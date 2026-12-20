import { useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { useAvisos } from '../../shared/avisos.js'
import { useConsulta } from '../../lib/useConsulta.js'
import Alerta from '../../shared/Alerta.jsx'
import { sedesAjenas, sedesQueGestiona } from '../auth/roles.js'
import { useAuth } from '../auth/useAuth.js'
import { listarSedes } from '../pacientes/api.js'
import CamposEspecialista from './CamposEspecialista.jsx'
import {
  editarEspecialista,
  listarEspecialidades,
  obtenerEspecialista,
} from './api.js'
import {
  DATOS_VACIOS,
  datosDesdeEspecialista,
  datosParaApi,
  sinElCampo,
  validarDatosEspecialista,
} from './datosEspecialista.js'
import { describirError, erroresDeCampo } from './errores.js'
import './especialistas.css'

/**
 * Edición del especialista (CU-04): nombre, sedes y especialidades.
 *
 * Las credenciales no se tocan aquí; el estado activo/inactivo se cambia
 * desde el detalle, no desde este formulario.
 */
export default function PaginaEditarEspecialista() {
  const { id } = useParams()
  const { usuario: sesion, token } = useAuth()
  const navegar = useNavigate()
  const { avisar } = useAvisos()

  const [datos, setDatos] = useState(DATOS_VACIOS)
  const [errores, setErrores] = useState({})
  const [errorAlGuardar, setErrorAlGuardar] = useState(null)
  const [enviando, setEnviando] = useState(false)

  const {
    datos: cargado,
    error,
    cargando,
  } = useConsulta(
    (senal) =>
      Promise.all([
        obtenerEspecialista(id, token, senal),
        listarSedes(token, senal),
        listarEspecialidades(token, senal),
      ]).then((cargado) => {
        // Precarga en el mismo lote que la respuesta, para que el formulario
        // nunca se pinte vacio entre la carga y el relleno.
        setDatos(datosDesdeEspecialista(cargado[0]))
        return cargado
      }),
    [id, token],
    { traducir: describirError }
  )
  const [especialista, sedes, especialidades] = cargado ?? [null, [], []]

  function alCambiar(clave, valor) {
    setDatos((previos) => ({ ...previos, [clave]: valor }))
    setErrores((previos) => sinElCampo(previos, clave))
  }

  async function alEnviar(evento) {
    evento.preventDefault()

    const problemas = validarDatosEspecialista(datos)
    setErrores(problemas)
    if (Object.keys(problemas).length > 0) return

    setErrorAlGuardar(null)
    setEnviando(true)
    try {
      await editarEspecialista(id, datosParaApi(datos), token)
      avisar('Cambios del especialista guardados')
      navegar(`/especialistas/${id}`, { replace: true })
    } catch (causa) {
      setErrorAlGuardar(describirError(causa))
      setErrores((previos) => ({ ...previos, ...erroresDeCampo(causa) }))
    } finally {
      setEnviando(false)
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
        <Link className="especialistas__volver" to={`/especialistas/${id}`}>
          ← {especialista.nombre}
        </Link>
        <h1 className="pagina__titulo">Editar especialista</h1>
        <p className="pagina__subtitulo">
          Identificador de acceso: {especialista.identificadorAcceso} (no se
          modifica aquí).
        </p>
      </header>

      <form
        className="tarjeta especialistas__formulario"
        onSubmit={alEnviar}
        noValidate
      >
        {errorAlGuardar && (
          <Alerta titulo="No se pudo guardar" {...errorAlGuardar} />
        )}

        {/* Cuenta compartida con otra sede (ADR-123): esa sede la gestiona el Administrador. */}
        {sedesAjenas(especialista.sedes ?? [], sesion).length > 0 && (
          <p className="campo__ayuda">
            También trabaja en{' '}
            {sedesAjenas(especialista.sedes, sesion)
              .map((sede) => sede.nombre)
              .join(', ')}
            . Esa sede y su activación los gestiona el Administrador.
          </p>
        )}

        <CamposEspecialista
          datos={datos}
          alCambiar={alCambiar}
          sedes={sedesQueGestiona(sedes, sesion)}
          especialidades={especialidades}
          deshabilitado={enviando}
          errores={errores}
        />

        <div className="especialistas__pie-formulario">
          <Link className="boton boton--secundario" to={`/especialistas/${id}`}>
            Cancelar
          </Link>
          <button aria-busy={enviando || undefined} type="submit" className="boton" disabled={enviando}>
            {enviando ? 'Guardando…' : 'Guardar cambios'}
          </button>
        </div>
      </form>
    </div>
  )
}
