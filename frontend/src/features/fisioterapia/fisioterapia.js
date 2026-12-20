/**
 * Ayudas puras de Fisioterapia (Fase 2, ADR-097; RF-25): etiquetas del plan,
 * conversion entre la API y los formularios, y la geometria de la curva de
 * dolor. Sin React ni fetch, para probarlas solas.
 */

import { hoyIso } from '../historia-clinica/historia.js'

/** Nombre de la especialidad en el catalogo sembrado (V9, ADR-060; Terapia general desde V42). */
export const ESPECIALIDAD_FISIOTERAPIA = 'Terapia general'

const ESTADOS_PLAN = {
  ACTIVO: { etiqueta: 'Activo', clase: 'etiqueta--primaria' },
  COMPLETADO: { etiqueta: 'Completado', clase: 'etiqueta--exito' },
  ABANDONADO: { etiqueta: 'Abandonado', clase: 'etiqueta--aviso' },
}

export function etiquetaDeEstadoPlan(estado) {
  return ESTADOS_PLAN[estado]?.etiqueta ?? estado ?? '—'
}

export function claseDeEstadoPlan(estado) {
  return ESTADOS_PLAN[estado]?.clase ?? ''
}

export const EVALUACION_FISIOTERAPEUTICA_VACIA = {
  fecha: '',
  motivo: '',
  zonaAfectada: '',
  inicioEvolucion: '',
  dolor: '',
  rangoMovimiento: '',
  fuerzaMuscular: '',
  pruebasFuncionales: '',
  objetivo: '',
  sesionesPrevistas: '',
}

const textoONulo = (valor) => (valor.trim() === '' ? null : valor.trim())
const numeroONulo = (valor) => (valor === '' ? null : Number(valor))
const numeroATexto = (valor) => (valor == null ? '' : String(valor))

export function datosDesdeEvaluacionFisioterapeutica(evaluacion) {
  if (!evaluacion) return { ...EVALUACION_FISIOTERAPEUTICA_VACIA, fecha: hoyIso() }
  return {
    fecha: evaluacion.fecha ?? '',
    motivo: evaluacion.motivo ?? '',
    zonaAfectada: evaluacion.zonaAfectada ?? '',
    inicioEvolucion: evaluacion.inicioEvolucion ?? '',
    dolor: numeroATexto(evaluacion.dolor),
    rangoMovimiento: evaluacion.rangoMovimiento ?? '',
    fuerzaMuscular: evaluacion.fuerzaMuscular ?? '',
    pruebasFuncionales: evaluacion.pruebasFuncionales ?? '',
    objetivo: evaluacion.objetivo ?? '',
    sesionesPrevistas: numeroATexto(evaluacion.sesionesPrevistas),
  }
}

export function evaluacionFisioterapeuticaParaApi(datos) {
  return {
    fecha: datos.fecha,
    motivo: textoONulo(datos.motivo),
    zonaAfectada: textoONulo(datos.zonaAfectada),
    inicioEvolucion: textoONulo(datos.inicioEvolucion),
    dolor: numeroONulo(datos.dolor),
    rangoMovimiento: textoONulo(datos.rangoMovimiento),
    fuerzaMuscular: textoONulo(datos.fuerzaMuscular),
    pruebasFuncionales: textoONulo(datos.pruebasFuncionales),
    objetivo: textoONulo(datos.objetivo),
    sesionesPrevistas: numeroONulo(datos.sesionesPrevistas),
  }
}

/**
 * Valores iniciales para abrir un plan. La evaluacion, si existe, propone
 * objetivo y sesiones previstas ("pasa al plan", Fase 2); ambos siguen
 * siendo editables.
 */
export function planNuevoDesde(evaluacion) {
  return {
    objetivo: evaluacion?.objetivo ?? '',
    sesionesPrevistas: numeroATexto(evaluacion?.sesionesPrevistas),
    fechaInicio: hoyIso(),
  }
}

export function datosDesdePlan(plan) {
  return {
    objetivo: plan.objetivo ?? '',
    sesionesPrevistas: numeroATexto(plan.sesionesPrevistas),
    fechaInicio: plan.fechaInicio ?? '',
  }
}

export function planParaApi(datos) {
  return {
    objetivo: textoONulo(datos.objetivo),
    sesionesPrevistas: numeroONulo(datos.sesionesPrevistas),
    fechaInicio: datos.fechaInicio,
  }
}

/** El unico plan activo del paciente, o nulo. */
export function planActivoDe(planes) {
  return planes?.find((plan) => plan.estado === 'ACTIVO') ?? null
}

/** Los planes ya cerrados, en el orden en que vienen (mas reciente primero). */
export function planesCerradosDe(planes) {
  return planes?.filter((plan) => plan.estado !== 'ACTIVO') ?? []
}

/** Numero que tendria la siguiente sesion del plan, para anunciarlo antes de registrarla. */
export function siguienteSesionDe(plan) {
  return plan ? plan.sesionesRealizadas + 1 : null
}

/**
 * Avance del plan redondeado a decenas (0, 10, ... 100), porque la barra lo
 * pinta con clases y no con un estilo en linea. Nunca pasa de 100.
 */
export function avanceEnDecenas(plan) {
  if (!plan.sesionesPrevistas) return 0
  const porcentaje = (plan.sesionesRealizadas * 100) / plan.sesionesPrevistas
  return Math.min(100, Math.round(porcentaje / 10) * 10)
}

export const CURVA = { ancho: 320, alto: 140, margenX: 28, margenY: 14 }
const DOLOR_MAXIMO = 10

/**
 * Coordenadas de la curva de dolor en el lienzo de `CURVA`: una columna por
 * sesion (aunque no tenga dolor, para que la distancia entre sesiones sea
 * uniforme) y un punto solo en las que lo registraron. Con una sola sesion el
 * punto va centrado.
 */
export function puntosCurvaDolor(sesiones, { ancho, alto, margenX, margenY } = CURVA) {
  const total = sesiones.length
  const anchoUtil = ancho - margenX * 2
  const altoUtil = alto - margenY * 2
  return sesiones
    .map((sesion, indice) => ({
      numero: sesion.numero,
      dolor: sesion.dolor,
      x: total === 1 ? margenX + anchoUtil / 2 : margenX + (anchoUtil * indice) / (total - 1),
      y:
        sesion.dolor == null
          ? null
          : margenY + altoUtil - (altoUtil * sesion.dolor) / DOLOR_MAXIMO,
    }))
    .filter((punto) => punto.y !== null)
}

/** Altura en el lienzo de un valor de dolor, para las lineas guia. */
export function alturaDeDolor(dolor, { alto, margenY } = CURVA) {
  const altoUtil = alto - margenY * 2
  return margenY + altoUtil - (altoUtil * dolor) / DOLOR_MAXIMO
}
