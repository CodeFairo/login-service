# Guia de Despliegue Multi-Ambiente (`cert` y `prod`) — `login-service` + `TerraBiz`

Este documento detalla como desplegar **`login-service`** y **`terrabiz-frontend`** compartiendo el mismo servidor backend de **CtrlBiz** (`ctrlbiz-network`, Eureka, Spring Cloud Gateway y PostgreSQL) sin interferir con los servicios actuales de CtrlBiz, y publicando el frontend de TerraBiz en su propio proyecto de Firebase Hosting.

---

## 1. Topologia Compartida (`cert` y `prod`)

```text
[Firebase Project: ctrlbiz-app]            [Firebase Project: terrabiz-app]
  - ctrlbiz-app.web.app (prod)               - terrabiz-app.web.app (prod)
  - ctrlbiz-cert.web.app (cert)              - terrabiz-cert.web.app (cert)
                 \                                        /
                  \-----> https://api.ctrlbiz.app <------/
                                     |
                        [ctrlbiz-gateway :8080]
                       (ctrlbiz-network + Eureka)
          /--------------------------+--------------------------\
         v                           v                           v
 [ctrlbiz-backend-*]        [login-service-prod/cert]    [inmobiliaria-service-*]
  schema: ctrlbiz            schema: auth (Flyway)        (futuro MS negocio)
         |                           |
   ctrlbiz-db (prod) <---------------+
   ctrlbiz-db-cert (cert) <----------/
```

---

## 2. Paso 1 en el Servidor: Generar Llaves RSA Independientes (`cert` y `prod`)

En el servidor Linux (por ejemplo `/opt/ctrlbiz/login-service`), genera pares de llaves RSA 2048 en formato PKCS#8 completamente independientes para **certificacion** y **produccion**:

```bash
mkdir -p /opt/ctrlbiz/login-service/secrets/cert
mkdir -p /opt/ctrlbiz/login-service/secrets/prod

# --- Llaves CERTIFICACION ---
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 \
  -out /opt/ctrlbiz/login-service/secrets/cert/privateKey.pem
openssl rsa -pubout \
  -in /opt/ctrlbiz/login-service/secrets/cert/privateKey.pem \
  -out /opt/ctrlbiz/login-service/secrets/cert/publicKey.pem

# --- Llaves PRODUCCION ---
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 \
  -out /opt/ctrlbiz/login-service/secrets/prod/privateKey.pem
openssl rsa -pubout \
  -in /opt/ctrlbiz/login-service/secrets/prod/privateKey.pem \
  -out /opt/ctrlbiz/login-service/secrets/prod/publicKey.pem

chmod 644 /opt/ctrlbiz/login-service/secrets/*/publicKey.pem
chmod 600 /opt/ctrlbiz/login-service/secrets/*/privateKey.pem
```

> **Nota sobre permisos en contenedor:** Si tu Dockerfile usa usuario no-root (`185`), asegúrate de ajustar el dueño (`chown`) o `chmod 644` sobre `privateKey.pem` restringiendo el directorio padre (`chmod 700 secrets/*`). El `Dockerfile` raiz incluido en `login-service` ejecuta con `eclipse-temurin:21-jre-alpine` igual que `ctrlbiz-backend`.

---

## 3. Paso 2 en el Servidor: Actualizar `ctrlbiz-gateway` (`ctrlbiz-infrastructure`)

Asegura que la red externa `ctrlbiz-network`, `eureka-server`, `ctrlbiz-db` y `ctrlbiz-db-cert` esten levantados, y reconstruye solo `gateway-filters` para activar las rutas `/identity/api/**`, `/cert/identity/api/**`, `/inmobiliaria/api/**`, `/cert/inmobiliaria/api/**` y los origenes CORS de TerraBiz:

```bash
cd /opt/ctrlbiz/ctrlbiz-infrastructure
docker compose up --build -d gateway-filters
```

Verifica las rutas publicadas en el Gateway:
```bash
curl -s http://localhost:8080/actuator/gateway/routes | grep -E "login-service|inmobiliaria-service"
```

---

## 4. Paso 3 en el Servidor: Crear `.env.cert` / `.env.prod` y Levantar `login-service`

Dentro de `/opt/ctrlbiz/login-service`, copia `.env.example` a `.env.cert` y `.env.prod`:

### `.env.cert`
```dotenv
JDBC_URL=jdbc:postgresql://ctrlbiz-db-cert:5432/postgres
DB_USER=postgres
DB_PASSWORD=<PASSWORD_POSTGRES_CERT>
AUTH_JWT_ISSUER=https://cert.auth.andextech.org
AUTH_JWT_KEY_ID=andextech-auth-cert-1
JWT_KEYS_HOST_DIR=./secrets/cert
JWT_PRIVATE_KEY_LOCATION=/run/secrets/privateKey.pem
JWT_PUBLIC_KEY_LOCATION=/run/secrets/publicKey.pem
CORS_ORIGINS=https://terrabiz-cert.web.app,https://terrabiz-cert.firebaseapp.com,https://cert.terrabiz.app,https://cert.ctrlbiz.app
AUTH_BOOTSTRAP_SECRET=<SECRETO_UNICO_CERT>
```

