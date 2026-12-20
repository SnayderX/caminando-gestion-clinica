import { Link } from 'react-router-dom'

/** Ruta inexistente dentro de la aplicacion. */
export default function PaginaNoEncontrada() {
  return (
    <div className="pagina">
      <header className="pagina__encabezado">
        <p className="etiqueta">Error 404</p>
        <h1 className="pagina__titulo">Esta página no existe</h1>
        <p className="pagina__subtitulo">
          Puede que el módulo aún no esté disponible o que la dirección sea
          incorrecta.
        </p>
      </header>
      <Link className="boton" to="/">
        Volver al inicio
      </Link>
    </div>
  )
}
