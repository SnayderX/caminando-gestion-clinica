import { peticion } from '../../lib/clienteHttp.js'

/**
 * API de recetas (Fase 2, ADR-101; RF-16, CU-14).
 *
 * Cuelgan de la atencion de la cita, que es desde donde se emiten. No hay
 * edicion ni borrado: una receta emitida es inmutable (RB-33). El PDF se
 * descarga por la ruta de documentos de la historia (`documentos/api.js`).
 */

export function listarRecetas(idCita, token, senal) {
  return peticion(`/api/citas/${idCita}/atencion/recetas`, { token, senal })
}

/** Especialista de la cita, Recepción o Administración; el backend lo exige. */
export function emitirReceta(idCita, datos, token) {
  return peticion(`/api/citas/${idCita}/atencion/recetas`, {
    metodo: 'POST',
    cuerpo: datos,
    token,
  })
}
