-- ============================================================================
-- V2: Semilla base RBAC para Aplicativo INMOBILIARIA (Venta de Terrenos)
-- ============================================================================

INSERT INTO auth.auth_application (
    code, name, description, audience,
    access_token_ttl_minutes, refresh_token_ttl_days, max_active_sessions, is_active
) VALUES (
    'INMOBILIARIA',
    'Sistema Inmobiliario - Venta de Terrenos',
    'Plataforma comercial, inventario de lotes, separaciones, contratos y cobranzas inmobiliarias',
    'INMOBILIARIA',
    30,
    7,
    5,
    TRUE
);

-- Modulos funcionales de INMOBILIARIA
INSERT INTO auth.auth_module (application_id, code, name, description, display_order, is_active)
SELECT a.id, m.code, m.name, m.description, m.display_order, TRUE
FROM auth.auth_application a
JOIN (
    VALUES
        ('PROYECTO',   'Proyectos y Urbanizaciones', 'Proyectos, etapas, manzanas y habilitaciones urbanas', 1),
        ('LOTE',       'Inventario de Lotes',        'Lotes/terrenos, estados y listas de precios por m2',   2),
        ('CLIENTE',    'Clientes y Prospectos',      'Leads, compradores titulares y copropietarios',        3),
        ('COTIZACION', 'Cotizaciones y Proformas',   'Simulador al contado/financiado y descuentos',         4),
        ('SEPARACION', 'Separaciones y Reservas',    'Reservas temporales, arras y validacion de vouchers',  5),
        ('CONTRATO',   'Contratos de Compraventa',   'Minutas, contratos, transferencias y resoluciones',    6),
        ('COBRANZA',   'Cobranzas y Cronogramas',    'Cuotas/letras, recaudacion, moras y refinanciamiento', 7),
        ('COMISION',   'Comisiones Comerciales',     'Calculo y liquidacion de comisiones de venta',         8),
        ('SEGURIDAD',  'Seguridad del Negocio',      'Gestion de colaboradores, asesores y roles',           9),
        ('REPORTE',    'Reportes e Indicadores',     'Dashboards de ventas, cartera e inventario',           10)
) AS m(code, name, description, display_order)
  ON a.code = 'INMOBILIARIA';

