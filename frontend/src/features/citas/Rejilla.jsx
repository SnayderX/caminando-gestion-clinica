import { useEffect, useId, useLayoutEffect, useRef, useState } from 'react'
import { createPortal } from 'react-dom'
import { Link } from 'react-router-dom'
import { formatearCelular } from '../../lib/texto.js'
import { BotonCopiar, EnlaceWhatsapp } from '../../shared/AtajosContacto.jsx'
import EtiquetaNuevo from '../../shared/EtiquetaNuevo.jsx'
import MarcaSolicitado from './MarcaSolicitado.jsx'
import Icono from '../../shared/Icono.jsx'
import {
  ALTO_CABECERA,
  archivoDe,
  citaEnConsulta,
  contactoPaciente,
  duracionLegible,
  esOcupacion,
  geometriaDe,
  horaAmPm,
  horaCorta,
  horaDeMinutos,
  horaLegible,
  huecosDeLaHora,
  turnosDe,
  idEspecialistaDe,
  idsDeCitasCruzadas,
  inicialesDe,
  insigniaDePago,
  MINUTOS_HUECO_MINIMO,
  minutosDelDia,
  nombreEspecialista,
  nombrePaciente,
  ocupacionDe,
  ocupaSuFranja,
  pausaDe,
  repartirSolapes,
  situacionDe,
  tonoDe,
} from './citas.js'
import ContactoPaciente from './ContactoPaciente.jsx'
import { origenDeApoyo } from './especialistasDeApoyo.js'
import { tonoAvatar } from '../../lib/avatar.js'

/**
 * Rejilla horaria de un dia: una columna por especialista y bloques
 * proporcionales a la duracion de cada cita (RB-24).
 *
 * El estado se codifica con color, pero nunca solo con color: cada bloque
 * lleva ademas su etiqueta escrita (RB-09). Quien atiende el mostrador puede
 * ser daltonico.
 *
 * `ahora` (instante en milisegundos) permite deducir lo que la hora dice de
 * cada cita: cual esta en consulta y cual quedo sin registrar. `esHoy`
 * dibuja la linea de la hora actual. `resaltar` es el id de la cita recien
 * creada o reprogramada, que se marca para ubicarla. Con `puedeReprogramar`
 * cada cita Pendiente lleva un acceso directo a su reprogramacion (reunion
 * con el cliente del 2026-09-04); solo lo activan las vistas de quien gestiona
 * la agenda (RB-25), y el backend vuelve a comprobarlo. `conInasistencias`
 * son los ids de los pacientes con inasistencias recurrentes (RB-13), cuya
 * tarjeta lo avisa; la marca de problematico viene en el propio paciente.
 * `idSedeVista` es la sede cuya agenda se mira: una cita de otra sede (la de
 * Biomecanica, reunion del 2026-09-04) se dibuja para que nadie agende encima,
 * pero se marca con su sede y no se reprograma desde aqui: la cobra y atiende
 * la sede que la registro (RB-07).
 *
 * Con `alMover(cita, especialista, hora)` las citas que se pueden reprogramar
 * se arrastran a otra hora u otra columna (reunion del 2026-10-08, ADR-124);
 * la hora se ajusta al cuarto de hora y quien llama pide el motivo antes de
 * guardar. El acceso a Reprogramar sigue siendo la via con teclado.
 *
 * `densidad` ('comoda' o 'compacta') fija el alto de cada hora. Hoy, las
 * horas que ya pasaron se atenuan por detras de las tarjetas. Al pasar el
 * raton por una cita (o enfocarla con el teclado) aparece su vista rapida;
 * con `alCrear`, arrastrar sobre un horario libre propone una cita con esa
 * hora y esa duracion.
 */
