# 04 - Ecosistema de Proyectos y Responsabilidades

## 1. Mapa de Repositorios en `D:\WORKSPACES\CTRLBIZ\`
| Proyecto | Rol en el Ecosistema | Puerto Dev / Ruta Gateway |
| :--- | :--- | :--- |
| **`login-service`** | IAM centralizado multi-app y multi-empresa (usuarios, credenciales, sesiones, RBAC, JWKS). | `:8086` / `/identity/api/**` (y `/cert/identity/api/**`) |
| **`terrabiz-frontend`** | Frontend Angular 22 exclusivo para inmobiliarias y venta de terrenos (`appCode = INMOBILIARIA`). | `:4200` / Firebase Hosting `terrabiz-app` & `terrabiz-cert` |
| **`ctrlbiz-infrastructure`** | `eureka-server` (`:8761`) + `gateway-filters` (`:8080`, `https://api.ctrlbiz.app`) compartido por todos los servicios. | `:8080` |
| **`inmobiliaria-service`** *(próximo MS)* | Lógica operativa inmobiliaria: proyectos, etapas, manzanas, lotes, precios, clientes, cotizaciones, separaciones, contratos, cobranzas y comisiones. | `:8087` / `/inmobiliaria/api/**` (y `/cert/inmobiliaria/api/**`) |
| **`ctrlbiz-*`** *(actual)* | Monolito modular + Angular 20 + Flutter de gimnasios/tiendas/grass. **No modificar** desde tareas de TerraBiz; migrará su login a `login-service` en una fase futura. | `:8085` / `/ctrlbiz/api/**` |

## 2. Frontera de Datos entre `login-service` e `inmobiliaria-service`
- **`login-service` (schema `auth`)** almacena únicamente identidad (`uid`, `public_id`, `email`, `full_name`, `document_number`, `phone`), pertenencia a empresas (`auth_tenant` con `external_business_id`) y permisos (`roles`, `overrides`).
- **`inmobiliaria-service` (schema `inmobiliaria`)** almacenará las tablas de negocio referenciando `tenant_id` y `usuario_id` (`uid` del JWT) sin duplicar contraseñas ni tablas de sesiones.
- Cuando se da de alta una nueva empresa inmobiliaria, su ID en `inmobiliaria-service` se guarda como `external_business_id` en `auth.auth_tenant`, viajando en cada JWT como claim `tenantId`.
