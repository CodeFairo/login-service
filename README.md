# login-service (AndexTech IAM Multi-Aplicacion y Multi-Negocio)

Microservicio centralizado de identidad, autenticacion y autorizacion (**IAM**) construido con **Quarkus 4.0.2.1**, **Java 21**, **PostgreSQL**, **Flyway** (esquema dedicado `auth`), **SmallRye JWT (`RS256` + `JWKS`)** y **BCrypt**.

Disenado para atender multiples aplicaciones y multiples negocios (tenants) desde un unico motor RBAC normalizado, habilitado inicialmente para el aplicativo **Inmobiliaria — Venta de Terrenos** (`appCode = INMOBILIARIA`), y preparado para absorber futuras aplicaciones (incluido `ctrlbiz` en el futuro) sin cambios de esquema ni codigo.

---

## 1. Arquitectura de Base de Datos (`schema: auth`)

El modelo RBAC normalizado evita crear tablas por rubro o flags booleanos en el JWT:

- `auth_application`: Aplicativos registrados (`INMOBILIARIA`, TTL de tokens, sesiones maximas).
- `auth_tenant`: Empresas/negocios dentro de cada aplicacion (`code`, `external_business_id`, `business_type`).
- `auth_user`: Identidad global unica (`public_id` UUID, `email`, `username`, `password_hash`, `must_change_password`, `token_version`, `failed_attempts`, `locked_until`, `status`).
- `auth_user_external_identity`: Identidades externas (`FIREBASE`, `GOOGLE`) para federacion futura.
- `auth_module` & `auth_permission`: Modulos y permisos atomicos (`PROYECTO:READ`, `LOTE:PRICE_MANAGE`, `SEPARACION:CREATE`, `COBRANZA:REGISTER_PAYMENT`, etc.).
- `auth_role` & `auth_role_permission`: Roles plantilla de la aplicacion (`tenant_id IS NULL`) o personalizados por negocio (`tenant_id IS NOT NULL`).
- `auth_user_tenant_access`, `auth_user_tenant_role`, `auth_user_permission_override`: Membresia del usuario por negocio, sus roles y excepciones `GRANT` / `DENY`.
  - Formula efectiva: `(Permisos de Roles ∪ GRANT) \ DENY`.
- `auth_refresh_token`: Refresh tokens almacenados como **SHA-256** con `family_id` para rotacion segura y deteccion de reuso.
- `auth_audit_log`: Auditoria de seguridad (`LOGIN_OK`, `LOGIN_FAIL`, `ACCOUNT_LOCKED`, `REFRESH_REUSE_DETECTED`, `TENANT_SWITCH`, etc.).

---

## 2. Endpoints Principales (`root-path: /identity/api`)

### Autenticacion (`/identity/api/v1/auth`)
- `POST /v1/auth/login`: Login con `identifier`, `password`, `appCode` y `tenantCode` opcional.
- `POST /v1/auth/change-temporary-password`: Reemplaza clave temporal usando `temporaryChangeToken`.
- `POST /v1/auth/refresh`: Rotacion de refresh token y emision de nuevo access token.
- `POST /v1/auth/switch-tenant`: Cambia de empresa activa sin volver a autenticar.
- `POST /v1/auth/change-password`: Cambio voluntario de clave autenticado.
- `POST /v1/auth/logout` / `POST /v1/auth/logout-all`: Cierre de sesion actual o todas las sesiones.
- `GET /v1/auth/me`: Perfil, negocio activo, roles y permisos efectivos.
- `GET /v1/auth/.well-known/jwks.json`: Claves publicas RSA (`JWKS` RFC 7517).

### Administracion RBAC (`/identity/api/v1/admin`)
- `POST /v1/admin/bootstrap`: Crea el primer `ADMIN_PLATAFORMA` cuando la BD esta vacia.
- `POST /v1/admin/tenants` y `GET /v1/admin/applications/{appCode}/tenants`
- `GET /v1/admin/applications/{appCode}/catalog`
- `POST /v1/admin/users`, `POST /v1/admin/users/{userId}/tenant-access`, `GET /v1/admin/tenants/{tenantId}/users`
- `PUT /v1/admin/tenants/{tenantId}/users/{userId}/roles`
- `PUT /v1/admin/tenants/{tenantId}/users/{userId}/overrides`
- `POST /v1/admin/users/{userId}/reset-temporary-password`, `POST /v1/admin/users/{userId}/unlock`
- `POST /v1/admin/roles`

---

## 3. Ejecucion y Pruebas

### Pruebas automatizadas (H2 en modo PostgreSQL + Flyway validate)
```shell
./mvnw.cmd test
```

### Modo desarrollo (PostgreSQL local en puerto 8086)
```shell
./mvnw.cmd quarkus:dev
```
Swagger UI: `http://localhost:8086/q/swagger-ui`

### Build de produccion
```shell
./mvnw.cmd package -DskipTests
java -jar target/quarkus-app/quarkus-run.jar
```

---

## 4. Integracion con Microservicios Consumidores (ej. `inmobiliaria-service`) y Gateway

En cualquier microservicio Quarkus consumidor, no es necesario conectarse a la BD `auth` ni copiar archivos `.pem`:
```properties
mp.jwt.verify.publickey.location=http://login-service:8080/identity/api/v1/auth/.well-known/jwks.json
mp.jwt.verify.publickey.algorithm=RS256
mp.jwt.verify.issuer=https://auth.andextech.org
mp.jwt.verify.groups-claim=groups
```

En `ctrlbiz-infrastructure/gateway-filters/src/main/resources/application.properties`:
```properties
spring.cloud.gateway.routes[2].id=login-service
spring.cloud.gateway.routes[2].uri=lb://login-service
spring.cloud.gateway.routes[2].predicates[0]=Path=/identity/api/**
```
