import { useId } from 'react'
import Icono from '../../shared/Icono.jsx'
import { puedeGestionarCitas } from '../auth/roles.js'
import { QUIEN, recorridoDe } from './citas.js'

/**
 * Quien hace lo de una tarjeta del detalle (2026-12-16): una pastilla junto a
 * su titulo, para que quien empieza sepa si le toca a el o a otro rol.
 */
export function QuienLoHace({ quien }) {
  return <span className="quien">{textoDeQuien(quien)}</span>
}

function textoDeQuien(quien) {
  const nombres = quien.map((clave) => QUIEN[clave])
  if (nombres.length < 2) return nombres[0] ?? ''
  return `${nombres[0]} o ${nombres[1].charAt(0).toLowerCase()}${nombres[1].slice(1)}`
}

/** Si el usuario puede dar el paso: Recepcion y Administracion, o el especialista. */
function leToca(usuario, quien) {
  return quien.some(
    (clave) =>
      (clave === 'recepcion' && puedeGestionarCitas(usuario)) ||
      (clave === 'especialista' && usuario.roles.includes('ESPECIALISTA'))
  )
}

/**
 * En que va la cita: agendada, en consulta, atendida y cobrada, con lo que
 * toca ahora y quien lo hace (pedido del 2026-12-16, personal nuevo en el uso
 * de sistemas). El color nunca va solo: cada paso dice su nombre y los hechos
 * llevan el check y «hecho» para lectores de pantalla.
 */
export default function RecorridoCita({ cita, ahora, usuario }) {
  const idTitulo = useId()
  const recorrido = recorridoDe(cita, ahora)
  if (!recorrido) return null
  const { pasos, actual, siguiente } = recorrido
  const tuyo = siguiente.quien.length > 0 && leToca(usuario, siguiente.quien)

  return (
    <section className="tarjeta recorrido" aria-labelledby={idTitulo}>
      <h2 id={idTitulo} className="recorrido__titulo">
        En qué va la cita
      </h2>
      <ol className="recorrido__pasos">
        {pasos.map((paso, indice) => (
          <li
            key={paso.clave}
            className={[
              'recorrido__paso',
              paso.hecho && 'recorrido__paso--hecho',
              paso.clave === actual && 'recorrido__paso--actual',
            ]
              .filter(Boolean)
              .join(' ')}
            aria-current={paso.clave === actual ? 'step' : undefined}
          >
            <span className="recorrido__marca" aria-hidden="true">
              {paso.hecho ? <Icono nombre="verificado" tamano={16} /> : indice + 1}
            </span>
            <span className="recorrido__textos">
              <span className="recorrido__nombre">
                {paso.texto}
                {paso.hecho && <span className="solo-lectores"> (hecho)</span>}
              </span>
              {paso.detalle && <span className="recorrido__detalle">{paso.detalle}</span>}
            </span>
          </li>
        ))}
      </ol>
      <p className={`recorrido__siguiente${tuyo ? ' recorrido__siguiente--tuyo' : ''}`}>
        <span>
          <strong>{siguiente.quien.length > 0 ? 'Ahora: ' : ''}</strong>
          {siguiente.texto}
        </span>
        {siguiente.quien.length > 0 && (
          <span className="quien">{tuyo ? 'Te toca a ti' : `Lo hace: ${textoDeQuien(siguiente.quien).replace(/^El /, 'el ')}`}</span>
        )}
      </p>
    </section>
  )
}
