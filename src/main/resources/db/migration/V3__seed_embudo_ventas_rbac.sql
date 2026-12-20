-- ============================================================================
-- V3: Modulo RBAC EMBUDO (Embudo de Ventas y Agenda Comercial) para INMOBILIARIA
-- SQL estandar compatible con PostgreSQL 16 y H2 (MODE=PostgreSQL)
-- ============================================================================

INSERT INTO auth.auth_module (application_id, code, name, description, display_order, is_active)
SELECT a.id, 'EMBUDO', 'Embudo de Ventas y Agenda',
       'Pipeline comercial, cadencia de seguimiento y agenda de visitas', 0, TRUE
FROM auth.auth_application a
WHERE a.code = 'INMOBILIARIA'
  AND NOT EXISTS (
      SELECT 1 FROM auth.auth_module m
      WHERE m.application_id = a.id AND m.code = 'EMBUDO'
  );

INSERT INTO auth.auth_permission (application_id, module_id, code, name, description, is_active)
SELECT a.id, mod.id, p.code, p.name, p.description, TRUE
FROM auth.auth_application a
JOIN auth.auth_module mod ON mod.application_id = a.id AND mod.code = 'EMBUDO'
JOIN (
    VALUES
        ('EMBUDO:READ_OWN', 'Ver mi embudo y agenda',          'Consultar leads y agenda asignados al propio asesor'),
        ('EMBUDO:READ_ALL', 'Ver embudo de todo el equipo',    'Consultar pipeline, metricas y agenda de todos los asesores'),
        ('EMBUDO:CREATE',   'Registrar prospectos',            'Registrar nuevos prospectos en el embudo comercial'),
        ('EMBUDO:UPDATE',   'Gestionar seguimiento y visitas', 'Registrar llamadas, agendar visitas, cambiar etapas y descartar prospectos'),
        ('EMBUDO:ASSIGN',   'Asignar y reasignar prospectos',  'Asignar o transferir prospectos entre asesores comerciales')
) AS p(code, name, description) ON 1 = 1
WHERE a.code = 'INMOBILIARIA'
  AND NOT EXISTS (
      SELECT 1 FROM auth.auth_permission existing
      WHERE existing.application_id = a.id AND existing.code = p.code
  );

-- ADMIN_PLATAFORMA: los 5 permisos EMBUDO:*
INSERT INTO auth.auth_role_permission (role_id, permission_id)
SELECT r.id, p.id
FROM auth.auth_role r
JOIN auth.auth_application a ON a.id = r.application_id AND a.code = 'INMOBILIARIA'
JOIN auth.auth_permission p ON p.application_id = a.id
WHERE r.code = 'ADMIN_PLATAFORMA' AND r.tenant_id IS NULL
  AND p.code IN ('EMBUDO:READ_OWN', 'EMBUDO:READ_ALL', 'EMBUDO:CREATE', 'EMBUDO:UPDATE', 'EMBUDO:ASSIGN')
  AND NOT EXISTS (
      SELECT 1 FROM auth.auth_role_permission rp
      WHERE rp.role_id = r.id AND rp.permission_id = p.id
  );

-- GERENTE_INMOBILIARIO: los 5 permisos EMBUDO:*
INSERT INTO auth.auth_role_permission (role_id, permission_id)
SELECT r.id, p.id
FROM auth.auth_role r
JOIN auth.auth_application a ON a.id = r.application_id AND a.code = 'INMOBILIARIA'
JOIN auth.auth_permission p ON p.application_id = a.id
WHERE r.code = 'GERENTE_INMOBILIARIO' AND r.tenant_id IS NULL
  AND p.code IN ('EMBUDO:READ_OWN', 'EMBUDO:READ_ALL', 'EMBUDO:CREATE', 'EMBUDO:UPDATE', 'EMBUDO:ASSIGN')
  AND NOT EXISTS (
      SELECT 1 FROM auth.auth_role_permission rp
      WHERE rp.role_id = r.id AND rp.permission_id = p.id
  );

-- JEFE_VENTAS: vista total del equipo, alta, gestion y asignacion
INSERT INTO auth.auth_role_permission (role_id, permission_id)
SELECT r.id, p.id
FROM auth.auth_role r
JOIN auth.auth_application a ON a.id = r.application_id AND a.code = 'INMOBILIARIA'
JOIN auth.auth_permission p ON p.application_id = a.id
WHERE r.code = 'JEFE_VENTAS' AND r.tenant_id IS NULL
  AND p.code IN ('EMBUDO:READ_ALL', 'EMBUDO:CREATE', 'EMBUDO:UPDATE', 'EMBUDO:ASSIGN')
  AND NOT EXISTS (
      SELECT 1 FROM auth.auth_role_permission rp
      WHERE rp.role_id = r.id AND rp.permission_id = p.id
  );

-- ASESOR_INMOBILIARIO: solo sus propios leads y agenda
INSERT INTO auth.auth_role_permission (role_id, permission_id)
SELECT r.id, p.id
FROM auth.auth_role r
JOIN auth.auth_application a ON a.id = r.application_id AND a.code = 'INMOBILIARIA'
JOIN auth.auth_permission p ON p.application_id = a.id
WHERE r.code = 'ASESOR_INMOBILIARIO' AND r.tenant_id IS NULL
  AND p.code IN ('EMBUDO:READ_OWN', 'EMBUDO:CREATE', 'EMBUDO:UPDATE')
  AND NOT EXISTS (
      SELECT 1 FROM auth.auth_role_permission rp
      WHERE rp.role_id = r.id AND rp.permission_id = p.id
  );
