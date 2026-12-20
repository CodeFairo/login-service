# Módulo: Administración de Usuarios, Empresas y RBAC (`/v1/admin`)

## 1. Propósito y Paquetes
Permite inicializar el primer administrador de plataforma, registrar empresas (`tenants`), consultar el catálogo RBAC por aplicación y administrar el ciclo completo de usuarios, roles y permisos puntuales por negocio con aislamiento estricto entre empresas.
- **Clases clave:** `AdminAccessResource`, `AccessManagementService`, `PermissionResolverService`, `RequiresPermissionInterceptor`.

## 2. Endpoints (`/identity/api/v1/admin`)
| Método y Ruta | Autorización | Descripción |
| :--- | :--- | :--- |
| `POST /bootstrap` | `@PermitAll` + `X-Bootstrap-Secret` opcional | Crea el primer `ADMIN_PLATAFORMA` **únicamente** si `auth_user` tiene `0` registros (`409` después). |
| `POST /tenants` | `@RolesAllowed("ADMIN_PLATAFORMA")` | Registra una nueva empresa (`tenant`) dentro de una aplicación. |
| `GET /applications/{appCode}/tenants` | `USUARIO_NEGOCIO:READ` | Lista todas las empresas (si es `ADMIN_PLATAFORMA`) o solo la empresa activa del usuario. |
| `GET /applications/{appCode}/catalog` | `USUARIO_NEGOCIO:READ` o `ROL_NEGOCIO:MANAGE` | Devuelve módulos, permisos y roles disponibles (plantilla + custom del `tenantCode`). |
| `POST /users` | `USUARIO_NEGOCIO:MANAGE` | Crea usuario nuevo y le asigna acceso + roles en un negocio (soporta `mustChangePassword`). |
| `POST /users/{userId}/tenant-access` | `USUARIO_NEGOCIO:MANAGE` | Otorga acceso a una empresa adicional para un usuario global ya existente. |
| `GET /tenants/{tenantId}/users` | `USUARIO_NEGOCIO:READ` | Lista los usuarios del negocio con sus roles, overrides y estado de bloqueo. |
| `PUT /tenants/{tenantId}/users/{userId}/roles` | `USUARIO_NEGOCIO:MANAGE` | Reemplaza los roles del usuario en ese negocio e incrementa `tokenVersion`. |
| `PATCH /tenants/{tenantId}/users/{userId}/status` | `USUARIO_NEGOCIO:MANAGE` | Activa (`ACTIVE`) o suspende (`SUSPENDED`) la cuenta del usuario en vivo, incrementa `tokenVersion` y revoca sesiones si pasa a `SUSPENDED`. |
| `PUT /tenants/{tenantId}/users/{userId}/overrides` | `USUARIO_NEGOCIO:MANAGE` | Configura excepciones `GRANT` / `DENY` por permiso e incrementa `tokenVersion`. |
| `POST /users/{userId}/reset-temporary-password` | `USUARIO_NEGOCIO:MANAGE` | Asigna clave temporal, activa `mustChangePassword=true`, incrementa `tokenVersion` y revoca sesiones. |
| `POST /users/{userId}/unlock` | `USUARIO_NEGOCIO:MANAGE` | Limpia `failedAttempts` y `lockedUntil` de un usuario bloqueado. |
| `POST /roles` | `ROL_NEGOCIO:MANAGE` | Crea un rol personalizado para la empresa (`tenant_id != null`) o global (solo `ADMIN_PLATAFORMA`). |
| `PUT /roles/{roleId}` | `ROL_NEGOCIO:MANAGE` | Actualiza nombre, descripción y permisos de un rol personalizado o, si es `ADMIN_PLATAFORMA`, también roles plantilla de negocio (el rol `ADMIN_PLATAFORMA` es inmutable `403 SYSTEM_ROLE_IMMUTABLE`) e incrementa `tokenVersion` de los usuarios afectados. |

## 3. Reglas de Aislamiento Multi-Empresa (Invariantes)
1. **Alcance por Tenant (`verifyTenantScope`):** Un `GERENTE_INMOBILIARIO` (o cualquier rol no `ADMIN_PLATAFORMA`) solo puede listar, crear o modificar usuarios y roles cuyo `tenantId` coincida exactamente con el claim `tid` de su JWT (`403 TENANT_ACCESS_DENIED` en caso contrario).
2. **Protección de escalamiento de privilegios:** Ningún usuario que no sea `ADMIN_PLATAFORMA` puede asignar el rol `ADMIN_PLATAFORMA` (`403 ROLE_ASSIGNMENT_FORBIDDEN`) ni crear roles globales sin `tenant`.
3. **Invalidación inmediata:** Todo cambio de roles, overrides o reseteo de clave incrementa `auth_user.token_version` para forzar renovación de claims.
