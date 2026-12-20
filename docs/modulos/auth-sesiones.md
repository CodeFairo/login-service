# Módulo: Autenticación y Sesiones (`/v1/auth`)

## 1. Propósito y Paquetes
Gestiona el ciclo de vida de sesión del usuario final para cualquier aplicación registrada: login, desafío de clave temporal, rotación de refresh token, cambio de empresa activa (`switch-tenant`), cambio de contraseña, cierre de sesión y exposición de llaves públicas `JWKS`.
- **Clases clave:** `AuthResource`, `AuthenticationService`, `JwtTokenService`, `RefreshTokenService`, `RefreshTokenRevocationService`, `LoginAttemptService`, `JwksService`.

## 2. Endpoints (`/identity/api/v1/auth`)
| Método y Ruta | Seguridad | Descripción |
| :--- | :--- | :--- |
| `POST /login` | `@PermitAll` | Autentica por `email` o `username` + `password` + `appCode` + `tenantCode?`. |
| `POST /change-temporary-password` | `@PermitAll` | Consume `temporaryChangeToken`, guarda nueva clave BCrypt e incrementa `tokenVersion`. |
| `POST /refresh` | `@PermitAll` | Rota `refreshToken` y emite nuevo par `accessToken` + `refreshToken` recalculando permisos efectivos. |
| `POST /switch-tenant` | `@Authenticated` | Cambia de empresa activa dentro de la misma aplicación sin pedir contraseña de nuevo. |
| `POST /change-password` | `@Authenticated` | Cambio voluntario validando `currentPassword`; incrementa `tokenVersion` y revoca sesiones. |
| `POST /logout` | `@PermitAll` | Revoca la familia del `refreshToken` enviado. |
| `POST /logout-all` | `@Authenticated` | Incrementa `tokenVersion` y revoca todos los refresh tokens activos del usuario. |
| `GET /me` | `@Authenticated` | Devuelve perfil, empresa activa, empresas disponibles, roles y permisos efectivos vigentes. |
| `GET /.well-known/jwks.json` | `@PermitAll` | Devuelve el conjunto `JWKS` RSA público para verificación desacoplada en otros microservicios. |

## 3. Reglas de Negocio Críticas
1. **Orden de validación en `login`:** Aplicación activa -> Usuario existe -> `status == ACTIVE` -> Verificación de bloqueo (`lockedUntil`) -> Validación BCrypt -> Registro/reseteo de intentos -> Acceso activo a la aplicación -> Verificación `mustChangePassword` -> Selección de `tenant` (explícito, `is_default`, o primero disponible) -> Emisión de tokens.
2. **Desafío de contraseña temporal:** Si `mustChangePassword == true`, el login **no** emite sesión ni refresh token; responde `403 PASSWORD_CHANGE_REQUIRED` con `details.temporaryChangeToken` (TTL 180s) y `details.tempTokenExpiresAtEpochMs`.
3. **Límite de sesiones concurrentes:** Controlado por `auth_application.max_active_sessions` (5 para `INMOBILIARIA`); al superarlo se revoca la familia más antigua.

## 4. Códigos de Error Principales
- `401 INVALID_CREDENTIALS` (incluye `details.failedAttempts`, `remainingAttempts`, `maxAttempts`)
- `423 ACCOUNT_LOCKED` (incluye `details.lockedUntil`, `remainingMinutes`)
- `403 PASSWORD_CHANGE_REQUIRED` (incluye `details.temporaryChangeToken`, `tempTokenExpiresAtEpochMs`)
- `403 USER_INACTIVE` | `NO_APPLICATION_ACCESS` | `TENANT_ACCESS_DENIED`
- `401 INVALID_TEMP_TOKEN` | `INVALID_TOKEN_PURPOSE` | `SESSION_INVALIDATED`
- `401 INVALID_REFRESH_TOKEN` | `REFRESH_TOKEN_EXPIRED` | `REFRESH_TOKEN_REUSED`
