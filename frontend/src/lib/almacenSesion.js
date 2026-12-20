/**
 * Almacen del token de acceso en el navegador.
 *
 * Se usa `sessionStorage`: los equipos de recepcion y consultorio se comparten,
 * y asi la sesion no sobrevive al cierre de la pestana. La API no guarda estado
 * de sesion, de modo que el token es lo unico que hay que conservar.
 */

const CLAVE = 'caminando.sesion'

function almacen() {
  try {
    return window.sessionStorage
  } catch {
    // Navegador con almacenamiento bloqueado: la sesion durara lo que la pagina.
    return null
  }
}

export function leerSesion() {
  const bruto = almacen()?.getItem(CLAVE)
  if (!bruto) return null

  try {
    const sesion = JSON.parse(bruto)
    if (!sesion?.token) return null
    if (sesion.expiraEn && Date.parse(sesion.expiraEn) <= Date.now()) {
      borrarSesion()
      return null
    }
    return sesion
  } catch {
    borrarSesion()
    return null
  }
}

export function guardarSesion({ token, expiraEn }) {
  almacen()?.setItem(CLAVE, JSON.stringify({ token, expiraEn }))
}

export function borrarSesion() {
  almacen()?.removeItem(CLAVE)
}
