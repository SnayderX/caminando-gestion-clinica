import { useId, useState } from 'react'
import { Navigate, useLocation } from 'react-router-dom'
import { CODIGO_SIN_CONEXION, ErrorApi } from '../../lib/clienteHttp.js'
import Alerta from '../../shared/Alerta.jsx'
import Icono from '../../shared/Icono.jsx'
import logoCaminando from '../../assets/logo-caminando.webp'
import Marca from '../../shared/Marca.jsx'
import PantallaCarga from '../../shared/PantallaCarga.jsx'
import { saludoPara } from './acceso.js'
import IlustracionAcceso from './IlustracionAcceso.jsx'
import { useAuth } from './useAuth.js'
import './login.css'

/** Sedes en funcionamiento (RB-02). Se configuran por el equipo (ADR-059). */
const SEDES = ['América', 'Kids', 'Larco']

/**
 * Traduce el error de la API a un mensaje accionable.
 *
 * Solo se interpretan los codigos que el backend emite hoy; para el resto se
 * muestra el mensaje que envia la API.
 */
function describirError(error) {
  if (!(error instanceof ErrorApi)) {
    return {
      mensaje: 'No se pudo iniciar sesión. Inténtalo de nuevo.',
      detalles: [],
    }
  }

  switch (error.codigo) {
    // El backend dice cuantos intentos quedan antes del bloqueo (decision del 2026-12-12).
    case 'credenciales_invalidas':
      return { mensaje: error.message || 'Usuario o contraseña incorrectos.', detalles: [] }
    case 'acceso_bloqueado':
      return {
        titulo: 'Acceso bloqueado',
        mensaje: error.message || 'Demasiados intentos fallidos. Vuelve a intentarlo en 15 minutos.',
        detalles: ['Si no recuerdas tu contraseña, pide a Administración que la restablezca y te desbloquee.'],
      }
    case 'usuario_inactivo':
      return {
        mensaje:
          'Esta cuenta está desactivada. Solicita su reactivación a Administración.',
        detalles: [],
      }
    case CODIGO_SIN_CONEXION:
      return {
        mensaje:
          'No se pudo contactar con el servidor. Vuelve a intentarlo en unos segundos.',
        detalles: [],
      }
    default:
      return { mensaje: error.message, detalles: error.detalles }
  }
}

