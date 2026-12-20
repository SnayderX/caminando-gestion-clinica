import { useId, useMemo, useRef, useState } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router-dom'
import { useAvisos } from '../../shared/avisos.js'
import { useConsulta } from '../../lib/useConsulta.js'
import Alerta from '../../shared/Alerta.jsx'
import Icono from '../../shared/Icono.jsx'
import { useConfirmacion } from '../../shared/useConfirmacion.jsx'
import { esAdministracion } from '../auth/roles.js'
import { useAuth } from '../auth/useAuth.js'
import { obtenerHistoriaClinica } from '../historia-clinica/api.js'
import { listarSedes, obtenerPaciente } from '../pacientes/api.js'
import { listarProcedimientos } from '../procedimientos/api.js'
import CampoHora from './CampoHora.jsx'
import LineaDelDia, { DuracionRapida } from './LineaDelDia.jsx'
import SeleccionarPaciente from './SeleccionarPaciente.jsx'
import {
  buscarCitasPorSede,
  crearCita,
  listarEspecialistas,
  obtenerAgendaEspecialista,
} from './api.js'
import {
  avisoDeCruce,
  citasQueSeCruzan,
  duracionLegible,
  fechaLarga,
  finDelDia,
  franjaHoraria,
  HORARIO_LEGIBLE,
  horaCorta,
  horaDeMinutos,
  horaLegible,
  horasLibres,
  turnosDe,
  hoyLocal,
  inicialesDe,
  inicioDelDia,
  minutosDelDia,
  nombreEspecialista,
  SIN_ASIGNAR,
} from './citas.js'
import SelectorConBusqueda from '../../shared/SelectorConBusqueda.jsx'
import { especialistasDeApoyo, origenDeApoyo } from './especialistasDeApoyo.js'
import { describirError } from './errores.js'
import './citas.css'
import { tonoAvatar } from '../../lib/avatar.js'

const ROL_ADMINISTRADOR = 'ADMINISTRADOR'
// Una hora salvo que el hueco de la Agenda traiga otra (reunion del 2026-10-08).
const DURACION_POR_DEFECTO = 60

/**
 * Como quedo la ultima cita pasada del paciente, si quedo mal (reunion del
 * 2026-09-04): No confirmada, No asistio o Cancelada. Nulo si no hay nada
 * que avisar. Es texto, no una regla: la decide Recepcion.
 */
function avisoDeUltimaCita(cita) {
  if (!cita) return null
  if (cita.estado === 'NO_ASISTIO') return { cita, texto: 'quedó como No asistió' }
  if (cita.estado === 'CANCELADO') return { cita, texto: 'quedó Cancelada' }
  if (cita.confirmacion === 'NO_CONFIRMADO') return { cita, texto: 'quedó No confirmada' }
  return null
}
// Un dia completo cabe de sobra: alcanza para contar las citas de cada
// especialista y comprobar solapamientos sin un endpoint dedicado.
const TAMANO_DIA = 200

/**
 * Alta de cita (RF-07; CU-07).
 *
 * Sin paciente, la cita queda Disponible: una franja abierta del especialista
 * que Recepción crea y luego asigna a un paciente. Con paciente, queda
 * Pendiente directamente. La duración no es fija: se introduce manualmente
 * (RB-24).
 *
 * El resumen de la derecha adelanta lo que va a validar el backend (RB-05,
 * ADR-084) para que el error no aparezca recien al enviar; el backend sigue
 * siendo quien decide de verdad.
 */
/** Fecha corta de un instante, para la sugerencia de proxima cita. */
function formatearDiaCorto(instante) {
  return new Date(instante).toLocaleDateString('es-PE', { dateStyle: 'medium' })
}

function sumarDiasA(instante, dias) {
  return new Date(new Date(instante).getTime() + dias * 86400000).toISOString()
}

