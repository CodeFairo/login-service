# 05 - Estándar de Documentación para Nuevos Módulos

## 1. Regla Obligatoria para Agentes y Desarrolladores
Cada vez que se agregue un nuevo módulo funcional en `login-service` (o cuando se cree el próximo microservicio `inmobiliaria-service` con su propia carpeta `docs/modulos/`), **se debe crear o actualizar su archivo `.md` dentro de `docs/modulos/`** y enlazarlo en `AGENTS.md`.

## 2. Cuándo Crear o Actualizar un `.md` en `docs/modulos/`
- Se agregan nuevos endpoints o se modifica un contrato request/response existente.
- Se añade una nueva aplicación al catálogo RBAC o nuevos permisos/roles en Flyway (`V3+`).
- Se implementa un nuevo flujo (ej. recuperación de clave por correo, invitaciones multi-empresa, OAuth/Firebase, auditoría administrativa).

## 3. Plantilla Estándar (`docs/modulos/<nombre-modulo>.md`)
```markdown
# Módulo: <Nombre del Módulo>

## 1. Propósito y Alcance
Resumen de qué problema resuelve y qué paquete Java lo implementa.

## 2. Entidades / Tablas Involucradas
Tablas del esquema y migración Flyway asociada.

## 3. Endpoints y Contratos
- `MÉTODO /ruta` — Rol o `@RequiresPermission` requerido, request/response resumido.

## 4. Reglas de Negocio e Invariantes
Validaciones críticas, aislamiento multi-tenant y efectos colaterales (tokenVersion, revocación, auditoría).

## 5. Códigos de Error (`BusinessException`)
Tabla o lista de códigos (`400`, `401`, `403`, `404`, `409`, `423`).
```
