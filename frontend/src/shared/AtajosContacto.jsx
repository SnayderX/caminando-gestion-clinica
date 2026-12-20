import { useAvisos } from './avisos.js'
import Icono from './Icono.jsx'

/** Copia un dato al portapapeles y lo confirma con un aviso. */
export function BotonCopiar({ texto, que, aviso }) {
  const { avisar } = useAvisos()
  if (!texto) return null

  async function copiar() {
    try {
      await navigator.clipboard.writeText(texto)
      avisar(aviso)
    } catch {
      avisar('No se pudo copiar: selecciónalo a mano')
    }
  }

  return (
    <button type="button" className="atajo" aria-label={`Copiar ${que}`} title="Copiar" onClick={copiar}>
      <Icono nombre="copiar" tamano={16} />
    </button>
  )
}

/**
 * Abre el chat de WhatsApp. Con un celular peruano de 9 digitos que empieza
 * en 9 se antepone el 51; uno extranjero ya trae su codigo tras el «+»
 * (2026-12-14). Con otro formato no se adivina el prefijo.
 */
export function EnlaceWhatsapp({ celular, nombre }) {
  const texto = String(celular ?? '').trim()
  const digitos = texto.replace(/\D/g, '')
  const numero = /^9\d{8}$/.test(digitos)
    ? `51${digitos}`
    : texto.startsWith('+') && /^[1-9]\d{7,14}$/.test(digitos)
      ? digitos
      : null
  if (!numero) return null
  return (
    <a
      className="atajo"
      href={`https://wa.me/${numero}`}
      target="_blank"
      rel="noopener noreferrer"
      aria-label={`Escribir por WhatsApp a ${nombre} (se abre en otra pestaña)`}
      title="WhatsApp"
    >
      <Icono nombre="mensaje" tamano={16} />
    </a>
  )
}
