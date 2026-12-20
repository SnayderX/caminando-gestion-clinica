import { describirErrorApi } from '../../lib/erroresApi.js'

/**
 * Mensajes propios de citas y atenciones. Los codigos que comparte con otros
 * modulos (acceso, sede, paciente, sin conexion) viven en `lib/erroresApi.js`.
 */
const MENSAJES = {
  cita_no_encontrada: 'Esta cita ya no existe.',
  atencion_no_encontrada: 'Esta cita todavía no tiene una atención registrada.',
  especialista_no_encontrado: 'El especialista elegido ya no existe.',
  especialista_no_pertenece_sede: 'Ese especialista no trabaja en la sede elegida.',
  cita_superpuesta: 'El especialista ya tiene otra cita en ese horario.',
  // El backend dice que citas chocan; ese mensaje es el accionable.
  citas_del_bloque_superpuestas: (error) => ({ mensaje: error.message, detalles: [] }),
  cita_en_el_pasado:
    'No se puede agendar en un día anterior a hoy. Solo Administración puede registrar una cita pasada.',
  consulta_fuera_de_su_dia: 'Solo se pasa a consulta el día de la cita.',
  inasistencia_fuera_de_plazo: 'No se puede deshacer el «No asistió» de una cita de un día anterior.',
  cita_no_en_curso:
    'La cita ya no está en curso: solo se termina antes entre su hora de inicio y su hora de fin.',
  estado_cita_invalido:
    'La cita cambió de estado y ya no admite esta acción. Actualiza la página.',
  cita_sin_importe:
    'La cita aún no tiene atención registrada: no hay importe que cobrar.',
  cita_ya_pagada:
    'La cita ya tiene un pago vigente. Para corregirlo, anúlalo primero.',
  cita_sin_pago: 'La cita no tiene ningún pago que anular.',
  pago_ya_anulado: 'Ese pago ya estaba anulado.',
  descuento_invalido:
    'Revisa el descuento: no puede ser negativo ni superar el importe, y necesita un motivo.',
}

/** Traduce el error de la API de citas y atenciones a un mensaje accionable. */
export function describirError(error) {
  return describirErrorApi(error, MENSAJES)
}