export default function Rejilla({
  columnas,
  numeros = new Map(),
  franja,
  ahora,
  esHoy = false,
  resaltar = null,
  puedeReprogramar = false,
  conInasistencias = new Set(),
  idSedeVista = null,
  alSeleccionar,
  alCrear = null,
  alMover = null,
  densidad = 'comoda',
}) {
  const geometria = geometriaDe(densidad)
  const rapida = useVistaRapida()
  // La cita que se esta arrastrando y a cuantos px de su borde superior se
  // la agarro, para que caiga donde se ve y no donde esta el puntero.
  const arrastradaRef = useRef(null)
  const horas = []
  for (let hora = franja.desde; hora < franja.hasta; hora += 1) horas.push(hora)

  const minutosAhora = ahora == null ? null : minutosDelDia(ahora)
  const lineaAhora =
    esHoy &&
    minutosAhora != null &&
    minutosAhora >= franja.desde * 60 &&
    minutosAhora < franja.hasta * 60
      ? (minutosAhora - franja.desde * 60) * geometria.pxPorMinuto
      : null

  // Hoy la agenda se abre en la hora actual, no en las 08:00: el dia mide
  // varias pantallas y lo que importa es lo que toca ahora. Una sola vez por
  // dia mostrado; el reloj avanza cada minuto y no debe volver a desplazar.
  const contenedor = useRef(null)
  const yaDesplazada = useRef(false)
  useEffect(() => {
    if (!esHoy) {
      yaDesplazada.current = false
      return
    }
    const caja = contenedor.current
    if (yaDesplazada.current || lineaAhora == null || !caja) return
    yaDesplazada.current = true
    // Se desplaza solo la caja de la rejilla, no la pagina: el titulo y los
    // filtros se quedan donde estan. ALTO_CABECERA es el padding-top de
    // .rejilla__horas, que alinea la primera hora bajo la cabecera.
    caja.scrollTop = Math.max(
      0,
      ALTO_CABECERA + lineaAhora - caja.clientHeight / 2
    )
  }, [esHoy, lineaAhora])

  return (
    // La caja toma la altura del panel lateral; la rejilla se desplaza dentro.
    <div className="rejilla-caja">
      {/* Al desplazar, la vista rapida quedaria lejos de su tarjeta: se cierra. */}
      <div className="rejilla" ref={contenedor} onScroll={rapida.ocultarYa}>
        <div className="rejilla__horas">
          {horas.map((hora) => (
            <div
              key={hora}
              className={`rejilla__hora${
                lineaAhora != null && (hora + 1) * 60 <= minutosAhora ? ' rejilla__hora--pasada' : ''
              }`}
              style={{ height: geometria.altoHora }}
            >
              <span className="rejilla__hora-texto">
                {/* Sin «:00» para que quepa: «9 a. m.». */}
                {horaAmPm(hora).replace(':00 ', ' ')}
              </span>
            </div>
          ))}
          {lineaAhora != null && (
            <span
              className="rejilla__ahora-marca"
              style={{ top: `${lineaAhora}px` }}
              role="img"
              aria-label={`Hora actual: ${horaCorta(ahora)}`}
            >
              {horaCorta(ahora)}
            </span>
          )}
        </div>

        <div className="rejilla__columnas">
          {columnas.map((columna) => (
            <Columna
              key={columna.especialista.id}
              especialista={columna.especialista}
              citas={columna.citas}
              numeros={numeros}
              franja={franja}
              horas={horas}
              ahora={ahora}
              lineaAhora={lineaAhora}
              alCrear={alCrear}
              resaltar={resaltar}
              puedeReprogramar={puedeReprogramar}
              conInasistencias={conInasistencias}
              idSedeVista={idSedeVista}
              alSeleccionar={alSeleccionar}
              alMover={alMover}
              arrastradaRef={arrastradaRef}
              geometria={geometria}
              rapida={rapida}
            />
          ))}
        </div>
      </div>
      {rapida.datos && (
        <TarjetaRapida
          {...rapida.datos}
          id={rapida.id}
          ahora={ahora}
          alEntrar={rapida.mantener}
          alSalir={rapida.ocultar}
        />
      )}
    </div>
  )
}

/** Espera antes de abrir la vista rapida: pasar el raton de largo no la abre. */
const ESPERA_VISTA_RAPIDA = 350
/** Margen para llevar el raton de la tarjeta a la vista rapida sin que se cierre. */
const GRACIA_VISTA_RAPIDA = 150

/**
 * Estado de la vista rapida: que cita muestra y junto a que caja. Una sola
 * para toda la rejilla. Escape la cierra (WCAG 1.4.13: se puede descartar,
 * se puede recorrer con el raton y no se va sola).
 */
function useVistaRapida() {
  const id = useId()
  const [datos, setDatos] = useState(null)
  const temporizador = useRef(null)

  const cancelar = () => clearTimeout(temporizador.current)
  const ocultarYa = () => {
    cancelar()
    setDatos(null)
  }

  useEffect(() => {
    if (!datos) return undefined
    const alTeclear = (evento) => {
      if (evento.key === 'Escape') setDatos(null)
    }
    window.addEventListener('keydown', alTeclear)
    return () => window.removeEventListener('keydown', alTeclear)
  }, [datos])

  useEffect(() => cancelar, [])

  return {
    id,
    datos,
    mostrar(nuevos, { inmediata = false } = {}) {
      cancelar()
      if (inmediata) setDatos(nuevos)
      else temporizador.current = setTimeout(() => setDatos(nuevos), ESPERA_VISTA_RAPIDA)
    },
    ocultar() {
      cancelar()
      temporizador.current = setTimeout(() => setDatos(null), GRACIA_VISTA_RAPIDA)
    },
    mantener: cancelar,
    ocultarYa,
  }
}

