import { Outlet } from 'react-router-dom'
import { useAuth } from '../features/auth/useAuth.js'
import { esAdministrador } from '../features/auth/roles.js'
import PaginaNoEncontrada from './PaginaNoEncontrada.jsx'

/**
 * Puerta de las rutas que solo existen para el Administrador (Productos e
 * Inventario): el cliente pidio que Recepcion no vea el inventario (reunion
 * del 2026-09-04). Para los demas roles la ruta no existe.
 *
 * Es una comodidad de navegacion, no un control de seguridad: el backend
 * exige el rol en cada peticion (ADR-026, ADR-053).
 */
export default function SoloAdministrador() {
  const { usuario } = useAuth()

  if (!esAdministrador(usuario)) return <PaginaNoEncontrada />

  return <Outlet />
}
