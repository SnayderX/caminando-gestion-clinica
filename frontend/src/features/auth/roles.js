/**
 * Roles del sistema tal como llegan en `usuario.roles` (ADR-049, ADR-053).
 * Solo los que el frontend necesita distinguir; la autorizacion real es del
 * backend (matriz fija, decisiones del equipo del 2026-09-13).
 */
export const ROL_ADMINISTRADOR = 'ADMINISTRADOR'
export const ROL_RECEPCION = 'RECEPCION'
export const ROL_CAJA = 'CAJA'
export const ROL_JEFE_AREA = 'JEFE_AREA'

/**
 * Indica si la sesion es del Administrador general (RB-17): todas las sedes
 * sin tenerlas asignadas (ADR-055), y lo que es de todas las sedes.
 */
export function esAdministrador(usuario) {
  return Boolean(usuario?.roles?.includes(ROL_ADMINISTRADOR))
}

/** Indica si la sesion es de un Jefe de área: Administrador de su sede (ADR-123). */
export function esJefeDeArea(usuario) {
  return Boolean(usuario?.roles?.includes(ROL_JEFE_AREA))
}

/**
 * Administrador o Jefe de área: lo que la matriz reserva a la administración
 * (gestionar cuentas, inventario, regularizar un día pasado). El Jefe de área
 * opera con las sedes de su sesión, no con todas (ADR-123).
 */
export function esAdministracion(usuario) {
  return esAdministrador(usuario) || esJefeDeArea(usuario)
}

/** Indica si la sesion es de Recepcion. */
export function esRecepcion(usuario) {
  return Boolean(usuario?.roles?.includes(ROL_RECEPCION))
}

/** Indica si la sesion es de Caja: consulta, cierra la caja y ve reportes; no registra. */
export function esCaja(usuario) {
  return Boolean(usuario?.roles?.includes(ROL_CAJA))
}

/** Caja y Administracion comparten la pantalla de Caja y los reportes (RF-18, RF-19). */
export function esCajaOAdministrador(usuario) {
  return esCaja(usuario) || esAdministracion(usuario)
}

/**
 * RF-21 (ADR-117): Recepcion y Administracion gestionan pacientes, agenda y
 * citas, y cobran; Caja y Especialista, no (Caja solo consulta, Especialista
 * no cambia, ADR-091).
 */
export function puedeGestionarPacientes(usuario) {
  return esRecepcion(usuario) || esAdministracion(usuario)
}

export function puedeGestionarCitas(usuario) {
  return esRecepcion(usuario) || esAdministracion(usuario)
}

export function puedeCobrar(usuario) {
  return esRecepcion(usuario) || esAdministracion(usuario)
}

/**
 * Cobranza: paquetes, cuotas y recordatorios del paciente (ADR-125). Todos
 * menos el Especialista, que no ve pagos (ADR-091).
 */
export function puedeVerCobranza(usuario) {
  return esRecepcion(usuario) || esCaja(usuario) || esAdministracion(usuario)
}

/**
 * Historia clinica, documentos, atencion y recetas: Especialista, Recepcion y
 * Administracion; Caja queda fuera (RF-21, ADR-117). Quien es Caja y ademas
 * otro de esos roles (roles combinados, 2026-12-14) la ve por ese otro rol.
 */
export function puedeVerHistoriaClinica(usuario) {
  return !esCaja(usuario) || (usuario?.roles ?? []).some((rol) => rol !== ROL_CAJA)
}

/**
 * Filtra los modulos que ve una sesion: `soloAdministrador` excluye a los
 * demas roles, `administracion` deja pasar tambien al Jefe de área y `roles`
 * (si existe) exige uno de esos; el Administrador ve todo. El backend es
 * quien lo exige de verdad.
 */
export function moduloVisible(modulo, usuario) {
  if (esAdministrador(usuario)) return true
  if (modulo.soloAdministrador) return false
  if (modulo.administracion) return esJefeDeArea(usuario)
  if (modulo.roles) return modulo.roles.some((rol) => usuario?.roles?.includes(rol))
  return true
}

/**
 * Sedes que la sesion puede asignar a una cuenta o especialista: todas para
 * el Administrador; las suyas para el Jefe de área (ADR-123). Las demas sedes
 * de una cuenta compartida no se muestran y se conservan tal cual.
 */
export function sedesQueGestiona(sedes, usuario) {
  if (esAdministrador(usuario)) return sedes
  return sedes.filter((sede) => usuario?.sedes?.some((suya) => suya.id === sede.id))
}

/** Roles que la sesion puede asignar: el Jefe de área no da los de administración (ADR-123). */
export function rolesQueAsigna(roles, usuario) {
  if (esAdministrador(usuario)) return roles
  return roles.filter(
    (rol) => rol.nombre !== ROL_ADMINISTRADOR && rol.nombre !== ROL_JEFE_AREA
  )
}

/** Nombres de las sedes de una cuenta que no gestiona la sesion (vacio para el Administrador). */
export function sedesAjenas(sedesDeLaCuenta, usuario) {
  if (esAdministrador(usuario)) return []
  return sedesDeLaCuenta.filter(
    (sede) => !usuario?.sedes?.some((suya) => suya.id === sede.id)
  )
}
