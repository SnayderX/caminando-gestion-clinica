import { Component } from 'react'

/**
 * Sin esto, un error al dibujar cualquier pantalla desmontaba toda la app y
 * quedaba en blanco (reporte de la clinica del 2026-12-14). Muestra un aviso
 * con un boton para recargar, en lugar de la pantalla vacia.
 */
export default class LimiteErrores extends Component {
  constructor(props) {
    super(props)
    this.state = { error: null }
  }

  static getDerivedStateFromError(error) {
    return { error }
  }

  componentDidCatch(error) {
    console.error('Error al dibujar la pantalla', error)
  }

  render() {
    if (!this.state.error) return this.props.children
    return (
      <div role="alert" style={{ padding: '2rem', textAlign: 'center' }}>
        <p>Algo falló al mostrar esta pantalla.</p>
        <button type="button" className="boton" onClick={() => window.location.reload()}>
          Recargar la página
        </button>
      </div>
    )
  }
}
