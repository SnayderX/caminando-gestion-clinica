import { describirErrorApi } from '../../lib/erroresApi.js'

/**
 * Codigos propios de la historia clinica y sus documentos; los comunes
 * (acceso, paciente, sin conexion) viven en erroresApi.
 */
const MENSAJES = {
  historia_clinica_no_encontrada:
    'Este paciente no tiene historia clínica. Avisa al equipo técnico.',
  documento_no_encontrado: 'Este documento ya no existe.',
  // El backend ya dice que tiene de malo el archivo (tipo, tamano): se muestra tal cual.
  documento_invalido: (error) => ({ mensaje: error.message, detalles: [] }),
  contenido_documento_no_disponible:
    'El archivo de este documento no está disponible. Avisa al equipo técnico.',
  condicion_clinica_no_encontrada: 'Alguna de las condiciones elegidas ya no está en la lista.',
  tipo_alergia_no_encontrado: 'Alguna de las alergias elegidas ya no está en la lista.',
  usuario_sin_perfil_especialista:
    'Tu cuenta tiene el rol Especialista pero no un perfil de especialista. Avisa a Administración.',
}

/** Traduce el error de la API a un mensaje accionable. */
export function describirError(error) {
  return describirErrorApi(error, MENSAJES)
}
