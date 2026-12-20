import { Route, Routes } from 'react-router-dom'
import PaginaNoEncontrada from './app/PaginaNoEncontrada.jsx'
import RutaProtegida from './app/RutaProtegida.jsx'
import SoloAdministracion from './app/SoloAdministracion.jsx'
import SoloAdministrador from './app/SoloAdministrador.jsx'
import SoloCajaOAdministrador from './app/SoloCajaOAdministrador.jsx'
import Disposicion from './app/layout/Disposicion.jsx'
import {
  PaginaAgenda,
  PaginaAuditoria,
  PaginaCaja,
  PaginaCambiarContrasena,
  PaginaDetalleCita,
  PaginaDetalleEspecialista,
  PaginaDetallePaciente,
  PaginaDetalleUsuario,
  PaginaDetalleVenta,
  PaginaEditarEspecialista,
  PaginaEditarPaciente,
  PaginaEditarProcedimiento,
  PaginaEditarProducto,
  PaginaEditarSede,
  PaginaEditarUsuario,
  PaginaEspecialistas,
  PaginaInicio,
  PaginaInventario,
  PaginaNuevaCita,
  PaginaPacientes,
  PaginaPaquetes,
  PaginaParametros,
  PaginaProcedimientos,
  PaginaProductos,
  PaginaRegistrarEspecialista,
  PaginaRegistrarPaciente,
  PaginaRegistrarProcedimiento,
  PaginaRegistrarProducto,
  PaginaRegistrarSede,
  PaginaRegistrarUsuario,
  PaginaReportes,
  PaginaReprogramarCita,
  PaginaSedes,
  PaginaUsuarios,
  PaginaVentas,
} from './app/pantallas.js'
import PaginaLogin from './features/auth/PaginaLogin.jsx'

/** Rutas de la aplicacion. Todo lo que no sea el login exige sesion. */
export default function App() {
  return (
    <Routes>
      <Route path="/ingresar" element={<PaginaLogin />} />
      <Route element={<RutaProtegida />}>
        <Route element={<Disposicion />}>
          <Route index element={<PaginaInicio />} />
          <Route path="cuenta/contrasena" element={<PaginaCambiarContrasena />} />
          <Route path="pacientes" element={<PaginaPacientes />} />
          <Route path="pacientes/nuevo" element={<PaginaRegistrarPaciente />} />
          <Route path="pacientes/:id" element={<PaginaDetallePaciente />} />
          <Route
            path="pacientes/:id/editar"
            element={<PaginaEditarPaciente />}
          />
          <Route path="auditoria" element={<PaginaAuditoria />} />
          <Route path="citas" element={<PaginaAgenda />} />
          <Route path="citas/nueva" element={<PaginaNuevaCita />} />
          <Route path="citas/:id" element={<PaginaDetalleCita />} />
          <Route
            path="citas/:id/reprogramar"
            element={<PaginaReprogramarCita />}
          />
          <Route path="especialistas" element={<PaginaEspecialistas />} />
          <Route
            path="especialistas/nuevo"
            element={<PaginaRegistrarEspecialista />}
          />
          <Route
            path="especialistas/:id"
            element={<PaginaDetalleEspecialista />}
          />
          <Route
            path="especialistas/:id/editar"
            element={<PaginaEditarEspecialista />}
          />
          <Route path="procedimientos" element={<PaginaProcedimientos />} />
          <Route
            path="procedimientos/nuevo"
            element={<PaginaRegistrarProcedimiento />}
          />
          <Route
            path="procedimientos/:id"
            element={<PaginaEditarProcedimiento />}
          />
          {/* El Jefe de área entra al inventario de su sede y consulta productos,
              parámetros y sedes (ADR-123); crear o editar lo de todas las
              sedes sigue siendo del Administrador. */}
          <Route element={<SoloAdministracion />}>
            <Route path="paquetes" element={<PaginaPaquetes />} />
            <Route path="productos" element={<PaginaProductos />} />
            <Route path="inventario" element={<PaginaInventario />} />
            <Route path="parametros" element={<PaginaParametros />} />
            <Route path="sedes" element={<PaginaSedes />} />
          </Route>
          <Route element={<SoloAdministrador />}>
            <Route
              path="productos/nuevo"
              element={<PaginaRegistrarProducto />}
            />
            <Route path="productos/:id" element={<PaginaEditarProducto />} />
            <Route path="sedes/nueva" element={<PaginaRegistrarSede />} />
            <Route path="sedes/:id" element={<PaginaEditarSede />} />
          </Route>
          <Route element={<SoloCajaOAdministrador />}>
            <Route path="caja" element={<PaginaCaja />} />
            <Route path="reportes" element={<PaginaReportes />} />
          </Route>
          <Route path="ventas" element={<PaginaVentas />} />
          <Route path="ventas/:id" element={<PaginaDetalleVenta />} />
          <Route path="usuarios" element={<PaginaUsuarios />} />
          <Route path="usuarios/nuevo" element={<PaginaRegistrarUsuario />} />
          <Route path="usuarios/:id" element={<PaginaDetalleUsuario />} />
          <Route path="usuarios/:id/editar" element={<PaginaEditarUsuario />} />
          <Route path="*" element={<PaginaNoEncontrada />} />
        </Route>
      </Route>
    </Routes>
  )
}
