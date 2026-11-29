-- =====================================================================
-- Sistema de Gestión Paolo's (SGP) - Versión 1.0 (Alineado al DAS 3FN)
-- Archivo: script_bd_v1.sql
-- Motor: PostgreSQL 15/16+ (compatible con Neon Cloud)
-- Re-ejecutable: usa IF NOT EXISTS y ON CONFLICT DO NOTHING.
-- =====================================================================

-- ---------- Secuencias para numeración de documentos ----------
CREATE SEQUENCE IF NOT EXISTS seq_boleta   START 1;
CREATE SEQUENCE IF NOT EXISTS seq_factura  START 1;
CREATE SEQUENCE IF NOT EXISTS seq_pedido   START 1;
CREATE SEQUENCE IF NOT EXISTS seq_despacho START 1;

-- =====================================================================
-- 1. SEGURIDAD, SEDES Y AUDITORÍA (CUS-10 y trazabilidad general)
-- =====================================================================
CREATE TABLE IF NOT EXISTS sede (
    id_sede    INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    codigo     VARCHAR(20)  NOT NULL UNIQUE,
    nombre     VARCHAR(80)  NOT NULL UNIQUE,
    tipo_sede  VARCHAR(20)  NOT NULL CHECK (tipo_sede IN ('TIENDA', 'PLANTA_CENTRAL')),
    direccion  VARCHAR(150),
    activo     BOOLEAN      NOT NULL DEFAULT TRUE
);

CREATE TABLE IF NOT EXISTS rol (
    id_rol       INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre_rol   VARCHAR(30)  NOT NULL UNIQUE,
    descripcion  VARCHAR(120) NOT NULL
);

