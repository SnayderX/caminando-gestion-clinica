import { useId, useState } from 'react'
import { Link } from 'react-router-dom'
import Alerta from '../../shared/Alerta.jsx'
import Icono from '../../shared/Icono.jsx'
import { cambiarContrasena } from './api.js'
import { MIN_CONTRASENA, sinElCampo, validarCambio } from './cuenta.js'
import { describirError } from './errores.js'
import { useAuth } from './useAuth.js'
import './cuenta.css'

const VACIO = { actual: '', nueva: '', repetida: '' }

/**
 * Cambio de la propia contrasena (ADR-113). Pide la actual para que una
 * sesion abierta en un equipo compartido no baste para apropiarse de la
 * cuenta; la nueva se escribe dos veces porque no se ve al teclearla.
 */
export default function PaginaCambiarContrasena() {
  const { usuario, token } = useAuth()
  const idCampo = useId()
  const [datos, setDatos] = useState(VACIO)
  const [errores, setErrores] = useState({})
  const [error, setError] = useState(null)
  const [enviando, setEnviando] = useState(false)
  const [cambiada, setCambiada] = useState(false)

  function alCambiar(clave, valor) {
    setDatos((previos) => ({ ...previos, [clave]: valor }))
    setErrores((previos) => sinElCampo(previos, clave))
    setCambiada(false)
  }

  async function alEnviar(evento) {
    evento.preventDefault()
    const problemas = validarCambio(datos)
    setErrores(problemas)
    if (Object.keys(problemas).length > 0) return

    setError(null)
    setEnviando(true)
    try {
      await cambiarContrasena(
        { contrasenaActual: datos.actual, contrasenaNueva: datos.nueva },
        token
      )
      setDatos(VACIO)
      setCambiada(true)
    } catch (causa) {
      setError(describirError(causa))
    } finally {
      setEnviando(false)
    }
  }

  const campos = [
    {
      clave: 'actual',
      etiqueta: 'Contraseña actual',
      autoComplete: 'current-password',
    },
    {
      clave: 'nueva',
      etiqueta: 'Contraseña nueva',
      autoComplete: 'new-password',
      ayuda: `Al menos ${MIN_CONTRASENA} caracteres.`,
    },
    {
      clave: 'repetida',
      etiqueta: 'Repite la contraseña nueva',
      autoComplete: 'new-password',
    },
  ]

  return (
    <div className="pagina cuenta">
      <header className="pagina__encabezado">
        <Link className="cuenta__volver" to="/">
          ← Inicio
        </Link>
        <h1 className="pagina__titulo">Cambiar contraseña</h1>
        <p className="pagina__subtitulo">
          Cuenta {usuario.identificadorAcceso}. La contraseña nueva vale desde
          el siguiente inicio de sesión; esta sesión sigue abierta.
        </p>
      </header>

      <form className="tarjeta cuenta__formulario" onSubmit={alEnviar} noValidate>
        {error && <Alerta titulo="No se pudo cambiar" {...error} />}
        {cambiada && (
          <p className="mensaje-exito" role="status">
            <Icono nombre="verificado" tamano={18} />
            Contraseña cambiada. Úsala la próxima vez que entres.
          </p>
        )}

        {campos.map(({ clave, etiqueta, autoComplete, ayuda }) => {
          const id = `${idCampo}-${clave}`
          const mensaje = errores[clave]
          return (
            <div className="campo" key={clave}>
              <label className="campo__etiqueta" htmlFor={id}>
                {etiqueta}
              </label>
              <input
                id={id}
                className="campo__control"
                type="password"
                autoComplete={autoComplete}
                maxLength={100}
                value={datos[clave]}
                disabled={enviando}
                aria-invalid={mensaje ? true : undefined}
                aria-describedby={mensaje || ayuda ? `${id}-ayuda` : undefined}
                onChange={(evento) => alCambiar(clave, evento.target.value)}
              />
              {mensaje ? (
                <p className="campo__error" id={`${id}-ayuda`}>
                  {mensaje}
                </p>
              ) : (
                ayuda && (
                  <p className="campo__ayuda" id={`${id}-ayuda`}>
                    {ayuda}
                  </p>
                )
              )}
            </div>
          )
        })}

        <div className="cuenta__pie">
          <Link className="boton boton--secundario" to="/">
            Cancelar
          </Link>
          <button aria-busy={enviando || undefined} type="submit" className="boton" disabled={enviando}>
            {enviando ? 'Cambiando…' : 'Cambiar contraseña'}
          </button>
        </div>
      </form>
    </div>
  )
}
