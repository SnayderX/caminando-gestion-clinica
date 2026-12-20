import { useId, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { useAvisos } from '../../shared/avisos.js'
import { useConsulta } from '../../lib/useConsulta.js'
import Alerta from '../../shared/Alerta.jsx'
import { useAuth } from '../auth/useAuth.js'
import { listarSedes } from '../pacientes/api.js'
import CamposSede from './CamposSede.jsx'
import { crearSede } from './api.js'
import {
  DATOS_VACIOS,
  MAX_CODIGO,
  MIN_CODIGO,
  datosParaApi,
  normalizarCodigo,
  sinElCampo,
  validarCodigo,
  validarDatosSede,
} from './datosSede.js'
import { describirError, erroresDeCampo } from './errores.js'
import './sedes.css'

/**
 * Alta de una sede (CU-03; ADR-111).
 *
 * El codigo se fija aqui y no cambia despues: forma el codigo de cada
 * paciente registrado en la sede (RB-14), asi que es la etiqueta de sus
 * folders. La sede nace activa.
 *
 * Con quien comparte pacientes tambien se elige aqui y no cambia (ADR-127):
 * elegir una sede la une a esa y a las que ya comparten con ella.
 */
export default function PaginaRegistrarSede() {
  const { token } = useAuth()
  const navegar = useNavigate()
  const { avisar } = useAvisos()
  const idCodigo = useId()
  const idGrupo = useId()

  const [codigo, setCodigo] = useState('')
  const [idSedeQueComparte, setIdSedeQueComparte] = useState('')
  const { datos: sedes } = useConsulta((senal) => listarSedes(token, senal), [token])
  const [datos, setDatos] = useState(DATOS_VACIOS)
  const [errores, setErrores] = useState({})
  const [error, setError] = useState(null)
  const [enviando, setEnviando] = useState(false)

  function alCambiar(clave, valor) {
    setDatos((previos) => ({ ...previos, [clave]: valor }))
    setErrores((previos) => sinElCampo(previos, clave))
  }

  async function alEnviar(evento) {
    evento.preventDefault()

    const problemas = validarDatosSede(datos)
    const problemaCodigo = validarCodigo(codigo)
    if (problemaCodigo) problemas.codigo = problemaCodigo
    setErrores(problemas)
    if (Object.keys(problemas).length > 0) return

    setError(null)
    setEnviando(true)
    try {
      const creada = await crearSede(
        {
          codigo: normalizarCodigo(codigo),
          ...datosParaApi(datos),
          idSedeQueComparte: idSedeQueComparte === '' ? null : Number(idSedeQueComparte),
        },
        token
      )
      avisar('Sede registrada')
      navegar(`/sedes/${creada.id}`, { replace: true })
    } catch (causa) {
      setError(describirError(causa))
      setErrores((previos) => ({ ...previos, ...erroresDeCampo(causa) }))
    } finally {
      setEnviando(false)
    }
  }

  return (
    <div className="pagina sedes">
      <header className="pagina__encabezado">
        <Link className="sedes__volver" to="/sedes">
          ← Sedes
        </Link>
        <h1 className="pagina__titulo">Nueva sede</h1>
        <p className="pagina__subtitulo">
          El código no se puede cambiar después: forma el código de cada
          paciente de la sede.
        </p>
      </header>

      <form className="tarjeta sedes__formulario" onSubmit={alEnviar} noValidate>
        {error && <Alerta titulo="No se pudo registrar" {...error} />}

        <div className="sedes__campos">
          <div className="campo">
            <label className="campo__etiqueta" htmlFor={idCodigo}>
              Código
            </label>
            <input
              id={idCodigo}
              className="campo__control"
              type="text"
              autoComplete="off"
              autoCapitalize="characters"
              maxLength={MAX_CODIGO}
              value={codigo}
              disabled={enviando}
              aria-invalid={errores.codigo ? true : undefined}
              aria-describedby={`${idCodigo}-ayuda`}
              onChange={(evento) => {
                setCodigo(evento.target.value)
                setErrores((previos) => sinElCampo(previos, 'codigo'))
              }}
            />
            {errores.codigo ? (
              <p className="campo__error" id={`${idCodigo}-ayuda`}>
                {errores.codigo}
              </p>
            ) : (
              <p className="campo__ayuda" id={`${idCodigo}-ayuda`}>
                De {MIN_CODIGO} a {MAX_CODIGO} letras o números, como AM o KI.
              </p>
            )}
          </div>
        </div>

        <CamposSede
          datos={datos}
          alCambiar={alCambiar}
          deshabilitado={enviando}
          errores={errores}
        />

        <div className="sedes__campos">
          <div className="campo sedes__campo--ancho">
            <label className="campo__etiqueta" htmlFor={idGrupo}>
              Comparte pacientes con
            </label>
            <select
              id={idGrupo}
              className="campo__control"
              value={idSedeQueComparte}
              disabled={enviando || !sedes}
              aria-describedby={`${idGrupo}-ayuda`}
              onChange={(evento) => setIdSedeQueComparte(evento.target.value)}
            >
              <option value="">Ninguna: sus pacientes solo los ve esta sede</option>
              {(sedes ?? []).map((sede) => (
                <option key={sede.id} value={sede.id}>
                  {sede.nombre}
                </option>
              ))}
            </select>
            <p className="campo__ayuda" id={`${idGrupo}-ayuda`}>
              Las sedes que comparten pacientes ven los mismos pacientes, y
              las demás no los ven. Elegir una sede la une también a las que
              ya comparten con ella. No se puede cambiar después.
            </p>
          </div>
        </div>

        <div className="sedes__pie-formulario">
          <Link className="boton boton--secundario" to="/sedes">
            Cancelar
          </Link>
          <button aria-busy={enviando || undefined} type="submit" className="boton" disabled={enviando}>
            {enviando ? 'Registrando…' : 'Registrar sede'}
          </button>
        </div>
      </form>
    </div>
  )
}
