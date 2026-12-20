/**
 * Ayudas puras de la historia clinica (Fase 2, ADR-097): conversion entre lo
 * que devuelve la API y los valores de formulario de antecedentes y de la
 * evaluacion inicial.
 */

export const ANTECEDENTES_VACIOS = {
  codigosCondiciones: [],
  codigosAlergias: [],
  alergiaOtra: '',
  medicacionActual: '',
  antecedentesOtros: '',
  observaciones: '',
  peso: '',
  estatura: '',
}

const PIE_VACIO = {
  tipoPie: '',
  alteraciones: [],
  alteracionOtra: '',
  pulsos: '',
  sensibilidad: '',
}

export const EVALUACION_VACIA = {
  fecha: '',
  motivoConsulta: '',
  calzadoHabitual: '',
  actividad: '',
  derecho: PIE_VACIO,
  izquierdo: PIE_VACIO,
  riesgoPieDiabetico: 'NO_APLICA',
  pielUnas: '',
  marcha: '',
  diagnosticoInicial: '',
  planInicial: '',
}

/** Texto de un codigo segun una lista del catalogo; cae al codigo si no esta. */
export function etiquetaDe(lista, codigo) {
  return lista?.find((item) => item.codigo === codigo)?.nombre ?? codigo ?? '—'
}

/** Añade o quita un codigo de una seleccion multiple sin mutar. */
export function alternarCodigo(seleccionados, codigo) {
  return seleccionados.includes(codigo)
    ? seleccionados.filter((actual) => actual !== codigo)
    : [...seleccionados, codigo]
}

/** Un dia sin hora (LocalDate de la API), en la zona horaria del equipo. */
export function formatearDia(fecha) {
  if (!fecha) return '—'
  return new Date(`${fecha}T12:00:00`).toLocaleDateString('es-PE', {
    dateStyle: 'medium',
  })
}

/** Fecha de hoy como YYYY-MM-DD local, para el valor inicial de un campo de fecha. */
export function hoyIso() {
  const ahora = new Date()
  const desplazada = new Date(ahora.getTime() - ahora.getTimezoneOffset() * 60000)
  return desplazada.toISOString().slice(0, 10)
}

export function hayAntecedentes(antecedentes) {
  if (!antecedentes) return false
  return (
    antecedentes.condiciones.length > 0 ||
    antecedentes.alergias.length > 0 ||
    Boolean(antecedentes.alergiaOtra) ||
    Boolean(antecedentes.medicacionActual) ||
    Boolean(antecedentes.antecedentesOtros) ||
    Boolean(antecedentes.observaciones) ||
    antecedentes.peso != null ||
    antecedentes.estatura != null
  )
}

export function datosDesdeAntecedentes(antecedentes) {
  return {
    codigosCondiciones: antecedentes.condiciones.map((c) => c.codigo),
    codigosAlergias: antecedentes.alergias.map((a) => a.codigo),
    alergiaOtra: antecedentes.alergiaOtra ?? '',
    medicacionActual: antecedentes.medicacionActual ?? '',
    antecedentesOtros: antecedentes.antecedentesOtros ?? '',
    observaciones: antecedentes.observaciones ?? '',
    peso: antecedentes.peso == null ? '' : String(antecedentes.peso),
    estatura: antecedentes.estatura == null ? '' : String(antecedentes.estatura),
  }
}

const textoONulo = (valor) => (valor.trim() === '' ? null : valor.trim())
const codigoONulo = (valor) => (valor === '' ? null : valor)

/**
 * Numero escrito en un campo, con punto o coma decimal; vacio a nulo. Lo que
 * no es un numero viaja tal cual para que el backend lo rechace con su
 * mensaje, en vez de perderse en silencio.
 */
export function numeroONulo(valor) {
  const limpio = String(valor ?? '').trim().replace(',', '.')
  if (limpio === '') return null
  const numero = Number(limpio)
  return Number.isFinite(numero) ? numero : limpio
}

export function antecedentesParaApi(datos) {
  return {
    codigosCondiciones: datos.codigosCondiciones,
    codigosAlergias: datos.codigosAlergias,
    alergiaOtra: textoONulo(datos.alergiaOtra),
    medicacionActual: textoONulo(datos.medicacionActual),
    antecedentesOtros: textoONulo(datos.antecedentesOtros),
    observaciones: textoONulo(datos.observaciones),
    peso: numeroONulo(datos.peso),
    estatura: numeroONulo(datos.estatura),
  }
}

/**
 * Indice de masa corporal, peso (kg) entre estatura (m) al cuadrado, con un
 * decimal (ADR-126). Solo se muestra, no se guarda. Nulo si falta alguno de
 * los dos o no son numeros validos.
 */
export function calcularImc(peso, estatura) {
  const kilos = typeof peso === 'number' ? peso : numeroONulo(peso)
  const metros = typeof estatura === 'number' ? estatura : numeroONulo(estatura)
  if (typeof kilos !== 'number' || typeof metros !== 'number' || kilos <= 0 || metros <= 0) {
    return null
  }
  return Math.round((kilos / (metros * metros)) * 10) / 10
}

/** Un numero con los decimales indicados, en el formato del equipo. */
export function formatearMedida(valor, decimales) {
  return Number(valor).toLocaleString('es-PE', {
    minimumFractionDigits: decimales,
    maximumFractionDigits: decimales,
  })
}

function pieDesdeApi(pie) {
  return {
    tipoPie: pie?.tipoPie ?? '',
    alteraciones: pie?.alteraciones ?? [],
    alteracionOtra: pie?.alteracionOtra ?? '',
    pulsos: pie?.pulsos ?? '',
    sensibilidad: pie?.sensibilidad ?? '',
  }
}

export function datosDesdeEvaluacion(evaluacion) {
  if (!evaluacion) return { ...EVALUACION_VACIA, fecha: hoyIso() }
  return {
    fecha: evaluacion.fecha ?? '',
    motivoConsulta: evaluacion.motivoConsulta ?? '',
    calzadoHabitual: evaluacion.calzadoHabitual ?? '',
    actividad: evaluacion.actividad ?? '',
    derecho: pieDesdeApi(evaluacion.derecho),
    izquierdo: pieDesdeApi(evaluacion.izquierdo),
    riesgoPieDiabetico: evaluacion.riesgoPieDiabetico ?? 'NO_APLICA',
    pielUnas: evaluacion.pielUnas ?? '',
    marcha: evaluacion.marcha ?? '',
    diagnosticoInicial: evaluacion.diagnosticoInicial ?? '',
    planInicial: evaluacion.planInicial ?? '',
  }
}

function pieParaApi(pie) {
  return {
    tipoPie: codigoONulo(pie.tipoPie),
    alteraciones: pie.alteraciones,
    alteracionOtra: textoONulo(pie.alteracionOtra),
    pulsos: codigoONulo(pie.pulsos),
    sensibilidad: codigoONulo(pie.sensibilidad),
  }
}

export function evaluacionParaApi(datos) {
  return {
    fecha: datos.fecha,
    motivoConsulta: textoONulo(datos.motivoConsulta),
    calzadoHabitual: textoONulo(datos.calzadoHabitual),
    actividad: textoONulo(datos.actividad),
    derecho: pieParaApi(datos.derecho),
    izquierdo: pieParaApi(datos.izquierdo),
    riesgoPieDiabetico: datos.riesgoPieDiabetico || 'NO_APLICA',
    pielUnas: textoONulo(datos.pielUnas),
    marcha: textoONulo(datos.marcha),
    diagnosticoInicial: textoONulo(datos.diagnosticoInicial),
    planInicial: textoONulo(datos.planInicial),
  }
}