/**
 * Vista rapida de una cita: lo que se pregunta por telefono (celular,
 * procedimiento, si confirmo, si pago) sin abrirla. Va en un portal y con
 * posicion fija, junto a la tarjeta, del lado donde quepa.
 */
function TarjetaRapida({ id, cita, caja, ahora, deOtraSede, conInasistencias, alEntrar, alSalir }) {
  const ref = useRef(null)

  // Se coloca despues de medirse: el alto depende de cuantos datos tenga.
  useLayoutEffect(() => {
    const tarjeta = ref.current
    if (!tarjeta) return
    const margen = 8
    const ancho = tarjeta.offsetWidth
    const alto = tarjeta.offsetHeight
    const cabeDerecha = caja.right + margen + ancho <= window.innerWidth - margen
    const izquierda = cabeDerecha ? caja.right + margen : Math.max(margen, caja.left - margen - ancho)
    const arriba = Math.min(Math.max(margen, caja.top), window.innerHeight - alto - margen)
    tarjeta.style.left = `${izquierda}px`
    tarjeta.style.top = `${Math.max(margen, arriba)}px`
    tarjeta.classList.add('rapida--colocada')
  }, [caja])

  const situacion = situacionDe(cita, ahora ?? Number.NEGATIVE_INFINITY)
  const pago = insigniaDePago(cita)
  const paciente = cita.paciente

  return createPortal(
    <div
      ref={ref}
      id={id}
      role="tooltip"
      className="rapida"
      onPointerEnter={alEntrar}
      onPointerLeave={alSalir}
    >
      <p className="rapida__hora">
        {horaCorta(cita.fechaHoraInicio)} – {horaCorta(cita.fechaHoraFin)} ·{' '}
        {duracionLegible(cita.duracionMinutos)}
      </p>
      <p className="rapida__paciente">
        {nombrePaciente(paciente)}
        {/* El archivo, del tamaño del nombre (pedido de la clinica del 2026-12-14). */}
        {paciente?.codigoArchivo && <span className="rapida__archivo">· {archivoDe(paciente, cita.sede?.id)}</span>}
        {cita.pacienteNuevo && <EtiquetaNuevo />}
      </p>
      <div className="rapida__etiquetas">
        <span className={`etiqueta ${situacion.clase}`}>{situacion.etiqueta}</span>
        {cita.especialistaSolicitado && <MarcaSolicitado conTexto />}
        {pago ? (
          <span className="etiqueta etiqueta--exito">{pago}</span>
        ) : (
          <span className="etiqueta">Sin pago registrado</span>
        )}
      </div>
      <dl className="rapida__datos">
        <div>
          <dt>Celular</dt>
          <dd className="rapida__celular">
            {paciente?.celular ? <strong className="cita__celular">{formatearCelular(paciente.celular)}</strong> : 'No registrado'}
            {/* Copiar o escribir por WhatsApp (pedido del 2026-12-14). */}
            <BotonCopiar
              texto={paciente?.celular}
              que={`el celular de ${nombrePaciente(paciente)}`}
              aviso="Celular copiado"
            />
            <EnlaceWhatsapp celular={paciente?.celular} nombre={nombrePaciente(paciente)} />
          </dd>
        </div>
        <div>
          <dt>Especialista</dt>
          <dd>{nombreEspecialista(cita.especialista)}</dd>
        </div>
        {cita.procedimientoPrevisto && (
          <div>
            <dt>Procedimiento</dt>
            <dd>{cita.procedimientoPrevisto.nombre}</dd>
          </div>
        )}
        {cita.motivo && (
          <div>
            <dt>Motivo</dt>
            <dd>{cita.motivo}</dd>
          </div>
        )}
        {deOtraSede && (
          <div>
            <dt>Sede</dt>
            <dd>{cita.sede.nombre}: la cobra y atiende esa sede</dd>
          </div>
        )}
      </dl>
      {(paciente?.problematico || conInasistencias) && (
        <div className="rapida__avisos">
          {paciente?.problematico && (
            <p>
              <span className="etiqueta etiqueta--error">Problemático</span>
              {paciente.motivoProblematico && ` ${paciente.motivoProblematico}`}
            </p>
          )}
          {conInasistencias && (
            <p>
              <span className="etiqueta etiqueta--aviso">Inasistencias</span> Falta seguido a sus citas
            </p>
          )}
        </div>
      )}
    </div>,
    document.body
  )
}

/** Un movimiento se ajusta al cuarto de hora: soltar con precision de minuto no sirve en el mostrador. */
const PASO_ARRASTRE = 15

