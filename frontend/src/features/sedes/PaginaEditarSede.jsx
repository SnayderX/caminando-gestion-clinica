import { useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { useAvisos } from '../../shared/avisos.js'
import { useConsulta } from '../../lib/useConsulta.js'
import Alerta from '../../shared/Alerta.jsx'
import Icono from '../../shared/Icono.jsx'
import { useAuth } from '../auth/useAuth.js'
import CamposSede from './CamposSede.jsx'
import { activarSede, desactivarSede, editarSede, obtenerSede } from './api.js'
import {
  DATOS_VACIOS,
  datosDesdeSede,
  datosParaApi,
  describirGrupo,
  sinElCampo,
  validarDatosSede,
} from './datosSede.js'
import { describirError } from './errores.js'
import './sedes.css'

/**
 * Detalle y edicion de una sede (CU-03; ADR-111): nombre, direccion y
 * telefono. El codigo se muestra pero no se edita (RB-14). Activar y
 * desactivar van en la misma pantalla porque la sede tiene tres datos y no
 * merece un detalle aparte; no hay eliminacion: una sede desactivada
 * conserva sus pacientes y citas y solo deja de recibir nuevos.
 */
export default function PaginaEditarSede() {
  const { id } = useParams()
  const { token } = useAuth()
  const navegar = useNavigate()
  const { avisar } = useAvisos()

  const [datos, setDatos] = useState(DATOS_VACIOS)
  const [errores, setErrores] = useState({})
  const [errorAlGuardar, setErrorAlGuardar] = useState(null)
  const [enviando, setEnviando] = useState(false)
  const [cambiandoEstado, setCambiandoEstado] = useState(false)

  const {
    datos: sede,
    error,
    cargando,
    actualizar,
  } = useConsulta(
    (senal) =>
      obtenerSede(id, token, senal).then((cargada) => {
        // Precarga en el mismo lote que la respuesta, para que el formulario
        // nunca se pinte vacio entre la carga y el relleno.
        setDatos(datosDesdeSede(cargada))
        return cargada
      }),
    [id, token],
    { traducir: describirError }
  )

  function alCambiar(clave, valor) {
    setDatos((previos) => ({ ...previos, [clave]: valor }))
    setErrores((previos) => sinElCampo(previos, clave))
  }

  async function alEnviar(evento) {
    evento.preventDefault()

    const problemas = validarDatosSede(datos)
    setErrores(problemas)
    if (Object.keys(problemas).length > 0) return

    setErrorAlGuardar(null)
    setEnviando(true)
    try {
      await editarSede(id, datosParaApi(datos), token)
      avisar('Cambios de la sede guardados')
      navegar('/sedes', { replace: true })
    } catch (causa) {
      setErrorAlGuardar(describirError(causa))
    } finally {
      setEnviando(false)
    }
  }

  async function alternarEstado() {
    setErrorAlGuardar(null)
    setCambiandoEstado(true)
    try {
      const actualizada = sede.activa
        ? await desactivarSede(id, token)
        : await activarSede(id, token)
      actualizar(actualizada)
    } catch (causa) {
      setErrorAlGuardar(describirError(causa))
    } finally {
      setCambiandoEstado(false)
    }
  }

  if (cargando) {
    return (
      <div className="pagina sedes">
        <p className="sedes__vacio">Cargando la sede…</p>
      </div>
    )
  }

  if (error) {
    return (
      <div className="pagina sedes">
        <Link className="sedes__volver" to="/sedes">
          ← Sedes
        </Link>
        <Alerta titulo="No se pudo abrir" {...error} />
      </div>
    )
  }

  const ocupado = enviando || cambiandoEstado

  return (
    <div className="pagina sedes">
      <header className="pagina__encabezado">
        <Link className="sedes__volver" to="/sedes">
          ← Sedes
        </Link>
        <span
          className={`etiqueta ${sede.activa ? 'etiqueta--exito' : 'etiqueta--error'}`}
        >
          {sede.activa ? 'Activa' : 'Inactiva'}
        </span>
        <h1 className="pagina__titulo">{sede.nombre}</h1>
        <p className="pagina__subtitulo">
          Código: {sede.codigo} (no se modifica: forma el código de cada
          paciente).
        </p>
        <p className="pagina__subtitulo">
          {describirGrupo(sede.compartePacientesCon)} No se modifica.
        </p>
      </header>

      <form className="tarjeta sedes__formulario" onSubmit={alEnviar} noValidate>
        {errorAlGuardar && (
          <Alerta titulo="No se pudo guardar" {...errorAlGuardar} />
        )}

        {!sede.activa && (
          <div className="alerta alerta--aviso" role="note">
            <Icono nombre="alerta" className="alerta__icono" />
            <div>
              <p className="alerta__titulo">Sede desactivada</p>
              <p>
                Conserva sus pacientes, citas y movimientos, pero no recibe
                citas ni pacientes nuevos hasta que se active.
              </p>
            </div>
          </div>
        )}

        <CamposSede
          datos={datos}
          alCambiar={alCambiar}
          deshabilitado={ocupado}
          errores={errores}
        />

        <div className="sedes__pie-formulario sedes__pie-formulario--con-estado">
          <button
            type="button"
            className="boton boton--secundario"
            disabled={ocupado}
            onClick={alternarEstado}
          >
            {cambiandoEstado
              ? 'Cambiando…'
              : sede.activa
                ? 'Desactivar sede'
                : 'Activar sede'}
          </button>
          <div className="sedes__pie-formulario">
            <Link className="boton boton--secundario" to="/sedes">
              Cancelar
            </Link>
            <button aria-busy={enviando || undefined} type="submit" className="boton" disabled={ocupado}>
              {enviando ? 'Guardando…' : 'Guardar cambios'}
            </button>
          </div>
        </div>
      </form>
    </div>
  )
}
