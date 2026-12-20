/**
 * Datos de la sede que comparten el alta y la edicion (CU-03): nombre,
 * direccion y telefono. El codigo solo esta en el alta, porque forma el
 * codigo de paciente y no cambia (RB-14); el estado activa/inactiva tiene
 * sus propias acciones.
 */

export const DATOS_VACIOS = {
  nombre: '',
  direccion: '',
  telefono: '',
}

export const MIN_CODIGO = 2
export const MAX_CODIGO = 5
export const MAX_NOMBRE = 100
export const MAX_DIRECCION = 200
export const MAX_TELEFONO = 30

const PATRON_CODIGO = /^[A-Z0-9]+$/

/**
 * Comprueba los datos antes de enviarlos. Solo el nombre es obligatorio;
 * direccion y telefono son opcionales y salen en los membretes si existen.
 *
 * @returns {Record<string, string>} mensaje por campo invalido; vacio si todo va bien
 */
export function validarDatosSede(datos) {
  const errores = {}

  if (datos.nombre.trim() === '') {
    errores.nombre = 'Escribe el nombre de la sede.'
  } else if (datos.nombre.trim().length > MAX_NOMBRE) {
    errores.nombre = `No puede superar los ${MAX_NOMBRE} caracteres.`
  }
  if (datos.direccion.trim().length > MAX_DIRECCION) {
    errores.direccion = `No puede superar los ${MAX_DIRECCION} caracteres.`
  }
  if (datos.telefono.trim().length > MAX_TELEFONO) {
    errores.telefono = `No puede superar los ${MAX_TELEFONO} caracteres.`
  }

  return errores
}

/**
 * Comprueba el codigo del alta: entre 2 y 5 letras mayusculas o numeros, tal
 * como lo exige el backend. Se normaliza antes de validarlo, asi `am` vale.
 *
 * @returns {string | null} mensaje de error, o nulo si el codigo es valido
 */
export function validarCodigo(codigo) {
  const normalizado = normalizarCodigo(codigo)
  if (normalizado === '') return 'Elige un código para la sede.'
  if (normalizado.length < MIN_CODIGO || normalizado.length > MAX_CODIGO) {
    return `Debe tener entre ${MIN_CODIGO} y ${MAX_CODIGO} caracteres.`
  }
  if (!PATRON_CODIGO.test(normalizado)) {
    return 'Solo admite letras y números, sin espacios.'
  }
  return null
}

/** El codigo se guarda en mayusculas: `am` y `AM` son la misma sede. */
export function normalizarCodigo(codigo) {
  return codigo.trim().toUpperCase()
}

/** Quita el aviso de un campo, para que deje de verse en cuanto se corrige. */
export function sinElCampo(errores, clave) {
  if (!(clave in errores)) return errores
  const resto = { ...errores }
  delete resto[clave]
  return resto
}

/** Convierte la sede que devuelve la API en valores de formulario. */
export function datosDesdeSede(sede) {
  return {
    nombre: sede.nombre ?? '',
    direccion: sede.direccion ?? '',
    telefono: sede.telefono ?? '',
  }
}

/**
 * Convierte los valores del formulario en el cuerpo que espera la API: lo
 * que se deja en blanco viaja como nulo, no como cadena vacia.
 */
export function datosParaApi(datos) {
  return {
    nombre: datos.nombre.trim(),
    direccion: datos.direccion.trim() === '' ? null : datos.direccion.trim(),
    telefono: datos.telefono.trim() === '' ? null : datos.telefono.trim(),
  }
}

/**
 * Con quien comparte pacientes la sede (ADR-127), en una frase: las sedes de
 * un mismo grupo ven los mismos pacientes y las demas no los ven.
 */
export function describirGrupo(compartePacientesCon) {
  const nombres = (compartePacientesCon ?? []).map((sede) => sede.nombre)
  if (nombres.length === 0) return 'No comparte pacientes con otra sede.'
  const lista =
    nombres.length === 1
      ? nombres[0]
      : `${nombres.slice(0, -1).join(', ')} y ${nombres.at(-1)}`
  return `Comparte pacientes con ${lista}.`
}