function Columna({
  especialista,
  citas,
  numeros,
  franja,
  horas,
  ahora,
  lineaAhora,
  resaltar,
  puedeReprogramar,
  conInasistencias,
  idSedeVista,
  alSeleccionar,
  alCrear,
  alMover,
  arrastradaRef,
  geometria,
  rapida,
}) {
  const nombre = nombreEspecialista(especialista)
  const [destino, setDestino] = useState(false)
  // Una cita Cancelada no se dibuja: su franja queda libre para agendar otra
  // (el backend tampoco la cuenta como solape, ADR-084). Sigue existiendo en
  // el detalle, en las citas del paciente y en el recuento de "El dia".
  const visibles = citas.filter((cita) => cita.estado !== 'CANCELADO')
  // Citas cruzadas del especialista, en rojo (pedido del 2026-12-15).
  const cruzadas = idsDeCitasCruzadas(citas, ahora ?? Number.NEGATIVE_INFINITY)
  const ocupadas = visibles.filter((cita) => cita.estado !== 'DISPONIBLE')
  // Manual (pedido del 2026-12-14): no depende de la hora.
  const enConsulta = citaEnConsulta(visibles)
  // Sin `ahora`, como en el bloque, manda el estado oficial. La que quedo sin
  // registrar ya no deja hueco libre (pedido del 2026-12-14).
  const reloj = ahora ?? Number.NEGATIVE_INFINITY
  const huecosPorHora = new Map(
    horas.map((hora) => [hora, huecosDeLaHora(visibles, hora, reloj, turnosDe(especialista))])
  )
  // Una cita que no ocupa su franja (no asistio) tapa el hueco que deja: su tarjeta lleva el acceso para
  // agendar ahi, si ese minuto sigue libre.
  function agendarEncima(cita) {
    if (!alCrear || ocupaSuFranja(cita, reloj)) return null
    const minuto = minutosDelDia(cita.fechaHoraInicio)
    const hueco = (huecosPorHora.get(Math.floor(minuto / 60)) ?? []).find(
      (h) => h.inicio <= minuto && minuto < h.fin
    )
    if (!hueco) return null
    const duracion = hueco.duracionMinutos - (minuto - hueco.inicio)
    return () => alCrear(especialista, horaDeMinutos(minuto), duracion)
  }

  const ocupacion = ocupacionDe(visibles, franja, reloj)
  const desdeTexto = horaLegible(franja.desde * 60)
  const hastaTexto = horaLegible(franja.hasta * 60)

  // Arrastrar sobre un horario libre propone una cita de esa hora y esa
  // duracion, ajustadas al cuarto de hora y sin pisar la cita de al lado.
  // Solo con raton: en pantalla tactil el dedo desplaza la agenda.
  const [seleccion, setSeleccion] = useState(null)
  const trazo = useRef(null)
  const suprimirClic = useRef(false)

  const minutoEn = (evento, lienzo) =>
    franja.desde * 60 + (evento.clientY - lienzo.getBoundingClientRect().top) / geometria.pxPorMinuto

  function tramoLibre(minuto) {
    let desde = franja.desde * 60
    let hasta = franja.hasta * 60
    for (const cita of visibles) {
      if (!ocupaSuFranja(cita, reloj)) continue
      const inicio = minutosDelDia(cita.fechaHoraInicio)
      const fin = inicio + cita.duracionMinutos
      if (fin <= minuto) desde = Math.max(desde, fin)
      else if (inicio > minuto) hasta = Math.min(hasta, inicio)
    }
    // Arrastrar tampoco entra en la pausa del mediodia (2026-12-19).
    const pausa = pausaDe(especialista)
    if (pausa.hasta <= minuto) desde = Math.max(desde, pausa.hasta)
    else if (pausa.desde > minuto) hasta = Math.min(hasta, pausa.desde)
    return { desde, hasta }
  }

  function empezarTrazo(evento) {
    if (!alCrear || evento.button !== 0 || evento.pointerType !== 'mouse') return
    if (!(evento.target instanceof Element) || !evento.target.closest('.rejilla__hueco')) return
    const lienzo = evento.currentTarget
    const minuto = minutoEn(evento, lienzo)
    const libre = tramoLibre(minuto)
    trazo.current = {
      lienzo,
      y0: evento.clientY,
      inicio: Math.max(Math.floor(minuto / PASO_ARRASTRE) * PASO_ARRASTRE, libre.desde),
      libre,
      movido: false,
      seleccion: null,
    }
    window.addEventListener('pointerup', terminarTrazo, { once: true })
  }

  function seguirTrazo(evento) {
    const actual = trazo.current
    if (!actual) return
    medirTrazo(actual, evento)
    setSeleccion(actual.seleccion)
  }

  // La seleccion sale de donde esta el puntero; al soltar se mide otra vez,
  // por si el ultimo movimiento no llego a registrarse.
  function medirTrazo(actual, evento) {
    if (!actual.movido && Math.abs(evento.clientY - actual.y0) < 6) return
    actual.movido = true
    const minuto = minutoEn(evento, actual.lienzo)
    const inicio = Math.max(
      Math.min(actual.inicio, Math.floor(minuto / PASO_ARRASTRE) * PASO_ARRASTRE),
      actual.libre.desde
    )
    const fin = Math.min(
      Math.max(actual.inicio + PASO_ARRASTRE, Math.ceil(minuto / PASO_ARRASTRE) * PASO_ARRASTRE),
      actual.libre.hasta
    )
    actual.seleccion = fin - inicio >= MINUTOS_HUECO_MINIMO ? { inicio, fin } : null
  }

  function terminarTrazo(evento) {
    const actual = trazo.current
    trazo.current = null
    setSeleccion(null)
    if (!actual) return
    if (Number.isFinite(evento?.clientY)) medirTrazo(actual, evento)
    if (!actual.movido) return
    // El clic que sigue a soltar no debe abrir ademas el hueco de una hora.
    suprimirClic.current = true
    setTimeout(() => {
      suprimirClic.current = false
    }, 0)
    if (actual.seleccion) {
      const { inicio, fin } = actual.seleccion
      alCrear(especialista, horaDeMinutos(inicio), fin - inicio)
    }
  }

  return (
    <div className={`rejilla__columna${especialista.sinAsignar ? ' rejilla__columna--sin-asignar' : ''}`}>
      <div className="rejilla__cabecera">
        <span
          className={`avatar avatar--sm ${
            especialista.sinAsignar ? 'citas__avatar-sin-asignar' : tonoAvatar(nombre)
          }`}
          aria-hidden="true"
        >
          {especialista.sinAsignar ? '?' : inicialesDe(nombre)}
        </span>
        <span className="rejilla__profesional">
          <span className="rejilla__nombre">{nombre}</span>
          {enConsulta ? (
            <span className="rejilla__en-consulta">
              En consulta desde las {horaCorta(enConsulta.enConsultaDesde)}
            </span>
          ) : (
            <span className="rejilla__especialidad">
              {/* De otra sede, solo el dia que atiende aqui (decision del 2026-12-14). */}
              {especialista.deApoyo && `${origenDeApoyo(especialista)} · `}
              {/* Mi agenda no las trae (`null`): ahi no se dice «Sin especialidad». */}
              {especialista.especialidades === null
                ? 'Tu agenda'
                : especialista.especialidades?.join(' · ') || 'Sin especialidad'}
            </span>
          )}
          {/* Sobre la franja que muestra la rejilla: el sistema no guarda horarios.
              «Sin asignar» no es de nadie: no tiene ocupacion que medir. */}
          {!especialista.sinAsignar && (
          <span
            className="rejilla__ocupacion"
            title={`Ocupado el ${ocupacion.porcentaje} % de ${desdeTexto} a ${hastaTexto}`}
          >
            <span className="rejilla__ocupacion-pista" aria-hidden="true">
              <span
                className="rejilla__ocupacion-barra"
                style={{ width: `${ocupacion.porcentaje}%` }}
              />
            </span>
            <span className="rejilla__ocupacion-texto">
              {ocupacion.porcentaje} % · {duracionLegible(ocupacion.minutosLibres)} libres
            </span>
          </span>
          )}
        </span>
        <span className="rejilla__cuenta">{ocupadas.length}</span>
      </div>

      <div
        className={`rejilla__lienzo${destino ? ' rejilla__lienzo--destino' : ''}${
          seleccion ? ' rejilla__lienzo--trazando' : ''
        }`}
        onPointerDown={empezarTrazo}
        onPointerMove={seguirTrazo}
        onDragOver={(evento) => {
          if (!alMover || !arrastradaRef.current || especialista.sinAsignar) return
          evento.preventDefault()
          setDestino(true)
        }}
        onDragLeave={() => setDestino(false)}
        onDrop={(evento) => {
          setDestino(false)
          const agarre = arrastradaRef.current
          arrastradaRef.current = null
          if (!alMover || !agarre) return
          evento.preventDefault()
          const caja = evento.currentTarget.getBoundingClientRect()
          const y = Number.isFinite(evento.clientY) ? evento.clientY - caja.top - agarre.desfase : 0
          const pasos = Math.round(y / geometria.pxPorMinuto / PASO_ARRASTRE)
          const minuto = Math.min(
            Math.max(franja.desde * 60 + pasos * PASO_ARRASTRE, franja.desde * 60),
            24 * 60 - PASO_ARRASTRE
          )
          const { cita } = agarre
          const mismoSitio =
            idEspecialistaDe(cita) === especialista.id && minutosDelDia(cita.fechaHoraInicio) === minuto
          if (!mismoSitio) alMover(cita, especialista, horaDeMinutos(minuto))
        }}
      >
        {visibles.length === 0 && (
          <p className="rejilla__sin-citas" aria-live="polite">
            Sin citas
          </p>
        )}
        {horas.map((hora) => (
          <div
            key={hora}
            className="rejilla__franja"
            style={{ height: geometria.altoHora }}
          >
            {/* Cada hueco libre se pulsa para agendar ahi (franjas de una hora,
                reunion del 2026-10-08): Nueva cita llega con especialista,
                fecha, hora y duracion puestos. Los bloques quedan por encima,
                asi que solo se alcanza el hueco vacio. */}
            {alCrear &&
              huecosPorHora.get(hora).map((hueco) => {
                const etiquetaHora = horaLegible(hueco.inicio)
                return (
                  <button
                    key={hueco.inicio}
                    type="button"
                    className={`rejilla__hueco${hueco.fin > hora * 60 + 60 ? ' rejilla__hueco--sigue' : ''}`}
                    style={{
                      top: `${((hueco.inicio - hora * 60) / 60) * 100}%`,
                      height: `${((hueco.fin - hueco.inicio) / 60) * 100}%`,
                    }}
                    aria-label={`Nueva cita a las ${etiquetaHora} con ${nombre}`}
                    onClick={() => {
                      if (suprimirClic.current) return
                      // A Nueva cita va «HH:MM»: la etiqueta a. m./p. m. es solo para leer.
                      alCrear(especialista, horaDeMinutos(hueco.inicio), hueco.duracionMinutos)
                    }}
                  >
                    <span className="rejilla__hueco-texto" aria-hidden="true">
                      + {etiquetaHora}
                    </span>
                  </button>
                )
              })}
          </div>
        ))}

        {/* Hoy, lo que ya paso queda tramado por detras de las tarjetas. */}
        {lineaAhora != null && (
          <div
            className="rejilla__pasado"
            style={{ height: `${lineaAhora}px` }}
            aria-hidden="true"
          />
        )}

        {seleccion && (
          <div
            className="rejilla__seleccion"
            style={{
              top: `${(seleccion.inicio - franja.desde * 60) * geometria.pxPorMinuto}px`,
              height: `${(seleccion.fin - seleccion.inicio) * geometria.pxPorMinuto}px`,
            }}
            aria-hidden="true"
          >
            <span className="rejilla__seleccion-texto">
              {horaLegible(seleccion.inicio)} – {horaLegible(seleccion.fin)} ·{' '}
              {duracionLegible(seleccion.fin - seleccion.inicio)}
            </span>
          </div>
        )}

        {/* Guia suave por detras de los bloques; la hora se lee en la columna de horas. */}
        {lineaAhora != null && (
          <div
            className="rejilla__ahora"
            style={{ top: `${lineaAhora}px` }}
            aria-hidden="true"
          />
        )}

        <div className="rejilla__bloques">
          {repartirSolapes(visibles).map(({ cita, columna, deTotal }) => (
            <Bloque
              key={cita.id}
              cita={cita}
              franja={franja}
              geometria={geometria}
              rapida={rapida}
              columna={columna}
              deTotal={deTotal}
              ahora={ahora}
              numero={numeros.get(cita.id)}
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
              alAgendarEncima={agendarEncima(cita)}
              alAgarrar={
                alMover
                  ? (desfase) => {
                      rapida.ocultarYa()
                      arrastradaRef.current = { cita, desfase }
                    }
                  : null
              }
              alSoltar={() => {
                arrastradaRef.current = null
              }}
            />
          ))}
        </div>
      </div>
    </div>
  )
}