-- 35 Permisos atomicos de INMOBILIARIA
INSERT INTO auth.auth_permission (application_id, module_id, code, name, description, is_active)
SELECT a.id, mod.id, p.code, p.name, p.description, TRUE
FROM auth.auth_application a
JOIN auth.auth_module mod ON mod.application_id = a.id
JOIN (
    VALUES
        -- PROYECTO
        ('PROYECTO', 'PROYECTO:READ',               'Ver proyectos',                    'Consultar proyectos, etapas y manzanas'),
        ('PROYECTO', 'PROYECTO:CREATE',             'Crear proyectos',                  'Registrar nuevos proyectos o urbanizaciones'),
        ('PROYECTO', 'PROYECTO:UPDATE',             'Editar proyectos',                 'Actualizar datos y configuracion de proyectos'),
        -- LOTE
        ('LOTE', 'LOTE:READ',                       'Ver lotes',                        'Consultar plano e inventario de terrenos'),
        ('LOTE', 'LOTE:CREATE',                     'Crear lotes',                      'Registrar lotes o manzaneo'),
        ('LOTE', 'LOTE:UPDATE',                     'Editar lotes',                     'Modificar linderos, area o caracteristicas'),
        ('LOTE', 'LOTE:CHANGE_STATUS',              'Cambiar estado de lote',           'Cambiar estado entre disponible, bloqueado, separado o vendido'),
        ('LOTE', 'LOTE:PRICE_MANAGE',               'Gestionar precios de lotes',       'Definir o actualizar precio base y precio por m2'),
        -- CLIENTE
        ('CLIENTE', 'CLIENTE:READ',                 'Ver clientes y prospectos',        'Consultar cartera de leads y compradores'),
        ('CLIENTE', 'CLIENTE:CREATE',               'Registrar clientes',               'Dar de alta prospectos y compradores'),
        ('CLIENTE', 'CLIENTE:UPDATE',               'Editar clientes',                  'Actualizar datos personales o copropietarios'),
        -- COTIZACION
        ('COTIZACION', 'COTIZACION:READ',           'Ver cotizaciones',                 'Consultar proformas y simulaciones'),
        ('COTIZACION', 'COTIZACION:CREATE',         'Emitir cotizaciones',              'Generar proformas al contado o financiadas'),
        ('COTIZACION', 'COTIZACION:DISCOUNT_APPROVE','Aprobar descuentos',              'Autorizar descuentos especiales sobre lista'),
        -- SEPARACION
        ('SEPARACION', 'SEPARACION:READ',           'Ver separaciones',                 'Consultar reservas de terrenos'),
        ('SEPARACION', 'SEPARACION:CREATE',         'Registrar separacion',             'Separar un lote y registrar abono inicial'),
        ('SEPARACION', 'SEPARACION:VALIDATE_VOUCHER','Validar voucher de separacion',   'Confirmar abono/deposito de separacion'),
        ('SEPARACION', 'SEPARACION:CANCEL',         'Anular separacion',                'Liberar lote por desistimiento o vencimiento'),
        -- CONTRATO
        ('CONTRATO', 'CONTRATO:READ',               'Ver contratos',                    'Consultar minutas y contratos de compraventa'),
        ('CONTRATO', 'CONTRATO:CREATE',             'Generar contrato',                 'Crear contrato de compraventa de lote'),
        ('CONTRATO', 'CONTRATO:APPROVE',            'Aprobar contrato',                 'Dar conformidad legal/gerencial al contrato'),
        ('CONTRATO', 'CONTRATO:RESOLVE',            'Resolver contrato',                'Ejecutar resolucion o transferencia de contrato'),
        -- COBRANZA
        ('COBRANZA', 'COBRANZA:READ',               'Ver cronogramas y pagos',          'Consultar letras, cuotas y morosidad'),
        ('COBRANZA', 'COBRANZA:REGISTER_PAYMENT',   'Registrar pago de cuota',          'Registrar cobranza de inicial o letras'),
        ('COBRANZA', 'COBRANZA:ANNUL_PAYMENT',      'Anular pago',                      'Extornar o anular un pago registrado'),
        ('COBRANZA', 'COBRANZA:REFINANCE',          'Refinanciar cronograma',           'Reprogramar cuotas o condonar moras'),
        -- COMISION
        ('COMISION', 'COMISION:READ_OWN',           'Ver comisiones propias',           'Consultar mis comisiones generadas'),
        ('COMISION', 'COMISION:READ_ALL',           'Ver todas las comisiones',         'Consultar comisiones de todo el equipo comercial'),
        ('COMISION', 'COMISION:LIQUIDATE',          'Liquidar comisiones',              'Aprobar y liquidar pago de comisiones'),
        -- SEGURIDAD
        ('SEGURIDAD', 'USUARIO_NEGOCIO:READ',       'Ver usuarios del negocio',         'Listar colaboradores y asesores de la empresa'),
        ('SEGURIDAD', 'USUARIO_NEGOCIO:MANAGE',     'Gestionar usuarios del negocio',   'Crear/desactivar usuarios y asignar roles'),
        ('SEGURIDAD', 'ROL_NEGOCIO:MANAGE',         'Gestionar roles del negocio',      'Crear o modificar roles personalizados del negocio'),
        -- REPORTE
        ('REPORTE', 'REPORTE:VENTAS',               'Reporte de ventas',                'Dashboard comercial, cotizaciones y separaciones'),
        ('REPORTE', 'REPORTE:CARTERA',              'Reporte de cartera y cobranzas',   'Flujo de caja, vencimientos y morosidad'),
        ('REPORTE', 'REPORTE:INVENTARIO',           'Reporte de inventario',            'Disponibilidad y valorizacion de terrenos')
) AS p(mod_code, code, name, description)
  ON mod.code = p.mod_code
WHERE a.code = 'INMOBILIARIA';

-- 6 Roles plantilla del sistema para INMOBILIARIA (tenant_id IS NULL)
INSERT INTO auth.auth_role (application_id, tenant_id, code, name, description, is_system, is_active)
SELECT a.id, NULL, r.code, r.name, r.description, TRUE, TRUE
FROM auth.auth_application a
JOIN (
    VALUES
        ('ADMIN_PLATAFORMA',     'Administrador de Plataforma', 'Administracion global SaaS del aplicativo Inmobiliaria'),
        ('GERENTE_INMOBILIARIO', 'Gerente Inmobiliario',        'Acceso total a la operacion y seguridad de su empresa inmobiliaria'),
        ('JEFE_VENTAS',          'Jefe de Ventas',              'Gestion de proyectos, precios, aprobacion de descuentos y equipo'),
        ('ASESOR_INMOBILIARIO',  'Asesor Inmobiliario',         'Atencion de prospectos, cotizaciones, separaciones y comisiones propias'),
        ('CAJA_COBRANZAS',       'Caja y Cobranzas',            'Validacion de abonos, cobro de cuotas y control de cartera'),
        ('LEGAL_CONTRATOS',      'Legal y Contratos',           'Revision documental, emision y aprobacion de contratos')
) AS r(code, name, description)
  ON a.code = 'INMOBILIARIA';

