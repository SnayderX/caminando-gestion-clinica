import { useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { useConsulta } from '../../lib/useConsulta.js'
import Alerta from '../../shared/Alerta.jsx'
import { useAuth } from '../auth/useAuth.js'
import {
  activarEspecialista,
  desactivarEspecialista,
  obtenerEspecialista,
} from './api.js'
import { inicialesDe } from './datosEspecialista.js'
import { describirError } from './errores.js'
import './especialistas.css'
import { tonoAvatar } from '../../lib/avatar.js'

/**
 * Detalle del especialista (CU-04).
 *
 * No hay eliminación: la baja es desactivar su cuenta (ADR-090). Un
 * especialista inactivo conserva sus citas pasadas y deja de recibir nuevas.
 */
export default function PaginaDetalleEspecialista() {
  const { id } = useParams()
  const { token } = useAuth()

  const [cambiandoEstado, setCambiandoEstado] = useState(false)
  const [errorAlCambiar, setErrorAlCambiar] = useState(null)

  const {
    datos: especialista,
    error,
    cargando,
    actualizar,
  } = useConsulta((senal) => obtenerEspecialista(id, token, senal), [id, token], {
    traducir: describirError,
  })

  async function alternarEstado(activo) {
    setErrorAlCambiar(null)
    setCambiandoEstado(true)
    try {
      const actualizado = activo
        ? await desactivarEspecialista(id, token)
        : await activarEspecialista(id, token)
      actualizar(actualizado)
    } catch (causa) {
      setErrorAlCambiar(describirError(causa))
    } finally {
      setCambiandoEstado(false)
    }
  }

  if (cargando) {
    return (
      <div className="pagina especialistas">
        <p className="especialistas__vacio">Cargando el especialista…</p>
      </div>
    )
  }

  if (error) {
    return (
      <div className="pagina especialistas">
        <Link className="especialistas__volver" to="/especialistas">
          ← Especialistas
        </Link>
        <Alerta titulo="No se pudo abrir" {...error} />
      </div>
    )
  }

  return (
    <div className="pagina especialistas">
      <header className="pagina__encabezado">
        <Link className="especialistas__volver" to="/especialistas">
          ← Especialistas
        </Link>
        <div className="especialistas__identidad">
          <span
            className={`avatar avatar--lg ${tonoAvatar(especialista.nombre)}`}
            aria-hidden="true"
          >
            {inicialesDe(especialista.nombre)}
          </span>
          <div>
            <span
              className={`etiqueta ${especialista.activo ? 'etiqueta--exito' : 'etiqueta--error'}`}
            >
              {especialista.activo ? 'Activo' : 'Inactivo'}
            </span>
            <h1 className="pagina__titulo">{especialista.nombre}</h1>
            <p className="pagina__subtitulo">
              Identificador de acceso: {especialista.identificadorAcceso}
            </p>
          </div>
        </div>
      </header>

      <section className="tarjeta especialistas__detalle">
        {errorAlCambiar && (
          <Alerta titulo="No se pudo completar" {...errorAlCambiar} />
        )}

        <h2 className="tarjeta__titulo">Especialidades</h2>
        <p className="tarjeta__descripcion">
          {especialista.especialidades.length === 0
            ? 'Sin especialidad asignada todavía.'
            : especialista.especialidades
                .map((especialidad) => especialidad.nombre)
                .join(', ')}
        </p>

        <h2 className="tarjeta__titulo">Sedes donde atiende</h2>
        <p className="tarjeta__descripcion">
          {especialista.sedes
            .map((sede) => `${sede.codigo} · ${sede.nombre}`)
            .join(', ')}
        </p>

        {!especialista.activo && (
          <p className="campo__ayuda">
            Mientras esté inactivo no puede iniciar sesión ni recibir citas
            nuevas. Sus citas anteriores se conservan.
          </p>
        )}

        <div className="especialistas__pie-formulario">
          <Link
            className="boton boton--fantasma"
            to={`/usuarios/${especialista.idUsuario}`}
          >
            Ver su cuenta
          </Link>
          <button
            type="button"
            className="boton boton--secundario"
            disabled={cambiandoEstado}
            onClick={() => alternarEstado(especialista.activo)}
          >
            {especialista.activo ? 'Desactivar' : 'Activar'}
          </button>
          <Link className="boton" to={`/especialistas/${especialista.id}/editar`}>
            Editar
          </Link>
        </div>
      </section>
    </div>
  )
}
