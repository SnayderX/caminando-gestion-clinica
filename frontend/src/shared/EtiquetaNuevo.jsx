import Icono from './Icono.jsx'

/**
 * Marca de paciente nuevo (decision del 2026-12-08): nunca tuvo una cita
 * atendida, ni en Caminando ni en el sistema anterior. Siempre con texto; el
 * icono es decoracion. `texto` cambia la palabra donde hay sitio
 * («Paciente nuevo» en la ficha, «Nuevo» en la agenda).
 */
export default function EtiquetaNuevo({ texto = 'Nuevo', className = '' }) {
  return (
    <span
      className={`etiqueta etiqueta--nuevo ${className}`.trim()}
      title="Primera vez en la clínica: no tiene ninguna atención registrada"
    >
      <Icono nombre="nuevo" tamano={12} />
      {texto}
    </span>
  )
}
