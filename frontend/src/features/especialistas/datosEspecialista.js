/**
 * Datos del especialista que comparten el alta y la edicion (CU-04): nombre,
 * sedes y especialidades. El identificador de acceso y la contraseña solo
 * estan en el alta, y el estado activo/inactivo tiene sus propias acciones.
 */

export const DATOS_VACIOS = {
  nombres: '',
  apellidos: '',
  idsSedes: [],
  idsEspecialidades: [],
}

export const MAX_NOMBRES = 100
export const MAX_APELLIDOS = 100

/**
 * Comprueba los datos antes de enviarlos. Al menos una sede es obligatoria:
 * sin sede no se le pueden agendar citas (RB-05). La especialidad es
 * opcional mientras su asignacion siga pendiente con el cliente (ADR-060).
 *
 * @returns {Record<string, string>} mensaje por campo invalido; vacio si todo va bien
 */
export function validarDatosEspecialista(datos) {
  const errores = {}

  if (datos.nombres.trim().length > MAX_NOMBRES) {
    errores.nombres = `No puede superar los ${MAX_NOMBRES} caracteres.`
  }
  if (datos.apellidos.trim().length > MAX_APELLIDOS) {
    errores.apellidos = `No puede superar los ${MAX_APELLIDOS} caracteres.`
  }
  if (datos.idsSedes.length === 0) {
    errores.idsSedes = 'Elige al menos una sede.'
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

/** Añade o quita un id de una seleccion multiple (checkboxes de sedes/especialidades). */
export function alternarId(seleccionados, id) {
  return seleccionados.includes(id)
    ? seleccionados.filter((actual) => actual !== id)
    : [...seleccionados, id]
}

/** Convierte el especialista que devuelve la API en valores de formulario. */
export function datosDesdeEspecialista(especialista) {
  return {
    nombres: especialista.nombres ?? '',
    apellidos: especialista.apellidos ?? '',
    idsSedes: especialista.sedes.map((sede) => sede.id),
    idsEspecialidades: especialista.especialidades.map(
      (especialidad) => especialidad.id
    ),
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
    idsSedes: datos.idsSedes,
    idsEspecialidades: datos.idsEspecialidades,
  }
}

/** Iniciales para el avatar, a partir del nombre para mostrar. */
export function inicialesDe(nombre) {
  return (nombre ?? '?')
    .trim()
    .split(/\s+/)
    .slice(0, 2)
    .map((parte) => parte[0])
    .join('')
    .toUpperCase()
}
