import { Outlet } from 'react-router-dom'
import { useAuth } from '../features/auth/useAuth.js'
import { esCajaOAdministrador } from '../features/auth/roles.js'
import PaginaNoEncontrada from './PaginaNoEncontrada.jsx'

/**
 * Rutas de Caja y Reportes (RF-18, RF-19): las ven Caja y Administracion
 * (decision 14 del equipo, 2026-09-13). Para los demas roles la ruta no
 * existe; el backend responde `acceso_denegado` igualmente.
 */
export default function SoloCajaOAdministrador() {
  const { usuario } = useAuth()
  if (!esCajaOAdministrador(usuario)) return <PaginaNoEncontrada />
  return <Outlet />
}
