import { useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { useConsulta } from '../../lib/useConsulta.js'
import Alerta from '../../shared/Alerta.jsx'
import { useAuth } from '../auth/useAuth.js'
import RestablecerContrasena from './RestablecerContrasena.jsx'
import { horaCorta } from '../citas/citas.js'
import { activarUsuario, desactivarUsuario, desbloquearUsuario, obtenerUsuario } from './api.js'
import { describirError } from './errores.js'
import './usuarios.css'

/**
 * Detalle de la cuenta de usuario (CU-02).
 *
 * El identificador de acceso no se edita aquí. La contraseña sí se
 * restablece, en su propia tarjeta (ADR-113): es la salida para quien la
 * olvidó, no parte de la edición normal.
 */
export default function PaginaDetalleUsuario() {
  const { id } = useParams()
  const { token } = useAuth()

  const [cambiandoEstado, setCambiandoEstado] = useState(false)
  const [errorAlCambiar, setErrorAlCambiar] = useState(null)

  const {
    datos: usuario,
    error,
    cargando,
    actualizar,
  } = useConsulta((senal) => obtenerUsuario(id, token, senal), [id, token], {
    traducir: describirError,
  })

  async function desbloquear() {
    setErrorAlCambiar(null)
    setCambiandoEstado(true)
    try {
      actualizar(await desbloquearUsuario(id, token))
    } catch (causa) {
      setErrorAlCambiar(describirError(causa))
    } finally {
      setCambiandoEstado(false)
    }
  }

  async function alternarEstado(activo) {
    setErrorAlCambiar(null)
    setCambiandoEstado(true)
    try {
      const actualizado = activo
        ? await desactivarUsuario(id, token)
        : await activarUsuario(id, token)
      actualizar(actualizado)
    } catch (causa) {
      setErrorAlCambiar(describirError(causa))
    } finally {
      setCambiandoEstado(false)
    }
  }

  if (cargando) {
    return (
      <div className="pagina usuarios">
        <p className="usuarios__vacio">Cargando el usuario…</p>
      </div>
    )
  }

  if (error) {
    return (
      <div className="pagina usuarios">
        <Link className="usuarios__volver" to="/usuarios">
          ← Usuarios
        </Link>
        <Alerta titulo="No se pudo abrir" {...error} />
      </div>
    )
  }

  return (
    <div className="pagina usuarios">
      <header className="pagina__encabezado">
        <Link className="usuarios__volver" to="/usuarios">
          ← Usuarios
        </Link>
        <span
          className={`etiqueta ${usuario.activo ? 'etiqueta--exito' : 'etiqueta--error'}`}
        >
          {usuario.activo ? 'Activo' : 'Inactivo'}
        </span>
        <h1 className="pagina__titulo">
          {[usuario.nombres, usuario.apellidos].filter(Boolean).join(' ') ||
            usuario.identificadorAcceso}
        </h1>
        <p className="pagina__subtitulo">
          Identificador de acceso: {usuario.identificadorAcceso}
        </p>
      </header>

      <section className="tarjeta usuarios__detalle">
        {errorAlCambiar && (
          <Alerta titulo="No se pudo completar" {...errorAlCambiar} />
        )}

        {usuario.bloqueadoHasta && (
          <div className="alerta alerta--aviso usuarios__bloqueo" role="note">
            <div>
              <p className="alerta__titulo">Acceso bloqueado</p>
              <p>
                Falló la contraseña 5 veces seguidas. Podrá volver a intentarlo a las{' '}
                {horaCorta(usuario.bloqueadoHasta)}, o desbloquéalo ahora.
              </p>
            </div>
            <button
              type="button"
              className="boton boton--secundario"
              disabled={cambiandoEstado}
              onClick={desbloquear}
            >
              Desbloquear
            </button>
          </div>
        )}

        <h2 className="tarjeta__titulo">Roles</h2>
        <p className="tarjeta__descripcion">
          {usuario.roles.length === 0
            ? 'Sin ningún rol asignado.'
            : usuario.roles.map((rol) => rol.nombre).join(', ')}
        </p>

        <h2 className="tarjeta__titulo">Sedes</h2>
        <p className="tarjeta__descripcion">
          {usuario.sedes.length === 0
            ? 'Ninguna (accede a todas si es Administrador).'
            : usuario.sedes.map((sede) => `${sede.codigo} · ${sede.nombre}`).join(', ')}
        </p>

        <div className="usuarios__pie-formulario">
          <button
            type="button"
            className="boton boton--secundario"
            disabled={cambiandoEstado}
            onClick={() => alternarEstado(usuario.activo)}
          >
            {usuario.activo ? 'Desactivar' : 'Activar'}
          </button>
          <Link className="boton" to={`/usuarios/${usuario.id}/editar`}>
            Editar
          </Link>
        </div>
      </section>

      <RestablecerContrasena usuario={usuario} />
    </div>
  )
}
