import { useRef, useState } from 'react'
import Alerta from '../../shared/Alerta.jsx'
import { describirError } from '../historia-clinica/errores.js'
import { subirDocumento } from './api.js'
import { ACEPTA, TIPOS_SUBIBLES, motivoDeRechazo } from './documentos.js'

/**
 * Formulario de subida de un documento clinico (RF-14, RF-15).
 *
 * El formato y el tamano se comprueban aqui para no enviar en balde, pero la
 * autoridad es el backend: si algo se cuela, su respuesta es la que manda.
 */
/**
 * `idAtencion` y `tipoFijo` sirven para las fotos de una atencion (ADR-097):
 * el documento queda vinculado a ella y el tipo no se elige.
 */
export default function SubirDocumento({ idPaciente, token, alSubir, idAtencion = null, tipoFijo = null }) {
  const campoArchivo = useRef(null)
  const [tipo, setTipo] = useState(tipoFijo ?? TIPOS_SUBIBLES[0].valor)
  const [archivo, setArchivo] = useState(null)
  const [error, setError] = useState(null)
  const [enviando, setEnviando] = useState(false)

  function alElegirArchivo(evento) {
    setArchivo(evento.target.files?.[0] ?? null)
    setError(null)
  }

  async function alEnviar(evento) {
    evento.preventDefault()

    const motivo = motivoDeRechazo(archivo)
    if (motivo) {
      setError({ mensaje: motivo, detalles: [] })
      return
    }

    setError(null)
    setEnviando(true)
    try {
      const subido = await subirDocumento(idPaciente, { tipo, archivo, idAtencion }, token)
      setArchivo(null)
      if (campoArchivo.current) campoArchivo.current.value = ''
      alSubir(subido)
    } catch (causa) {
      setError(describirError(causa))
    } finally {
      setEnviando(false)
    }
  }

  return (
    <form className="historia__subida" onSubmit={alEnviar} noValidate>
      {!tipoFijo && (
      <div className="campo">
        <label className="campo__etiqueta" htmlFor="tipo-documento">
          Tipo de documento
        </label>
        <select
          id="tipo-documento"
          className="campo__control"
          value={tipo}
          onChange={(evento) => setTipo(evento.target.value)}
        >
          {TIPOS_SUBIBLES.map((opcion) => (
            <option key={opcion.valor} value={opcion.valor}>
              {opcion.etiqueta}
            </option>
          ))}
        </select>
      </div>
      )}

      <div className="campo">
        <label className="campo__etiqueta" htmlFor="archivo-documento">
          Archivo
        </label>
        <input
          id="archivo-documento"
          ref={campoArchivo}
          className="campo__control"
          type="file"
          accept={ACEPTA}
          onChange={alElegirArchivo}
        />
        <p className="campo__ayuda">PDF, JPG, PNG o WebP. Hasta 10 MB.</p>
      </div>

      <div className="historia__subida-accion">
        <button aria-busy={enviando || undefined} className="boton" type="submit" disabled={enviando}>
          {enviando ? 'Subiendo…' : 'Subir documento'}
        </button>
      </div>

      {error && <Alerta titulo="No se pudo subir" {...error} />}
    </form>
  )
}
