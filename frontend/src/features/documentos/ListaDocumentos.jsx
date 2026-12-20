import { useState } from 'react'
import Alerta from '../../shared/Alerta.jsx'
import { useConfirmacion } from '../../shared/useConfirmacion.jsx'
import Icono from '../../shared/Icono.jsx'
import { describirError } from '../historia-clinica/errores.js'
import { descargarDocumento, eliminarDocumento } from './api.js'
import {
  esEliminable,
  etiquetaDeTipo,
  formatearFecha,
  formatearTamano,
} from './documentos.js'

/**
 * Documentos de la historia clinica (RB-19).
 *
 * La descarga no puede ser un enlace normal: el token viaja en la cabecera
 * (ADR-054), asi que el contenido se pide con `fetch` y se entrega al navegador
 * desde memoria.
 *
 * La eliminacion queda registrada en la auditoria del backend (RF-22); por eso
 * se confirma antes de pedirla.
 */
export default function ListaDocumentos({
  idPaciente,
  documentos,
  token,
  alEliminar,
}) {
  const [error, setError] = useState(null)
  const [ocupado, setOcupado] = useState(null)
  const [dialogo, confirmar] = useConfirmacion()

  async function abrir(documento) {
    setError(null)
    setOcupado(documento.id)
    try {
      const contenido = await descargarDocumento(
        idPaciente,
        documento.id,
        token
      )
      const url = URL.createObjectURL(contenido)
      const enlace = document.createElement('a')
      enlace.href = url
      enlace.download = documento.nombreArchivo
      enlace.click()
      // La URL temporal se libera en cuanto el navegador ha tomado el contenido.
      URL.revokeObjectURL(url)
    } catch (causa) {
      setError(describirError(causa))
    } finally {
      setOcupado(null)
    }
  }

  async function eliminar(documento) {
    const confirmado = await confirmar({
      titulo: '¿Eliminar este documento?',
      mensaje: `«${documento.nombreArchivo}» se borrará de la historia clínica. La acción queda registrada y no se puede deshacer.`,
      accion: 'Eliminar documento',
      peligro: true,
    })
    if (!confirmado) return

    setError(null)
    setOcupado(documento.id)
    try {
      await eliminarDocumento(idPaciente, documento.id, token)
      alEliminar(documento.id)
    } catch (causa) {
      setError(describirError(causa))
    } finally {
      setOcupado(null)
    }
  }

  if (documentos.length === 0) {
    return (
      <>
        <p className="historia__vacio">
          Todavía no hay documentos en esta historia clínica.
        </p>
        {error && <Alerta titulo="No se pudo completar" {...error} />}
        {dialogo}
      </>
    )
  }

  return (
    <>
      {error && <Alerta titulo="No se pudo completar" {...error} />}
      <ul className="historia__documentos-grilla">
        {documentos.map((documento) => (
          <li key={documento.id} className="historia__documento">
            <Icono nombre="documentos" className="historia__documento-icono" tamano={20} />
            <div className="historia__documento-info">
              <p className="historia__documento-nombre">{documento.nombreArchivo}</p>
              <p className="historia__documento-meta">
                {etiquetaDeTipo(documento.tipo)} ·{' '}
                {formatearTamano(documento.tamanoBytes)} ·{' '}
                {formatearFecha(documento.subidoEn)}
              </p>
            </div>
            <div className="historia__documento-acciones">
              <button
                type="button"
                className="historia__documento-boton"
                title="Descargar"
                onClick={() => abrir(documento)}
                disabled={ocupado === documento.id}
              >
                <Icono nombre="descargar" titulo="Descargar" tamano={18} />
              </button>
              {esEliminable(documento) && (
                <button
                  type="button"
                  className="historia__documento-boton"
                  title="Eliminar"
                  onClick={() => eliminar(documento)}
                  disabled={ocupado === documento.id}
                >
                  <Icono nombre="cerrar" titulo="Eliminar" tamano={18} />
                </button>
              )}
            </div>
          </li>
        ))}
      </ul>
      {dialogo}
    </>
  )
}
