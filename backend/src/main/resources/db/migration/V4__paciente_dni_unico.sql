-- Unicidad del DNI del paciente (ADR-073).
--
-- El DNI sigue siendo opcional (ADR-068), de modo que el indice es parcial:
-- ignora las filas sin DNI, que pueden ser tantas como haga falta. La unicidad
-- se comprueba tambien en el servicio para devolver un 409 con mensaje propio;
-- este indice es la garantia real ante dos altas simultaneas.

create unique index if not exists uq_paciente_dni on paciente (dni) where dni is not null;