export default function PaginaLogin() {
  const { usuario, restaurando, entrar } = useAuth()
  const ubicacion = useLocation()
  const idUsuario = useId()
  const idContrasena = useId()

  const [identificadorAcceso, setIdentificadorAcceso] = useState('')
  const [contrasena, setContrasena] = useState('')
  const [mostrarContrasena, setMostrarContrasena] = useState(false)
  const [faltantes, setFaltantes] = useState({})
  const [error, setError] = useState(null)
  const [enviando, setEnviando] = useState(false)
  // Bloq Mayus encendido es la causa mas comun de «contraseña incorrecta».
  const [mayusculas, setMayusculas] = useState(false)
  const [saludo] = useState(() => saludoPara(new Date().getHours()))

  if (restaurando) return <PantallaCarga mensaje="Comprobando la sesión…" />
  if (usuario) return <Navigate to={ubicacion.state?.desde ?? '/'} replace />

  function revisarMayusculas(evento) {
    if (typeof evento.getModifierState === 'function') {
      setMayusculas(evento.getModifierState('CapsLock'))
    }
  }

  async function alEnviar(evento) {
    evento.preventDefault()

    const pendientes = {
      identificadorAcceso: identificadorAcceso.trim() === '',
      contrasena: contrasena === '',
    }
    setFaltantes(pendientes)
    if (pendientes.identificadorAcceso || pendientes.contrasena) return

    setError(null)
    setEnviando(true)
    try {
      await entrar({
        identificadorAcceso: identificadorAcceso.trim(),
        contrasena,
      })
    } catch (causa) {
      setError(describirError(causa))
      setContrasena('')
    } finally {
      setEnviando(false)
    }
  }

  return (
    <main className="login">
      <aside className="login__camino" aria-label="Caminando, gestión clínica">
        <div className="login__camino-marca">
          <Marca tamano={40} conNombre subtitulo="Gestión clínica" />
        </div>

        <IlustracionAcceso />

        <div className="login__promesa">
          <h2 className="login__titular">Cada paso del paciente, en un solo lugar.</h2>
          <p className="login__bajada">
            Pacientes, agenda, historia clínica y caja de las tres sedes.
          </p>
          <ul className="login__sedes">
            {SEDES.map((sede) => (
              <li key={sede} className="login__sede">
                <Icono nombre="sede" tamano={14} />
                {sede}
              </li>
            ))}
          </ul>
        </div>

        <p className="login__pie">Uso interno. El acceso queda registrado.</p>
      </aside>

      <section className="login__panel">
        <form className="login__formulario" onSubmit={alEnviar} noValidate>
          {/* El logo sobre el titulo, en grande. */}
          <img
            className="login__logo"
            src={logoCaminando}
            width={280}
            height={182}
            alt="Caminando · Podología Especializada"
          />

          <header className="login__encabezado">
            <p className="login__saludo">{saludo}</p>
            <h1 className="login__titulo">Inicia sesión</h1>
            <p className="login__subtitulo">
              Accede con el usuario que te asignó Administración.
            </p>
          </header>

          {error && <Alerta titulo="No se pudo entrar" {...error} />}

          <div className="campo">
            <label className="campo__etiqueta" htmlFor={idUsuario}>
              Usuario
            </label>
            <span className="login__control">
              <Icono nombre="usuario" className="login__control-icono" tamano={18} />
              <input
                id={idUsuario}
                className="campo__control"
                type="text"
                name="usuario"
                autoComplete="username"
                autoCapitalize="none"
                spellCheck={false}
                autoFocus
                value={identificadorAcceso}
                onChange={(evento) => setIdentificadorAcceso(evento.target.value)}
                aria-invalid={faltantes.identificadorAcceso || undefined}
                aria-describedby={
                  faltantes.identificadorAcceso ? `${idUsuario}-error` : undefined
                }
              />
            </span>
            {faltantes.identificadorAcceso && (
              <p className="campo__error" id={`${idUsuario}-error`}>
                Escribe tu usuario.
              </p>
            )}
          </div>

          <div className="campo">
            <label className="campo__etiqueta" htmlFor={idContrasena}>
              Contraseña
            </label>
            <span className="login__control">
              <Icono nombre="candado" className="login__control-icono" tamano={18} />
              <input
                id={idContrasena}
                className="campo__control login__control-contrasena"
                type={mostrarContrasena ? 'text' : 'password'}
                name="contrasena"
                autoComplete="current-password"
                value={contrasena}
                onChange={(evento) => setContrasena(evento.target.value)}
                onKeyDown={revisarMayusculas}
                onKeyUp={revisarMayusculas}
                onBlur={() => setMayusculas(false)}
                aria-invalid={faltantes.contrasena || undefined}
                aria-describedby={
                  [
                    faltantes.contrasena && `${idContrasena}-error`,
                    mayusculas && `${idContrasena}-mayusculas`,
                  ]
                    .filter(Boolean)
                    .join(' ') || undefined
                }
              />
              <button
                type="button"
                className="login__alternar"
                onClick={() => setMostrarContrasena((valor) => !valor)}
                aria-label={mostrarContrasena ? 'Ocultar contraseña' : 'Mostrar contraseña'}
                aria-pressed={mostrarContrasena}
                aria-controls={idContrasena}
              >
                <Icono nombre={mostrarContrasena ? 'ojo-oculto' : 'ojo'} tamano={18} />
              </button>
            </span>
            {mayusculas && (
              <p className="login__mayusculas" id={`${idContrasena}-mayusculas`} role="status">
                <Icono nombre="alerta" tamano={14} />
                Bloq Mayús está activado.
              </p>
            )}
            {faltantes.contrasena && (
              <p className="campo__error" id={`${idContrasena}-error`}>
                Escribe tu contraseña.
              </p>
            )}
          </div>

          <button
            type="submit"
            className="boton boton--bloque login__entrar"
            disabled={enviando}
          >
            {enviando ? (
              <>
                <span className="login__girando" aria-hidden="true" />
                Entrando…
              </>
            ) : (
              <>
                Entrar
                <Icono nombre="despues" tamano={18} />
              </>
            )}
          </button>

          <p className="login__nota">
            Si no puedes entrar, avisa a Administración para revisar tu cuenta.
          </p>
        </form>
      </section>
    </main>
  )
}
