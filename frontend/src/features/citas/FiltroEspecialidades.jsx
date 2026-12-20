import { useEffect, useId, useRef, useState } from 'react'
import Icono from '../../shared/Icono.jsx'

/** Especialidad con la que arranca la Agenda (decision del 2026-12-12). */
export const ESPECIALIDAD_PREDETERMINADA = 'Podología'

/** Lo que dice el boton: ninguna elegida es «todas». */
function resumenEspecialidades(elegidas) {
  if (elegidas.length === 0) return 'Todas las especialidades'
  if (elegidas.length <= 2) return elegidas.join(' + ')
  return `${elegidas.length} especialidades`
}

/**
 * Filtro de especialidades de la Agenda (decision del 2026-12-12): arranca en
 * Podologia y se pueden marcar mas. `elegidas` vacio es «todas», y entonces
 * se ven todas marcadas; la ultima marcada no se puede quitar. Propio y no `<select multiple>`,
 * que en el navegador obliga a usar Ctrl para elegir varias.
 */
export default function FiltroEspecialidades({ especialidades, elegidas, alCambiar, deshabilitado }) {
  const [abierto, setAbierto] = useState(false)
  const contenedor = useRef(null)
  const boton = useRef(null)
  const idPanel = useId()

  useEffect(() => {
    if (!abierto) return undefined
    const alPulsarFuera = (evento) => {
      if (!contenedor.current?.contains(evento.target)) setAbierto(false)
    }
    document.addEventListener('pointerdown', alPulsarFuera)
    return () => document.removeEventListener('pointerdown', alPulsarFuera)
  }, [abierto])

  const marcadas = elegidas.length === 0 ? especialidades : elegidas
  const alternar = (nombre, marcada) => {
    const nuevas = especialidades.filter((una) =>
      una === nombre ? marcada : marcadas.includes(una)
    )
    alCambiar(nuevas.length === especialidades.length ? [] : nuevas)
  }

  return (
    <div
      className="filtro-especialidades"
      ref={contenedor}
      onKeyDown={(evento) => {
        if (evento.key === 'Escape' && abierto) {
          evento.stopPropagation()
          setAbierto(false)
          boton.current?.focus()
        }
      }}
    >
      <button
        ref={boton}
        type="button"
        className="selector citas__filtro filtro-especialidades__boton"
        aria-haspopup="true"
        aria-expanded={abierto}
        aria-controls={abierto ? idPanel : undefined}
        disabled={deshabilitado}
        onClick={() => setAbierto((antes) => !antes)}
      >
        <span className="solo-lectores">Especialidad:</span>{' '}
        <span className="filtro-especialidades__resumen">{resumenEspecialidades(elegidas)}</span>
        <Icono nombre="desplegar" tamano={16} />
      </button>
      {abierto && (
        <div id={idPanel} className="filtro-especialidades__panel" role="group" aria-label="Especialidades">
          <label className="casilla filtro-especialidades__opcion">
            <input
              type="checkbox"
              checked={elegidas.length === 0}
              onChange={() => alCambiar([])}
            />
            Todas las especialidades
          </label>
          {especialidades.map((nombre) => (
            <label key={nombre} className="casilla filtro-especialidades__opcion">
              <input
                type="checkbox"
                checked={marcadas.includes(nombre)}
                disabled={marcadas.length === 1 && marcadas[0] === nombre}
                onChange={(evento) => alternar(nombre, evento.target.checked)}
              />
              {nombre}
            </label>
          ))}
        </div>
      )}
    </div>
  )
}
