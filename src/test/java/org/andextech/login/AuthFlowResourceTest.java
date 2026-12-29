package org.andextech.login;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

import java.util.List;
import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;

@QuarkusTest
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class AuthFlowResourceTest {

    private static String adminAccessToken;
    private static Long tenantNorteId;
    private static Long tenantSurId;
    private static Long asesorUserId;
    private static String tempChangeToken;
    private static String asesorRefreshTokenA;
    private static String asesorRefreshTokenB;
    private static String gerenteNorteToken;

    @Test
    @Order(1)
    void jwksEndpointExposesValidRsaPublicKey() {
        given()
                .when()
                .get("/v1/auth/.well-known/jwks.json")
                .then()
                .statusCode(200)
                .body("keys", hasSize(1))
                .body("keys[0].kty", equalTo("RSA"))
                .body("keys[0].use", equalTo("sig"))
                .body("keys[0].alg", equalTo("RS256"))
                .body("keys[0].kid", equalTo("andextech-auth-key-1"))
                .body("keys[0].n", notNullValue())
                .body("keys[0].e", notNullValue());
    }

    @Test
    @Order(2)
    void bootstrapPlatformAdminSucceedsOnceAndRejectsSecondAttempt() {
        given()
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "appCode", "INMOBILIARIA",
                        "email", "platform.admin@andextech.org",
                        "username", "platformadmin",
                        "fullName", "Admin Plataforma",
                        "password", "Admin123!",
                        "phone", "999000111"
                ))
                .when()
                .post("/v1/admin/bootstrap")
                .then()
                .statusCode(201)
                .body("email", equalTo("platform.admin@andextech.org"))
                .body("roles", hasItem("ADMIN_PLATAFORMA"));

        given()
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "appCode", "INMOBILIARIA",
                        "email", "other@andextech.org",
                        "fullName", "Otro Admin",
                        "password", "Admin123!"
                ))
                .when()
                .post("/v1/admin/bootstrap")
                .then()
                .statusCode(409)
                .body("code", equalTo("BOOTSTRAP_ALREADY_COMPLETED"));

        adminAccessToken = given()
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "identifier", "platform.admin@andextech.org",
                        "password", "Admin123!",
                        "appCode", "INMOBILIARIA"
                ))
                .when()
                .post("/v1/auth/login")
                .then()
                .statusCode(200)
                .body("accessToken", notNullValue())
                .body("roles", hasItem("ADMIN_PLATAFORMA"))
                .extract()
                .path("accessToken");
    }

    @Test
    @Order(3)
    void createTenantsAndCatalogForInmobiliaria() {
        Integer norteId = given()
                .header("Authorization", "Bearer " + adminAccessToken)
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "appCode", "INMOBILIARIA",
                        "code", "INMO-NORTE",
                        "name", "Inmobiliaria Horizonte Norte SAC",
                        "businessType", "VENTA_TERRENOS",
                        "externalBusinessId", "1001"
                ))
                .when()
                .post("/v1/admin/tenants")
                .then()
                .statusCode(201)
                .body("code", equalTo("INMO-NORTE"))
                .extract()
                .path("id");
        tenantNorteId = norteId.longValue();

        Integer surId = given()
                .header("Authorization", "Bearer " + adminAccessToken)
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "appCode", "INMOBILIARIA",
                        "code", "INMO-SUR",
                        "name", "Lotizadora Valle Sur SAC",
                        "businessType", "VENTA_TERRENOS",
                        "externalBusinessId", "1002"
                ))
                .when()
                .post("/v1/admin/tenants")
                .then()
                .statusCode(201)
                .body("code", equalTo("INMO-SUR"))
                .extract()
                .path("id");
        tenantSurId = surId.longValue();

        given()
                .header("Authorization", "Bearer " + adminAccessToken)
                .when()
                .get("/v1/admin/applications/INMOBILIARIA/catalog")
                .then()
                .statusCode(200)
                .body("appCode", equalTo("INMOBILIARIA"))
                .body("modules.code", hasItems("EMBUDO", "PROYECTO", "LOTE", "SEPARACION", "CONTRATO", "COBRANZA"))
                .body("roles.code", hasItems("GERENTE_INMOBILIARIO", "JEFE_VENTAS", "ASESOR_INMOBILIARIO", "CAJA_COBRANZAS", "LEGAL_CONTRATOS"));
    }

    @Test
    @Order(4)
    void createMultiTenantAdvisorWithTemporaryPassword() {
        Integer createdUserId = given()
                .header("Authorization", "Bearer " + adminAccessToken)
                .contentType(ContentType.JSON)
                .body(Map.ofEntries(
                        Map.entry("appCode", "INMOBILIARIA"),
                        Map.entry("tenantCode", "INMO-NORTE"),
                        Map.entry("email", "asesor@inmo.pe"),
                        Map.entry("username", "asesor1"),
                        Map.entry("fullName", "Carlos Mendoza"),
                        Map.entry("documentType", "DNI"),
                        Map.entry("documentNumber", "44556677"),
                        Map.entry("phone", "987654321"),
                        Map.entry("password", "Temp1234"),
                        Map.entry("mustChangePassword", true),
                        Map.entry("roleCodes", List.of("ASESOR_INMOBILIARIO"))
                ))
                .when()
                .post("/v1/admin/users")
                .then()
                .statusCode(201)
                .body("mustChangePassword", equalTo(true))
                .body("roles", hasItem("ASESOR_INMOBILIARIO"))
                .body("effectivePermissions", hasItems("EMBUDO:READ_OWN", "EMBUDO:CREATE", "EMBUDO:UPDATE", "LOTE:READ", "SEPARACION:CREATE", "COMISION:READ_OWN"))
                .extract()
                .path("userId");
        asesorUserId = createdUserId.longValue();

        given()
                .header("Authorization", "Bearer " + adminAccessToken)
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "appCode", "INMOBILIARIA",
                        "tenantCode", "INMO-SUR",
                        "roleCodes", List.of("JEFE_VENTAS"),
                        "defaultAccess", false
                ))
                .when()
                .post("/v1/admin/users/" + asesorUserId + "/tenant-access")
                .then()
                .statusCode(201)
                .body("roles", hasItem("JEFE_VENTAS"))
                .body("effectivePermissions", hasItems("EMBUDO:READ_ALL", "EMBUDO:ASSIGN", "LOTE:PRICE_MANAGE"));
    }

    @Test
    @Order(5)
    void temporaryPasswordChallengeBlocksProtectedAccessUntilChanged() {
        Response loginChallenge = given()
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "identifier", "asesor@inmo.pe",
                        "password", "Temp1234",
                        "appCode", "INMOBILIARIA"
                ))
                .when()
                .post("/v1/auth/login")
                .then()
                .statusCode(403)
                .body("code", equalTo("PASSWORD_CHANGE_REQUIRED"))
                .body("details.temporaryChangeToken", notNullValue())
                .extract()
                .response();

        tempChangeToken = loginChallenge.path("details.temporaryChangeToken");

        // El token temporal no debe servir para endpoints protegidos
        given()
                .header("Authorization", "Bearer " + tempChangeToken)
                .when()
                .get("/v1/auth/me")
                .then()
                .statusCode(401)
                .body("code", equalTo("INVALID_TOKEN_PURPOSE"));

        // Cambiar clave temporal
        given()
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "temporaryChangeToken", tempChangeToken,
                        "identifier", "asesor@inmo.pe",
                        "newPassword", "AsesorSecure2026!"
                ))
                .when()
                .post("/v1/auth/change-temporary-password")
                .then()
                .statusCode(204);

        // Login exitoso tras cambio de clave
        Response okLogin = given()
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "identifier", "asesor1",
                        "password", "AsesorSecure2026!",
                        "appCode", "INMOBILIARIA"
                ))
                .when()
                .post("/v1/auth/login")
                .then()
                .statusCode(200)
                .body("activeTenant.code", equalTo("INMO-NORTE"))
                .body("availableTenants", hasSize(2))
                .body("roles", hasItem("ASESOR_INMOBILIARIO"))
                .body("permissions", hasItems("LOTE:READ", "SEPARACION:CREATE", "COMISION:READ_OWN"))
                .extract()
                .response();

        asesorRefreshTokenA = okLogin.path("refreshToken");
    }

    @Test
    @Order(6)
    void permissionOverridesGrantAndDenyReflectOnRefresh() {
        given()
                .header("Authorization", "Bearer " + adminAccessToken)
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "overrides", List.of(
                                Map.of(
                                        "permissionCode", "COTIZACION:DISCOUNT_APPROVE",
                                        "effect", "GRANT",
                                        "reason", "Autorizacion temporal de descuento"
                                ),
                                Map.of(
                                        "permissionCode", "SEPARACION:CREATE",
                                        "effect", "DENY",
                                        "reason", "Restriccion puntual"
                                )
                        )
                ))
                .when()
                .put("/v1/admin/tenants/" + tenantNorteId + "/users/" + asesorUserId + "/overrides")
                .then()
                .statusCode(200)
                .body("effectivePermissions", hasItem("COTIZACION:DISCOUNT_APPROVE"))
                .body("effectivePermissions", not(hasItem("SEPARACION:CREATE")));

        // Rotar refresh token A -> B y verificar permisos actualizados
        Response refreshed = given()
                .contentType(ContentType.JSON)
                .body(Map.of("refreshToken", asesorRefreshTokenA))
                .when()
                .post("/v1/auth/refresh")
                .then()
                .statusCode(200)
                .body("permissions", hasItem("COTIZACION:DISCOUNT_APPROVE"))
                .body("permissions", not(hasItem("SEPARACION:CREATE")))
                .extract()
                .response();

        asesorRefreshTokenB = refreshed.path("refreshToken");
        String accessTokenB = refreshed.path("accessToken");

        // Cambiar de negocio a INMO-SUR (donde es JEFE_VENTAS)
        given()
                .header("Authorization", "Bearer " + accessTokenB)
                .contentType(ContentType.JSON)
                .body(Map.of("tenantCode", "INMO-SUR"))
                .when()
                .post("/v1/auth/switch-tenant")
                .then()
                .statusCode(200)
                .body("activeTenant.code", equalTo("INMO-SUR"))
                .body("roles", hasItem("JEFE_VENTAS"))
                .body("permissions", hasItems("LOTE:PRICE_MANAGE", "REPORTE:VENTAS"));
    }

    @Test
    @Order(7)
    void refreshTokenReuseDetectionRevokesEntireFamily() {
        // Reutilizar asesorRefreshTokenA (ya rotado a B) debe disparar deteccion de reuso y revocar B
        given()
                .contentType(ContentType.JSON)
                .body(Map.of("refreshToken", asesorRefreshTokenA))
                .when()
                .post("/v1/auth/refresh")
                .then()
                .statusCode(401)
                .body("code", equalTo("REFRESH_TOKEN_REUSED"));

        // El token B de la misma familia tambien quedo revocado
        given()
                .contentType(ContentType.JSON)
                .body(Map.of("refreshToken", asesorRefreshTokenB))
                .when()
                .post("/v1/auth/refresh")
                .then()
                .statusCode(401)
                .body("code", equalTo("REFRESH_TOKEN_REUSED"));
    }

    @Test
    @Order(8)
    void tenantIsolationPreventsCrossTenantAdministration() {
        given()
                .header("Authorization", "Bearer " + adminAccessToken)
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "appCode", "INMOBILIARIA",
                        "tenantCode", "INMO-NORTE",
                        "email", "gerente.norte@inmo.pe",
                        "fullName", "Gerente Norte",
                        "password", "Gerente123!",
                        "mustChangePassword", false,
                        "roleCodes", List.of("GERENTE_INMOBILIARIO")
                ))
                .when()
                .post("/v1/admin/users")
                .then()
                .statusCode(201);

        gerenteNorteToken = given()
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "identifier", "gerente.norte@inmo.pe",
                        "password", "Gerente123!",
                        "appCode", "INMOBILIARIA"
                ))
                .when()
                .post("/v1/auth/login")
                .then()
                .statusCode(200)
                .extract()
                .path("accessToken");

        // Gerente de INMO-NORTE puede listar usuarios de INMO-NORTE
        given()
                .header("Authorization", "Bearer " + gerenteNorteToken)
                .when()
                .get("/v1/admin/tenants/" + tenantNorteId + "/users")
                .then()
                .statusCode(200);

        // Gerente de INMO-NORTE NO puede consultar ni administrar INMO-SUR
        given()
                .header("Authorization", "Bearer " + gerenteNorteToken)
                .when()
                .get("/v1/admin/tenants/" + tenantSurId + "/users")
                .then()
                .statusCode(403)
                .body("code", equalTo("TENANT_ACCESS_DENIED"));
    }

    @Test
    @Order(9)
    void accountLockoutAfterFiveFailedAttemptsAndAdminUnlock() {
        for (int i = 1; i <= 4; i++) {
            given()
                    .contentType(ContentType.JSON)
                    .body(Map.of(
                            "identifier", "asesor@inmo.pe",
                            "password", "WrongPass" + i,
                            "appCode", "INMOBILIARIA"
                    ))
                    .when()
                    .post("/v1/auth/login")
                    .then()
                    .statusCode(401)
                    .body("code", equalTo("INVALID_CREDENTIALS"))
                    .body("details.failedAttempts", equalTo(i));
        }

        // 5to intento -> bloqueo 423
        given()
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "identifier", "asesor@inmo.pe",
                        "password", "WrongPass5",
                        "appCode", "INMOBILIARIA"
                ))
                .when()
                .post("/v1/auth/login")
                .then()
                .statusCode(423)
                .body("code", equalTo("ACCOUNT_LOCKED"));

        // Gerente del mismo negocio desbloquea la cuenta
        given()
                .header("Authorization", "Bearer " + gerenteNorteToken)
                .when()
                .post("/v1/admin/users/" + asesorUserId + "/unlock")
                .then()
                .statusCode(204);

        // Login vuelve a funcionar
        given()
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "identifier", "asesor@inmo.pe",
                        "password", "AsesorSecure2026!",
                        "appCode", "INMOBILIARIA"
                ))
                .when()
                .post("/v1/auth/login")
                .then()
                .statusCode(200);
    }

    @Test
    @Order(10)
    void suspendAndReactivateUserRevokesLiveSession() {
        String asesorToken = given()
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "identifier", "asesor@inmo.pe",
                        "password", "AsesorSecure2026!",
                        "appCode", "INMOBILIARIA"
                ))
                .when()
                .post("/v1/auth/login")
                .then()
                .statusCode(200)
                .extract()
                .path("accessToken");

        // Suspender cuenta revoca sesion activa inmediatamente
        given()
                .contentType(ContentType.JSON)
                .header("Authorization", "Bearer " + gerenteNorteToken)
                .body(Map.of("status", "SUSPENDED"))
                .when()
                .patch("/v1/admin/tenants/" + tenantNorteId + "/users/" + asesorUserId + "/status")
                .then()
                .statusCode(200)
                .body("status", equalTo("SUSPENDED"));

        given()
                .header("Authorization", "Bearer " + asesorToken)
                .when()
                .get("/v1/auth/me")
                .then()
                .statusCode(401)
                .body("code", equalTo("USER_INACTIVE"));

        given()
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "identifier", "asesor@inmo.pe",
                        "password", "AsesorSecure2026!",
                        "appCode", "INMOBILIARIA"
                ))
                .when()
                .post("/v1/auth/login")
                .then()
                .statusCode(403)
                .body("code", equalTo("USER_INACTIVE"));

        // Reactivar cuenta permite volver a iniciar sesion
        given()
                .contentType(ContentType.JSON)
                .header("Authorization", "Bearer " + gerenteNorteToken)
                .body(Map.of("status", "ACTIVE"))
                .when()
                .patch("/v1/admin/tenants/" + tenantNorteId + "/users/" + asesorUserId + "/status")
                .then()
                .statusCode(200)
                .body("status", equalTo("ACTIVE"));

        given()
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "identifier", "asesor@inmo.pe",
                        "password", "AsesorSecure2026!",
                        "appCode", "INMOBILIARIA"
                ))
                .when()
                .post("/v1/auth/login")
                .then()
                .statusCode(200);
    }

    @Test
    @Order(11)
    void customRoleUpdateRefreshesPermissionsAndProtectsSystemRoles() {
        Number customRoleId = given()
                .contentType(ContentType.JSON)
                .header("Authorization", "Bearer " + gerenteNorteToken)
                .body(Map.of(
                        "appCode", "INMOBILIARIA",
                        "tenantCode", "INMO-NORTE",
                        "code", "SUPERVISOR_CAMPO",
                        "name", "Supervisor de Campo",
                        "description", "Supervision en obra",
                        "permissionCodes", List.of("PROYECTO:READ", "LOTE:READ")
                ))
                .when()
                .post("/v1/admin/roles")
                .then()
                .statusCode(201)
                .body("code", equalTo("SUPERVISOR_CAMPO"))
                .body("system", equalTo(false))
                .extract()
                .path("id");

        given()
                .contentType(ContentType.JSON)
                .header("Authorization", "Bearer " + gerenteNorteToken)
                .body(Map.of(
                        "name", "Supervisor Senior de Campo",
                        "description", "Supervision y clientes",
                        "permissionCodes", List.of("PROYECTO:READ", "LOTE:READ", "CLIENTE:READ")
                ))
                .when()
                .put("/v1/admin/roles/" + customRoleId.longValue())
                .then()
                .statusCode(200)
                .body("name", equalTo("Supervisor Senior de Campo"))
                .body("permissionCodes", hasItems("PROYECTO:READ", "LOTE:READ", "CLIENTE:READ"));

        // Intentar modificar un rol plantilla del sistema como gerente de negocio debe rechazarse con 403
        Integer systemRoleId = given()
                .header("Authorization", "Bearer " + gerenteNorteToken)
                .when()
                .get("/v1/admin/applications/INMOBILIARIA/catalog?tenantCode=INMO-NORTE")
                .then()
                .statusCode(200)
                .extract()
                .path("roles.find { it.code == 'ASESOR_INMOBILIARIO' }.id");

        List<String> originalAsesorPerms = given()
                .header("Authorization", "Bearer " + adminAccessToken)
                .when()
                .get("/v1/admin/applications/INMOBILIARIA/catalog")
                .then()
                .statusCode(200)
                .extract()
                .path("roles.find { it.code == 'ASESOR_INMOBILIARIO' }.permissionCodes");

        given()
                .contentType(ContentType.JSON)
                .header("Authorization", "Bearer " + gerenteNorteToken)
                .body(Map.of(
                        "name", "Intento Hackeo",
                        "description", "No permitido",
                        "permissionCodes", List.of("LOTE:READ")
                ))
                .when()
                .put("/v1/admin/roles/" + systemRoleId.longValue())
                .then()
                .statusCode(403)
                .body("code", equalTo("SYSTEM_ROLE_IMMUTABLE"));

        // ADMIN_PLATAFORMA SI puede editar roles plantilla de negocio (y restaurar permisos originales)
        given()
                .contentType(ContentType.JSON)
                .header("Authorization", "Bearer " + adminAccessToken)
                .body(Map.of(
                        "name", "Asesor Inmobiliario Comercial",
                        "description", "Actualizado por Admin Plataforma",
                        "permissionCodes", List.of("PROYECTO:READ", "LOTE:READ", "CLIENTE:READ")
                ))
                .when()
                .put("/v1/admin/roles/" + systemRoleId.longValue())
                .then()
                .statusCode(200)
                .body("name", equalTo("Asesor Inmobiliario Comercial"))
                .body("permissionCodes", hasItems("PROYECTO:READ", "LOTE:READ", "CLIENTE:READ"));

        given()
                .contentType(ContentType.JSON)
                .header("Authorization", "Bearer " + adminAccessToken)
                .body(Map.of(
                        "name", "Asesor Inmobiliario",
                        "description", "Atencion de prospectos, cotizaciones, separaciones y comisiones propias",
                        "permissionCodes", originalAsesorPerms
                ))
                .when()
                .put("/v1/admin/roles/" + systemRoleId.longValue())
                .then()
                .statusCode(200);

        // ADMIN_PLATAFORMA NO puede modificarse a si mismo
        Integer platformAdminRoleId = given()
                .header("Authorization", "Bearer " + adminAccessToken)
                .when()
                .get("/v1/admin/applications/INMOBILIARIA/catalog")
                .then()
                .statusCode(200)
                .extract()
                .path("roles.find { it.code == 'ADMIN_PLATAFORMA' }.id");

        given()
                .contentType(ContentType.JSON)
                .header("Authorization", "Bearer " + adminAccessToken)
                .body(Map.of(
                        "name", "Hack Admin",
                        "description", "No permitido",
                        "permissionCodes", List.of("LOTE:READ")
                ))
                .when()
                .put("/v1/admin/roles/" + platformAdminRoleId.longValue())
                .then()
                .statusCode(403)
                .body("code", equalTo("SYSTEM_ROLE_IMMUTABLE"));
    }

    @Test
    @Order(12)
    void adminPasswordResetRespectsMustChangePasswordFlag() {
        // 1) Reset con mustChangePassword=false permite login directo (200)
        given()
                .contentType(ContentType.JSON)
                .header("Authorization", "Bearer " + gerenteNorteToken)
                .body(Map.of(
                        "temporaryPassword", "DirectPass2026!",
                        "mustChangePassword", false
                ))
                .when()
                .post("/v1/admin/users/" + asesorUserId + "/reset-temporary-password")
                .then()
                .statusCode(204);

        given()
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "identifier", "asesor@inmo.pe",
                        "password", "DirectPass2026!",
                        "appCode", "INMOBILIARIA"
                ))
                .when()
                .post("/v1/auth/login")
                .then()
                .statusCode(200);

        // 2) Reset con mustChangePassword=true exige cambio obligatorio (403)
        given()
                .contentType(ContentType.JSON)
                .header("Authorization", "Bearer " + gerenteNorteToken)
                .body(Map.of(
                        "temporaryPassword", "TempAgain2026!",
                        "mustChangePassword", true
                ))
                .when()
                .post("/v1/admin/users/" + asesorUserId + "/reset-temporary-password")
                .then()
                .statusCode(204);

        given()
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "identifier", "asesor@inmo.pe",
                        "password", "TempAgain2026!",
                        "appCode", "INMOBILIARIA"
                ))
                .when()
                .post("/v1/auth/login")
                .then()
                .statusCode(403)
                .body("code", equalTo("PASSWORD_CHANGE_REQUIRED"));
    }
}
