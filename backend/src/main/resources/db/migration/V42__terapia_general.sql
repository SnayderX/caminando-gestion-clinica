-- La especialidad Fisioterapia pasa a llamarse Terapia general (decision de la
-- clinica del 2026-12-12). Es la misma especialidad: sus especialistas siguen
-- abriendo la evaluacion fisioterapeutica y el plan de tratamiento.
update especialidad
   set nombre = 'Terapia general', updated_at = now()
 where nombre = 'Fisioterapia';
