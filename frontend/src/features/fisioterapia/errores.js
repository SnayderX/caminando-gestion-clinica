import { describirErrorApi } from '../../lib/erroresApi.js'

/**
 * Codigos propios de Fisioterapia; los comunes (acceso, paciente, sin
 * conexion) viven en erroresApi. Donde el backend ya explica el motivo, se
 * muestra tal cual.
 */
const MENSAJES = {
  plan_tratamiento_no_encontrado: 'Ese plan de tratamiento ya no existe para este paciente.',
  plan_tratamiento_activo_existente:
    'El paciente ya tiene un plan de tratamiento activo. Ciérralo antes de abrir otro.',
  estado_plan_invalido: 'Ese plan ya está cerrado y no admite cambios. Abre uno nuevo si hace falta.',
  cierre_plan_invalido: (error) => ({ mensaje: error.message, detalles: [] }),
  sesiones_previstas_invalidas: (error) => ({ mensaje: error.message, detalles: [] }),
  sesion_no_aplicable: (error) => ({ mensaje: error.message, detalles: [] }),
  usuario_sin_perfil_especialista:
    'Tu cuenta tiene el rol Especialista pero no un perfil de especialista. Avisa a Administración.',
  historia_clinica_no_encontrada:
    'Este paciente no tiene historia clínica. Avisa al equipo técnico.',
}

/** Traduce el error de la API a un mensaje accionable. */
export function describirError(error) {
  return describirErrorApi(error, MENSAJES)
}
