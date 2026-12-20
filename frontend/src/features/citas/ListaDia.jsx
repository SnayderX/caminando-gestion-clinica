import { Link } from 'react-router-dom'
import EtiquetaNuevo from '../../shared/EtiquetaNuevo.jsx'
import MarcaSolicitado from './MarcaSolicitado.jsx'
import Icono from '../../shared/Icono.jsx'
import {
  archivoDe,
  contactoPaciente,
  esOcupacion,
  horaAmPm,
  horaCorta,
  horaDeMinutos,
  horaLegible,
  huecosDeLaHora,
  turnosDe,
  idsDeCitasCruzadas,
  insigniaDePago,
  minutosDelDia,
  nombreEspecialista,
  nombrePaciente,
  situacionDe,
  tonoDe,
} from './citas.js'
import ContactoPaciente from './ContactoPaciente.jsx'

/**
 * La agenda del dia en filas (ADR-110): una fila por cita, ordenadas por hora
 * y agrupadas por franja horaria, con el especialista que la atiende. Es la
 * otra vista de la misma agenda que dibuja `Rejilla`: mismas citas, mismas
 * situaciones y mismos accesos (detalle y Reprogramar), sin la proporcion de
 * la duracion, que aqui se lee como texto.
 *
 * Las canceladas no se listan, igual que en la rejilla: su franja quedo
 * libre. Las Disponibles si, como «Libre», porque son franjas que Recepcion
 * puede asignar.
 *
 * Cada hora dice ademas que especialistas estan libres en ella (reunion con
 * el cliente del 2026-10-08): los de `columnas` activos con un hueco en esa
 * hora, con la misma regla que la rejilla (`huecosDeLaHora`, ADR-121), cada
 * uno en su propia fila para que se note que esta libre (2026-12-10). Con
 * `alCrear` cada uno es un acceso a Nueva cita; sin el, solo se lee. «Libre»
 * es no tener cita; no hay horario de trabajo por especialista.
 */
export default function ListaDia({
  citas,
  columnas = [],
  numeros = new Map(),
  franja = null,
  ahora,
  resaltar = null,
  puedeReprogramar = false,
  conInasistencias = new Set(),
  idSedeVista = null,
  alSeleccionar,
  alCrear = null,
}) {
  // Citas cruzadas del mismo especialista, en rojo (pedido del 2026-12-15).
  const cruzadas = idsDeCitasCruzadas(citas, ahora ?? Number.NEGATIVE_INFINITY)
  const visibles = [...citas]
    .filter((cita) => cita.estado !== 'CANCELADO')
    .sort(
      (a, b) =>
        new Date(a.fechaHoraInicio) - new Date(b.fechaHoraInicio) ||
        nombreEspecialista(a.especialista).localeCompare(
          nombreEspecialista(b.especialista)
        )
    )

  // Una seccion por hora en la que empieza alguna cita o hay alguien libre.
  const porHora = new Map()
  for (const cita of visibles) {
    const hora = Math.floor(minutosDelDia(cita.fechaHoraInicio) / 60)
    if (!porHora.has(hora)) porHora.set(hora, [])
    porHora.get(hora).push(cita)
  }

  // Sin `ahora`, como en la fila, manda el estado oficial.
  const reloj = ahora ?? Number.NEGATIVE_INFINITY
  const libresPorHora = new Map()
  if (franja) {
    for (let hora = franja.desde; hora < franja.hasta; hora += 1) {
      const libres = columnas
        // Un especialista inactivo ya no recibe citas (ADR-094); «Sin asignar» no es nadie.
        .filter((columna) => columna.especialista.activo !== false && !columna.especialista.sinAsignar)
        // El primer hueco de la hora; con turnos de Biomecanica (2026-12-17), cada turno libre.
        .flatMap((columna) => {
          const turnos = turnosDe(columna.especialista)
          const huecos = huecosDeLaHora(columna.citas, hora, reloj, turnos)
          return (turnos ? huecos : huecos.slice(0, 1)).map((hueco) => ({ especialista: columna.especialista, hueco }))
        })
      if (libres.length > 0) libresPorHora.set(hora, libres)
    }
  }

  const horas = [...new Set([...porHora.keys(), ...libresPorHora.keys()])].sort(
    (a, b) => a - b
  )

  if (horas.length === 0) {
    return <p className="citas__vacio">No hay citas en este día.</p>
  }

  return (
    <div className="lista-dia">
      {horas.map((hora) => (
        <section key={hora} className="lista-dia__franja">
          <h3 className="lista-dia__hora">
            {horaAmPm(hora)}
          </h3>
          <ul className="lista-dia__filas">
            {(porHora.get(hora) ?? []).map((cita) => (
              <Fila
                key={cita.id}
                cita={cita}
                numero={numeros.get(cita.id)}
                ahora={ahora}
                cruzada={cruzadas.has(cita.id)}
                resaltada={
                  resaltar != null && String(cita.id) === String(resaltar)
                }
                puedeReprogramar={puedeReprogramar}
                conInasistencias={conInasistencias.has(cita.paciente?.id)}
                deOtraSede={
                  idSedeVista != null &&
                  String(cita.sede?.id) !== String(idSedeVista)
                }
                alSeleccionar={alSeleccionar}
              />
            ))}
            {/* Libres despues de las citas, cada uno en su propia fila (2026-12-10). */}
            {(libresPorHora.get(hora) ?? []).map(({ especialista, hueco }) => (
              <FilaLibre
                key={`libre-${especialista.id}-${hueco.inicio}`}
                especialista={especialista}
                hueco={hueco}
                alCrear={alCrear}
              />
            ))}
          </ul>
        </section>
      ))}
    </div>
  )
}

