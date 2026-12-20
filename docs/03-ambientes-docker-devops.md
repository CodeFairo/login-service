# 03 - Ambientes, Docker y DevOps

## 1. Archivos de Perfil Quarkus (`src/main/resources/`)
| Archivo | Activación | Uso |
| :--- | :--- | :--- |
| `application.properties` | Siempre | Configuración base (`root-path=/identity/api`, schema `auth`, Flyway, CORS build-time, defaults de seguridad y Eureka). |
| `application-dev.properties` | `quarkus:dev` | Puerto `8086`, PostgreSQL local (`localhost:5432`), llaves `jwt/dev-*.pem`, Eureka apagado por defecto. |
| `application-cert.properties` | `QUARKUS_PROFILE=cert` | Contenedor `login-service-cert`, `LOGIN-SERVICE-CERT`, BD `ctrlbiz-db-cert`, llaves en `/run/secrets`. |
| `application-prod.properties` | `QUARKUS_PROFILE=prod` | Contenedor `login-service-prod`, `LOGIN-SERVICE`, BD `ctrlbiz-db` (schema `auth`), llaves en `/run/secrets`. |
| `application-test.properties` | `mvnw test` | H2 en memoria (`MODE=PostgreSQL`), `DB_KIND=h2` inyectado por Surefire. |

> **Importante:** `application-test.properties` debe permanecer en `src/main/resources/` junto a `application.properties` (Quarkus ignora `src/test/resources/application-test.properties` si no hay un `application.properties` en esa misma carpeta).

## 2. Coexistencia en el Servidor (`ctrlbiz-network`)
`login-service` comparte VPS, red Docker `ctrlbiz-network`, Eureka y Spring Cloud Gateway con CtrlBiz:
- `docker-compose.cert.yml` -> levanta `login-service-cert` con `--env-file .env.cert`.
- `docker-compose.prod.yml` -> levanta `login-service-prod` con `--env-file .env.prod`.
- Las llaves privadas RSA se montan en solo lectura desde `./secrets/cert` y `./secrets/prod` hacia `/run/secrets` (excluidas de Git en `.gitignore`).

Para la secuencia exacta de comandos `openssl`, actualización del Gateway, Docker Compose y `bootstrap` del primer administrador, consultar [`../DEPLOYMENT.md`](../DEPLOYMENT.md).
