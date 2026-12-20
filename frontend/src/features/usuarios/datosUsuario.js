/**
 * Datos de la cuenta que comparten el alta y la edicion (CU-02): nombre,
 * roles y sedes. El identificador de acceso y la contraseña solo estan en el
 * alta, y el estado activo/inactivo tiene sus propias acciones.
 */

export const DATOS_VACIOS = {
  nombres: '',
  apellidos: '',
  idsRoles: [],
  idsSedes: [],
}

export const MAX_NOMBRES = 100
export const MAX_APELLIDOS = 100

/**
 * Comprueba los datos antes de enviarlos. Nombres y apellidos son opcionales
 * (como en el resto del sistema, no todo dato personal es obligatorio); al
 * menos un rol si lo es, porque una cuenta sin ninguno no podria hacer nada.
 *
 * @returns {Record<string, string>} mensaje por campo invalido; vacio si todo va bien
 */
export function validarDatosUsuario(datos) {
  const errores = {}

  if (datos.nombres.trim().length > MAX_NOMBRES) {
    errores.nombres = `No puede superar los ${MAX_NOMBRES} caracteres.`
  }
  if (datos.apellidos.trim().length > MAX_APELLIDOS) {
    errores.apellidos = `No puede superar los ${MAX_APELLIDOS} caracteres.`
  }
  if (datos.idsRoles.length === 0) {
    errores.idsRoles = 'Elige al menos un rol.'
  }

  return errores
}

/** Quita el aviso de un campo, para que deje de verse en cuanto se corrige. */
export function sinElCampo(errores, clave) {
  if (!(clave in errores)) return errores
  const resto = { ...errores }
  delete resto[clave]
  return resto
}

/** Añade o quita un id de una seleccion multiple (checkboxes de roles/sedes). */
export function alternarId(seleccionados, id) {
  return seleccionados.includes(id)
    ? seleccionados.filter((actual) => actual !== id)
    : [...seleccionados, id]
}

/** Convierte el usuario que devuelve la API en valores de formulario. */
export function datosDesdeUsuario(usuario) {
  return {
    nombres: usuario.nombres ?? '',
    apellidos: usuario.apellidos ?? '',
    idsRoles: usuario.roles.map((rol) => rol.id),
    idsSedes: usuario.sedes.map((sede) => sede.id),
  }
}

/**
 * Convierte los valores del formulario en el cuerpo que espera la API: lo
 * que el usuario deja en blanco viaja como nulo, no como cadena vacia.
 */
export function datosParaApi(datos) {
  return {
    nombres: datos.nombres.trim() === '' ? null : datos.nombres.trim(),
    apellidos: datos.apellidos.trim() === '' ? null : datos.apellidos.trim(),
    idsRoles: datos.idsRoles,
    idsSedes: datos.idsSedes,
  }
}
