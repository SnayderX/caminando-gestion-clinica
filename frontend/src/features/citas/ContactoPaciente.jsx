import { formatearCelular } from '../../lib/texto.js'
import { edadDesde } from '../pacientes/datosPaciente.js'

/**
 * Segunda linea de la cita en la agenda: el celular en negrita, para leerlo
 * de un vistazo y escribir por WhatsApp (pedido de la clinica del
 * 2026-12-14), y la edad. El texto es el de `contactoPaciente`.
 */
export default function ContactoPaciente({ paciente }) {
  const edad = edadDesde(paciente?.fechaNacimiento)
  return (
    <>
      {paciente?.celular && <strong className="cita__celular">{formatearCelular(paciente.celular)}</strong>}
      {paciente?.celular && edad !== null && ' · '}
      {edad !== null && `${edad} años`}
    </>
  )
}
