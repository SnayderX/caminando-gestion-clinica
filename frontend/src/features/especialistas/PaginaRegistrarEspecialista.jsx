import { useId, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { useAvisos } from '../../shared/avisos.js'
import { useConsulta } from '../../lib/useConsulta.js'
import Alerta from '../../shared/Alerta.jsx'
import { listarSedes } from '../pacientes/api.js'
import { sedesQueGestiona } from '../auth/roles.js'
import { useAuth } from '../auth/useAuth.js'
import CamposEspecialista from './CamposEspecialista.jsx'
import { crearEspecialista, listarEspecialidades } from './api.js'
import {
  DATOS_VACIOS,
  datosParaApi,
  sinElCampo,
  validarDatosEspecialista,
} from './datosEspecialista.js'
import { describirError, erroresDeCampo } from './errores.js'
import './especialistas.css'

const MIN_CONTRASENA = 8

/**
 * Alta de un especialista (CU-04).
 *
 * Dar de alta un especialista es crear su cuenta (ADR-090): por eso pide
 * credenciales. La contraseña la fija el propio Administrador (ADR-058), y
 * el rol Especialista lo pone el backend, no este formulario.
 */
export default function PaginaRegistrarEspecialista() {
  const { usuario: sesion, token } = useAuth()
  const navegar = useNavigate()
  const { avisar } = useAvisos()
  const idIdentificador = useId()
  const idContrasena = useId()

  const [identificadorAcceso, setIdentificadorAcceso] = useState('')
  const [contrasena, setContrasena] = useState('')
  const [datos, setDatos] = useState(DATOS_VACIOS)
  const [errores, setErrores] = useState({})
  const [error, setError] = useState(null)
  const [enviando, setEnviando] = useState(false)

  const catalogos = useConsulta(
    (senal) =>
      Promise.all([listarSedes(token, senal), listarEspecialidades(token, senal)]),
    [token],
    { traducir: describirError }
  )
  const [sedes, especialidades] = catalogos.datos ?? [[], []]

  function alCambiar(clave, valor) {
    setDatos((previos) => ({ ...previos, [clave]: valor }))
    setErrores((previos) => sinElCampo(previos, clave))
  }

  async function alEnviar(evento) {
    evento.preventDefault()

    const problemas = validarDatosEspecialista(datos)
    if (identificadorAcceso.trim() === '') {
      problemas.identificadorAcceso = 'Elige un identificador de acceso.'
    }
    if (contrasena.length < MIN_CONTRASENA) {
      problemas.contrasena = `Debe tener al menos ${MIN_CONTRASENA} caracteres.`
    }
    setErrores(problemas)
    if (Object.keys(problemas).length > 0) return

    setError(null)
    setEnviando(true)
    try {
      const creado = await crearEspecialista(
        {
          identificadorAcceso: identificadorAcceso.trim(),
          contrasena,
          ...datosParaApi(datos),
        },
        token
      )
      avisar('Especialista registrado')
      navegar(`/especialistas/${creado.id}`, { replace: true })
    } catch (causa) {
      setError(describirError(causa))
      setErrores((previos) => ({ ...previos, ...erroresDeCampo(causa) }))
    } finally {
      setEnviando(false)
    }
  }

  return (
    <div className="pagina especialistas">
      <header className="pagina__encabezado">
        <Link className="especialistas__volver" to="/especialistas">
          ← Especialistas
        </Link>
        <h1 className="pagina__titulo">Nuevo especialista</h1>
        <p className="pagina__subtitulo">
          Se crea con su propia cuenta de acceso. El identificador y la
          contraseña no se pueden cambiar después desde aquí.
        </p>
      </header>

      <form
        className="tarjeta especialistas__formulario"
        onSubmit={alEnviar}
        noValidate
      >
        {(error ?? catalogos.error) && (
          <Alerta titulo="No se pudo registrar" {...(error ?? catalogos.error)} />
        )}

        <div className="especialistas__campos">
          <div className="campo">
            <label className="campo__etiqueta" htmlFor={idIdentificador}>
              Identificador de acceso
            </label>
            <input
              id={idIdentificador}
              className="campo__control"
              type="text"
              autoComplete="username"
              maxLength={100}
              value={identificadorAcceso}
              disabled={enviando}
              aria-invalid={errores.identificadorAcceso ? true : undefined}
              onChange={(evento) => {
                setIdentificadorAcceso(evento.target.value)
                setErrores((previos) => sinElCampo(previos, 'identificadorAcceso'))
              }}
            />
            {errores.identificadorAcceso && (
              <p className="campo__error">{errores.identificadorAcceso}</p>
            )}
          </div>

          <div className="campo">
            <label className="campo__etiqueta" htmlFor={idContrasena}>
              Contraseña
            </label>
            <input
              id={idContrasena}
              className="campo__control"
              type="password"
              autoComplete="new-password"
              value={contrasena}
              disabled={enviando}
              aria-invalid={errores.contrasena ? true : undefined}
              aria-describedby={`${idContrasena}-ayuda`}
              onChange={(evento) => {
                setContrasena(evento.target.value)
                setErrores((previos) => sinElCampo(previos, 'contrasena'))
              }}
            />
            {errores.contrasena ? (
              <p className="campo__error" id={`${idContrasena}-ayuda`}>
                {errores.contrasena}
              </p>
            ) : (
              <p className="campo__ayuda" id={`${idContrasena}-ayuda`}>
                Al menos {MIN_CONTRASENA} caracteres.
              </p>
            )}
          </div>
        </div>

        <CamposEspecialista
          datos={datos}
          alCambiar={alCambiar}
          sedes={sedesQueGestiona(sedes, sesion)}
          especialidades={especialidades}
          deshabilitado={enviando}
          errores={errores}
        />

        <div className="especialistas__pie-formulario">
          <Link className="boton boton--secundario" to="/especialistas">
            Cancelar
          </Link>
          <button aria-busy={enviando || undefined} type="submit" className="boton" disabled={enviando}>
            {enviando ? 'Registrando…' : 'Registrar especialista'}
          </button>
        </div>
      </form>
    </div>
  )
}
