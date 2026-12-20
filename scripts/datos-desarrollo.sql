-- Datos de desarrollo. NUNCA en produccion.
--
-- Este archivo NO es una migracion y Flyway no lo ejecuta: vive en scripts/ a
-- proposito. ADR-057 dice que las migraciones no siembran usuarios reales, y
-- estos son usuarios con contrasena conocida.
--
-- Existe para tener especialistas y citas de ejemplo sin cargarlos a mano.
-- Desde ADR-094 el Administrador tambien puede darlos de alta en la pantalla
-- de Especialistas; en produccion es la unica via.
--
-- Contrasena de todos: "desarrollo"
--
-- Uso:
--   docker compose exec -T postgres psql -U caminando -d caminando < scripts/datos-desarrollo.sql
--
-- Se puede ejecutar varias veces sin duplicar usuarios, pacientes ni
-- especialistas. Las citas de ejemplo son la excepcion: se borran y se
-- vuelven a crear en cada corrida porque estan ancladas al momento en que se
-- ejecuta el script (ver el bloque de citas mas abajo).

begin;

-- Tres especialistas con su cuenta (ADR-090: el vinculo es obligatorio).
insert into usuario (identificador_acceso, contrasena_hash, activo, nombres, apellidos, created_at, updated_at)
values ('lmendoza',  '{bcrypt}$2b$10$1U1Va65pqp0gt6bqq2Gz3ua34P5RNimEyVYxKa3VLnRTQj4NA.blK', true, 'Luis',   'Mendoza',   now(), now()),
       ('caguirre',  '{bcrypt}$2b$10$1U1Va65pqp0gt6bqq2Gz3ua34P5RNimEyVYxKa3VLnRTQj4NA.blK', true, 'Carmen', 'Aguirre',   now(), now()),
       ('rdelsolar', '{bcrypt}$2b$10$1U1Va65pqp0gt6bqq2Gz3ua34P5RNimEyVYxKa3VLnRTQj4NA.blK', true, 'Rosa',   'Del Solar', now(), now())
on conflict (identificador_acceso) do nothing;

-- Y una recepcionista, para poder probar la agenda con el rol que la gestiona
-- de verdad (RB-25, ADR-085).
insert into usuario (identificador_acceso, contrasena_hash, activo, nombres, apellidos, created_at, updated_at)
values ('rvargas', '{bcrypt}$2b$10$1U1Va65pqp0gt6bqq2Gz3ua34P5RNimEyVYxKa3VLnRTQj4NA.blK', true, 'Rocío', 'Vargas', now(), now())
on conflict (identificador_acceso) do nothing;

-- Y un Administrador, para poder probar la gestion de usuarios y de
-- especialistas (RB-17, ADR-093, ADR-094) sin depender del bootstrap.
insert into usuario (identificador_acceso, contrasena_hash, activo, nombres, apellidos, created_at, updated_at)
values ('admin.desarrollo', '{bcrypt}$2b$10$1U1Va65pqp0gt6bqq2Gz3ua34P5RNimEyVYxKa3VLnRTQj4NA.blK', true, 'Admin', 'Desarrollo', now(), now())
on conflict (identificador_acceso) do nothing;

insert into usuario_rol (usuario_id, rol_id)
select u.id, r.id
from usuario u
join rol r on r.nombre = case u.identificador_acceso
                             when 'rvargas' then 'RECEPCION'
                             when 'admin.desarrollo' then 'ADMINISTRADOR'
                             else 'ESPECIALISTA' end
where u.identificador_acceso in ('lmendoza', 'caguirre', 'rdelsolar', 'rvargas', 'admin.desarrollo')
on conflict do nothing;

-- Recepcion trabaja en America; los especialistas se reparten (RB-04, RB-05).
insert into usuario_sede (usuario_id, sede_id)
select u.id, s.id
from usuario u
join sede s on s.codigo = case when u.identificador_acceso = 'caguirre' then 'KI' else 'AM' end
where u.identificador_acceso in ('lmendoza', 'caguirre', 'rdelsolar', 'rvargas')
on conflict do nothing;

insert into especialista (usuario_id, created_at, updated_at)
select u.id, now(), now()
from usuario u
where u.identificador_acceso in ('lmendoza', 'caguirre', 'rdelsolar')
  and not exists (select 1 from especialista e where e.usuario_id = u.id);

-- Carmen atiende en las dos sedes de podologia; los otros en la suya.
insert into especialista_sede (especialista_id, sede_id)
select e.id, s.id
from especialista e
join usuario u on u.id = e.usuario_id
join sede s on s.codigo = 'AM'
where u.identificador_acceso in ('lmendoza', 'caguirre', 'rdelsolar')
on conflict do nothing;

insert into especialista_sede (especialista_id, sede_id)
select e.id, s.id
from especialista e
join usuario u on u.id = e.usuario_id
join sede s on s.codigo = 'KI'
where u.identificador_acceso = 'caguirre'
on conflict do nothing;