export default function PaginaNuevaCita() {
  const { usuario, token } = useAuth()
  const navegar = useNavigate()
  const { avisar } = useAvisos()
  const [parametros] = useSearchParams()
  const idSedeInicial = parametros.get('idSede') ?? ''
  const idPacienteInicial = parametros.get('idPaciente') ?? ''
  const idCampo = useId()

  const esAdministrador = usuario.roles.includes(ROL_ADMINISTRADOR)
  // Un día pasado lo regularizan el Administrador y el Jefe de área en su sede (RB-35, ADR-123).
  const regularizaDiasPasados = esAdministracion(usuario)

  // Desde un hueco de la Agenda llegan ya el especialista, la fecha y la
  // hora, y la duracion que cabe en el hueco: Recepcion solo elige al
  // paciente y, si quiere, cambia la duracion.
  const [idSedeElegida, setIdSede] = useState(idSedeInicial)
  const [idEspecialista, setIdEspecialista] = useState(parametros.get('idEspecialista') ?? '')
  const [pacienteElegido, setPaciente] = useState(undefined)
  // El alta rapida abierta (2026-12-16): «Registrar cita» registra antes al paciente.
  const refAlta = useRef(null)
  const [altaAbierta, setAltaAbierta] = useState(false)
  const [fecha, setFecha] = useState(parametros.get('fecha') ?? hoyLocal)
  const [hora, setHora] = useState(parametros.get('hora') ?? '')
  const [duracionMinutos, setDuracionMinutos] = useState(
    Number(parametros.get('duracion')) || DURACION_POR_DEFECTO
  )
  const [motivo, setMotivo] = useState('')
  const [idProcedimientoPrevisto, setIdProcedimientoPrevisto] = useState('')
  // El paciente pidio a este especialista (2026-12-12); cambiar de especialista lo quita.
  const [solicitado, setSolicitado] = useState(false)
  const [error, setError] = useState(null)
  const [enviando, setEnviando] = useState(false)
  const [dialogo, confirmar] = useConfirmacion()

  // Si se llega desde la ficha de un paciente ("+ Nueva cita"), viene ya
  // elegido: no tendria sentido volver a buscarlo. Vale hasta que el usuario
  // elige o quita uno a mano.
  const pacienteInicial = useConsulta(
    (senal) => obtenerPaciente(idPacienteInicial, token, senal),
    [idPacienteInicial, token],
    { activa: Boolean(idPacienteInicial) }
  )
  const paciente =
    pacienteElegido === undefined ? pacienteInicial.datos : pacienteElegido

  const consultaSedes = useConsulta(
    (senal) => listarSedes(token, senal),
    [token],
    { activa: esAdministrador, traducir: describirError }
  )
  // Una sede desactivada conserva sus citas pero no recibe nuevas (ADR-111).
  const sedes = (esAdministrador ? (consultaSedes.datos ?? []) : usuario.sedes).filter(
    (sede) => sede.activa !== false
  )
  // Quien trabaja en una sola sede no la elige: se pone sola. El Administrador
  // y quien tiene varias la eligen (falla del 2026-12-14: Recepcion entraba
  // por «Nueva cita» sin sede y sin selector, y no veia especialistas).
  const eligeSede = esAdministrador || sedes.length > 1
  const idSede = idSedeElegida || (!eligeSede && sedes.length === 1 ? String(sedes[0].id) : '')

  const consultaEspecialistas = useConsulta(
    (senal) =>
      listarEspecialistas({ idSede }, token, senal)
        // Un especialista inactivo no recibe citas (ADR-094); el backend lo
        // rechaza igual, esto solo evita ofrecerlo.
        .then((datos) => datos.filter((uno) => uno.activo)),
    [idSede, token],
    { activa: Boolean(idSede) }
  )
  const deLaSede = consultaEspecialistas.datos ?? []

  // De apoyo (decision del 2026-12-14): especialistas de otra sede que vienen
  // a atender aqui. Se piden al marcar la casilla, o si llega elegido uno de
  // ellos (desde su columna en la agenda).
  const [verOtrasSedes, setVerOtrasSedes] = useState(false)
  const elegidoDeFuera =
    Boolean(idEspecialista) &&
    idEspecialista !== SIN_ASIGNAR.id &&
    consultaEspecialistas.datos != null &&
    !deLaSede.some((uno) => String(uno.id) === idEspecialista)
  const mostrarApoyo = verOtrasSedes || elegidoDeFuera
  const consultaApoyo = useConsulta(
    (senal) => listarEspecialistas({}, token, senal),
    [token],
    { activa: Boolean(idSede) && mostrarApoyo }
  )
  const deApoyo = mostrarApoyo ? especialistasDeApoyo(consultaApoyo.datos, deLaSede) : []
  const especialistas = [...deLaSede, ...deApoyo]

  // Procedimiento previsto (opcional, ADR-103): se guarda en la cita, propone
  // la duracion (RB-24) y el motivo, y la atencion lo precarga para que el
  // especialista lo confirme o cambie.
  const consultaProcedimientos = useConsulta(
    (senal) => listarProcedimientos({}, token, senal),
    [token],
    { activa: Boolean(idSede) }
  )
  // «Cualquier podologo» (decision del 2026-12-10): sin especialista, la toma quien la atiende.
  const sinAsignar = idEspecialista === SIN_ASIGNAR.id
  const especialistaElegido = especialistas.find((uno) => String(uno.id) === idEspecialista)
  // Sin asignar, vale cualquier procedimiento de alguien de la sede: la
  // especialidad se comprueba con quien registre la atencion.
  const especialidadesPosibles = sinAsignar
    ? especialistas.flatMap((uno) => uno.especialidades ?? [])
    : (especialistaElegido?.especialidades ?? [])
  const procedimientosPrevistos = (consultaProcedimientos.datos ?? []).filter((procedimiento) =>
    // RB-27 desde la reunion del 2026-09-04: basta con que compartan una especialidad.
    procedimiento.especialidades.some((especialidad) =>
      especialidadesPosibles.includes(especialidad.nombre)
    )
  )

  // Sugerencia de la ultima atencion del paciente (ADR-097): Recepcion la ve
  // al agendar; la fecha la decide ella.
  const historiaPaciente = useConsulta(
    (senal) => obtenerHistoriaClinica(paciente.id, token, senal),
    [paciente?.id, token],
    { activa: Boolean(paciente?.id) }
  )
  const sugerencia = historiaPaciente.datos?.atenciones?.find((atencion) => atencion.proximaCitaDias)

  // Aviso al registrar la proxima cita (reunion del 2026-09-04): si la ultima
  // cita que ya paso quedo No confirmada, No asistio o Cancelada.
  const avisoUltimaCita = avisoDeUltimaCita(historiaPaciente.datos?.ultimaCitaPasada)

  function alElegirProcedimientoPrevisto(valor) {
    setIdProcedimientoPrevisto(valor)
    const previsto = procedimientosPrevistos.find((uno) => String(uno.id) === valor)
    if (!previsto) return
    if (previsto.duracionSugeridaMinutos) setDuracionMinutos(previsto.duracionSugeridaMinutos)
    if (motivo.trim() === '') setMotivo(previsto.nombre)
  }

  // Citas del dia elegido en esa sede: de aca salen el recuento de cada
  // especialista y el aviso de solapamiento, sin pedir nada por especialista.
  const consultaCitas = useConsulta(
    (senal) =>
      buscarCitasPorSede(
        { idSede, desde: inicioDelDia(fecha), hasta: finDelDia(fecha), tamano: TAMANO_DIA },
        token,
        senal
      ),
    [idSede, fecha, token],
    { activa: Boolean(idSede && fecha) }
  )
  const citasDelDia = useMemo(
    () => consultaCitas.datos?.contenido ?? [],
    [consultaCitas.datos]
  )

  const sedeActual = sedes.find((sede) => String(sede.id) === String(idSede))

  const inicioIso = useMemo(() => {
    if (!fecha || !hora) return null
    const instante = new Date(`${fecha}T${hora}`)
    return Number.isNaN(instante.getTime()) ? null : instante.toISOString()
  }, [fecha, hora])

  const finIso = useMemo(() => {
    if (!inicioIso || !duracionMinutos) return null
    const fin = new Date(inicioIso).getTime() + Number(duracionMinutos) * 60000
    return new Date(fin).toISOString()
  }, [inicioIso, duracionMinutos])

  // Agenda del especialista ese dia en todas sus sedes (RB-05): de aca salen
  // las horas libres y el aviso de solapamiento. Las citas de esta sede se
  // toman de la consulta de la sede, que trae la confirmacion; las de otras
  // sedes llegan sin ella y cuentan como ocupadas, del lado prudente.
  const consultaAgenda = useConsulta(
    (senal) =>
      obtenerAgendaEspecialista(
        { idEspecialista, desde: inicioDelDia(fecha), hasta: finDelDia(fecha) },
        token,
        senal
      ),
    [idEspecialista, fecha, token],
    { activa: Boolean(idEspecialista && fecha && !sinAsignar) }
  )
  const citasDelEspecialista = useMemo(() => {
    // Una cita sin asignar no ocupa a nadie: no hay con que cruzarse.
    if (sinAsignar) return []
    const deLaSede = citasDelDia.filter((cita) => String(cita.especialista?.id) === idEspecialista)
    const yaEstan = new Set(deLaSede.map((cita) => cita.id))
    const deOtrasSedes = (consultaAgenda.datos?.citas ?? []).filter((cita) => !yaEstan.has(cita.id))
    return [...deLaSede, ...deOtrasSedes]
  }, [citasDelDia, consultaAgenda.datos, idEspecialista, sinAsignar])

  const cruces = useMemo(() => {
    if (!idEspecialista || !inicioIso || !finIso) return []
    return citasQueSeCruzan(citasDelEspecialista, inicioIso, finIso)
  }, [citasDelEspecialista, idEspecialista, inicioIso, finIso])
  const seCruza = cruces.length > 0

  // Hoy no se proponen horas que ya pasaron; escribirlas a mano sigue valiendo.
  const desdeMinuto = fecha === hoyLocal() ? minutosDelDia(new Date().toISOString()) : 0
  // Biomecanica agenda en turnos fijos de 40 minutos desde las 8:20 (2026-12-17).
  const turnos = turnosDe(especialistaElegido)
  const libres = horasLibres(citasDelEspecialista, duracionMinutos, franjaHoraria([]), desdeMinuto, undefined, turnos)
  // Sin horas porque ya paso el horario de hoy, no porque este lleno: el aviso
  // lo dice distinto (consulta del 2026-12-12).
  const sinTiempoHoy =
    desdeMinuto > 0 && horasLibres([], duracionMinutos, franjaHoraria([]), desdeMinuto, undefined, turnos).length === 0

  function citasDe(idEsp) {
    return citasDelDia.filter(
      (cita) => cita.especialista?.id === idEsp && cita.estado !== 'DISPONIBLE'
    ).length
  }

  // Sin asignar solo se agenda con paciente: una franja libre es de alguien.
  const puedeCrear = Boolean(
    idSede && idEspecialista && inicioIso && duracionMinutos && (!sinAsignar || paciente || altaAbierta)
  )
  const especialistaDelResumen = sinAsignar
    ? SIN_ASIGNAR
    : especialistas.find((e) => String(e.id) === idEspecialista)

  // Pasos: guian el orden sin obligarlo. Todo el formulario sigue a la vista
  // y cada paso lleva a su seccion.
  const pasos = [
    eligeSede && {
      clave: 'sede',
      titulo: 'Sede',
      hecho: Boolean(idSede),
      detalle: sedeActual?.nombre ?? 'Por elegir',
    },
    {
      clave: 'paciente',
      titulo: 'Paciente',
      hecho: Boolean(paciente),
      opcional: true,
      detalle: paciente
        ? [paciente.nombres, paciente.apellidos].filter(Boolean).join(' ')
        : 'Opcional',
    },
    {
      clave: 'especialista',
      titulo: 'Especialista',
      hecho: Boolean(idEspecialista),
      detalle: especialistaDelResumen ? nombreEspecialista(especialistaDelResumen) : 'Por elegir',
    },
    {
      clave: 'horario',
      titulo: 'Fecha y hora',
      hecho: Boolean(inicioIso && duracionMinutos),
      detalle: inicioIso ? cuandoCorto(inicioIso) : 'Por elegir',
    },
    {
      clave: 'confirmar',
      titulo: 'Confirmar',
      hecho: false,
      detalle: puedeCrear ? 'Listo para crear' : 'Falta completar',
    },
  ].filter(Boolean)
  const actual = pasos.find((paso) => !paso.hecho && !paso.opcional)?.clave

  function irAlPaso(clave) {
    const seccion = document.getElementById(`${idCampo}-${clave}`)
    seccion?.scrollIntoView?.({ behavior: 'smooth', block: 'start' })
    seccion?.querySelector('h2')?.focus({ preventScroll: true })
  }

  async function alEnviar(evento) {
    evento.preventDefault()
    if (!(idSede && idEspecialista && inicioIso && duracionMinutos)) {
      setError({ mensaje: 'Completa la sede, el especialista, la fecha, la hora y la duración.', detalles: [] })
      return
    }

    // Paciente nuevo a medio registrar (queja de la clinica del 2026-12-16):
    // antes la cita salia Libre. Ahora se registra primero y queda en la cita.
    let elegido = paciente
    if (!elegido && refAlta.current) {
      setError(null)
      elegido = await refAlta.current.registrar()
      if (!elegido) {
        irAlPaso('paciente')
        return
      }
    }

    if (sinAsignar && !elegido) {
      setError({
        mensaje: 'Una cita sin asignar necesita paciente: una franja libre es de un especialista.',
        detalles: [],
      })
      return
    }

    // Horario ocupado: se registra igual solo si lo confirman (2026-12-15).
    if (seCruza && !(await confirmarCruce(cruces))) return
    await crear(seCruza, elegido)
  }

  async function crear(permitirCruce, elegido = paciente) {
    setError(null)
    setEnviando(true)
    try {
      const creada = await crearCita(
        {
          idSede: Number(idSede),
          idEspecialista: sinAsignar ? null : Number(idEspecialista),
          idPaciente: elegido?.id ?? null,
          fechaHoraInicio: inicioIso,
          duracionMinutos: Number(duracionMinutos),
          motivo: motivo.trim() || null,
          idProcedimientoPrevisto: idProcedimientoPrevisto ? Number(idProcedimientoPrevisto) : null,
          especialistaSolicitado: !sinAsignar && solicitado,
          permitirCruce,
        },
        token
      )
      // Se registra la cita, no la atencion: de vuelta a la agenda, en el dia
      // de la cita, con la cita resaltada.
      avisar('Cita agendada')
      navegar(`/citas?idSede=${idSede}&fecha=${fecha}&resaltar=${creada.id}`, { replace: true })
    } catch (causa) {
      // Otra cita entro mientras se llenaba el formulario: el mismo aviso.
      if (causa?.codigo === 'cita_superpuesta' && !permitirCruce) {
        setEnviando(false)
        if (await confirmarCruce([])) await crear(true, elegido)
        return
      }
      setError(describirError(causa))
    } finally {
      setEnviando(false)
    }
  }

  async function confirmarCruce(conQuien) {
    const seguir = await confirmar(avisoDeCruce(especialistaDelResumen, conQuien))
    // Despues de que el dialogo devuelva el foco al boton: lleva a elegir otra hora.
    if (!seguir) setTimeout(() => irAlPaso('horario'), 0)
    return seguir
  }

  return (
    <div className="pagina citas">
      <header className="pagina__encabezado">
        <Link className="citas__volver" to="/citas">
          ← Citas y agenda
        </Link>
        <h1 className="pagina__titulo">Nueva cita</h1>
        <p className="pagina__subtitulo">
          {sedeActual ? `${sedeActual.codigo} · ${sedeActual.nombre}` : 'Elige una sede'}
          {fecha ? ` · ${fechaLarga(fecha)}` : ''}
        </p>
      </header>

      <form className="citas__formulario" onSubmit={alEnviar} noValidate>
        {(error ?? consultaSedes.error) && (
          <Alerta titulo="No se pudo crear la cita" {...(error ?? consultaSedes.error)} />
        )}

        <ol className="pasos" aria-label="Pasos para agendar">
          {pasos.map((paso, indice) => {
            const estado = paso.hecho ? 'hecho' : paso.clave === actual ? 'actual' : 'pendiente'
            return (
              <li
                key={paso.clave}
                className={`pasos__paso pasos__paso--${estado}`}
                aria-current={estado === 'actual' ? 'step' : undefined}
              >
                <button
                  type="button"
                  className="pasos__boton"
                  aria-labelledby={`${idCampo}-paso-${paso.clave}`}
                  aria-describedby={`${idCampo}-paso-${paso.clave}-detalle`}
                  onClick={() => irAlPaso(paso.clave)}
                >
                  <span className="pasos__marca" aria-hidden="true">
                    {paso.hecho ? <Icono nombre="verificado" tamano={18} /> : indice + 1}
                  </span>
                  <span className="pasos__textos">
                    <span className="pasos__titulo" id={`${idCampo}-paso-${paso.clave}`}>
                      {paso.titulo}
                      {paso.hecho && <span className="solo-lectores">, completado</span>}
                    </span>
                    <span className="pasos__detalle" id={`${idCampo}-paso-${paso.clave}-detalle`}>
                      {paso.detalle}
                    </span>
                  </span>
                </button>
              </li>
            )
          })}
        </ol>

        <div className="area">
          <div className="citas__nueva-principal">
            {eligeSede && (
              <section className="tarjeta citas__seccion" id={`${idCampo}-sede`}>
                <h2 className="tarjeta__titulo" tabIndex={-1}>Sede</h2>
                <select
                  className="campo__control"
                  aria-label="Sede"
                  value={idSede}
                  disabled={enviando}
                  onChange={(evento) => {
                    setIdSede(evento.target.value)
                    setIdEspecialista('')
                  }}
                >
                  <option value="">Elige una sede</option>
                  {sedes.map((sede) => (
                    <option key={sede.id} value={sede.id}>
                      {sede.codigo} · {sede.nombre}
                    </option>
                  ))}
                </select>
              </section>
            )}

            <section className="tarjeta citas__seccion" id={`${idCampo}-paciente`}>
              <h2 className="tarjeta__titulo" tabIndex={-1}>Paciente</h2>
              <SeleccionarPaciente
                token={token}
                paciente={paciente}
                permitirAlta
                idSede={idSede}
                alElegir={setPaciente}
                refAlta={refAlta}
                alCambiarAlta={setAltaAbierta}
              />
              <p className="campo__ayuda">
                La cita puede quedar sin paciente: se crea como{' '}
                <strong>Disponible</strong> y se asigna después.
              </p>
              {/* Avisos al elegir al paciente (reunion del 2026-09-04): la marca de
                  problematico y las inasistencias recurrentes (RB-13, umbral
                  de Parámetros). Informan; la cita se puede crear igual. */}
              {paciente?.problematico && (
                <div className="alerta alerta--aviso citas__aviso-paciente" role="note">
                  <Icono nombre="alerta" className="alerta__icono" tamano={18} />
                  <p>
                    <strong>Paciente problemático.</strong> {paciente.motivoProblematico}
                  </p>
                </div>
              )}
              {avisoUltimaCita && (
                <div className="alerta alerta--aviso citas__aviso-paciente" role="note">
                  <Icono nombre="alerta" className="alerta__icono" tamano={18} />
                  <p>
                    <strong>Su última cita</strong> ({formatearDiaCorto(avisoUltimaCita.cita.fechaHoraInicio)}){' '}
                    {avisoUltimaCita.texto}.
                  </p>
                </div>
              )}
              {historiaPaciente.datos?.inasistenciasRecurrentes && (
                <div className="alerta alerta--aviso citas__aviso-paciente" role="note">
                  <Icono nombre="alerta" className="alerta__icono" tamano={18} />
                  <p>
                    <strong>Inasistencias recurrentes:</strong> acumula{' '}
                    {historiaPaciente.datos.inasistenciasRecientes} en{' '}
                    {historiaPaciente.datos.mesesInasistencias} meses.
                  </p>
                </div>
              )}
              {sugerencia && (
                <p className="campo__ayuda citas__sugerencia">
                  La última atención ({formatearDiaCorto(sugerencia.fechaCita)}) sugirió volver
                  en {sugerencia.proximaCitaDias} días: hacia el{' '}
                  {formatearDiaCorto(sumarDiasA(sugerencia.fechaCita, sugerencia.proximaCitaDias))}.
                </p>
              )}
            </section>

            <section className="tarjeta citas__seccion" id={`${idCampo}-especialista`}>
              <h2 className="tarjeta__titulo" tabIndex={-1}>Especialista</h2>
              {idSede && especialistas.length === 0 && (
                <p className="campo__ayuda">
                  Ningún especialista trabaja en esta sede.
                </p>
              )}
              {!idSede && (
                <p className="campo__ayuda">Elige una sede para ver sus especialistas.</p>
              )}
              {especialistas.length > 0 && (
                <>
                  <div className="citas__especialistas-tarjetas">
                    {especialistas.map((especialista) => {
                      const activa = idEspecialista === String(especialista.id)
                      const total = citasDe(especialista.id)
                      return (
                        <button
                          key={especialista.id}
                          type="button"
                          className={`citas__especialista-tarjeta ${activa ? 'citas__especialista-tarjeta--activa' : ''}`}
                          disabled={enviando}
                          onClick={() => {
                            if (idEspecialista !== String(especialista.id)) setSolicitado(false)
                            setIdEspecialista(String(especialista.id))
                            setIdProcedimientoPrevisto('')
                            // Su turno dura 40 minutos (Biomecanica, 2026-12-17).
                            const turnosDelElegido = turnosDe(especialista)
                            if (turnosDelElegido) setDuracionMinutos(turnosDelElegido.minutos)
                          }}
                        >
                          <span
                            className={`avatar avatar--sm ${tonoAvatar(nombreEspecialista(especialista))}`}
                            aria-hidden="true"
                          >
                            {inicialesDe(nombreEspecialista(especialista))}
                          </span>
                          <span className="citas__especialista-info">
                            <span className="citas__especialista-nombre">
                              {nombreEspecialista(especialista)}
                            </span>
                            <span className="citas__especialista-detalle">
                              {deApoyo.includes(especialista) && `${origenDeApoyo(especialista)} · `}
                              {especialista.especialidades?.join(' · ') || 'Sin especialidad'}
                              {' · '}
                              {total} {total === 1 ? 'cita' : 'citas'}
                            </span>
                          </span>
                          {activa && (
                            <Icono
                              nombre="verificado"
                              className="citas__especialista-check"
                              tamano={20}
                            />
                          )}
                        </button>
                      )
                    })}
                    <button
                      type="button"
                      className={`citas__especialista-tarjeta ${sinAsignar ? 'citas__especialista-tarjeta--activa' : ''}`}
                      disabled={enviando}
                      onClick={() => {
                        setIdEspecialista(SIN_ASIGNAR.id)
                        setIdProcedimientoPrevisto('')
                        setSolicitado(false)
                      }}
                    >
                      <span className="avatar avatar--sm citas__avatar-sin-asignar" aria-hidden="true">
                        ?
                      </span>
                      <span className="citas__especialista-info">
                        <span className="citas__especialista-nombre">Cualquier podólogo</span>
                        <span className="citas__especialista-detalle">
                          Sin asignar: la toma el que quede libre
                        </span>
                      </span>
                      {sinAsignar && (
                        <Icono nombre="verificado" className="citas__especialista-check" tamano={20} />
                      )}
                    </button>
                  </div>
                  {especialistaElegido && (
                    <label className="casilla citas__solicitado">
                      <input
                        type="checkbox"
                        checked={solicitado}
                        disabled={enviando}
                        onChange={(evento) => setSolicitado(evento.target.checked)}
                      />
                      <Icono nombre="pies" tamano={18} />
                      El paciente pidió a {nombreEspecialista(especialistaElegido)}
                    </label>
                  )}
                  {sinAsignar && !paciente && (
                    <p className="campo__error">
                      Una cita sin asignar necesita paciente: elige uno arriba.
                    </p>
                  )}
                  <label className="casilla">
                    <input
                      type="checkbox"
                      checked={mostrarApoyo}
                      disabled={enviando || elegidoDeFuera}
                      onChange={(evento) => setVerOtrasSedes(evento.target.checked)}
                    />
                    Ver especialistas de otras sedes (vienen de apoyo)
                  </label>
                  {mostrarApoyo && consultaApoyo.cargando && (
                    <p className="campo__ayuda">Buscando especialistas de otras sedes…</p>
                  )}
                  {!mostrarApoyo && (
                    <p className="campo__ayuda">
                      Aparecen los especialistas asignados
                      {sedeActual ? ` a la sede ${sedeActual.nombre}.` : ' a esta sede.'} Si alguien
                      viene de apoyo de otra sede, marca la casilla.
                    </p>
                  )}
                </>
              )}
            </section>

            <section className="tarjeta citas__seccion" id={`${idCampo}-horario`}>
              <h2 className="tarjeta__titulo" tabIndex={-1}>Fecha y duración</h2>
              <div className="citas__campos">
                <div className="campo">
                  <label className="campo__etiqueta" htmlFor={`${idCampo}-fecha`}>
                    Fecha
                  </label>
                  <input
                    id={`${idCampo}-fecha`}
                    className="campo__control"
                    type="date"
                    min={regularizaDiasPasados ? undefined : hoyLocal()}
                    value={fecha}
                    disabled={enviando}
                    onChange={(evento) => setFecha(evento.target.value)}
                  />
                  {!regularizaDiasPasados && (
                    <p className="campo__ayuda">
                      Hoy, a cualquier hora, o un día futuro. Una cita de un día anterior solo la
                      registra Administración.
                    </p>
                  )}
                </div>

                <div className="campo">
                  <label className="campo__etiqueta" htmlFor={`${idCampo}-hora`}>
                    Hora de inicio
                  </label>
                  <CampoHora
                    id={`${idCampo}-hora`}
                    valor={hora}
                    citas={citasDelEspecialista}
                    duracion={duracionMinutos}
                    esHoy={fecha === hoyLocal()}
                    deshabilitado={enviando}
                    alCambiar={setHora}
                  />
                </div>

                {idEspecialista && procedimientosPrevistos.length > 0 && (
                  <div className="campo">
                    <label className="campo__etiqueta" htmlFor={`${idCampo}-procedimiento`}>
                      Procedimiento previsto <span className="etiqueta">Opcional</span>
                    </label>
                    {/* Se filtra escribiendo (pedido de la clinica del 2026-12-14). */}
                    <SelectorConBusqueda
                      id={`${idCampo}-procedimiento`}
                      valor={idProcedimientoPrevisto}
                      deshabilitado={enviando}
                      alCambiar={alElegirProcedimientoPrevisto}
                      opciones={procedimientosPrevistos.map((procedimiento) => ({
                        valor: procedimiento.id,
                        etiqueta: procedimiento.nombre,
                        detalle: procedimiento.duracionSugeridaMinutos
                          ? `${procedimiento.duracionSugeridaMinutos} min`
                          : null,
                      }))}
                    />
                  </div>
                )}
                <div className="campo">
                  <label className="campo__etiqueta" htmlFor={`${idCampo}-duracion`}>
                    Duración (minutos)
                  </label>
                  <input
                    id={`${idCampo}-duracion`}
                    className="campo__control"
                    type="number"
                    min="1"
                    value={duracionMinutos}
                    disabled={enviando}
                    onChange={(evento) => setDuracionMinutos(evento.target.value)}
                  />
                  <DuracionRapida valor={duracionMinutos} deshabilitado={enviando} alElegir={setDuracionMinutos} />
                </div>
              </div>
              {finIso && (
                <p className="campo__ayuda citas__termina">
                  Termina a las {horaCorta(finIso)}.
                </p>
              )}

              {(idEspecialista || sinAsignar) && fecha && (
                <LineaDelDia
                  citas={citasDelEspecialista}
                  hora={hora}
                  duracion={duracionMinutos}
                  esHoy={fecha === hoyLocal()}
                  deshabilitado={enviando}
                  alElegir={setHora}
                />
              )}

              {especialistaDelResumen && fecha && (
                <HorasLibres
                  id={`${idCampo}-libres`}
                  especialista={nombreEspecialista(especialistaDelResumen)}
                  duracion={Number(duracionMinutos)}
                  libres={libres}
                  sinTiempoHoy={sinTiempoHoy}
                  cargando={!consultaAgenda.datos && !consultaAgenda.error}
                  hora={hora}
                  deshabilitado={enviando}
                  alElegir={setHora}
                />
              )}

              <div className="campo">
                <label className="campo__etiqueta" htmlFor={`${idCampo}-motivo`}>
                  Motivo de la consulta <span className="etiqueta">Opcional</span>
                </label>
                <input
                  id={`${idCampo}-motivo`}
                  className="campo__control"
                  type="text"
                  placeholder="Ej. Control post-quirúrgico"
                  value={motivo}
                  disabled={enviando}
                  onChange={(evento) => setMotivo(evento.target.value)}
                />
              </div>
            </section>
          </div>

          <aside className="panel">
            <section className="tarjeta citas__seccion" id={`${idCampo}-confirmar`}>
              <h2 className="tarjeta__titulo" tabIndex={-1}>Resumen</h2>
              <dl className="lista-datos">
                <div>
                  <dt>Cuándo</dt>
                  <dd>{inicioIso ? cuandoCorto(inicioIso) : '—'}</dd>
                </div>
                <div>
                  <dt>Duración</dt>
                  <dd>{duracionMinutos ? `${duracionMinutos} min` : '—'}</dd>
                </div>
                <div>
                  <dt>Con</dt>
                  <dd>
                    {especialistaDelResumen ? nombreEspecialista(especialistaDelResumen) : '—'}
                  </dd>
                </div>
                <div>
                  <dt>Estado inicial</dt>
                  <dd className="citas__resumen-estado">
                    <span className={`etiqueta ${paciente ? 'etiqueta--primaria' : ''}`}>
                      {paciente ? 'Pendiente' : 'Disponible'}
                    </span>
                  </dd>
                </div>
              </dl>

              {sinAsignar && inicioIso && (
                <ul className="citas__resumen-checklist">
                  <li>
                    <Icono nombre="verificado" className="citas__ok-icono" tamano={16} />
                    No ocupa a nadie: la toma el podólogo que registre la atención
                  </li>
                </ul>
              )}
              {idEspecialista && !sinAsignar && inicioIso && (
                <ul className="citas__resumen-checklist">
                  <li>
                    <Icono nombre="verificado" className="citas__ok-icono" tamano={16} />
                    {deApoyo.some((uno) => String(uno.id) === idEspecialista)
                      ? 'Viene de apoyo de otra sede'
                      : 'El especialista trabaja en esta sede'}
                  </li>
                  <li>
                    <Icono
                      nombre={seCruza ? 'alerta' : 'verificado'}
                      className={seCruza ? 'citas__aviso-icono' : 'citas__ok-icono'}
                      tamano={16}
                    />
                    {seCruza
                      ? 'Se cruza con otra cita suya'
                      : 'No se cruza con otra cita suya'}
                  </li>
                </ul>
              )}
            </section>

            <section className="tarjeta citas__resumen-ayuda">
              <Icono nombre="reloj" tamano={16} />
              <p>
                Elige 15, 30, 45 o 60 minutos, o escribe la duración que
                necesite la cita.
              </p>
            </section>
          </aside>
        </div>

        {/* Barra fija abajo (pedido de la clinica del 2026-12-14): el boton
            acompana mientras se baja por el formulario, sin subir a buscarlo. */}
        <div className="citas__barra-crear">
          <p className="citas__barra-crear-resumen">
            {[
              inicioIso ? cuandoCorto(inicioIso) : 'Falta la hora',
              duracionMinutos ? `${duracionMinutos} min` : null,
              especialistaDelResumen ? nombreEspecialista(especialistaDelResumen) : 'Falta el especialista',
            ]
              .filter(Boolean)
              .join(' · ')}
          </p>
          <button
            aria-busy={enviando || undefined}
            type="submit"
            className="boton"
            disabled={!puedeCrear || enviando}
          >
            {enviando ? 'Creando…' : 'Crear cita'}
          </button>
        </div>
      </form>
      {dialogo}
    </div>
  )
}