CREATE TABLE IF NOT EXISTS usuario (
    id_usuario             INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_sede                INT REFERENCES sede(id_sede),
    id_rol                 INT NOT NULL REFERENCES rol(id_rol),
    username               VARCHAR(40)  NOT NULL UNIQUE,
    password_hash          VARCHAR(100) NOT NULL,
    nombres_completos      VARCHAR(100) NOT NULL,
    correo                 VARCHAR(120) UNIQUE,
    activo                 BOOLEAN      NOT NULL DEFAULT TRUE,
    requiere_cambio_clave  BOOLEAN      NOT NULL DEFAULT FALSE,
    fecha_creacion         TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS log_auditoria (
    id_log            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_usuario        INT REFERENCES usuario(id_usuario),
    id_sede           INT REFERENCES sede(id_sede),
    accion            VARCHAR(40) NOT NULL,
    modulo            VARCHAR(40) NOT NULL,
    entidad_afectada  VARCHAR(40) NOT NULL,
    id_registro       VARCHAR(40),
    detalle           TEXT,
    fecha_hora        TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- =====================================================================
-- 2. CATÁLOGO, RECETAS ESTÁNDAR E INVENTARIO (CUS-03, 04, 05, 07, 08)
-- =====================================================================
CREATE TABLE IF NOT EXISTS categoria_producto (
    id_categoria  INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre        VARCHAR(60) NOT NULL UNIQUE
);

CREATE TABLE IF NOT EXISTS producto (
    id_producto   INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_categoria  INT NOT NULL REFERENCES categoria_producto(id_categoria),
    codigo        VARCHAR(20)   NOT NULL UNIQUE,
    nombre        VARCHAR(100)  NOT NULL UNIQUE,
    precio_venta  NUMERIC(12,2) NOT NULL CHECK (precio_venta >= 0),
    activo        BOOLEAN       NOT NULL DEFAULT TRUE
);

CREATE TABLE IF NOT EXISTS insumo (
    id_insumo             INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    codigo                VARCHAR(20)   NOT NULL UNIQUE,
    nombre                VARCHAR(100)  NOT NULL UNIQUE,
    unidad_medida         VARCHAR(20)   NOT NULL,
    costo_unitario        NUMERIC(12,4) NOT NULL DEFAULT 0 CHECK (costo_unitario >= 0),
    stock_minimo_default  NUMERIC(12,4) NOT NULL CHECK (stock_minimo_default > 0),
    stock_optimo_default  NUMERIC(12,4) NOT NULL CHECK (stock_optimo_default >= stock_minimo_default),
    activo                BOOLEAN       NOT NULL DEFAULT TRUE
);

CREATE TABLE IF NOT EXISTS receta (
    id_receta               INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_producto             INT NOT NULL UNIQUE REFERENCES producto(id_producto) ON DELETE CASCADE,
    version                 INT NOT NULL DEFAULT 1,
    costo_total_produccion  NUMERIC(12,4) NOT NULL DEFAULT 0,
    activa                  BOOLEAN       NOT NULL DEFAULT TRUE,
    fecha_creacion          TIMESTAMPTZ   NOT NULL DEFAULT now(),
    fecha_actualizacion     TIMESTAMPTZ   NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS detalle_receta (
    id_detalle_receta   INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_receta           INT NOT NULL REFERENCES receta(id_receta) ON DELETE CASCADE,
    id_insumo           INT NOT NULL REFERENCES insumo(id_insumo),
    cantidad_requerida  NUMERIC(12,4) NOT NULL CHECK (cantidad_requerida > 0),
    UNIQUE (id_receta, id_insumo)
);

CREATE TABLE IF NOT EXISTS stock_sede (
    id_stock_sede        INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_sede              INT NOT NULL REFERENCES sede(id_sede),
    id_insumo            INT NOT NULL REFERENCES insumo(id_insumo),
    stock_actual         NUMERIC(12,4) NOT NULL DEFAULT 0,
    stock_minimo         NUMERIC(12,4) NOT NULL CHECK (stock_minimo > 0),
    stock_optimo         NUMERIC(12,4) NOT NULL CHECK (stock_optimo >= stock_minimo),
    fecha_actualizacion  TIMESTAMPTZ   NOT NULL DEFAULT now(),
    UNIQUE (id_sede, id_insumo)
);

-- =====================================================================
-- 3. CAJA Y VENTAS POS (CUS-01 y CUS-02)
-- =====================================================================
CREATE TABLE IF NOT EXISTS turno_caja (
    id_turno                 BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_sede                  INT NOT NULL REFERENCES sede(id_sede),
    id_usuario_apertura      INT NOT NULL REFERENCES usuario(id_usuario),
    id_usuario_supervisor    INT REFERENCES usuario(id_usuario),
    monto_inicial            NUMERIC(12,2) NOT NULL DEFAULT 0 CHECK (monto_inicial >= 0),
    efectivo_esperado        NUMERIC(12,2),
    tarjeta_esperado         NUMERIC(12,2),
    billetera_esperado       NUMERIC(12,2),
    efectivo_contado         NUMERIC(12,2),
    diferencia               NUMERIC(12,2),
    justificacion_descuadre  VARCHAR(300),
    estado_turno             VARCHAR(15) NOT NULL DEFAULT 'ABIERTO'
        CHECK (estado_turno IN ('ABIERTO', 'EN_CUADRE', 'CERRADO')),
    fecha_apertura           TIMESTAMPTZ NOT NULL DEFAULT now(),
    fecha_cierre             TIMESTAMPTZ
);
CREATE UNIQUE INDEX IF NOT EXISTS ux_turno_abierto_usuario
    ON turno_caja (id_usuario_apertura) WHERE estado_turno IN ('ABIERTO', 'EN_CUADRE');

CREATE TABLE IF NOT EXISTS venta (
    id_venta           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_turno           BIGINT NOT NULL REFERENCES turno_caja(id_turno),
    id_sede            INT NOT NULL REFERENCES sede(id_sede),
    id_usuario         INT NOT NULL REFERENCES usuario(id_usuario),
    tipo_comprobante   VARCHAR(10) NOT NULL CHECK (tipo_comprobante IN ('BOLETA', 'FACTURA')),
    serie_correlativo  VARCHAR(20) NOT NULL UNIQUE,
    tipo_venta         VARCHAR(15) NOT NULL DEFAULT 'MOSTRADOR'
        CHECK (tipo_venta IN ('MOSTRADOR', 'DELIVERY', 'TAKE_AWAY')),
    subtotal           NUMERIC(12,2) NOT NULL CHECK (subtotal >= 0),
    igv                NUMERIC(12,2) NOT NULL CHECK (igv >= 0),
    total              NUMERIC(12,2) NOT NULL CHECK (total >= 0),
    estado_venta       VARCHAR(15) NOT NULL DEFAULT 'COMPLETADA'
        CHECK (estado_venta IN ('COMPLETADA', 'ANULADA')),
    sincronizado       BOOLEAN NOT NULL DEFAULT TRUE,
    cliente_doc        VARCHAR(20),
    cliente_nombre     VARCHAR(120),
    fecha_hora         TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS detalle_venta (
    id_detalle_venta         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_venta                 BIGINT NOT NULL REFERENCES venta(id_venta) ON DELETE CASCADE,
    id_producto              INT NOT NULL REFERENCES producto(id_producto),
    cantidad                 INT NOT NULL CHECK (cantidad > 0),
    precio_unitario          NUMERIC(12,2) NOT NULL,
    costo_unitario_snapshot  NUMERIC(12,4) NOT NULL DEFAULT 0,
    subtotal_linea           NUMERIC(12,2) NOT NULL
);

CREATE TABLE IF NOT EXISTS pago_venta (
    id_pago              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_venta             BIGINT NOT NULL REFERENCES venta(id_venta) ON DELETE CASCADE,
    metodo_pago          VARCHAR(20) NOT NULL
        CHECK (metodo_pago IN ('EFECTIVO', 'TARJETA', 'BILLETERA_DIGITAL')),
    monto_recibido       NUMERIC(12,2),
    monto_pagado         NUMERIC(12,2) NOT NULL CHECK (monto_pagado >= 0),
    vuelto               NUMERIC(12,2) NOT NULL DEFAULT 0,
    codigo_autorizacion  VARCHAR(60),
    estado_pago          VARCHAR(15) NOT NULL DEFAULT 'APROBADO'
        CHECK (estado_pago IN ('APROBADO', 'RECHAZADO', 'PENDIENTE'))
);

-- =====================================================================
-- 4. MOVIMIENTOS, ALERTAS Y ABASTECIMIENTO (CUS-03, 04, 05, 06, 07)
-- =====================================================================
CREATE TABLE IF NOT EXISTS movimiento_inventario (
    id_movimiento         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_sede               INT NOT NULL REFERENCES sede(id_sede),
    id_insumo             INT NOT NULL REFERENCES insumo(id_insumo),
    id_usuario            INT REFERENCES usuario(id_usuario),
    tipo_movimiento       VARCHAR(20) NOT NULL
        CHECK (tipo_movimiento IN ('INGRESO', 'SALIDA', 'SALIDA_VENTA', 'MERMA', 'AJUSTE_RECETA')),
    subtipo_movimiento    VARCHAR(40),
    cantidad              NUMERIC(12,4) NOT NULL,
    stock_resultante      NUMERIC(12,4) NOT NULL DEFAULT 0,
    costo_unitario        NUMERIC(12,4) NOT NULL DEFAULT 0,
    documento_referencia  VARCHAR(60),
    motivo                VARCHAR(30),
    comentario            VARCHAR(100),
    id_venta              BIGINT REFERENCES venta(id_venta),
    id_pedido_abast       BIGINT,
    fecha_hora            TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS alerta_stock (
    id_alerta              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_sede                INT NOT NULL REFERENCES sede(id_sede),
    id_insumo              INT NOT NULL REFERENCES insumo(id_insumo),
    id_usuario_reviso      INT REFERENCES usuario(id_usuario),
    stock_detectado        NUMERIC(12,4) NOT NULL,
    stock_minimo           NUMERIC(12,4) NOT NULL,
    stock_optimo_sugerido  NUMERIC(12,4) NOT NULL,
    estado_alerta          VARCHAR(20) NOT NULL DEFAULT 'PENDIENTE'
        CHECK (estado_alerta IN ('PENDIENTE', 'REVISADA')),
    fecha_generacion       TIMESTAMPTZ NOT NULL DEFAULT now(),
    fecha_revision         TIMESTAMPTZ
);
CREATE UNIQUE INDEX IF NOT EXISTS ux_alerta_pendiente
    ON alerta_stock (id_sede, id_insumo) WHERE estado_alerta = 'PENDIENTE';

CREATE TABLE IF NOT EXISTS pedido_abastecimiento (
    id_pedido_abast      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    numero_pedido        VARCHAR(20) NOT NULL UNIQUE,
    id_sede_solicitante  INT NOT NULL REFERENCES sede(id_sede),
    id_sede_planta       INT NOT NULL REFERENCES sede(id_sede),
    id_usuario_solicita  INT NOT NULL REFERENCES usuario(id_usuario),
    id_usuario_aprueba   INT REFERENCES usuario(id_usuario),
    estado_pedido        VARCHAR(15) NOT NULL DEFAULT 'PENDIENTE'
        CHECK (estado_pedido IN ('PENDIENTE', 'APROBADO', 'RECHAZADO', 'CANCELADO', 'RECIBIDO')),
    motivo_rechazo       VARCHAR(200),
    fecha_solicitud      TIMESTAMPTZ NOT NULL DEFAULT now(),
    fecha_respuesta      TIMESTAMPTZ
);

CREATE TABLE IF NOT EXISTS detalle_pedido_abast (
    id_detalle_abast     BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_pedido_abast      BIGINT NOT NULL REFERENCES pedido_abastecimiento(id_pedido_abast) ON DELETE CASCADE,
    id_insumo            INT NOT NULL REFERENCES insumo(id_insumo),
    cantidad_solicitada  NUMERIC(12,4) NOT NULL CHECK (cantidad_solicitada > 0),
    cantidad_aprobada    NUMERIC(12,4) CHECK (cantidad_aprobada >= 0),
    UNIQUE (id_pedido_abast, id_insumo)
);

CREATE TABLE IF NOT EXISTS orden_despacho (
    id_despacho      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_pedido_abast  BIGINT NOT NULL UNIQUE REFERENCES pedido_abastecimiento(id_pedido_abast),
    numero_despacho  VARCHAR(20) NOT NULL UNIQUE,
    estado_despacho  VARCHAR(20) NOT NULL DEFAULT 'EMITIDA'
        CHECK (estado_despacho IN ('EMITIDA', 'EN_TRANSITO', 'ENTREGADA')),
    fecha_emision    TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS notificacion (
    id_notificacion  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_sede          INT NOT NULL REFERENCES sede(id_sede),
    rol_objetivo     VARCHAR(30) NOT NULL,
    mensaje          VARCHAR(250) NOT NULL,
    leida            BOOLEAN NOT NULL DEFAULT FALSE,
    fecha_creacion   TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS reporte_log (
    id_reporte_log  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_usuario      INT NOT NULL REFERENCES usuario(id_usuario),
    tipo_reporte    VARCHAR(20) NOT NULL,
    filtros         TEXT,
    fecha_hora      TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- =====================================================================
-- 5. ÍNDICES DE RENDIMIENTO (DAS sección 8.2.1)
-- =====================================================================
CREATE INDEX IF NOT EXISTS ix_stock_sede_lookup  ON stock_sede (id_sede, id_insumo);
CREATE INDEX IF NOT EXISTS ix_venta_sede_fecha   ON venta (id_sede, fecha_hora);
CREATE INDEX IF NOT EXISTS ix_venta_turno        ON venta (id_turno);
CREATE INDEX IF NOT EXISTS ix_det_venta_prod     ON detalle_venta (id_producto);
CREATE INDEX IF NOT EXISTS ix_det_venta_venta    ON detalle_venta (id_venta);
CREATE INDEX IF NOT EXISTS ix_pago_venta_venta   ON pago_venta (id_venta);
CREATE INDEX IF NOT EXISTS ix_mov_sede_fecha     ON movimiento_inventario (id_sede, fecha_hora);
CREATE INDEX IF NOT EXISTS ix_mov_sede_insumo    ON movimiento_inventario (id_sede, id_insumo, fecha_hora);
CREATE INDEX IF NOT EXISTS ix_alerta_sede_estado ON alerta_stock (id_sede, estado_alerta);
CREATE INDEX IF NOT EXISTS ix_pedido_sede_estado ON pedido_abastecimiento (id_sede_solicitante, estado_pedido);
CREATE INDEX IF NOT EXISTS ix_notif_sede_rol     ON notificacion (id_sede, rol_objetivo, leida);
CREATE INDEX IF NOT EXISTS ix_auditoria_fecha    ON log_auditoria (fecha_hora);

-- =====================================================================
-- 6. INMUTABILIDAD DE AUDITORÍA Y MOVIMIENTOS (CUS-04, 07, 10)
-- =====================================================================
CREATE OR REPLACE FUNCTION sgp_bloquear_modificacion() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'La tabla % es de solo escritura (registro inmutable)', TG_TABLE_NAME;
END;
$$;

DROP TRIGGER IF EXISTS trg_inmutable_mov ON movimiento_inventario;
CREATE TRIGGER trg_inmutable_mov BEFORE UPDATE OR DELETE ON movimiento_inventario
    FOR EACH ROW EXECUTE FUNCTION sgp_bloquear_modificacion();

DROP TRIGGER IF EXISTS trg_inmutable_auditoria ON log_auditoria;
CREATE TRIGGER trg_inmutable_auditoria BEFORE UPDATE OR DELETE ON log_auditoria
    FOR EACH ROW EXECUTE FUNCTION sgp_bloquear_modificacion();

-- =====================================================================
-- 7. DATOS INICIALES (4 sedes + planta central, 7 roles, usuarios, catálogo)
-- =====================================================================
INSERT INTO rol (nombre_rol, descripcion) VALUES
 ('ADMIN',      'Administrador del Sistema'),
 ('GERENTE',    'Gerente General'),
 ('CAJERO',     'Cajero'),
 ('COCINA',     'Personal de Cocina'),
 ('ALMACEN',    'Encargado de Almacén'),
 ('SUPERVISOR', 'Supervisor de Sede'),
 ('CONTABLE',   'Área Contable')
ON CONFLICT (nombre_rol) DO NOTHING;

INSERT INTO sede (codigo, nombre, tipo_sede, direccion) VALUES
 ('PLANTA-01', 'Planta Central',  'PLANTA_CENTRAL', 'Av. Industrial 100'),
 ('SEDE-01',   'Sede 1 - Centro', 'TIENDA',         'Jr. Principal 123'),
 ('SEDE-02',   'Sede 2 - Norte',  'TIENDA',         'Av. Norte 456'),
 ('SEDE-03',   'Sede 3 - Sur',    'TIENDA',         'Av. Sur 789'),
 ('SEDE-04',   'Sede 4 - Este',   'TIENDA',         'Av. Este 321')
ON CONFLICT (codigo) DO NOTHING;

-- Contraseñas de prueba (BCrypt):
-- admin / Admin2026! | gerente / Gerente2026! | cajero1 / Cajero2026!
-- cocina1 / Cocina2026! | almacen_central / AlmacenC2026! | almacen_sede1 / AlmacenS2026!
INSERT INTO usuario (id_sede, id_rol, username, password_hash, nombres_completos, correo) VALUES
 (NULL,
  (SELECT id_rol FROM rol WHERE nombre_rol='ADMIN'),
  'admin', '$2b$10$RLwmd6HZjQKfm/.dfz5NAeJ5ovz.laINuVBwVzBSathHvq1Vw8xKi',
  'Administrador del Sistema', 'admin@paolos.pe'),
 (NULL,
  (SELECT id_rol FROM rol WHERE nombre_rol='GERENTE'),
  'gerente', '$2b$10$Buas.s8AMpNiw57EaJhDr.T4x4.Yvjj8lFF12JTJ8guBuCaTVZ2xq',
  'Gerente General', 'gerente@paolos.pe'),
 ((SELECT id_sede FROM sede WHERE codigo='SEDE-01'),
  (SELECT id_rol FROM rol WHERE nombre_rol='CAJERO'),
  'cajero1', '$2b$10$dRbXdlVSAedkOx7IzdCD1OnwUKrfUXRbiNX/F4NjoWEgGuElGsvaW',
  'Cajero Sede Centro', 'cajero1@paolos.pe'),
 ((SELECT id_sede FROM sede WHERE codigo='SEDE-01'),
  (SELECT id_rol FROM rol WHERE nombre_rol='COCINA'),
  'cocina1', '$2b$10$g6jskh7JBgVIfNFXtCc9t.nugNQY5RFT8N1SANBDXT6LtuwnuBLlG',
  'Cocinero Sede Centro', 'cocina1@paolos.pe'),
 ((SELECT id_sede FROM sede WHERE codigo='PLANTA-01'),
  (SELECT id_rol FROM rol WHERE nombre_rol='ALMACEN'),
  'almacen_central', '$2b$10$fJuAo2VCX679PEiC1swW8OIP3v1tTdCicsj1LL3wqkfZsXLTFOTX6',
  'Encargado Almacén Central', 'almacen.central@paolos.pe'),
 ((SELECT id_sede FROM sede WHERE codigo='SEDE-01'),
  (SELECT id_rol FROM rol WHERE nombre_rol='ALMACEN'),
  'almacen_sede1', '$2b$10$OSTkDZs2J/kuFzmjZ86hG.Qk5jdMBeAcOOtpgj/CIYKs7eHnNnUNm',
  'Encargado Almacén Sede 1', 'almacen.sede1@paolos.pe')
ON CONFLICT (username) DO NOTHING;

INSERT INTO categoria_producto (nombre) VALUES ('Pizzas'), ('Bebidas')
ON CONFLICT (nombre) DO NOTHING;

INSERT INTO insumo (codigo, nombre, unidad_medida, costo_unitario, stock_minimo_default, stock_optimo_default) VALUES
 ('INS-001', 'Harina de trigo',       'kg',  3.2000, 10.0000,  40.0000),
 ('INS-002', 'Queso mozzarella',      'kg', 28.0000,  5.0000,  20.0000),
 ('INS-003', 'Salsa de tomate',       'kg',  9.5000,  4.0000,  15.0000),
 ('INS-004', 'Pepperoni',             'kg', 35.0000,  3.0000,  10.0000),
 ('INS-005', 'Jamón',                 'kg', 22.0000,  3.0000,  10.0000),
 ('INS-006', 'Piña en trozos',        'kg', 12.0000,  2.0000,   8.0000),
 ('INS-007', 'Champiñones',           'kg', 15.0000,  2.0000,   8.0000),
 ('INS-008', 'Caja de pizza mediana', 'und', 1.2000, 30.0000, 120.0000),
 ('INS-009', 'Gaseosa 500 ml',        'und', 2.0000, 24.0000,  96.0000)
ON CONFLICT (codigo) DO NOTHING;

INSERT INTO stock_sede (id_sede, id_insumo, stock_actual, stock_minimo, stock_optimo)
SELECT s.id_sede, i.id_insumo,
       CASE WHEN s.tipo_sede = 'PLANTA_CENTRAL' THEN i.stock_optimo_default * 3 ELSE i.stock_optimo_default END,
       i.stock_minimo_default,
       i.stock_optimo_default
FROM sede s CROSS JOIN insumo i
ON CONFLICT (id_sede, id_insumo) DO NOTHING;

INSERT INTO producto (id_categoria, codigo, nombre, precio_venta) VALUES
 ((SELECT id_categoria FROM categoria_producto WHERE nombre='Pizzas'),  'PROD-001', 'Pizza Margarita Mediana',   27.90),
 ((SELECT id_categoria FROM categoria_producto WHERE nombre='Pizzas'),  'PROD-002', 'Pizza Pepperoni Mediana',   32.90),
 ((SELECT id_categoria FROM categoria_producto WHERE nombre='Pizzas'),  'PROD-003', 'Pizza Hawaiana Mediana',    31.90),
 ((SELECT id_categoria FROM categoria_producto WHERE nombre='Pizzas'),  'PROD-004', 'Pizza Champiñones Mediana', 31.90),
 ((SELECT id_categoria FROM categoria_producto WHERE nombre='Bebidas'), 'PROD-005', 'Gaseosa 500 ml',             5.00)
ON CONFLICT (codigo) DO NOTHING;

INSERT INTO receta (id_producto)
SELECT id_producto FROM producto
ON CONFLICT (id_producto) DO NOTHING;

INSERT INTO detalle_receta (id_receta, id_insumo, cantidad_requerida)
SELECT r.id_receta, i.id_insumo, v.cant
FROM (VALUES
  ('PROD-001', 'INS-001', 0.2500),
  ('PROD-001', 'INS-002', 0.2000),
  ('PROD-001', 'INS-003', 0.0800),
  ('PROD-001', 'INS-008', 1.0000),
  ('PROD-002', 'INS-001', 0.2500),
  ('PROD-002', 'INS-002', 0.2000),
  ('PROD-002', 'INS-003', 0.0800),
  ('PROD-002', 'INS-004', 0.1000),
  ('PROD-002', 'INS-008', 1.0000),
  ('PROD-003', 'INS-001', 0.2500),
  ('PROD-003', 'INS-002', 0.2000),
  ('PROD-003', 'INS-003', 0.0800),
  ('PROD-003', 'INS-005', 0.0800),
  ('PROD-003', 'INS-006', 0.0800),
  ('PROD-003', 'INS-008', 1.0000),
  ('PROD-004', 'INS-001', 0.2500),
  ('PROD-004', 'INS-002', 0.2000),
  ('PROD-004', 'INS-003', 0.0800),
  ('PROD-004', 'INS-007', 0.1000),
  ('PROD-004', 'INS-008', 1.0000),
  ('PROD-005', 'INS-009', 1.0000)
) AS v(cod_prod, cod_ins, cant)
JOIN producto p ON p.codigo = v.cod_prod
JOIN receta   r ON r.id_producto = p.id_producto
JOIN insumo   i ON i.codigo = v.cod_ins
ON CONFLICT (id_receta, id_insumo) DO NOTHING;

UPDATE receta r SET costo_total_produccion = COALESCE((
    SELECT SUM(dr.cantidad_requerida * i.costo_unitario)
    FROM detalle_receta dr JOIN insumo i ON i.id_insumo = dr.id_insumo
    WHERE dr.id_receta = r.id_receta), 0);