-- Especialidades del catalogo de ADR-060, sembrado por V9.
insert into especialista_especialidad (especialista_id, especialidad_id)
select e.id, esp.id
from especialista e
join usuario u on u.id = e.usuario_id
join especialidad esp
  on esp.nombre = case when u.identificador_acceso = 'rdelsolar' then 'Fisioterapia' else 'Podología' end
where u.identificador_acceso in ('lmendoza', 'caguirre', 'rdelsolar')
on conflict do nothing;

-- Pacientes y citas de ejemplo, para ver la agenda del dia con una mezcla de
-- estados (Disponible, Pendiente, Atendido, Cancelado, No asistio) en vez de
-- una rejilla vacia. Las citas se siembran relativas al momento en que se
-- corre el script (ver mas abajo), asi que la agenda tiene contenido sin
-- importar cuando se ejecute.
insert into paciente (codigo, sede_registro_id, nombres, apellidos, created_at, updated_at)
select v.codigo, s.id, v.nombres, v.apellidos, now(), now()
from (values
    ('AM-000101', 'Rosa',    'Quispe'),
    ('AM-000102', 'Diego',   'Ayán'),
    ('AM-000103', 'Carla',   'Fernández'),
    ('AM-000104', 'Marta',   'León'),
    ('AM-000105', 'Pablo',   'Salazar'),
    ('AM-000106', 'Sofía',   'Rojas'),
    ('AM-000107', 'Elena',   'Vidal'),
    ('AM-000108', 'Teresa',  'Ochoa'),
    ('AM-000109', 'Ana',     'Cárdenas'),
    ('AM-000110', 'Julia',   'Ramírez'),
    ('AM-000111', 'Luis',    'Tapia')
) as v(codigo, nombres, apellidos)
join sede s on s.codigo = 'AM'
on conflict (codigo) do nothing;

-- Pacientes de ejemplo en Kids y Larco, con DNI y celular, para probar el
-- listado y el filtro por sede de registro con las tres sedes pobladas. Sin
-- citas: solo aparecen en el listado y en la busqueda.
insert into paciente (codigo, sede_registro_id, nombres, apellidos, dni, celular, created_at, updated_at)
select v.codigo, s.id, v.nombres, v.apellidos, v.dni, v.celular, now(), now()
from (values
    ('KI', 'KI-000101', 'Valentina', 'Paredes',    '61010101', '911010101'),
    ('KI', 'KI-000102', 'Mateo',     'Huamán',     '61010102', '911010102'),
    ('KI', 'KI-000103', 'Lucía',     'Torres',     '61010103', '911010103'),
    ('KI', 'KI-000104', 'Gael',      'Chávez',     '61010104', '911010104'),
    ('KI', 'KI-000105', 'Camila',    'Rivas',      '61010105', '911010105'),
    ('KI', 'KI-000106', 'Thiago',    'Espinoza',   '61010106', '911010106'),
    ('LA', 'LA-000101', 'Ricardo',   'Benites',    '62010101', '912010101'),
    ('LA', 'LA-000102', 'Patricia',  'Zevallos',   '62010102', '912010102'),
    ('LA', 'LA-000103', 'Jorge',     'Castañeda',  '62010103', '912010103'),
    ('LA', 'LA-000104', 'Mónica',    'Alarcón',    '62010104', '912010104'),
    ('LA', 'LA-000105', 'Hernán',    'Villanueva', '62010105', '912010105'),
    ('LA', 'LA-000106', 'Gabriela',  'Montoya',    '62010106', '912010106')
) as v(sede, codigo, nombres, apellidos, dni, celular)
join sede s on s.codigo = v.sede
on conflict (codigo) do nothing;

-- Historia clinica con un documento para casi todos, menos Elena Vidal
-- (AM-000107): asi el aviso "sin documentos en su historia clinica" (RB-13)
-- tiene sentido para ella y no aparece para el resto. Es idempotente por las
-- claves unicas de cada tabla, sin necesidad de borrar y volver a crear.
-- Los de Kids y Larco tambien la reciben: el alta la abre siempre (ADR-038).
insert into historia_clinica (paciente_id, created_at, updated_at)
select p.id, now(), now()
from paciente p
where (p.codigo like 'AM-0001%' or p.codigo like 'KI-0001%' or p.codigo like 'LA-0001%')
  and p.codigo <> 'AM-000107'
on conflict (paciente_id) do nothing;

insert into documento_clinico (
    historia_clinica_id, tipo, nombre_archivo, tipo_contenido, tamano_bytes, referencia_almacenamiento, created_at, updated_at
)
select h.id, 'EXAMEN', 'examen-inicial.pdf', 'application/pdf', 102400, 'dato-desarrollo-' || p.codigo, now(), now()
from historia_clinica h
join paciente p on p.id = h.paciente_id
where p.codigo like 'AM-0001%' and p.codigo <> 'AM-000107'
on conflict (referencia_almacenamiento) do nothing;

