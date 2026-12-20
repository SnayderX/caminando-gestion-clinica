import { useCallback, useMemo, useRef, useState } from 'react'
import { createPortal } from 'react-dom'
import { ContextoAvisos } from './avisos.js'
import Icono from './Icono.jsx'

const DURACION_MS = 4500

/**
 * Muestra abajo a la derecha que algo salio bien despues de guardar, aunque
 * la pantalla haya cambiado (registrar un paciente lleva a su ficha). Se van
 * solos, se pueden cerrar y se leen en voz alta (role="status"). Los errores
 * no van aqui: se quedan junto a lo que fallo, con su Alerta.
 */
export default function ProveedorAvisos({ children }) {
  const [avisos, setAvisos] = useState([])
  const siguienteId = useRef(0)

  const cerrar = useCallback((id) => {
    setAvisos((actuales) => actuales.filter((aviso) => aviso.id !== id))
  }, [])

  const avisar = useCallback(
    (texto) => {
      siguienteId.current += 1
      const id = siguienteId.current
      // Como mucho tres a la vista: el mas viejo deja sitio.
      setAvisos((actuales) => [...actuales.slice(-2), { id, texto }])
      setTimeout(() => cerrar(id), DURACION_MS)
    },
    [cerrar]
  )

  const valor = useMemo(() => ({ avisar }), [avisar])

  return (
    <ContextoAvisos.Provider value={valor}>
      {children}
      {createPortal(
        <div className="avisos" role="status" aria-live="polite">
          {avisos.map((aviso) => (
            <div key={aviso.id} className="aviso">
              <span className="aviso__icono" aria-hidden="true">
                <Icono nombre="verificado" tamano={16} />
              </span>
              <span className="aviso__texto">{aviso.texto}</span>
              <button
                type="button"
                className="aviso__cerrar"
                aria-label="Cerrar aviso"
                onClick={() => cerrar(aviso.id)}
              >
                <Icono nombre="cerrar" tamano={14} />
              </button>
            </div>
          ))}
        </div>,
        document.body
      )}
    </ContextoAvisos.Provider>
  )
}