/**
 * Un especialista libre en la hora, en su propia fila y con el mismo orden de
 * columnas que una cita: de que hora a que hora, quien, y «Libre» en lugar del
 * paciente. Con `alCrear` toda la fila agenda ahi; sin el, solo se lee.
 */
function FilaLibre({ especialista, hueco, alCrear }) {
  const nombre = nombreEspecialista(especialista)
  const desde = horaLegible(hueco.inicio)
  const hasta = horaLegible(hueco.fin)
  const contenido = (
    <>
      <Horario inicio={desde} fin={hasta} detalle={`${hueco.fin - hueco.inicio} min libres`} />
      <span className="lista-dia__especialista">{nombre}</span>
      <span className="lista-dia__quien">
        <span className="lista-dia__paciente lista-dia__paciente--libre">Libre</span>
        <span className="lista-dia__contacto">Sin cita en este horario</span>
      </span>
      <span className="lista-dia__estado-celda">
        <span className="etiqueta lista-dia__estado">Libre</span>
      </span>
      <span className="lista-dia__motivo">
        {alCrear && (
          <span className="lista-dia__agendar">
            <Icono nombre="mas" tamano={14} />
            Agendar aquí
          </span>
        )}
      </span>
    </>
  )
  return (
    <li className="lista-dia__fila lista-dia__fila--libre">
      <NumeroCita />
      {alCrear ? (
        <button
          type="button"
          className="lista-dia__cita"
          aria-label={`Nueva cita a las ${desde} con ${nombre}`}
          // A Nueva cita va «HH:MM»; «desde» es solo para leer.
          onClick={() => alCrear(especialista, horaDeMinutos(hueco.inicio), hueco.duracionMinutos)}
        >
          {contenido}
        </button>
      ) : (
        <div className="lista-dia__cita lista-dia__cita--lectura">{contenido}</div>
      )}
    </li>
  )
}

/** De que hora a que hora, en grande y en una sola linea; debajo, el detalle. */
/** «9:40 a. m.» con el a. m./p. m. en pequeño, para que el rango quepa en su columna. */
function HoraConSufijo({ texto }) {
  const corte = texto.indexOf(' ')
  if (corte < 0) return texto
  return (
    <>
      {texto.slice(0, corte)}
      <span className="lista-dia__sufijo"> {texto.slice(corte + 1)}</span>
    </>
  )
}

function Horario({ inicio, fin, detalle }) {
  return (
    <span className="lista-dia__cuando">
      <span className="lista-dia__rango">
        <span className="lista-dia__inicio"><HoraConSufijo texto={inicio} /></span>
        <span className="lista-dia__guion" aria-hidden="true">
          –
        </span>
        <span className="solo-lectores"> a </span>
        <span className="lista-dia__inicio"><HoraConSufijo texto={fin} /></span>
      </span>
      <span className="lista-dia__fin">{detalle}</span>
    </span>
  )
}

/**
 * El numero de la cita en el dia (2026-12-15), en su propia columna; las
 * filas sin numero (libres, ocupadas) dejan el hueco para alinear.
 */
function NumeroCita({ numero }) {
  return numero == null ? (
    <span className="lista-dia__numero" aria-hidden="true" />
  ) : (
    <span className="lista-dia__numero">
      <span className="solo-lectores">Cita número </span>
      {numero}
    </span>
  )
}