function Bloque({
  cita,
  franja,
  geometria,
  rapida,
  columna,
  deTotal,
  ahora,
  numero = null,
  cruzada = false,
  resaltada,
  puedeReprogramar,
  conInasistencias,
  deOtraSede = false,
  alSeleccionar,
  alAgendarEncima = null,
  alAgarrar = null,
  alSoltar,
}) {
  const inicio = minutosDelDia(cita.fechaHoraInicio)
  const duracion = Math.max(cita.duracionMinutos, 15)
  const arriba = (inicio - franja.desde * 60) * geometria.pxPorMinuto
  const alto = duracion * geometria.pxPorMinuto - 5

  const ancho = 100 / deTotal
  const posicion = {
    top: `${arriba}px`,
    height: `${alto}px`,
    left: `${columna * ancho}%`,
    width: `calc(${ancho}% - 4px)`,
  }

  // Sin `ahora` (una prueba, o un dia que no es hoy) manda el estado oficial.
  const situacion =
    ahora == null
      ? situacionDe(cita, Number.NEGATIVE_INFINITY)
      : situacionDe(cita, ahora)
  const modificador = tonoDe(situacion)
  const compacto = duracion <= geometria.minutosCompacto
  // Un bloque de menos de media hora solo tiene sitio para una linea: ahi el
  // estado acompaña al nombre. En el resto va debajo, para que el nombre
  // ocupe todo el ancho y se lea completo.
  const breve = duracion < geometria.minutosBreve
  const etiqueta = (
    <>
      <span className={`etiqueta rejilla__estado ${situacion.clase}`}>
        {situacion.etiqueta}
      </span>
      {/* El color nunca va solo: el cruce tambien se dice. */}
      {cruzada && <span className="etiqueta etiqueta--error rejilla__estado">Se cruza</span>}
    </>
  )
  const claseResaltada = resaltada ? ' rejilla__bloque--resaltado' : ''

  // Se arrastra lo que se puede reprogramar (RB-10): Pendiente o Libre, y de
  // esta sede; una cita de otra sede se mueve desde la suya (RB-07).
  const movible =
    alAgarrar != null &&
    puedeReprogramar &&
    (cita.estado === 'PENDIENTE' || cita.estado === 'DISPONIBLE') &&
    !deOtraSede
  const arrastre = movible
    ? {
        draggable: true,
        onDragStart: (evento) => {
          const caja = evento.currentTarget.getBoundingClientRect()
          alAgarrar(Number.isFinite(evento.clientY) ? evento.clientY - caja.top : 0)
          if (evento.dataTransfer) {
            evento.dataTransfer.effectAllowed = 'move'
            evento.dataTransfer.setData('text/plain', String(cita.id))
          }
        },
        onDragEnd: alSoltar,
        title: 'Arrastra para moverla',
      }
    : {}

  // Paciente de otro grupo de sedes (ADR-127): solo se ve que esta ocupado.
  if (esOcupacion(cita)) {
    return (
      <div
        className={`rejilla__bloque rejilla__bloque--ocupado${
          compacto ? ' rejilla__bloque--compacto' : ''
        }`}
        style={posicion}
        title={`Cita de la sede ${cita.sede.nombre} con un paciente que esta sede no ve.`}
      >
        <span className="rejilla__cita rejilla__cita--ocupada">
          <span className="rejilla__linea">
            <span className="rejilla__paciente">Ocupado</span>
          </span>
          <span className="rejilla__insignias">
            <span className="rejilla__hora-bloque">
              {horaCorta(cita.fechaHoraInicio)}
            </span>
            <span className="etiqueta etiqueta--primaria rejilla__aviso">
              {cita.procedimientoPrevisto?.nombre ?? 'Cita'} · {cita.sede.codigo}
            </span>
          </span>
        </span>
      </div>
    )
  }

  if (cita.estado === 'DISPONIBLE') {
    return (
      <button
        type="button"
        className={`rejilla__bloque rejilla__bloque--disponible${claseResaltada}`}
        style={posicion}
        onClick={() => alSeleccionar(cita)}
        {...arrastre}
      >
        <Icono nombre="mas" tamano={14} />
        <span className="rejilla__hora-bloque">
          {horaCorta(cita.fechaHoraInicio)}
        </span>
        <span>Libre</span>
      </button>
    )
  }

  const contacto = contactoPaciente(cita.paciente)
  const datosRapida = { cita, deOtraSede, conInasistencias }
  const mostrarRapida = (elemento, opciones) =>
    rapida.mostrar({ ...datosRapida, caja: elemento.getBoundingClientRect() }, opciones)
  const conRapida = rapida.datos?.cita.id === cita.id
  const pago = insigniaDePago(cita)
  // Una cita de otra sede se reprograma desde su sede (RB-07): aqui solo se ve.
  const reprogramable =
    puedeReprogramar && cita.estado === 'PENDIENTE' && !deOtraSede

  // La tarjeta es un `div` y no un `button` porque el acceso a Reprogramar
  // es un segundo control dentro de ella, y un boton no puede contener otro.
  return (
    <div
      className={`rejilla__bloque rejilla__bloque--${modificador} ${
        compacto ? 'rejilla__bloque--compacto' : ''
      }${breve ? ' rejilla__bloque--breve' : ''}${cruzada ? ' rejilla__bloque--cruzada' : ''}${claseResaltada}`}
      style={posicion}
      {...arrastre}
      onPointerEnter={(evento) => {
        if (evento.pointerType === 'mouse') mostrarRapida(evento.currentTarget)
      }}
      onPointerLeave={(evento) => {
        if (evento.pointerType === 'mouse') rapida.ocultar()
      }}
    >
      <button
        type="button"
        className="rejilla__cita"
        aria-describedby={conRapida ? rapida.id : undefined}
        onClick={() => {
          rapida.ocultarYa()
          alSeleccionar(cita)
        }}
        onFocus={(evento) => {
          // Con el teclado se abre al instante; un clic de raton ya la abrio al pasar.
          if (enfoqueDeTeclado(evento.currentTarget)) {
            mostrarRapida(evento.currentTarget.parentElement, { inmediata: true })
          }
        }}
        onBlur={rapida.ocultar}
      >
        {/* El nombre va solo en la primera linea, con todo el ancho; la hora y el
            estado bajan a la segunda. La franja ya dice la hora por su posicion. */}
        <span className="rejilla__linea">
          {/* El numero de la cita en el dia (2026-12-15), antes que nada. */}
          {numero != null && (
            <span className="rejilla__numero">
              <span className="solo-lectores">Cita número </span>
              {numero}
            </span>
          )}
          {breve && (
            <span className="rejilla__hora-bloque">
              {horaCorta(cita.fechaHoraInicio)}
            </span>
          )}
          {/* Paciente nuevo (decision del 2026-12-08): en una cita corta no hay segunda
              linea, asi que va junto al nombre. */}
          {breve && cita.pacienteNuevo && <EtiquetaNuevo className="rejilla__nuevo" />}
          <span className="rejilla__paciente">
            {nombrePaciente(cita.paciente)}
            {/* El archivo, del tamaño del nombre (pedido del 2026-12-14). */}
            {cita.paciente?.codigoArchivo && (
              <span className="cita__archivo"> · {archivoDe(cita.paciente, cita.sede?.id)}</span>
            )}
          </span>
          {/* El paciente pidio a este especialista (2026-12-12): junto al nombre. */}
          {cita.especialistaSolicitado && <MarcaSolicitado className="rejilla__solicitado" />}
          {breve && etiqueta}
        </span>
        <span className="rejilla__insignias">
          {/* Primera de la linea para que se vea antes que el resto, sin quitarle sitio al nombre. */}
          {!breve && cita.pacienteNuevo && <EtiquetaNuevo className="rejilla__nuevo" />}
          {!breve && (
            <span className="rejilla__hora-bloque">
              {horaCorta(cita.fechaHoraInicio)}
            </span>
          )}
          {!breve && etiqueta}
          {/* Avisos sobre el paciente (reunion del 2026-09-04): siempre con texto, nunca solo color. */}
          {cita.paciente?.problematico && (
            <span
              className="etiqueta etiqueta--error rejilla__aviso"
              title={cita.paciente.motivoProblematico ?? undefined}
            >
              Problemático
            </span>
          )}
          {conInasistencias && (
            <span className="etiqueta etiqueta--aviso rejilla__aviso">
              Inasistencias
            </span>
          )}
          {/* Cita de otra sede (Biomecanica, reunion del 2026-09-04): se ve para no agendar encima. */}
          {deOtraSede && (
            <span
              className="etiqueta etiqueta--primaria rejilla__aviso"
              title={`Cita de la sede ${cita.sede.nombre}: la cobra y atiende esa sede.`}
            >
              {cita.procedimientoPrevisto?.nombre ?? 'Cita'} ·{' '}
              {cita.sede.codigo}
            </span>
          )}
          {/* Cobro (ADR-114): solo cuando hay pago vigente; lo demas se lee en el detalle. */}
          {pago && (
            <span className="etiqueta etiqueta--exito rejilla__aviso">
              {pago}
            </span>
          )}
          {/* En el bloque compacto solo caben dos lineas: el contacto comparte la del estado. */}
          {compacto && contacto && (
            <span className="rejilla__contacto"><ContactoPaciente paciente={cita.paciente} /></span>
          )}
        </span>
        {!compacto && contacto && (
          <span className="rejilla__contacto"><ContactoPaciente paciente={cita.paciente} /></span>
        )}
        {!breve && (
          <span className="rejilla__duracion">
            {cita.motivo ||
              `${horaCorta(cita.fechaHoraInicio)} – ${horaCorta(cita.fechaHoraFin)} · ${cita.duracionMinutos} min`}
          </span>
        )}
      </button>
      {alAgendarEncima && (
        <button
          type="button"
          className="rejilla__reprogramar"
          onClick={alAgendarEncima}
          aria-label={`Agendar otra cita a las ${horaCorta(cita.fechaHoraInicio)} en este horario`}
          title="Agendar aquí"
        >
          <Icono nombre="mas" tamano={16} />
        </button>
      )}
      {reprogramable && (
        <Link
          className="rejilla__reprogramar"
          to={`/citas/${cita.id}/reprogramar`}
          aria-label={`Reprogramar la cita de ${nombrePaciente(cita.paciente)}`}
          title="Reprogramar"
        >
          <Icono nombre="reprogramar" tamano={16} />
        </Link>
      )}
    </div>
  )
}

function enfoqueDeTeclado(elemento) {
  try {
    return elemento.matches(':focus-visible')
  } catch {
    return false
  }
}
