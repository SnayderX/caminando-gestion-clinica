import { useId, useState } from 'react'
import Alerta from '../../shared/Alerta.jsx'
import Icono from '../../shared/Icono.jsx'
import { useAuth } from '../auth/useAuth.js'
import { restablecerContrasena } from './api.js'
import { sinElCampo } from './datosUsuario.js'
import { describirError } from './errores.js'

const MIN_CONTRASENA = 8

/**
 * Restablecimiento de la contrasena de una cuenta por el Administrador
 * (ADR-113). Va plegado: es una accion rara y no debe confundirse con la
 * edicion normal. No pide la anterior, porque quien la olvido no la sabe; la
 * nueva se escribe dos veces porque no se ve al teclearla.
 */
export default function RestablecerContrasena({ usuario }) {
  const { token } = useAuth()
  const idCampo = useId()
  const [abierto, setAbierto] = useState(false)
  const [nueva, setNueva] = useState('')
  const [repetida, setRepetida] = useState('')
  const [errores, setErrores] = useState({})
  const [error, setError] = useState(null)
  const [enviando, setEnviando] = useState(false)
  const [restablecida, setRestablecida] = useState(false)

  function abrir() {
    setAbierto(true)
    setRestablecida(false)
  }

  function cerrar() {
    setAbierto(false)
    setNueva('')
    setRepetida('')
    setErrores({})
    setError(null)
  }

  async function alEnviar(evento) {
    evento.preventDefault()
    const problemas = {}
    if (nueva.length < MIN_CONTRASENA) {
      problemas.nueva = `Debe tener al menos ${MIN_CONTRASENA} caracteres.`
    }
    if (repetida !== nueva) problemas.repetida = 'No coincide con la nueva.'
    setErrores(problemas)
    if (Object.keys(problemas).length > 0) return

    setError(null)
    setEnviando(true)
    try {
      await restablecerContrasena(usuario.id, nueva, token)
      cerrar()
      setRestablecida(true)
    } catch (causa) {
      setError(describirError(causa))
    } finally {
      setEnviando(false)
    }
  }

  return (
    <section className="tarjeta usuarios__detalle">
      <h2 className="tarjeta__titulo">Contraseña</h2>
      <p className="tarjeta__descripcion">
        Si {usuario.identificadorAcceso} olvidó su contraseña, fíjale una
        nueva y comunícasela. Podrá cambiarla después desde su cuenta.
      </p>

      {restablecida && (
        <p className="mensaje-exito" role="status">
          <Icono nombre="verificado" tamano={18} />
          Contraseña restablecida. Ya puede entrar con la nueva.
        </p>
      )}

      {!abierto ? (
        <div className="usuarios__pie-formulario">
          <button type="button" className="boton boton--secundario" onClick={abrir}>
            <Icono nombre="candado" tamano={18} />
            Restablecer contraseña
          </button>
        </div>
      ) : (
        <form className="usuarios__formulario" onSubmit={alEnviar} noValidate>
          {error && <Alerta titulo="No se pudo restablecer" {...error} />}

          <div className="usuarios__campos">
            <div className="campo">
              <label className="campo__etiqueta" htmlFor={`${idCampo}-nueva`}>
                Contraseña nueva
              </label>
              <input
                id={`${idCampo}-nueva`}
                className="campo__control"
                type="password"
                autoComplete="new-password"
                maxLength={100}
                value={nueva}
                disabled={enviando}
                aria-invalid={errores.nueva ? true : undefined}
                aria-describedby={`${idCampo}-nueva-ayuda`}
                onChange={(evento) => {
                  setNueva(evento.target.value)
                  setErrores((previos) => sinElCampo(previos, 'nueva'))
                }}
              />
              {errores.nueva ? (
                <p className="campo__error" id={`${idCampo}-nueva-ayuda`}>
                  {errores.nueva}
                </p>
              ) : (
                <p className="campo__ayuda" id={`${idCampo}-nueva-ayuda`}>
                  Al menos {MIN_CONTRASENA} caracteres.
                </p>
              )}
            </div>

            <div className="campo">
              <label className="campo__etiqueta" htmlFor={`${idCampo}-repetida`}>
                Repite la contraseña nueva
              </label>
              <input
                id={`${idCampo}-repetida`}
                className="campo__control"
                type="password"
                autoComplete="new-password"
                maxLength={100}
                value={repetida}
                disabled={enviando}
                aria-invalid={errores.repetida ? true : undefined}
                aria-describedby={errores.repetida ? `${idCampo}-repetida-error` : undefined}
                onChange={(evento) => {
                  setRepetida(evento.target.value)
                  setErrores((previos) => sinElCampo(previos, 'repetida'))
                }}
              />
              {errores.repetida && (
                <p className="campo__error" id={`${idCampo}-repetida-error`}>
                  {errores.repetida}
                </p>
              )}
            </div>
          </div>

          <div className="usuarios__pie-formulario">
            <button
              type="button"
              className="boton boton--secundario"
              disabled={enviando}
              onClick={cerrar}
            >
              Cancelar
            </button>
            <button aria-busy={enviando || undefined} type="submit" className="boton" disabled={enviando}>
              {enviando ? 'Restableciendo…' : 'Guardar contraseña nueva'}
            </button>
          </div>
        </form>
      )}
    </section>
  )
}
