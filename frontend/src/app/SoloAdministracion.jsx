import { Outlet } from 'react-router-dom'
import { useAuth } from '../features/auth/useAuth.js'
import { esAdministracion } from '../features/auth/roles.js'
import PaginaNoEncontrada from './PaginaNoEncontrada.jsx'

/**
 * Puerta de las rutas de administración que también abre el Jefe de área
 * (ADR-123): inventario de su sede y, en solo lectura, productos, parámetros
 * y sedes. Las pantallas deciden qué puede cambiar; lo de todas las sedes
 * sigue bajo `SoloAdministrador`.
 *
 * Es una comodidad de navegacion, no un control de seguridad: el backend
 * exige el rol en cada peticion (ADR-026, ADR-053).
 */
export default function SoloAdministracion() {
  const { usuario } = useAuth()

  if (!esAdministracion(usuario)) return <PaginaNoEncontrada />

  return <Outlet />
}
