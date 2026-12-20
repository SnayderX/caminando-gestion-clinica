import { useId, useImperativeHandle, useState } from 'react'
import Alerta from '../../shared/Alerta.jsx'
import CampoDocumento from '../pacientes/CampoDocumento.jsx'
import { registrarPaciente } from '../pacientes/api.js'
import {
  CAMPOS,
  DATOS_VACIOS,
  datosParaApi,
  sinElCampo,
  validarDatosPaciente,
} from '../pacientes/datosPaciente.js'
import { describirError, erroresDeCampo } from '../pacientes/errores.js'

const CLAVES_RAPIDAS = ['nombres', 'apellidos', 'dni', 'celular']
const CAMPOS_RAPIDOS = CAMPOS.filter((campo) => CLAVES_RAPIDAS.includes(campo.clave))

/**
 * Alta rapida de paciente desde la nueva cita (ADR-120), para el que llega
 * por primera vez y la busqueda no encuentra.
 *
 * Pide solo nombres, apellidos, DNI y celular; el resto se completa despues
 * en la ficha. Como en el alta completa, ninguno es obligatorio (ADR-068) y
 * el formato se adelanta en el navegador (ADR-072). La sede de registro es
 * la de la cita: no se pregunta otra vez, y queda fijada para siempre
 * (ADR-025) porque forma el codigo (ADR-065).
 *
 * Vive dentro del formulario de la cita, y un `<form>` no puede anidarse:
 * registra con un boton propio y Enter en sus campos registra al paciente en
 * vez de enviar la cita.
 *
 * `textoBuscado` precarga el DNI o el celular si lo buscado tiene esa forma.
 *
 * `refAlta` deja que la cita registre al paciente si Recepcion pulsa
 * «Registrar cita» sin haber pulsado «Registrar y elegir» (queja de la
 * clinica del 2026-12-16: la cita salia Libre).
 */
export default function AltaRapidaPaciente({ token, idSede, textoBuscado, alRegistrar, alCancelar, refAlta }) {
  const prefijo = useId()
  const [datos, setDatos] = useState(() => datosIniciales(textoBuscado))
  const [errores, setErrores] = useState({})
  const [error, setError] = useState(null)
  const [enviando, setEnviando] = useState(false)

  function alCambiar(clave, valor) {
    setDatos((previos) => ({ ...previos, [clave]: valor }))
    setErrores((previos) => sinElCampo(previos, clave))
  }

  const tieneDatos = CLAVES_RAPIDAS.some((clave) => String(datos[clave] ?? '').trim() !== '')

  /** Registra al paciente y lo devuelve; null si falta algo o falla (el error queda a la vista). */
  async function registrar() {
    const problemas = validarDatosPaciente(datos)
    if (!tieneDatos) problemas.nombres = 'Escribe al menos el nombre del paciente nuevo.'
    setErrores(problemas)
    if (Object.keys(problemas).length > 0) return null

    setError(null)
    setEnviando(true)
    try {
      const creado = await registrarPaciente(
        { idSedeRegistro: Number(idSede), ...datosParaApi(datos) },
        token
      )
      alRegistrar(creado)
      return creado
    } catch (causa) {
      setError(describirError(causa))
      setErrores(erroresDeCampo(causa))
      setEnviando(false)
      return null
    }
  }

  useImperativeHandle(refAlta, () => ({ registrar }))

  function alTeclear(evento) {
    if (evento.key !== 'Enter') return
    evento.preventDefault()
    if (!enviando) registrar()
  }

  return (
    <div className="citas__alta-paciente" role="group" aria-labelledby={`${prefijo}-titulo`}>
      <h3 className="citas__alta-paciente-titulo" id={`${prefijo}-titulo`}>
        Registrar paciente nuevo
      </h3>
      {error && <Alerta titulo="No se pudo registrar" {...error} />}

      <div className="citas__alta-paciente-campos">
        {CAMPOS_RAPIDOS.map((campo) => {
          const id = `${prefijo}-${campo.clave}`
          const aviso = errores[campo.clave]
          if (campo.documento) {
            return (
              <CampoDocumento
                key={campo.clave}
                id={id}
                tipo={datos.tipoDocumento}
                numero={datos.dni}
                deshabilitado={enviando}
                error={aviso}
                alCambiar={alCambiar}
                alTeclear={alTeclear}
              />
            )
          }
          return (
            <div key={campo.clave} className="campo">
              <label className="campo__etiqueta" htmlFor={id}>
                {campo.etiqueta}
              </label>
              <input
                id={id}
                className="campo__control"
                type={campo.tipo}
                autoComplete={campo.auto}
                inputMode={campo.modo}
                maxLength={campo.maxima}
                value={datos[campo.clave]}
                disabled={enviando}
                aria-invalid={aviso ? true : undefined}
                aria-describedby={aviso ? `${id}-error` : campo.ayuda ? `${id}-ayuda` : undefined}
                onChange={(evento) => alCambiar(campo.clave, evento.target.value)}
                onKeyDown={alTeclear}
              />
              {aviso ? (
                <p className="campo__error" id={`${id}-error`}>
                  {aviso}
                </p>
              ) : (
                campo.ayuda && (
                  <p className="campo__ayuda" id={`${id}-ayuda`}>
                    {campo.ayuda}
                  </p>
                )
              )}
            </div>
          )
        })}
      </div>

      <p className="campo__ayuda">
        Se registra en la sede de la cita. Los demás datos se completan después en su ficha.
      </p>

      <div className="citas__alta-paciente-pie">
        <button type="button" className="boton boton--secundario" disabled={enviando} onClick={alCancelar}>
          Cancelar
        </button>
        <button aria-busy={enviando || undefined} type="button" className="boton" disabled={enviando} onClick={registrar}>
          {enviando ? 'Registrando…' : 'Registrar y elegir'}
        </button>
      </div>
    </div>
  )
}

function datosIniciales(textoBuscado = '') {
  const texto = textoBuscado.trim()
  if (/^\d{8}$/.test(texto)) return { ...DATOS_VACIOS, dni: texto }
  if (/^9\d{8}$/.test(texto)) return { ...DATOS_VACIOS, celular: texto }
  if (/^\+[1-9]\d{7,14}$/.test(texto)) return { ...DATOS_VACIOS, celular: texto }
  return DATOS_VACIOS
}
