import { Navigate, Outlet, useLocation } from 'react-router-dom'
import { useAuth } from '../features/auth/useAuth.js'
import PantallaCarga from '../shared/PantallaCarga.jsx'

/**
 * Puerta de las rutas privadas.
 *
 * Es una comodidad de navegacion, no un control de seguridad: cada peticion se
 * autentica y autoriza en el backend (ADR-026).
 */
export default function RutaProtegida() {
  const { usuario, restaurando } = useAuth()
  const ubicacion = useLocation()

  if (restaurando) return <PantallaCarga mensaje="Comprobando la sesión…" />

  if (!usuario) {
    return (
      <Navigate to="/ingresar" replace state={{ desde: ubicacion.pathname }} />
    )
  }

  return <Outlet />
}
