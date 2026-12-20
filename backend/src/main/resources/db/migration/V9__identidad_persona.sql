-- Identidad de las personas del sistema (ADR-089 y ADR-090).
--
-- Hasta ahora ningun usuario tenia nombre: la interfaz mostraba el
-- identificador de acceso alli donde correspondia una persona, y un
-- especialista sin usuario vinculado no era identificable en absoluto
-- (la agenda mostraba "Especialista #3").

-- ADR-089: el nombre de las personas vive en Usuario, no en Especialista.
--
-- Quedan nullable a proposito. El primer administrador se crea por bootstrap
-- desde variables de entorno (ADR-058) y ese contrato no incluye un nombre;
-- exigirlo aqui obligaria a cambiarlo y a inventar un nombre para una cuenta
-- que ya existe. La interfaz cae al identificador de acceso cuando faltan.
alter table usuario add column nombres   text;
alter table usuario add column apellidos text;

-- ADR-090: Especialista 1:1 Usuario, obligatorio.
--
-- Sustituye a ADR-061, que hacia el vinculo opcional. La consecuencia de
-- aquella decision era que un especialista sin usuario existia en el modelo
-- pero no podia mostrarse ni autenticarse.
--
-- No hay ninguna fila en especialista todavia, asi que la restriccion no
-- necesita relleno previo. La unicidad ya la garantizaba
-- uq_especialista_usuario desde V1.
alter table especialista alter column usuario_id set not null;

-- ADR-060 aprobo este catalogo y nunca llego a sembrarse. Sin el, un
-- especialista no puede tener especialidad y la agenda no puede filtrarse
-- por ella.
--
-- Es catalogo, no datos reales: ADR-057 sigue vigente en cuanto a no sembrar
-- usuarios ni especialistas desde una migracion.
insert into especialidad (nombre, created_at, updated_at)
values ('Podología', now(), now()),
       ('Fisioterapia', now(), now())
on conflict (nombre) do nothing;
