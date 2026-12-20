import { useCallback, useEffect, useMemo, useState } from 'react'
import {
  borrarSesion,
  guardarSesion,
  leerSesion,
} from '../../lib/almacenSesion.js'
import { ErrorApi } from '../../lib/clienteHttp.js'
import { iniciarSesion, obtenerUsuarioActual } from './api.js'
import { ContextoAuth } from './contextoAuth.js'

/**
 * Sesion de la aplicacion.
 *
 * Al arrancar, si hay un token guardado se confirma contra `GET /api/auth/yo`:
 * los roles y las sedes se releen del backend en cada peticion (ADR-052), de
 * modo que el frontend nunca da por buenos los datos que lleva almacenados.
 */
export default function ProveedorAuth({ children }) {
  // Sesion guardada al cargar la pagina; determina si hay algo que restaurar.
  const [sesionGuardada] = useState(leerSesion)
  const [usuario, setUsuario] = useState(null)
  // El token acompana a cada llamada a la API en la cabecera Authorization
  // (ADR-054). Se mantiene en el contexto para que las features no tengan que
  // leerlo del almacen por su cuenta.
  const [token, setToken] = useState(() => sesionGuardada?.token ?? null)
  const [restaurando, setRestaurando] = useState(() => sesionGuardada !== null)

  const salir = useCallback(() => {
    borrarSesion()
    setToken(null)
    setUsuario(null)
  }, [])

  useEffect(() => {
    if (!sesionGuardada) return undefined

    const control = new AbortController()

    obtenerUsuarioActual(sesionGuardada.token, control.signal)
      .then((datos) => setUsuario(datos))
      .catch((error) => {
        if (error?.name === 'AbortError') return
        // Token caducado, revocado o usuario dado de baja: la sesion no vale.
        if (error instanceof ErrorApi && error.esNoAutenticado) borrarSesion()
        setToken(null)
        setUsuario(null)
      })
      .finally(() => {
        if (!control.signal.aborted) setRestaurando(false)
      })

    return () => control.abort()
  }, [sesionGuardada])

  const entrar = useCallback(async (credenciales) => {
    const respuesta = await iniciarSesion(credenciales)
    guardarSesion({ token: respuesta.token, expiraEn: respuesta.expiraEn })
    setToken(respuesta.token)
    setUsuario(respuesta.usuario)
  }, [])

  const valor = useMemo(
    () => ({ usuario, token, restaurando, entrar, salir }),
    [usuario, token, restaurando, entrar, salir]
  )

  return <ContextoAuth.Provider value={valor}>{children}</ContextoAuth.Provider>
}
