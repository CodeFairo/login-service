# 02 - Seguridad, Contrato JWT y JWKS para Otros Microservicios

## 1. Firma Asimétrica RS256 y Descubrimiento JWKS
- `login-service` firma los tokens con su clave privada RSA (`smallrye.jwt.sign.key.location`) incluyendo `kid` (`login.jwt.key-id`).
- Publica la clave pública en formato estándar RFC 7517 en:
  - Local dev: `GET http://localhost:8086/identity/api/v1/auth/.well-known/jwks.json`
  - Gateway cert: `GET https://api.ctrlbiz.app/cert/identity/api/v1/auth/.well-known/jwks.json`
  - Gateway prod: `GET https://api.ctrlbiz.app/identity/api/v1/auth/.well-known/jwks.json`

## 2. Payload Estándar del Access Token
```json
{
  "iss": "https://auth.andextech.org",
  "sub": "550e8400-e29b-41d4-a716-446655440000",
  "upn": "asesor@inmo.pe",
  "aud": "INMOBILIARIA",
  "uid": 104,
  "app": "INMOBILIARIA",
  "fullName": "CARLOS MENDOZA",
  "tid": 1,
  "tenantId": "1001",
  "tenantCode": "INMO-NORTE",
  "groups": ["ASESOR_INMOBILIARIO"],
  "perms": ["PROYECTO:READ", "LOTE:READ", "COTIZACION:CREATE", "SEPARACION:CREATE"],
  "tv": 0
}
```
- `tid`: ID interno en `auth.auth_tenant`.
- `tenantId`: `external_business_id` (ID de la empresa inmobiliaria en `inmobiliaria-service`).
- `groups`: Alimenta nativamente `@RolesAllowed` en MicroProfile JWT / Quarkus.
- `perms`: Lista de permisos efectivos para autorización fina (`@RequiresPermission`).
- `tv`: `token_version` para revocación inmediata de sesiones.

## 3. Cómo Integrar el Futuro `inmobiliaria-service` (Quarkus)
El nuevo microservicio de negocio **no debe conectarse al esquema `auth`**. Solo agrega `quarkus-smallrye-jwt` y configura:

```properties
mp.jwt.verify.publickey.location=${AUTH_JWKS_URL:http://localhost:8086/identity/api/v1/auth/.well-known/jwks.json}
mp.jwt.verify.publickey.algorithm=RS256
mp.jwt.verify.issuer=${AUTH_JWT_ISSUER:https://auth.andextech.org}
mp.jwt.verify.audiences=INMOBILIARIA
mp.jwt.verify.groups-claim=groups
```
En `cert`/`prod` dentro de `ctrlbiz-network`, `AUTH_JWKS_URL` puede apuntar directo por red interna Docker:
- Cert: `http://login-service-cert:8080/identity/api/v1/auth/.well-known/jwks.json`
- Prod: `http://login-service-prod:8080/identity/api/v1/auth/.well-known/jwks.json`

## 4. Mecanismos de Protección Activos
1. **Bloqueo anti fuerza bruta (`LoginAttemptService` en `REQUIRES_NEW`):** 5 intentos fallidos bloquean la cuenta por 15 minutos (`423 ACCOUNT_LOCKED`).
2. **Tokens temporales aislados (`TokenVersionFilter`):** El JWT de cambio de clave temporal lleva `purpose = "TEMP_PASSWORD_CHANGE"` (TTL 180s) y es rechazado con `401 INVALID_TOKEN_PURPOSE` en cualquier endpoint autenticado.
3. **Rotación y Detección de Robo de Refresh Token:** Cada `/v1/auth/refresh` invalida el token anterior y emite uno nuevo en la misma `family_id`. Si un token ya rotado vuelve a presentarse, `RefreshTokenRevocationService` (`REQUIRES_NEW`) revoca toda la familia y devuelve `401 REFRESH_TOKEN_REUSED`.
