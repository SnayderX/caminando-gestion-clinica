import { useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { useAvisos } from '../../shared/avisos.js'
import { useConsulta } from '../../lib/useConsulta.js'
import Alerta from '../../shared/Alerta.jsx'
import { useAuth } from '../auth/useAuth.js'
import CamposPaciente from './CamposPaciente.jsx'
import { listarEspecialistas } from '../especialistas/api.js'
import { actualizarPaciente, obtenerPaciente } from './api.js'
import {
  DATOS_VACIOS,
  datosDesdePaciente,
  datosParaApi,
  sinElCampo,
  validarDatosPaciente,
} from './datosPaciente.js'
import { describirError, erroresDeCampo } from './errores.js'
import './pacientes.css'

/**
 * Edicion del paciente (CU-21).
 *
 * Solo se envian los datos personales: el codigo y la sede de registro se
 * muestran, pero no se editan ni viajan en la peticion (ADR-067).
 */
export default function PaginaEditarPaciente() {
  const { id } = useParams()
  const { token } = useAuth()
  const navegar = useNavigate()
  const { avisar } = useAvisos()

  const [datos, setDatos] = useState(DATOS_VACIOS)
  const [errores, setErrores] = useState({})
  const [errorAlGuardar, setErrorAlGuardar] = useState(null)
  const [enviando, setEnviando] = useState(false)

  // El formulario se precarga en cuanto llega el paciente; la peticion
  // abortada nunca llega aqui, asi que no pisa lo que se este editando.
  const {
    datos: paciente,
    error,
    cargando,
  } = useConsulta(
    (senal) =>
      obtenerPaciente(id, token, senal).then((paciente) => {
        setDatos(datosDesdePaciente(paciente))
        return paciente
      }),
    [token, id],
    { traducir: describirError }
  )
  // Para el especialista preferido (reunion del 2026-09-04); si falla, el
  // selector queda vacio y el resto de la edicion sigue.
  const { datos: especialistas } = useConsulta((senal) => listarEspecialistas(token, senal), [token])

  function alCambiar(clave, valor) {
    setDatos((previos) => ({ ...previos, [clave]: valor }))
    setErrores((previos) => sinElCampo(previos, clave))
  }

  async function alEnviar(evento) {
    evento.preventDefault()

    // Las mismas comprobaciones que en el alta (ADR-072).
    const problemas = validarDatosPaciente(datos)
    setErrores(problemas)
    if (Object.keys(problemas).length > 0) return

    setErrorAlGuardar(null)
    setEnviando(true)
    try {
      await actualizarPaciente(id, datosParaApi(datos), token)
      avisar('Cambios del paciente guardados')
      navegar(`/pacientes/${id}`, { replace: true })
    } catch (causa) {
      setErrorAlGuardar(describirError(causa))
      setErrores(erroresDeCampo(causa))
    } finally {
      setEnviando(false)
    }
  }

  if (cargando) {
    return (
      <div className="pagina pacientes">
        <p className="pacientes__vacio">Cargando el paciente…</p>
      </div>
    )
  }

  if (error) {
    return (
      <div className="pagina pacientes">
        <Link className="pacientes__volver" to="/pacientes">
          ← Pacientes
        </Link>
        <Alerta titulo="No se pudo abrir" {...error} />
      </div>
    )
  }

  return (
    <div className="pagina pacientes">
      <header className="pagina__encabezado">
        <Link className="pacientes__volver" to={`/pacientes/${id}`}>
          ← Detalle del paciente
        </Link>
        <p className="etiqueta etiqueta--primaria">{paciente.codigo}</p>
        <h1 className="pagina__titulo">Editar paciente</h1>
      </header>

      <form
        className="tarjeta pacientes__formulario"
        onSubmit={alEnviar}
        noValidate
      >
        {errorAlGuardar && (
          <Alerta titulo="No se pudo guardar" {...errorAlGuardar} />
        )}

        <dl className="pacientes__fijos">
          <div className="pacientes__dato">
            <dt>Código</dt>
            <dd>{paciente.codigo}</dd>
          </div>
          <div className="pacientes__dato">
            <dt>Sede de registro</dt>
            <dd>
              {paciente.sedeRegistro.codigo} · {paciente.sedeRegistro.nombre}
            </dd>
          </div>
          <p className="campo__ayuda pacientes__campo--ancho">
            El código y la sede de registro no se modifican.
          </p>
        </dl>

        <fieldset className="pacientes__grupo">
          <legend className="pacientes__leyenda">
            Datos personales <span className="etiqueta">Opcionales</span>
          </legend>
          <CamposPaciente
            datos={datos}
            alCambiar={alCambiar}
            deshabilitado={enviando}
            errores={errores}
            especialistas={especialistas ?? []}
          />
        </fieldset>

        <div className="pacientes__pie-formulario">
          <Link className="boton boton--secundario" to={`/pacientes/${id}`}>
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
