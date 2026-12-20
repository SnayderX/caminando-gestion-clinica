import {
  peticion,
  peticionArchivo,
  peticionMultipart,
} from '../../lib/clienteHttp.js'

/**
 * API de documentos clinicos (RF-14, RF-15).
 *
 * Los documentos se asocian a la historia clinica del paciente (RB-19), de ahi
 * la ruta anidada.
 */

function ruta(idPaciente) {
  return `/api/pacientes/${idPaciente}/historia-clinica/documentos`
}

export function listarDocumentos(idPaciente, token, senal) {
  return peticion(ruta(idPaciente), { token, senal })
}

/** `idAtencion` vincula el documento (una foto) a una atencion del mismo paciente (ADR-097). */
export function subirDocumento(idPaciente, { tipo, archivo, idAtencion }, token) {
  const formulario = new FormData()
  formulario.append('archivo', archivo)
  const parametros = new URLSearchParams({ tipo })
  if (idAtencion) parametros.set('idAtencion', String(idAtencion))
  return peticionMultipart(`${ruta(idPaciente)}?${parametros}`, {
    formulario,
    token,
  })
}

/** Contenido del documento, para abrirlo o guardarlo desde el navegador. */
export function descargarDocumento(idPaciente, idDocumento, token, senal) {
  return peticionArchivo(`${ruta(idPaciente)}/${idDocumento}/contenido`, {
    token,
    senal,
  })
}

export function eliminarDocumento(idPaciente, idDocumento, token) {
  return peticion(`${ruta(idPaciente)}/${idDocumento}`, {
    metodo: 'DELETE',
    token,
  })
}
