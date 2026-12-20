# 00 - Arquitectura de `login-service`

## 1. Propósito del Microservicio
`login-service` es el motor centralizado de **Identidad, Autenticación y Autorización (IAM)** para múltiples aplicaciones y múltiples empresas (multi-tenant).

- **Primer aplicativo soportado:** `INMOBILIARIA` (consumido por **TerraBiz**).
- **Extensibilidad sin DDL:** Incorporar futuras aplicaciones (o migrar `ctrlbiz` más adelante) solo requiere registrar catálogo en tablas RBAC (`auth_application`, `auth_module`, `auth_permission`, `auth_role`), sin agregar columnas ni `if/switch` por rubro.

## 2. Stack Tecnológico
- **Lenguaje y Runtime:** Java `21` + **Quarkus `4.0.2.1`**
- **Persistencia y Migraciones:** Hibernate ORM Panache + Flyway sobre PostgreSQL 16 (esquema aislado `auth`).
- **Seguridad:** SmallRye JWT (`RS256`), endpoint público **JWKS** (RFC 7517), hashing BCrypt (`BcryptUtil`, factor 12).
- **Pruebas:** `@QuarkusTest` + RestAssured + H2 (`MODE=PostgreSQL`).
- **Service Discovery:** Cliente ligero Eureka (`EurekaRegistrationLifecycle`) activable por configuración.

## 3. Estructura de Paquetes (`src/main/java/org/andextech/login/`)
```text
org.andextech.login
├── auth/          # Recursos REST (/v1/auth, /v1/admin), AuthenticationService y DTOs
├── access/        # Modelo RBAC, PermissionResolverService y AccessManagementService
├── user/          # AuthUser, identidades externas, PasswordHasher y LoginAttemptService
├── token/         # Emisión JWT RS256, rotación SHA-256 de Refresh Tokens y JwksService
├── security/      # AuthContext (@RequestScoped), CustomJwtAuthMechanism, TokenVersionFilter, @RequiresPermission
└── shared/        # BusinessException, GlobalExceptionMapper, SecurityAuditService y Eureka
```

## 4. Flujo de Capas e Invariantes
1. **`Resource`** recibe y valida DTOs (`@Valid`), delega toda lógica al `Service`.
2. **`Service`** aplica reglas transaccionales, aislamiento multi-tenant y auditoría.
3. **`Repository` (Panache)** encapsula consultas parametrizadas JPQL sobre el esquema `auth`.
4. **Regla de Oro:** Ninguna tabla ni regla operativa de negocios (`lotes`, `contratos`, `membresías`, `finanzas`) debe vivir en `login-service`. Esos dominios pertenecen a sus propios microservicios (`inmobiliaria-service`, `ctrlbiz-backend`, etc.).