/** La media tarde empieza a la una: separa la lista de horas en dos filas. */
const MINUTO_TARDE = 13 * 60

/**
 * Horas de inicio libres del especialista para la duracion elegida, en
 * botones: pulsar una la pone en «Hora de inicio». Es un atajo; la hora se
 * puede seguir escribiendo a mano.
 */
function HorasLibres({ id, especialista, duracion, libres, sinTiempoHoy, cargando, hora, deshabilitado, alElegir }) {
  const grupos = [
    { titulo: 'Mañana', horas: libres.filter((minuto) => minuto < MINUTO_TARDE) },
    { titulo: 'Tarde', horas: libres.filter((minuto) => minuto >= MINUTO_TARDE) },
  ].filter((grupo) => grupo.horas.length > 0)

  return (
    <div className="horas-libres" role="group" aria-labelledby={id}>
      <p className="horas-libres__titulo" id={id}>
        <Icono nombre="reloj" tamano={16} />
        Horas libres de {especialista}
        {duracion > 0 && <span className="etiqueta">{duracionLegible(duracion)}</span>}
      </p>
      {cargando ? (
        <p className="campo__ayuda">Buscando sus horas libres…</p>
      ) : grupos.length === 0 && sinTiempoHoy ? (
        <p className="campo__ayuda">
          Ya pasó el horario de hoy ({HORARIO_LEGIBLE}): elige otro día. Si hace falta, la hora se
          puede escribir a mano.
        </p>
      ) : grupos.length === 0 ? (
        <p className="campo__ayuda">
          No le queda un espacio de esa duración en el horario ({HORARIO_LEGIBLE}). Puedes escribir otra
          hora o acortar la duración.
        </p>
      ) : (
        grupos.map((grupo) => (
          <div className="horas-libres__grupo" key={grupo.titulo}>
            <span className="horas-libres__momento">{grupo.titulo}</span>
            <div className="horas-libres__lista">
              {grupo.horas.map((minuto) => {
                const valor = horaDeMinutos(minuto)
                return (
                  <button
                    key={minuto}
                    type="button"
                    className="horas-libres__hora"
                    aria-pressed={hora === valor}
                    disabled={deshabilitado}
                    onClick={() => alElegir(valor)}
                  >
                    {horaLegible(minuto)}
                  </button>
                )
              })}
            </div>
          </div>
        ))
      )}
    </div>
  )
}

/** «30 ago, 15:30», para el Resumen. */
function cuandoCorto(iso) {
  const fecha = new Date(iso)
  const texto = fecha.toLocaleDateString('es-PE', { day: 'numeric', month: 'short' })
  return `${texto}, ${horaCorta(iso)}`
}
