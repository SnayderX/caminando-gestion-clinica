import { useId, useRef, useState } from 'react'
import { coincide } from '../lib/texto.js'

/**
 * Un selector que se filtra escribiendo (pedido de la clinica del 2026-12-14,
 * para el procedimiento previsto de Nueva cita): con decenas de opciones, un
 * <select> obliga a recorrer la lista. Combobox con lista (patron ARIA
 * «combobox» con «listbox»): escribir filtra sin tildes ni mayusculas, las
 * flechas recorren, Enter elige, Escape cierra sin cambiar nada.
 *
 * `opciones`: [{ valor, etiqueta, detalle? }]; `valor` es el elegido ('' sin
 * eleccion, que se ofrece primero con `textoVacio`).
 */
export default function SelectorConBusqueda({
  id,
  opciones,
  valor,
  alCambiar,
  textoVacio = 'Sin definir',
  deshabilitado = false,
  placeholder = 'Escribe para filtrar',
}) {
  const idLista = `${useId()}-lista`
  const refEntrada = useRef(null)
  const elegida = opciones.find((opcion) => String(opcion.valor) === String(valor))
  const [texto, setTexto] = useState(null)
  const [abierto, setAbierto] = useState(false)
  const [activo, setActivo] = useState(0)

  // Mientras no se escribe, el campo muestra lo elegido.
  const escribiendo = texto !== null
  const visibles = [
    { valor: '', etiqueta: textoVacio },
    ...opciones.filter((opcion) => !escribiendo || coincide(texto, opcion.etiqueta)),
  ]
  const indice = Math.min(activo, visibles.length - 1)

  function cerrar() {
    setAbierto(false)
    setTexto(null)
    setActivo(0)
  }

  function elegir(opcion) {
    alCambiar(String(opcion.valor))
    cerrar()
  }

  function alTeclear(evento) {
    if (evento.key === 'ArrowDown') {
      evento.preventDefault()
      if (!abierto) setAbierto(true)
      else setActivo((indice + 1) % visibles.length)
    } else if (evento.key === 'ArrowUp') {
      evento.preventDefault()
      setActivo((indice - 1 + visibles.length) % visibles.length)
    } else if (evento.key === 'Enter') {
      if (abierto) {
        // No envia el formulario: Enter elige la opcion resaltada.
        evento.preventDefault()
        elegir(visibles[indice])
      }
    } else if (evento.key === 'Escape' && abierto) {
      evento.preventDefault()
      cerrar()
    }
  }

  const textoMostrado = escribiendo ? texto : elegida ? elegida.etiqueta : ''

  return (
    <div className="selector-busqueda">
      <input
        ref={refEntrada}
        id={id}
        className="campo__control selector-busqueda__entrada"
        type="text"
        role="combobox"
        aria-expanded={abierto}
        aria-controls={idLista}
        aria-autocomplete="list"
        aria-activedescendant={abierto ? `${idLista}-${indice}` : undefined}
        autoComplete="off"
        spellCheck="false"
        placeholder={elegida ? undefined : `${textoVacio} · ${placeholder.toLowerCase()}`}
        value={textoMostrado}
        disabled={deshabilitado}
        onFocus={(evento) => {
          evento.target.select()
          setAbierto(true)
        }}
        onClick={() => setAbierto(true)}
        onBlur={cerrar}
        onChange={(evento) => {
          setTexto(evento.target.value)
          setAbierto(true)
          setActivo(evento.target.value.trim() ? 1 : 0)
        }}
        onKeyDown={alTeclear}
      />
      {abierto && (
        <ul className="selector-busqueda__lista" id={idLista} role="listbox">
          {visibles.map((opcion, posicion) => (
            <li
              key={String(opcion.valor) || 'vacio'}
              id={`${idLista}-${posicion}`}
              role="option"
              aria-selected={String(opcion.valor) === String(valor ?? '')}
              className={`selector-busqueda__opcion${
                posicion === indice ? ' selector-busqueda__opcion--activa' : ''
              }${opcion.valor === '' ? ' selector-busqueda__opcion--vacia' : ''}`}
              // Antes del blur del campo: si no, la lista se cierra sin elegir.
              onMouseDown={(evento) => {
                evento.preventDefault()
                elegir(opcion)
              }}
              onMouseEnter={() => setActivo(posicion)}
            >
              <span>{opcion.etiqueta}</span>
              {opcion.detalle && <span className="selector-busqueda__detalle">{opcion.detalle}</span>}
            </li>
          ))}
          {visibles.length === 1 && escribiendo && (
            <li className="selector-busqueda__sin-resultados" role="presentation">
              Ningún resultado para «{texto.trim()}»
            </li>
          )}
        </ul>
      )}
    </div>
  )
}