-- ADMIN_PLATAFORMA: todos los permisos
INSERT INTO auth.auth_role_permission (role_id, permission_id)
SELECT r.id, p.id
FROM auth.auth_role r
JOIN auth.auth_application a ON a.id = r.application_id AND a.code = 'INMOBILIARIA'
JOIN auth.auth_permission p ON p.application_id = a.id
WHERE r.code = 'ADMIN_PLATAFORMA' AND r.tenant_id IS NULL;

-- GERENTE_INMOBILIARIO: todos los permisos del negocio
INSERT INTO auth.auth_role_permission (role_id, permission_id)
SELECT r.id, p.id
FROM auth.auth_role r
JOIN auth.auth_application a ON a.id = r.application_id AND a.code = 'INMOBILIARIA'
JOIN auth.auth_permission p ON p.application_id = a.id
WHERE r.code = 'GERENTE_INMOBILIARIO' AND r.tenant_id IS NULL;

-- JEFE_VENTAS
INSERT INTO auth.auth_role_permission (role_id, permission_id)
SELECT r.id, p.id
FROM auth.auth_role r
JOIN auth.auth_application a ON a.id = r.application_id AND a.code = 'INMOBILIARIA'
JOIN auth.auth_permission p ON p.application_id = a.id
WHERE r.code = 'JEFE_VENTAS' AND r.tenant_id IS NULL
  AND p.code IN (
      'PROYECTO:READ', 'PROYECTO:CREATE', 'PROYECTO:UPDATE',
      'LOTE:READ', 'LOTE:CREATE', 'LOTE:UPDATE', 'LOTE:CHANGE_STATUS', 'LOTE:PRICE_MANAGE',
      'CLIENTE:READ', 'CLIENTE:CREATE', 'CLIENTE:UPDATE',
      'COTIZACION:READ', 'COTIZACION:CREATE', 'COTIZACION:DISCOUNT_APPROVE',
      'SEPARACION:READ', 'SEPARACION:CREATE', 'SEPARACION:CANCEL',
      'CONTRATO:READ',
      'COMISION:READ_ALL',
      'USUARIO_NEGOCIO:READ',
      'REPORTE:VENTAS', 'REPORTE:INVENTARIO'
  );

-- ASESOR_INMOBILIARIO
INSERT INTO auth.auth_role_permission (role_id, permission_id)
SELECT r.id, p.id
FROM auth.auth_role r
JOIN auth.auth_application a ON a.id = r.application_id AND a.code = 'INMOBILIARIA'
JOIN auth.auth_permission p ON p.application_id = a.id
WHERE r.code = 'ASESOR_INMOBILIARIO' AND r.tenant_id IS NULL
  AND p.code IN (
      'PROYECTO:READ',
      'LOTE:READ',
      'CLIENTE:READ', 'CLIENTE:CREATE', 'CLIENTE:UPDATE',
      'COTIZACION:READ', 'COTIZACION:CREATE',
      'SEPARACION:READ', 'SEPARACION:CREATE',
      'COMISION:READ_OWN'
  );

-- CAJA_COBRANZAS
INSERT INTO auth.auth_role_permission (role_id, permission_id)
SELECT r.id, p.id
FROM auth.auth_role r
JOIN auth.auth_application a ON a.id = r.application_id AND a.code = 'INMOBILIARIA'
JOIN auth.auth_permission p ON p.application_id = a.id
WHERE r.code = 'CAJA_COBRANZAS' AND r.tenant_id IS NULL
  AND p.code IN (
      'PROYECTO:READ',
      'LOTE:READ',
      'CLIENTE:READ',
      'SEPARACION:READ', 'SEPARACION:VALIDATE_VOUCHER',
      'CONTRATO:READ',
      'COBRANZA:READ', 'COBRANZA:REGISTER_PAYMENT', 'COBRANZA:ANNUL_PAYMENT', 'COBRANZA:REFINANCE',
      'REPORTE:CARTERA'
  );

-- LEGAL_CONTRATOS
INSERT INTO auth.auth_role_permission (role_id, permission_id)
SELECT r.id, p.id
FROM auth.auth_role r
JOIN auth.auth_application a ON a.id = r.application_id AND a.code = 'INMOBILIARIA'
JOIN auth.auth_permission p ON p.application_id = a.id
WHERE r.code = 'LEGAL_CONTRATOS' AND r.tenant_id IS NULL
  AND p.code IN (
      'PROYECTO:READ',
      'LOTE:READ',
      'CLIENTE:READ', 'CLIENTE:UPDATE',
      'SEPARACION:READ',
      'CONTRATO:READ', 'CONTRATO:CREATE', 'CONTRATO:APPROVE', 'CONTRATO:RESOLVE'
  );
