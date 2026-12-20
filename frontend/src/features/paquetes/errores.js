import { describirErrorApi } from '../../lib/erroresApi.js'

const MENSAJE_DUPLICADO = 'Ya existe un paquete con ese nombre.'

const MENSAJES = {
  paquete_no_encontrado: 'Este paquete ya no existe.',
  paquete_duplicado: MENSAJE_DUPLICADO,
  paquete_inactivo: 'Ese paquete está desactivado en el catálogo: ya no se asigna.',
  vencimientos_invalidos: 'Indica una fecha de vencimiento para cada cuota.',
  paquete_ya_abandonado: 'El paquete ya estaba abandonado.',
  cuota_no_encontrada: 'Esa cuota ya no existe.',
  cuota_ya_pagada: 'La cuota ya tiene un pago vigente. Para corregirlo, anúlalo primero.',
  cuota_sin_pago: 'La cuota no tiene ningún pago que anular.',
  procedimiento_no_encontrado: 'El procedimiento elegido ya no existe.',
  procedimiento_repetido_en_paquete: 'Un procedimiento va una sola vez en el paquete: suma sus sesiones en esa línea.',
  descuento_invalido:
    'Revisa el descuento: no puede ser negativo ni superar el importe, y necesita un motivo.',
  dia_cerrado: 'La caja de ese día ya está cerrada: solo Administración puede cobrar o anular.',
}

export function describirError(error) {
  return describirErrorApi(error, MENSAJES)
}

/** El nombre duplicado es el unico error que senala un campo concreto. */
export function erroresDeCampo(error) {
  return error?.codigo === 'paquete_duplicado' ? { nombre: MENSAJE_DUPLICADO } : {}
}