function Fila({
  cita,
  numero,
  ahora,
  cruzada = false,
  resaltada,
  puedeReprogramar,
  conInasistencias,
  deOtraSede,
  alSeleccionar,
}) {
  // Sin `ahora` (una prueba, o un dia que no es hoy) manda el estado oficial.
  const situacion =
    ahora == null
      ? situacionDe(cita, Number.NEGATIVE_INFINITY)
      : situacionDe(cita, ahora)
  const modificador = tonoDe(situacion)
  const libre = cita.estado === 'DISPONIBLE'
  const contacto = libre ? null : contactoPaciente(cita.paciente)
  const pago = libre ? null : insigniaDePago(cita)
  // Una cita de otra sede se reprograma desde su sede (RB-07): aqui solo se ve.
  const reprogramable =
    puedeReprogramar && cita.estado === 'PENDIENTE' && !deOtraSede

  // Paciente de otro grupo de sedes (ADR-127): solo se ve que esta ocupado.
  if (esOcupacion(cita)) {
    return (
      <li
        className="lista-dia__fila lista-dia__fila--ocupado"
        title={`Cita de la sede ${cita.sede.nombre} con un paciente que esta sede no ve.`}
      >
        <NumeroCita />
        <div className="lista-dia__cita lista-dia__cita--ocupada">
          <Horario
            inicio={horaCorta(cita.fechaHoraInicio)}
            fin={horaCorta(cita.fechaHoraFin)}
            detalle={`${cita.duracionMinutos} min`}
          />
          <span className="lista-dia__especialista">
            {nombreEspecialista(cita.especialista)}
          </span>
          <span className="lista-dia__quien">
            <span className="lista-dia__paciente">Ocupado</span>
          </span>
          <span className="lista-dia__estado-celda">
            <span className="etiqueta etiqueta--primaria lista-dia__aviso">
              {cita.procedimientoPrevisto?.nombre ?? 'Cita'} · {cita.sede.codigo}
            </span>
          </span>
          <span className="lista-dia__motivo" />
        </div>
      </li>
    )
  }

  return (
    <li
      className={`lista-dia__fila lista-dia__fila--${modificador}${
        cruzada ? ' lista-dia__fila--cruzada' : ''
      }${resaltada ? ' lista-dia__fila--resaltada' : ''}`}
    >
      <NumeroCita numero={numero} />
      <button
        type="button"
        className="lista-dia__cita"
        onClick={() => alSeleccionar(cita)}
      >
        <Horario
          inicio={horaCorta(cita.fechaHoraInicio)}
          fin={horaCorta(cita.fechaHoraFin)}
          detalle={`${cita.duracionMinutos} min`}
        />
        <span className="lista-dia__especialista">
          {nombreEspecialista(cita.especialista)}
        </span>
        <span className="lista-dia__quien">
          <span className="lista-dia__paciente">
            {libre ? 'Libre' : nombrePaciente(cita.paciente)}
            {/* El archivo, del tamaño del nombre (pedido del 2026-12-14). */}
            {!libre && cita.paciente?.codigoArchivo && (
              <span className="cita__archivo"> · {archivoDe(cita.paciente, cita.sede?.id)}</span>
            )}
            {/* Paciente nuevo (decision del 2026-12-08). */}
            {cita.pacienteNuevo && <EtiquetaNuevo className="lista-dia__nuevo" />}
            {cita.especialistaSolicitado && <MarcaSolicitado className="lista-dia__solicitado" />}
          </span>
          {contacto && (
            <span className="lista-dia__contacto">
              <ContactoPaciente paciente={cita.paciente} />
            </span>
          )}
        </span>
        <span className="lista-dia__estado-celda">
          <span className={`etiqueta lista-dia__estado ${situacion.clase}`}>
            {situacion.etiqueta}
          </span>
          {/* El color nunca va solo: el cruce tambien se dice (2026-12-15). */}
          {cruzada && <span className="etiqueta etiqueta--error lista-dia__aviso">Se cruza</span>}
          {/* Avisos sobre el paciente (reunion del 2026-09-04): siempre con texto, nunca solo color. */}
          {cita.paciente?.problematico && (
            <span
              className="etiqueta etiqueta--error lista-dia__aviso"
              title={cita.paciente.motivoProblematico ?? undefined}
            >
              Problemático
            </span>
          )}
          {conInasistencias && (
            <span className="etiqueta etiqueta--aviso lista-dia__aviso">
              Inasistencias
            </span>
          )}
          {deOtraSede && (
            <span
              className="etiqueta etiqueta--primaria lista-dia__aviso"
              title={`Cita de la sede ${cita.sede.nombre}: la cobra y atiende esa sede.`}
            >
              {cita.procedimientoPrevisto?.nombre ?? 'Cita'} ·{' '}
              {cita.sede.codigo}
            </span>
          )}
          {/* Cobro (ADR-114): solo cuando hay pago vigente. */}
          {pago && (
            <span className="etiqueta etiqueta--exito lista-dia__aviso">
              {pago}
            </span>
          )}
        </span>
        <span className="lista-dia__motivo">{cita.motivo ?? ''}</span>
      </button>
      {reprogramable && (
        <Link
          className="lista-dia__reprogramar"
          to={`/citas/${cita.id}/reprogramar`}
          aria-label={`Reprogramar la cita de ${nombrePaciente(cita.paciente)}`}
          title="Reprogramar"
        >
          <Icono nombre="reprogramar" tamano={16} />
        </Link>
      )}
    </li>
  )
}
