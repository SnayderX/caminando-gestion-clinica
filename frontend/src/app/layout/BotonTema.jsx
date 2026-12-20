import { useTema } from '../../lib/tema.js'
import Icono from '../../shared/Icono.jsx'

/**
 * Cambia entre tema claro y oscuro. Muestra el tema al que se pasa (la luna
 * en claro, el sol en oscuro) y lo dice con palabras al lector de pantalla.
 */
export default function BotonTema({ className }) {
  const { tema, alternar } = useTema()
  const destino = tema === 'oscuro' ? 'Usar tema claro' : 'Usar tema oscuro'
  return (
    <button type="button" className={className} title={destino} onClick={alternar}>
      <Icono nombre={tema === 'oscuro' ? 'sol' : 'luna'} titulo={destino} />
    </button>
  )
}
