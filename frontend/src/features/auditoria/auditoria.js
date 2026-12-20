/**
 * Ayudas puras de la pantalla de auditoria (RF-22, CU-20).
 *
 * Las acciones y los tipos de recurso llegan tal como los declara cada modulo
 * del backend (mayusculas con guiones bajos, ADR-082) y aqui se vuelven
 * legibles. No hay una lista central: lo que no se conoce se muestra igual,
 * solo con mejor forma.
 */

/** Tipos de recurso con nombre propio; el resto se deriva del identificador. */
const NOMBRES_RECURSO = {
  CITA: 'Cita',
  VENTA: 'Venta',
  PAGO: 'Pago',
  PRODUCTO: 'Producto',
  MOVIMIENTO_INVENTARIO: 'Movimiento de inventario',
  PLAN_TRATAMIENTO: 'Plan de tratamiento',
  HISTORIA_CLINICA: 'Historia clínica',
  DOCUMENTO_CLINICO: 'Documento clínico',
  RECETA: 'Receta',
  PACIENTE: 'Paciente',
  USUARIO: 'Usuario',
  ESPECIALISTA: 'Especialista',
  PROCEDIMIENTO: 'Procedimiento',
}

/** Pantalla que muestra el recurso, cuando la hay. */
const RUTAS_RECURSO = {
  CITA: '/citas',
  VENTA: '/ventas',
  PACIENTE: '/pacientes',
  USUARIO: '/usuarios',
  ESPECIALISTA: '/especialistas',
  PROCEDIMIENTO: '/procedimientos',
}

/** `VENTA_ANULADA` → «Venta anulada». */
export function etiquetaDeAccion(accion) {
  return legible(accion)
}

/** `HISTORIA_CLINICA` → «Historia clínica»; lo desconocido, derivado del identificador. */
export function etiquetaDeRecurso(tipoRecurso) {
  return NOMBRES_RECURSO[tipoRecurso] ?? legible(tipoRecurso)
}

/** Enlace al recurso si tiene pantalla y el registro guardo su identificador; si no, nulo. */
export function rutaDelRecurso(tipoRecurso, idRecurso) {
  const base = RUTAS_RECURSO[tipoRecurso]
  return base && idRecurso != null ? `${base}/${idRecurso}` : null
}

/**
 * Tono de la pildora de la accion, siempre acompañado del texto: lo que deshace
 * o quita en rojo, lo que corrige en ambar, el resto neutro.
 */
export function tonoDeAccion(accion) {
  if (/ANULAD|ELIMINAD|CERRAD|DESACTIVAD/.test(accion)) return 'etiqueta--error'
  if (/MODIFICAD|CORREGID|ACTUALIZAD|EDITAD/.test(accion))
    return 'etiqueta--aviso'
  return ''
}

/** Fecha local `YYYY-MM-DD` de hace `dias` dias (0 es hoy). */
export function fechaHace(dias, ahora = new Date()) {
  const fecha = new Date(ahora)
  fecha.setDate(fecha.getDate() - dias)
  const mes = String(fecha.getMonth() + 1).padStart(2, '0')
  const dia = String(fecha.getDate()).padStart(2, '0')
  return `${fecha.getFullYear()}-${mes}-${dia}`
}

/** Los ultimos siete dias, que es lo que se revisa al volver de un fin de semana largo. */
export function filtrosPorDefecto(ahora = new Date()) {
  return {
    desde: fechaHace(6, ahora),
    hasta: fechaHace(0, ahora),
    identificadorAcceso: '',
    accion: '',
    tipoRecurso: '',
    idRecurso: '',
  }
}

/**
 * Convierte los filtros del formulario en los parametros de la API: las
 * fechas locales pasan a instantes, con `hasta` inclusivo (hasta el final de
 * ese dia). Lo vacio no viaja.
 */
export function filtrosParaApi(filtros) {
  return {
    desde: filtros.desde
      ? new Date(`${filtros.desde}T00:00:00`).toISOString()
      : undefined,
    hasta: filtros.hasta ? finDelDiaLocal(filtros.hasta) : undefined,
    identificadorAcceso: filtros.identificadorAcceso?.trim() || undefined,
    accion: filtros.accion || undefined,
    tipoRecurso: filtros.tipoRecurso || undefined,
    idRecurso: filtros.idRecurso ? Number(filtros.idRecurso) : undefined,
  }
}

function finDelDiaLocal(fecha) {
  const siguiente = new Date(`${fecha}T00:00:00`)
  siguiente.setDate(siguiente.getDate() + 1)
  return siguiente.toISOString()
}

/** Palabras que en los identificadores van sin tilde y en pantalla la llevan. */
const CON_TILDE = {
  atencion: 'atención',
  evaluacion: 'evaluación',
  fisioterapeutica: 'fisioterapéutica',
  podologica: 'podológica',
  minimo: 'mínimo',
  clinico: 'clínico',
  clinica: 'clínica',
  sesion: 'sesión',
  devolucion: 'devolución',
  anulacion: 'anulación',
}

function legible(identificador) {
  if (!identificador) return '—'
  const texto = identificador
    .toLowerCase()
    .split('_')
    .map((palabra) => CON_TILDE[palabra] ?? palabra)
    .join(' ')
  return texto.charAt(0).toUpperCase() + texto.slice(1)
}
