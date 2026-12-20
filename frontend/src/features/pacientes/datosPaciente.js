/**
 * Datos personales del paciente: el conjunto exacto de campos que se escriben
 * en el alta y en la edicion (ADR-047, ADR-067, ADR-068).
 *
 * Todos son opcionales. El codigo y la sede de registro no estan aqui: no se
 * escriben nunca (ADR-025, ADR-065).
 */

export const DATOS_VACIOS = {
  nombres: '',
  apellidos: '',
  dni: '',
  // DNI o carnet de extranjeria (decision del 2026-12-10); el numero va en `dni`.
  tipoDocumento: 'DNI',
  domicilio: '',
  telefono: '',
  celular: '',
  email: '',
  fechaNacimiento: '',
  // Especialista preferido (reunion del 2026-09-04): opcional y solo informativo.
  // Viaja como id numerico; en el formulario es el valor del selector.
  idEspecialistaPreferido: '',
}

/**
 * Orden y presentacion de los campos en el formulario.
 *
 * `maxima` y `ayuda` reflejan las restricciones aprobadas en ADR-072, que el
 * backend vuelve a comprobar: aqui solo se adelanta el aviso al usuario.
 */
export const CAMPOS = [
  {
    clave: 'nombres',
    etiqueta: 'Nombres',
    tipo: 'text',
    auto: 'given-name',
    maxima: 100,
  },
  {
    clave: 'apellidos',
    etiqueta: 'Apellidos',
    tipo: 'text',
    auto: 'family-name',
    maxima: 100,
  },
  {
    // Se dibuja con `CampoDocumento`: el tipo y el numero juntos.
    clave: 'dni',
    etiqueta: 'Documento',
    tipo: 'text',
    auto: 'off',
    maxima: 12,
    documento: true,
  },
  {
    clave: 'fechaNacimiento',
    etiqueta: 'Fecha de nacimiento',
    tipo: 'date',
    auto: 'off',
  },
  {
    clave: 'telefono',
    etiqueta: 'Teléfono',
    tipo: 'tel',
    auto: 'tel',
    maxima: 12,
    modo: 'numeric',
    ayuda: 'Entre 6 y 12 dígitos',
  },
  {
    clave: 'celular',
    etiqueta: 'Celular',
    tipo: 'tel',
    auto: 'tel',
    // Cabe uno extranjero con espacios: «+54 9 11 2345-6789» (2026-12-14).
    maxima: 22,
    modo: 'tel',
    ayuda: '9 dígitos, empieza por 9. Si es extranjero: + y el código de país',
  },
  {
    clave: 'email',
    etiqueta: 'Email',
    tipo: 'email',
    auto: 'email',
    maxima: 150,
  },
  {
    clave: 'domicilio',
    etiqueta: 'Domicilio',
    tipo: 'text',
    auto: 'street-address',
    maxima: 200,
    ancho: true,
  },
]

/**
 * Tipos de documento (decision del 2026-12-10). El DNI son 8 digitos
 * (ADR-072); el carnet de extranjeria, de 9 a 12 letras o digitos. La
 * duplicidad la comprueba el backend por tipo y numero: un carnet solo choca
 * con otro carnet igual.
 */
export const TIPOS_DOCUMENTO = [
  {
    valor: 'DNI',
    etiqueta: 'DNI',
    corta: 'DNI',
    maxima: 8,
    modo: 'numeric',
    ayuda: '8 dígitos',
    patron: /^\d{8}$/,
    mensaje: 'El DNI debe tener 8 dígitos.',
  },
  {
    valor: 'CARNET_EXTRANJERIA',
    etiqueta: 'Carnet de extranjería',
    // Corto en el selector, para que no le quite sitio al numero (2026-12-14).
    opcion: 'Carnet ext.',
    corta: 'CE',
    maxima: 12,
    modo: 'text',
    ayuda: 'De 9 a 12 letras o dígitos',
    patron: /^[A-Z0-9]{9,12}$/,
    mensaje: 'El carnet de extranjería debe tener de 9 a 12 letras o dígitos.',
  },
]

/** El tipo de documento por su valor; sin tipo, DNI. */
export function tipoDocumento(valor) {
  return TIPOS_DOCUMENTO.find((tipo) => tipo.valor === valor) ?? TIPOS_DOCUMENTO[0]
}

/** «DNI 40404040» o «CE 001234567»; nulo si el paciente no tiene documento. */
export function documentoDe(paciente) {
  if (!paciente?.dni) return null
  return `${tipoDocumento(paciente.tipoDocumento).corta} ${paciente.dni}`
}

/**
 * Formato aprobado de cada campo (ADR-072). El backend es la autoridad: esto
 * solo evita el viaje cuando el dato ya se ve mal escrito.
 *
 * El patron del email es deliberadamente laxo, para no rechazar direcciones que
 * el backend si acepta.
 */
