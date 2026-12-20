# AGENTS.md — `login-service`

## 1) Resumen Rápido
- **Rol:** Microservicio IAM centralizado multi-aplicación y multi-empresa (`org.andextech.login`).
- **Stack:** Java `21`, Quarkus `4.0.2.1`, PostgreSQL 16 (esquema aislado `auth` con Flyway), SmallRye JWT (`RS256` + `JWKS`), BCrypt (`BcryptUtil`), Eureka opcional (`LOGIN-SERVICE` / `LOGIN-SERVICE-CERT`).
- **Primer vertical activo:** `INMOBILIARIA` (consumido por `../terrabiz-frontend`). Preparado para futuras apps y futura migración de `ctrlbiz` sin cambios DDL.

## 2) Mapa de Documentación (`docs/`) — Leer según la tarea
Antes de modificar código, consulta el documento específico en `docs/`:
- [`docs/00-arquitectura.md`](docs/00-arquitectura.md) — Capas, paquetes e invariante de desacoplamiento de dominio.
- [`docs/01-base-datos-rbac.md`](docs/01-base-datos-rbac.md) — Las 13 tablas del esquema `auth`, fórmula `(Roles ∪ GRANT) \ DENY`, semilla `INMOBILIARIA` y reglas Flyway.
- [`docs/02-seguridad-jwt-jwks.md`](docs/02-seguridad-jwt-jwks.md) — Claims del JWT, endpoint `JWKS`, rotación de refresh tokens, lockout `423` e integración con `inmobiliaria-service`.
- [`docs/03-ambientes-docker-devops.md`](docs/03-ambientes-docker-devops.md) — Perfiles `dev`/`cert`/`prod`/`test`, Docker Compose en `ctrlbiz-network` y referencia a [`DEPLOYMENT.md`](DEPLOYMENT.md).
- [`docs/04-ecosistema-proyectos.md`](docs/04-ecosistema-proyectos.md) — Relación entre `login-service`, `terrabiz-frontend`, `ctrlbiz-infrastructure` y el próximo `inmobiliaria-service`.
- [`docs/05-estandar-documentacion-modulos.md`](docs/05-estandar-documentacion-modulos.md) — **Regla obligatoria** y plantilla para documentar nuevos módulos.

### Documentación por Módulo (`docs/modulos/`)
- [`docs/modulos/auth-sesiones.md`](docs/modulos/auth-sesiones.md) — Endpoints `/v1/auth/*` (login, clave temporal, refresh, switch-tenant, logout, me, jwks).
- [`docs/modulos/admin-usuarios-tenants.md`](docs/modulos/admin-usuarios-tenants.md) — Endpoints `/v1/admin/*` (bootstrap, tenants, usuarios, roles, overrides, aislamiento multi-empresa).

> **Regla de mantenimiento:** Todo nuevo módulo, aplicación RBAC o cambio de contrato API **debe** crear o actualizar su `.md` en `docs/modulos/` y registrarse en esta lista.

## 3) Comandos (Windows PowerShell 5.1)
- No usar `&&` ni `||`; usar `;` y verificar `$LASTEXITCODE`.
- Dev local (`:8086`): `.\mvnw.cmd quarkus:dev`
- Tests (`AuthFlowResourceTest`, 9 tests sobre H2 + Flyway): `.\mvnw.cmd test`
- Empaquetado producción: `.\mvnw.cmd package -DskipTests`

## 4) Gotchas Críticos (No Romper)
1. **Cero lógica de negocio:** Nunca agregar tablas ni flags operativos de inmobiliaria o gimnasios en `login-service`.
2. **Quarkus 4:** Mantener `quarkus-junit` (no `quarkus-junit5`), `quarkus.hibernate-orm.schema-management.strategy=validate` y `application-test.properties` dentro de `src/main/resources/`.
3. **Flyway dual (PG16 + H2):** No usar índices funcionales como `LOWER(col)` en migraciones SQL.
4. **Transacciones `REQUIRES_NEW`:** Mantener en beans CDI separados (`LoginAttemptService`, `SecurityAuditService`, `RefreshTokenRevocationService`) para que no se reviertan al lanzar `BusinessException`.
5. **Bootstrap inicial:** Nunca insertar `ADMIN_PLATAFORMA` por SQL manual; usar `POST /identity/api/v1/admin/bootstrap`.