### `.env.prod`
```dotenv
JDBC_URL=jdbc:postgresql://ctrlbiz-db:5432/postgres
DB_USER=postgres
DB_PASSWORD=<PASSWORD_POSTGRES_PROD>
AUTH_JWT_ISSUER=https://auth.andextech.org
AUTH_JWT_KEY_ID=andextech-auth-prod-1
JWT_KEYS_HOST_DIR=./secrets/prod
JWT_PRIVATE_KEY_LOCATION=/run/secrets/privateKey.pem
JWT_PUBLIC_KEY_LOCATION=/run/secrets/publicKey.pem
CORS_ORIGINS=https://terrabiz-app.web.app,https://terrabiz-app.firebaseapp.com,https://terrabiz.app,https://www.terrabiz.app,https://ctrlbiz.app,https://www.ctrlbiz.app
AUTH_BOOTSTRAP_SECRET=<SECRETO_UNICO_PROD>
```

Levanta cada ambiente de forma independiente:

```bash
# 1) Certificacion
cd /opt/ctrlbiz/login-service
docker compose --env-file .env.cert -f docker-compose.cert.yml up --build -d

# 2) Produccion
docker compose --env-file .env.prod -f docker-compose.prod.yml up --build -d
```

### Verificacion y Bootstrap Inicial (`ADMIN_PLATAFORMA`)
Espera ~15-25s a que Flyway cree el esquema `auth` y Eureka registre `LOGIN-SERVICE-CERT` y `LOGIN-SERVICE`, luego verifica el JWKS a traves del Gateway:

```bash
curl -s https://api.ctrlbiz.app/cert/identity/api/v1/auth/.well-known/jwks.json
curl -s https://api.ctrlbiz.app/identity/api/v1/auth/.well-known/jwks.json
```

Crea el primer administrador de plataforma (una sola vez por base de datos) usando `X-Bootstrap-Secret`:

```bash
curl -X POST https://api.ctrlbiz.app/cert/identity/api/v1/admin/bootstrap \
  -H "Content-Type: application/json" \
  -H "X-Bootstrap-Secret: <SECRETO_UNICO_CERT>" \
  -d '{
    "appCode": "INMOBILIARIA",
    "email": "admin@terrabiz.app",
    "username": "admin",
    "fullName": "Administrador TerraBiz",
    "password": "<CLAVE_SEGURA>",
    "phone": "999000111"
  }'
```

---

## 5. Paso 4: Crear `.env.cert` / `.env.prod` y Levantar `terrabiz-backend`

Dentro de `/opt/ctrlbiz/terrabiz-backend`, copia `.env.example` a `.env.cert` y `.env.prod`:

### `.env.cert`
```dotenv
JDBC_URL=jdbc:postgresql://ctrlbiz-db-cert:5432/postgres
DB_USER=postgres
DB_PASSWORD=<PASSWORD_POSTGRES_CERT>
AUTH_JWT_ISSUER=https://cert.auth.andextech.org
AUTH_JWKS_URL=http://login-service-cert:8080/identity/api/v1/auth/.well-known/jwks.json
IDENTITY_API_BASE_URL=http://login-service-cert:8080/identity/api
CORS_ORIGINS=https://terrabiz-cert.web.app,https://terrabiz-cert.firebaseapp.com,https://cert.terrabiz.app
```

### `.env.prod`
```dotenv
JDBC_URL=jdbc:postgresql://ctrlbiz-db:5432/postgres
DB_USER=postgres
DB_PASSWORD=<PASSWORD_POSTGRES_PROD>
AUTH_JWT_ISSUER=https://auth.andextech.org
AUTH_JWKS_URL=http://login-service-prod:8080/identity/api/v1/auth/.well-known/jwks.json
IDENTITY_API_BASE_URL=http://login-service-prod:8080/identity/api
CORS_ORIGINS=https://terrabiz-app.web.app,https://terrabiz-app.firebaseapp.com,https://terrabiz.app,https://www.terrabiz.app
```

Levanta cada ambiente (requiere que `login-service-*` ya esté activo para validar `JWKS`):

```bash
cd /opt/ctrlbiz/terrabiz-backend

# 1) Certificacion (registra INMOBILIARIA-SERVICE-CERT en Eureka)
docker compose --env-file .env.cert -f docker-compose.cert.yml up --build -d

# 2) Produccion (registra INMOBILIARIA-SERVICE en Eureka)
docker compose --env-file .env.prod -f docker-compose.prod.yml up --build -d
```

Verifica salud a través del Gateway:
```bash
curl -s https://api.ctrlbiz.app/cert/inmobiliaria/api/q/health
curl -s https://api.ctrlbiz.app/inmobiliaria/api/q/health
```

---

## 6. Paso 5: Configurar y Desplegar `terrabiz-frontend` en Firebase Hosting

1. En Firebase Console crea el proyecto **`terrabiz-app`** (o el ID de tu preferencia; si usas otro ID, actualizalo en `terrabiz-frontend/.firebaserc`).
2. Crea el sitio secundario de certificacion y vincula los targets con Firebase CLI:

```powershell
cd D:\WORKSPACES\CTRLBIZ\terrabiz-frontend
firebase login
firebase use terrabiz-app
firebase hosting:sites:create terrabiz-cert
firebase target:apply hosting prod terrabiz-app
firebase target:apply hosting cert terrabiz-cert
```

3. Despliega cada ambiente (requiere Node `22.24.0`):

```powershell
nvm use 22.24.0
npm run deploy:cert
npm run deploy:prod
```

- **Certificacion:** `https://terrabiz-cert.web.app` -> apunta a `https://api.ctrlbiz.app/cert/identity/api/v1`
- **Produccion:** `https://terrabiz-app.web.app` -> apunta a `https://api.ctrlbiz.app/identity/api/v1`
