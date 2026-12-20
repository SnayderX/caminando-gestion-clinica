import Icono from '../../shared/Icono.jsx'

export const TEXTO_SOLICITADO = 'Pidió a este especialista'

/**
 * El paciente pidio a este especialista (pedido de la clinica del 2026-12-12):
 * unos piecitos, como el logo, en un circulo para que se note (pedido del
 * 2026-12-12). En la tarjeta de la agenda va solo el icono,
 * con su nombre para lectores de pantalla y al pasar el raton; donde hay
 * sitio, `conTexto` lo escribe.
 */
export default function MarcaSolicitado({ conTexto = false, className = '' }) {
  if (conTexto) {
    return (
      <span className={`etiqueta solicitado solicitado--texto ${className}`.trim()}>
        <Icono nombre="pies" tamano={18} />
        {TEXTO_SOLICITADO}
      </span>
    )
  }
  return (
    <span className={`solicitado ${className}`.trim()} title={TEXTO_SOLICITADO}>
      <Icono nombre="pies" tamano={26} titulo={TEXTO_SOLICITADO} />
    </span>
  )
}