const FORMATOS = [
  {
    clave: 'telefono',
    patron: /^\d{6,12}$/,
    mensaje: 'El teléfono debe tener entre 6 y 12 dígitos.',
  },
  {
    clave: 'celular',
    // Peruano, o extranjero con + y codigo de pais (2026-12-14). Espacios y
    // guiones se aceptan: el backend los quita.
    patron: /^(9\d{8}|\+[1-9]\d{7,14})$/,
    normalizar: (valor) => valor.replace(/[\s\-()]/g, ''),
    mensaje: 'El celular debe tener 9 dígitos y empezar por 9; si es extranjero, empieza por + y el código de país.',
  },
  {
    clave: 'email',
    patron: /^[^\s@]+@[^\s@]+$/,
    mensaje: 'El email no tiene un formato válido.',
  },
]

const LONGITUDES = Object.fromEntries(
  CAMPOS.filter((campo) => campo.maxima).map((campo) => [
    campo.clave,
    campo.maxima,
  ])
)

/**
 * Comprueba los datos personales antes de enviarlos (ADR-072).
 *
 * Un campo en blanco nunca es un error: todos son opcionales (ADR-068).
 *
 * @returns {Record<string, string>} mensaje por campo invalido; vacio si todo va bien
 */
export function validarDatosPaciente(datos) {
  const errores = {}

  for (const [clave, maxima] of Object.entries(LONGITUDES)) {
    if (datos[clave].trim().length > maxima) {
      errores[clave] = `No puede superar los ${maxima} caracteres.`
    }
  }

  for (const { clave, patron, mensaje, normalizar } of FORMATOS) {
    const valor = normalizar ? normalizar(datos[clave].trim()) : datos[clave].trim()
    if (valor !== '' && !patron.test(valor)) errores[clave] = mensaje
  }

  const documento = datos.dni.trim().toUpperCase()
  const tipo = tipoDocumento(datos.tipoDocumento)
  if (documento !== '' && !tipo.patron.test(documento)) errores.dni = tipo.mensaje

  const nacimiento = datos.fechaNacimiento.trim()
  if (nacimiento !== '' && nacimiento > hoy()) {
    errores.fechaNacimiento = 'No puede ser posterior a hoy.'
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

/** Fecha local de hoy en el mismo formato que usa el campo (`aaaa-mm-dd`). */
function hoy() {
  const ahora = new Date()
  const desplazado = new Date(
    ahora.getTime() - ahora.getTimezoneOffset() * 60000
  )
  return desplazado.toISOString().slice(0, 10)
}

/** Edad en años a partir de la fecha de nacimiento (opcional); nula si no se conoce. */
export function edadDesde(fechaNacimiento) {
  if (!fechaNacimiento) return null
  const nacimiento = new Date(fechaNacimiento)
  if (Number.isNaN(nacimiento.getTime())) return null

  const hoy = new Date()
  let edad = hoy.getFullYear() - nacimiento.getFullYear()
  const antesDelCumpleanos =
    hoy.getMonth() < nacimiento.getMonth() ||
    (hoy.getMonth() === nacimiento.getMonth() && hoy.getDate() < nacimiento.getDate())
  if (antesDelCumpleanos) edad -= 1
  return edad
}

/** Convierte el paciente que devuelve la API en valores de formulario. */
export function datosDesdePaciente(paciente) {
  return {
    ...Object.fromEntries(
      Object.keys(DATOS_VACIOS).map((clave) => [clave, paciente[clave] ?? ''])
    ),
    tipoDocumento: paciente.tipoDocumento ?? 'DNI',
    // La API devuelve al especialista como objeto; el formulario guarda su id.
    idEspecialistaPreferido:
      paciente.especialistaPreferido?.id != null ? String(paciente.especialistaPreferido.id) : '',
  }
}

/**
 * Convierte los valores del formulario en el cuerpo que espera la API: lo que
 * el usuario deja en blanco viaja como nulo, no como cadena vacia.
 */
export function datosParaApi(datos) {
  return Object.fromEntries(
    Object.entries(datos).map(([clave, valor]) => [
      clave,
      valor.trim() === ''
        ? null
        : clave === 'idEspecialistaPreferido'
          ? Number(valor)
          : clave === 'dni'
            ? valor.trim().toUpperCase()
            : valor.trim(),
    ])
  )
}

/**
 * Codigo de archivo del sistema anterior (decision del 2026-12-12), tal como
 * lo guarda la migracion: «M-592 (América)», o varios separados por « / » si
 * la persona tenia mas de una ficha. Devuelve cada uno con su sede.
 */
export function codigosArchivoAnterior(texto) {
  if (!texto) return []
  return texto.split(' / ').map((parte) => {
    const partes = parte.match(/^(.*) \((.*)\)$/)
    return partes ? { codigo: partes[1], sede: partes[2] } : { codigo: parte, sede: null }
  })
}