-- Una cita por franja, con su motivo (texto libre, opcional), en minutos
-- relativos a AHORA en vez de horas fijas: si se usaran horas fijas (p. ej.
-- "08:00"), quedarian en el pasado apenas avanzara el reloj y el panel
-- "Siguiente" de la Agenda (que solo muestra una Pendiente futura) se veria
-- vacio salvo que el script se corriera justo antes de esa hora. Con
-- desplazamientos relativos siempre hay al menos una Pendiente por delante,
-- sin importar cuando se ejecute.
--
-- Se borran y se vuelven a crear en cada corrida (identificadas por el
-- paciente de ejemplo o por el motivo marcador de las Disponibles) en vez de
-- "no duplicar si ya existen": una cita vieja con horas ya pasadas no sirve
-- para ver el panel "Siguiente", asi que hay que refrescarlas, no conservarlas.
delete from atencion
where cita_id in (
    select c.id from cita c
    join paciente p on p.id = c.paciente_id
    where p.codigo like 'AM-0001%'
) or cita_id in (
    select id from cita where motivo = 'Dato de desarrollo'
);

delete from cita
where paciente_id in (select id from paciente where codigo like 'AM-0001%')
   or motivo = 'Dato de desarrollo';

with datos as (
    select *
    from (values
        ('lmendoza',  'AM-000101', -240, 60, 'ATENDIDO',   'Onicomicosis'),
        ('lmendoza',  'AM-000110', -180, 30, 'ATENDIDO',   'Control'),
        ('lmendoza',  'AM-000104',  -60, 60, 'PENDIENTE',  'Control post-quirúrgico'),
        ('lmendoza',  null,          45, 30, 'DISPONIBLE', 'Dato de desarrollo'),
        ('lmendoza',  'AM-000108',  200, 45, 'PENDIENTE',  'Pie diabético'),
        ('caguirre',  'AM-000102', -210, 30, 'ATENDIDO',   'Verrugas plantares'),
        ('caguirre',  'AM-000105',  -50, 30, 'NO_ASISTIO', 'Control'),
        -- Dos inasistencias mas de Pablo Salazar, dentro de los 6 meses del
        -- umbral provisional (RB-13, ver ServicioAvisos): con la de hoy suma
        -- 3 y dispara el aviso, igual que en el mockup de Agenda.
        ('caguirre',  'AM-000105', -57600, 30, 'NO_ASISTIO', 'Control (inasistencia anterior 1)'),
        ('caguirre',  'AM-000105', -100800, 30, 'NO_ASISTIO', 'Control (inasistencia anterior 2)'),
        ('caguirre',  'AM-000106',   20, 45, 'PENDIENTE',  'Quiropodia'),
        ('caguirre',  null,         130, 30, 'DISPONIBLE', 'Dato de desarrollo'),
        ('caguirre',  'AM-000109',  260, 30, 'PENDIENTE',  'Ortesis plantar'),
        ('rdelsolar', 'AM-000103', -170, 60, 'ATENDIDO',   'Fascitis plantar'),
        ('rdelsolar', 'AM-000111', -100, 30, 'CANCELADO',  'Rehabilitación'),
        ('rdelsolar', 'AM-000107',   75, 60, 'PENDIENTE',  'Post-esguince')
    ) as v(especialista, paciente_codigo, offset_minutos, duracion, estado, motivo)
),
insertadas as (
    insert into cita (
        sede_id, especialista_id, paciente_id, fecha_hora_inicio, fecha_hora_fin,
        duracion_minutos, estado, motivo, created_at, updated_at
    )
    select
        s.id,
        e.id,
        p.id,
        now() + (d.offset_minutos || ' minutes')::interval,
        now() + (d.offset_minutos || ' minutes')::interval + (d.duracion || ' minutes')::interval,
        d.duracion,
        d.estado,
        d.motivo,
        now(),
        now()
    from datos d
    join usuario u on u.identificador_acceso = d.especialista
    join especialista e on e.usuario_id = u.id
    join sede s on s.codigo = 'AM'
    left join paciente p on p.codigo = d.paciente_codigo
    returning id, estado
)
-- La cita Atendida necesita su Atencion 1:1 (ADR-037); sin esto, el
-- especialista no podria ver la observacion en la ficha de la cita.
insert into atencion (cita_id, observacion, created_at, updated_at)
select id, 'Sin novedad.', now(), now()
from insertadas
where estado = 'ATENDIDO';

commit;

select u.identificador_acceso, u.nombres || ' ' || u.apellidos as nombre, r.nombre as rol
from usuario u
join usuario_rol ur on ur.usuario_id = u.id
join rol r on r.id = ur.rol_id
order by u.id;
