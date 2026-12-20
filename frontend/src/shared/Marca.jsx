import emblema from '../assets/emblema-caminando.png'

/**
 * Marca de Caminando: el emblema (un monograma generico en esta version
 * publica) y, si se pide, el nombre.
 */
export default function Marca({ tamano = 32, conNombre = false, subtitulo }) {
  return (
    <span className="marca">
      <img
        className="marca__simbolo"
        src={emblema}
        width={tamano}
        height={tamano}
        // Con el nombre al lado, el emblema es decorativo: no se lee dos veces.
        alt={conNombre ? '' : 'Caminando'}
      />
      {conNombre && (
        <span className="marca__texto">
          <span className="marca__nombre">Caminando</span>
          {subtitulo && <span className="marca__subtitulo">{subtitulo}</span>}
        </span>
      )}
    </span>
  )
}
