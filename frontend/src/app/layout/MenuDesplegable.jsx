import { useEffect, useId, useRef, useState } from 'react'
import { NavLink, useLocation } from 'react-router-dom'
import Icono from '../../shared/Icono.jsx'

/**
 * Un grupo de modulos de la barra superior tras un boton (MENUS_BARRA).
 *
 * Es un desplegable de enlaces, no un menu de aplicacion: el boton anuncia
 * si esta abierto (aria-expanded) y dentro hay enlaces normales, que se
 * recorren con Tab. Se cierra con Escape (el foco vuelve al boton), al
 * pulsar fuera, al salir el foco del grupo y al elegir un modulo.
 *
 * El panel es `position: fixed` porque la fila de modulos se desplaza en
 * horizontal (overflow), y un panel absoluto quedaria recortado por ella. La
 * posicion se toma del boton al abrir; BarraSuperior lo cierra si la fila se
 * desplaza o la ventana cambia de tamano, para que no quede flotando lejos.
 *
 * El boton se marca activo cuando la ruta actual es de uno de sus modulos,
 * para que se sepa donde se esta aunque el menu este cerrado.
 */
export default function MenuDesplegable({
  titulo,
  icono,
  modulos,
  abierto,
  alAlternar,
  alCerrar,
}) {
  const { pathname } = useLocation()
  const grupoRef = useRef(null)
  const botonRef = useRef(null)
  const [posicion, setPosicion] = useState({ top: 0, left: 0 })
  const idPanel = useId()

  const activo = modulos.some(
    (modulo) =>
      pathname === modulo.ruta || pathname.startsWith(`${modulo.ruta}/`)
  )

  useEffect(() => {
    if (!abierto) return
    const alPulsarFuera = (evento) => {
      if (!grupoRef.current?.contains(evento.target)) alCerrar()
    }
    const alTeclear = (evento) => {
      if (evento.key !== 'Escape') return
      alCerrar()
      botonRef.current?.focus()
    }
    document.addEventListener('mousedown', alPulsarFuera)
    document.addEventListener('keydown', alTeclear)
    return () => {
      document.removeEventListener('mousedown', alPulsarFuera)
      document.removeEventListener('keydown', alTeclear)
    }
  }, [abierto, alCerrar])

  const alternar = () => {
    const caja = botonRef.current.getBoundingClientRect()
    setPosicion({ top: caja.bottom + 6, left: caja.left })
    alAlternar()
  }

  const alPerderFoco = (evento) => {
    if (abierto && !grupoRef.current?.contains(evento.relatedTarget)) alCerrar()
  }

  return (
    <div className="superior__desplegable" ref={grupoRef} onBlur={alPerderFoco}>
      <button
        type="button"
        ref={botonRef}
        className={`superior__enlace superior__boton-menu${activo ? ' active' : ''}`}
        aria-expanded={abierto}
        aria-controls={idPanel}
        onClick={alternar}
      >
        <Icono nombre={icono} tamano={18} />
        <span>{titulo}</span>
        <Icono nombre="desplegar" tamano={14} className="superior__chevron" />
      </button>
      {abierto && (
        <ul
          id={idPanel}
          className="superior__panel"
          aria-label={titulo}
          style={posicion}
        >
          {modulos.map((modulo) => (
            <li key={modulo.clave}>
              <NavLink
                to={modulo.ruta}
                className="superior__enlace"
                onClick={alCerrar}
              >
                <Icono nombre={modulo.icono} tamano={18} />
                <span>{modulo.nombre}</span>
              </NavLink>
            </li>
          ))}
        </ul>
      )}
    </div>
  )
}
