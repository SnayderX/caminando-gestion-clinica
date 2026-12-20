import { useId, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { useAvisos } from '../../shared/avisos.js'
import { useConsulta } from '../../lib/useConsulta.js'
import Alerta from '../../shared/Alerta.jsx'
import { useAuth } from '../auth/useAuth.js'
import CamposPaciente from './CamposPaciente.jsx'
import { listarEspecialistas } from '../especialistas/api.js'
import { listarSedes, registrarPaciente } from './api.js'
import {
  DATOS_VACIOS,
  datosParaApi,
  sinElCampo,
  validarDatosPaciente,
} from './datosPaciente.js'
import { describirError, erroresDeCampo } from './errores.js'
import './pacientes.css'

const ROL_ADMINISTRADOR = 'ADMINISTRADOR'

/**
 * Alta de paciente (CU-05).
 *
 * La sede de registro es el unico dato obligatorio (ADR-068) y queda fijada
 * para siempre (ADR-025). El codigo lo genera el backend (ADR-065).
 */
export default function PaginaRegistrarPaciente() {
  const { usuario, token } = useAuth()
  const navegar = useNavigate()
  const { avisar } = useAvisos()
  const idSede = useId()

  const esAdministrador = usuario.roles.includes(ROL_ADMINISTRADOR)

  const [idSedeRegistro, setIdSedeRegistro] = useState('')
  const [datos, setDatos] = useState(DATOS_VACIOS)
  const [faltaSede, setFaltaSede] = useState(false)
  const [errores, setErrores] = useState({})
  const [errorAlRegistrar, setErrorAlRegistrar] = useState(null)
  const [enviando, setEnviando] = useState(false)

  // El Administrador accede a todas las sedes y no figura en usuario_sede
  // (ADR-055), de modo que su lista llega vacia en la sesion y hay que pedirla
  // al backend (ADR-071). Para el resto, las de la sesion.
  const { datos: sedesDelBackend, error: errorSedes } = useConsulta(
    (senal) => listarSedes(token, senal),
    [token],
    { activa: esAdministrador, traducir: describirError }
  )
  // Una sede desactivada conserva sus pacientes pero no registra nuevos (ADR-111).
  const sedes = (esAdministrador ? (sedesDelBackend ?? []) : usuario.sedes).filter(
    (sede) => sede.activa !== false
  )
  // Para el especialista preferido (reunion del 2026-09-04): de cualquier
  // sede, porque el paciente puede atenderse en todas (RB-06). Si falla, el
  // selector queda vacio y el alta sigue siendo posible.
  const { datos: especialistas } = useConsulta((senal) => listarEspecialistas(token, senal), [token])
  const error = errorAlRegistrar ?? errorSedes

  function alCambiar(clave, valor) {
    setDatos((previos) => ({ ...previos, [clave]: valor }))
    setErrores((previos) => sinElCampo(previos, clave))
  }

  async function alEnviar(evento) {
    evento.preventDefault()

    // Se comprueba todo de una vez para que el usuario vea juntos los avisos
    // (ADR-072); el backend vuelve a validarlo en cualquier caso.
    const sinSede = idSedeRegistro === ''
    const problemas = validarDatosPaciente(datos)
    setFaltaSede(sinSede)
    setErrores(problemas)
    if (sinSede || Object.keys(problemas).length > 0) return

    setErrorAlRegistrar(null)
    setEnviando(true)
    try {
      const creado = await registrarPaciente(
        { idSedeRegistro: Number(idSedeRegistro), ...datosParaApi(datos) },
        token
      )
      avisar('Paciente registrado')
      navegar(`/pacientes/${creado.id}`, { replace: true })
    } catch (causa) {
      setErrorAlRegistrar(describirError(causa))
      setErrores(erroresDeCampo(causa))
    } finally {
      setEnviando(false)
    }
  }

  return (
    <div className="pagina pacientes">
      <header className="pagina__encabezado">
        <Link className="pacientes__volver" to="/pacientes">
          ← Pacientes
        </Link>
        <h1 className="pagina__titulo">Registrar paciente</h1>
        <p className="pagina__subtitulo">
          El código se genera solo a partir de la sede y no podrá cambiarse
          después.
        </p>
      </header>

      <form
        className="tarjeta pacientes__formulario"
        onSubmit={alEnviar}
        noValidate
      >
        {error && <Alerta titulo="No se pudo registrar" {...error} />}

        <div className="campo">
          <label className="campo__etiqueta" htmlFor={idSede}>
            Sede de registro
          </label>
          <select
            id={idSede}
            className="campo__control"
            value={idSedeRegistro}
            disabled={enviando}
            onChange={(evento) => setIdSedeRegistro(evento.target.value)}
            aria-invalid={faltaSede || undefined}
            aria-describedby={faltaSede ? `${idSede}-error` : `${idSede}-ayuda`}
          >
            <option value="">Elige una sede</option>
            {sedes.map((sede) => (
              <option key={sede.id} value={sede.id}>
                {sede.codigo} · {sede.nombre}
              </option>
            ))}
          </select>
          {faltaSede ? (
            <p className="campo__error" id={`${idSede}-error`}>
              Elige la sede donde se registra el paciente.
            </p>
          ) : (
            <p className="campo__ayuda" id={`${idSede}-ayuda`}>
              {esAdministrador
                ? 'Como Administrador puedes registrar en cualquier sede.'
                : 'Solo aparecen las sedes a las que tienes acceso.'}
            </p>
          )}
          {sedes.length === 0 && (
            <p className="campo__error">
              No tienes ninguna sede disponible. Avisa a Administración.
            </p>
          )}
        </div>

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
          <Link className="boton boton--secundario" to="/pacientes">
            Cancelar
          </Link>
          <button aria-busy={enviando || undefined}
            type="submit"
            className="boton"
            disabled={enviando || sedes.length === 0}
          >
            {enviando ? 'Registrando…' : 'Registrar paciente'}
          </button>
        </div>
      </form>
    </div>
  )
}
