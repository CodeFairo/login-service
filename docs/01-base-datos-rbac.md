# 01 - Base de Datos y Modelo RBAC (`schema: auth`)

## 1. Estrategia de Esquema y Flyway
- Esquema exclusivo en PostgreSQL: **`auth`** (`quarkus.flyway.schemas=auth`, `quarkus.hibernate-orm.database.default-schema=auth`).
- Hibernate usa `quarkus.hibernate-orm.schema-management.strategy=validate` en todos los ambientes (incluyendo `%test`), garantizando sincronía exacta entre entidades JPA y scripts SQL de `src/main/resources/db/migration/`.

## 2. Las 13 Tablas Normalizadas (`V1__init_auth_schema.sql`)
| Tabla | Responsabilidad |
| :--- | :--- |
| `auth_application` | Catálogo de aplicaciones (`code` único ej. `INMOBILIARIA`, `audience`, TTL access/refresh, `max_active_sessions`). |
| `auth_tenant` | Empresas/negocios por aplicación (`code` único por app, `external_business_id` hacia el MS de negocio, `business_type`). |
| `auth_user` | Identidad única global (`public_id` UUID, `email`, `username`, `password_hash`, `must_change_password`, `token_version`, `failed_attempts`, `locked_until`, `status`). |
| `auth_user_external_identity` | Proveedores federados (`FIREBASE`, `GOOGLE`) preparados para SSO o migraciones futuras. |
| `auth_module` | Agrupadores funcionales por aplicación (`PROYECTO`, `LOTE`, `COBRANZA`, etc.). |
| `auth_permission` | Permisos atómicos (`code` ej. `LOTE:PRICE_MANAGE`, `UNIQUE(application_id, code)`). |
| `auth_role` | Roles plantilla del sistema (`tenant_id IS NULL`) o roles personalizados de una empresa (`tenant_id IS NOT NULL`). |
| `auth_role_permission` | Matriz N:M entre roles y permisos. |
| `auth_user_tenant_access` | Membresía de un usuario en una empresa de una aplicación (`tenant_id IS NULL` solo para administradores globales de plataforma). |
| `auth_user_tenant_role` | Uno o más roles asignados al usuario en esa empresa. |
| `auth_user_permission_override` | Excepciones puntuales por usuario-empresa con `effect` (`GRANT` o `DENY`). |
| `auth_refresh_token` | Sesiones activas almacenando `token_hash` (**SHA-256**, nunca texto plano) y `family_id`. |
| `auth_audit_log` | Bitácora inmutable de eventos de seguridad. |

## 3. Cálculo de Permisos Efectivos
`PermissionResolverService` calcula los permisos activos para una relación `auth_user_tenant_access`:

```text
Permisos Efectivos = (Unión de permisos activos de sus roles ∪ Overrides GRANT) \ Overrides DENY
```
`DENY` siempre prevalece sobre cualquier permiso heredado por rol o `GRANT`.

## 4. Semilla Base `INMOBILIARIA` (`V2__seed_inmobiliaria_rbac.sql` + `V3__seed_embudo_ventas_rbac.sql`)
- **11 módulos:** `EMBUDO` (`V3`, `display_order = 0`), `PROYECTO`, `LOTE`, `CLIENTE`, `COTIZACION`, `SEPARACION`, `CONTRATO`, `COBRANZA`, `COMISION`, `SEGURIDAD`, `REPORTE`.
- **40 permisos atómicos** (`35` en `V2` + `5` en `V3` para `EMBUDO`: `EMBUDO:READ_OWN`, `EMBUDO:READ_ALL`, `EMBUDO:CREATE`, `EMBUDO:UPDATE`, `EMBUDO:ASSIGN`).
- **6 roles plantilla:** `ADMIN_PLATAFORMA`, `GERENTE_INMOBILIARIO`, `JEFE_VENTAS`, `ASESOR_INMOBILIARIO`, `CAJA_COBRANZAS`, `LEGAL_CONTRATOS`.
  - `ADMIN_PLATAFORMA` y `GERENTE_INMOBILIARIO`: los 5 permisos `EMBUDO:*`.
  - `JEFE_VENTAS`: `EMBUDO:READ_ALL`, `EMBUDO:CREATE`, `EMBUDO:UPDATE`, `EMBUDO:ASSIGN`.
  - `ASESOR_INMOBILIARIO`: `EMBUDO:READ_OWN`, `EMBUDO:CREATE`, `EMBUDO:UPDATE`.
  - `CAJA_COBRANZAS` y `LEGAL_CONTRATOS`: sin acceso a `EMBUDO`.

## 5. Reglas para Nuevas Migraciones Flyway (`V3__...`)
1. Nunca editar migraciones ya versionadas (`V1`, `V2`); crear siempre `V3__descripcion.sql`, `V4__...`.
2. Mantener SQL estándar compatible tanto con **PostgreSQL 16** como con **H2 (`MODE=PostgreSQL`)** para que `./mvnw.cmd test` valide siempre las migraciones reales.
3. No crear índices con expresiones funcionales como `LOWER(columna)` (H2 no los soporta; los emails y usernames ya se persisten normalizados en minúsculas).
