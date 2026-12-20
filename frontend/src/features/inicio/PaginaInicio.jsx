import { useEffect, useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import { useConsulta } from '../../lib/useConsulta.js'
import { tonoAvatar } from '../../lib/avatar.js'
import Alerta from '../../shared/Alerta.jsx'
import EstadoVacio from '../../shared/EstadoVacio.jsx'
import EtiquetaNuevo from '../../shared/EtiquetaNuevo.jsx'
import Icono from '../../shared/Icono.jsx'
import { useCifraAnimada } from '../../shared/useCifraAnimada.js'
import { saludoPara } from '../auth/acceso.js'
import { puedeGestionarCitas } from '../auth/roles.js'
import { useAuth } from '../auth/useAuth.js'
import { PanelAvisos, PanelDia } from '../citas/PaginaAgenda.jsx'
import {
  buscarCitasPorSede,
  buscarCitasPropias,
  listarEspecialistas,
  obtenerAvisosDelDia,
  obtenerResumenDelDia,
  obtenerResumenPropioDelDia,
} from '../citas/api.js'
import {
  citaEnConsulta,
  fechaCompleta,
  finDelDia,
  horaCorta,
  hoyLocal,
  inicialesDe,
  inicioDelDia,
  nombreEspecialista,
  proximasPendientes,
  quienDeLaCita,
  sumarDias,
} from '../citas/citas.js'
import { describirError } from '../citas/errores.js'
import { listarSedes } from '../pacientes/api.js'
import '../citas/citas.css'
import { AnilloProgreso, GraficoSemana, Huellas } from './Graficos.jsx'
import './inicio.css'

const ROL_ADMINISTRADOR = 'ADMINISTRADOR'
const ROL_ESPECIALISTA = 'ESPECIALISTA'
const ROL_CAJA = 'CAJA'

// Un dia completo cabe de sobra (igual que en la Agenda): alcanza para
// "Proximas citas" sin necesitar un segundo endpoint paginado.
const TAMANO_DIA = 200

const ACCESOS_RAPIDOS = [
  {
    to: '/pacientes/nuevo',
    icono: 'pacientes',
    titulo: 'Registrar paciente',
    detalle: 'Alta con código por sede',
  },
  {
    to: '/pacientes',
    icono: 'historia',
    titulo: 'Buscar historia clínica',
    detalle: 'Por código, DNI, nombre o celular',
  },
  {
    to: '/pacientes',
    icono: 'documentos',
    titulo: 'Subir documento',
    detalle: 'Desde la historia clínica del paciente',
  },
]

function saludo() {
  return saludoPara(new Date().getHours())
}

/**
 * Citas con paciente de un resumen (RB-09): Pendientes, Atendidas y No
 * asistio. Las Libres y las Canceladas no son citas que atender; es la base
 * del anillo de avance y del grafico de la semana.
 */
function citasDelResumen(resumen) {
  const total = (estado) =>
    resumen?.porEstado.find((fila) => fila.estado === estado)?.total ?? 0
  return {
    total: total('PENDIENTE') + total('ATENDIDO') + total('NO_ASISTIO'),
    atendidas: total('ATENDIDO'),
  }
}

/** Lunes a domingo de la semana de `hoy`, como fechas `YYYY-MM-DD`. */
function diasDeLaSemana(hoy) {
  const diaSemana = new Date(`${hoy}T12:00:00`).getDay()
  const lunes = sumarDias(hoy, -((diaSemana + 6) % 7))
  return Array.from({ length: 7 }, (_, indice) => sumarDias(lunes, indice))
}

/**
 * Las citas de cada dia de la semana, con el mismo resumen del turno pedido
 * dia a dia: siete consultas pequeñas en lugar de un endpoint nuevo. Es un
 * complemento: si falla, el grafico no se muestra y el resto sigue.
 */
function useSemana(hoy, pedirResumen, dependencias, activa = true) {
  const consulta = useConsulta(
    (senal) =>
      Promise.all(
        diasDeLaSemana(hoy).map((fecha) =>
          pedirResumen(
            { desde: inicioDelDia(fecha), hasta: finDelDia(fecha) },
            senal
          ).then((resumen) => ({ fecha, ...citasDelResumen(resumen) }))
        )
      ),
    [hoy, ...dependencias],
    { activa }
  )
  return consulta.datos
}

/**
 * Bienvenida del turno: saludo, fecha, una frase con el avance del dia y el
 * anillo de citas atendidas, sobre una banda de color con huellas.
 */
function Bienvenida({ usuario, subtitulo, resumen, citas, ahora, children }) {
  const { total, atendidas } = citasDelResumen(resumen)
  const siguiente = proximasPendientes(citas, ahora)[0] ?? null
  let frase = null
  if (resumen) {
    frase =
      total === 0
        ? 'Hoy no hay citas agendadas.'
        : `Llevas ${atendidas} de ${total} ${total === 1 ? 'cita programada' : 'citas programadas'}.`
    if (siguiente) {
      frase += ` La siguiente es a las ${horaCorta(siguiente.fechaHoraInicio)} con ${quienDeLaCita(siguiente)}.`
    }
  }

  return (
    <header className="bienvenida">
      <Huellas className="bienvenida__huellas" />
      <div className="bienvenida__texto">
        <h1 className="bienvenida__titulo">
          {saludo()}, {primerNombre(usuario.nombre)}
        </h1>
        <p className="bienvenida__fecha">{subtitulo}</p>
        {frase && <p className="bienvenida__frase">{frase}</p>}
        {children && <div className="bienvenida__acciones">{children}</div>}
      </div>
      {resumen && <AnilloProgreso hechas={atendidas} total={total} />}
    </header>
  )
}

/** Citas de la semana en barras, con hoy resaltado. */
function PanelSemana({ dias, hoy }) {
  if (!dias) return null
  const total = dias.reduce((suma, dia) => suma + dia.total, 0)
  return (
    <section className="tarjeta">
      <div className="inicio__panel-titulo">
        <h2 className="tarjeta__titulo">Esta semana</h2>
        <span className="inicio__cita-meta">
          {total} {total === 1 ? 'cita' : 'citas'} · sin libres ni canceladas
        </span>
      </div>
      <GraficoSemana dias={dias} hoy={hoy} />
    </section>
  )
}

function primerNombre(nombreCompleto) {
  return nombreCompleto?.split(' ')[0] ?? nombreCompleto
}

/**
 * Instante actual, refrescado cada minuto: las cifras "hasta las..." y
 * "la siguiente a las..." no deben quedar congeladas mientras la pantalla
 * sigue abierta. Misma idea que en la Agenda (`PaginaAgenda.jsx`).
 */
function useAhora() {
  const [ahora, setAhora] = useState(() => Date.now())
  useEffect(() => {
    const reloj = setInterval(() => setAhora(Date.now()), 60000)
    return () => clearInterval(reloj)
  }, [])
  return ahora
}

/**
 * Inicio (mockup "Inicio · panel del turno").
 *
 * Recepción y Administración gestionan la agenda (RB-25): ven el turno de su
 * sede -- cifras del día, próximas citas, accesos rápidos y avisos (RB-13) --
 * con selector de sede si son Administrador, igual que en Agenda. El
 * Especialista ve la misma estructura de cifras y próximas citas, pero de sus
 * propias citas (RB-25, ADR-041): sin selector de sede ni "Nueva cita" (no la
 * crea), y sin accesos rápidos ni avisos, que son tareas de gestión. Caja
 * (decisiones del equipo del 2026-09-13, punto 14; ADR-117) consulta: ve las
 * mismas cifras y el turno de su sede, sin "Nueva cita", accesos rápidos
 * (registrar paciente, historia clínica, documentos: fuera de su alcance) ni
 * avisos, que son tareas de gestión.
 */
export default function PaginaInicio() {
  const { usuario } = useAuth()
  // El Jefe de área gestiona su sede como el Administrador (ADR-123).
  const gestionaAgenda = puedeGestionarCitas(usuario)
  const esEspecialista = usuario.roles.includes(ROL_ESPECIALISTA)
  const esCaja = usuario.roles.includes(ROL_CAJA)

  if (gestionaAgenda) return <VistaTurno />
  if (esCaja) return <VistaTurno soloLectura />
  if (esEspecialista) return <VistaPropia />

  return (
    <div className="pagina inicio">
      <header className="pagina__encabezado">
        <p className="etiqueta etiqueta--primaria">Sesión iniciada</p>
        <h1 className="pagina__titulo">{usuario.nombre}</h1>
        <p className="pagina__subtitulo">
          Tu usuario aún no tiene roles asignados. Avisa a Administración.
        </p>
      </header>
    </div>
  )
}

/** Una cifra del turno: sube hasta su valor al llegar o cambiar (useCifraAnimada). */
function Cifra({ valor }) {
  const mostrada = useCifraAnimada(valor)
  return <p className="indicador__cifra">{mostrada ?? '…'}</p>
}

/** Las cuatro cifras del turno, a partir del resumen (RB-09) y las citas ya cargadas. */
function TarjetasCifras({ resumen, citas, ahora, detalleCitasHoy }) {
  // Un estado sin ninguna cita hoy no aparece en `porEstado` (el backend no
  // rellena ceros): con el resumen ya cargado eso es 0, no "todavia sin
  // datos". Solo antes de que llegue la respuesta la cifra es null (el "…").
  const cifra = (estado) =>
    resumen
      ? (resumen.porEstado.find((fila) => fila.estado === estado)?.total ?? 0)
      : null
  const totalHoy = resumen
    ? resumen.porEstado.reduce((acumulado, fila) => acumulado + fila.total, 0)
    : null
  const atendidas = cifra('ATENDIDO')
  const porAtender = cifra('PENDIENTE')
  const noAsistio = cifra('NO_ASISTIO')
  const siguiente = proximasPendientes(citas, ahora)[0] ?? null

  return (
    <div className="inicio__indicadores">
      <div className="indicador">
        <div>
          <Cifra valor={totalHoy} />
          <p className="indicador__etiqueta">Citas de hoy</p>
          {detalleCitasHoy && (
            <p className="indicador__detalle">{detalleCitasHoy}</p>
          )}
        </div>
        <span
          className="indicador__icono indicador__icono--primario"
          aria-hidden="true"
        >
          <Icono nombre="citas" tamano={20} />
        </span>
      </div>

      <div className="indicador">
        <div>
          <Cifra valor={atendidas} />
          <p className="indicador__etiqueta">Atendidas</p>
          <p className="indicador__detalle">hasta las {horaCorta(ahora)}</p>
        </div>
        <span
          className="indicador__icono indicador__icono--exito"
          aria-hidden="true"
        >
          <Icono nombre="verificado" tamano={20} />
        </span>
      </div>

      <div className="indicador">
        <div>
          <Cifra valor={porAtender} />
          <p className="indicador__etiqueta">Por atender</p>
          {siguiente && (
            <p className="indicador__detalle">
              la siguiente a las {horaCorta(siguiente.fechaHoraInicio)}
            </p>
          )}
        </div>
        <span
          className="indicador__icono indicador__icono--aviso"
          aria-hidden="true"
        >
          <Icono nombre="reloj" tamano={20} />
        </span>
      </div>

      <div className="indicador">
        <div>
          <Cifra valor={noAsistio} />
          <p className="indicador__etiqueta">No asistió</p>
          {noAsistio > 0 && (
            <p className="indicador__detalle">requiere seguimiento</p>
          )}
        </div>
        <span
          className="indicador__icono indicador__icono--error"
          aria-hidden="true"
        >
          <Icono nombre="alerta" tamano={20} />
        </span>
      </div>
    </div>
  )
}

/** Hasta cinco citas Pendientes por venir hoy. */
function PanelProximasCitas({ citas, ahora, mostrarEspecialista }) {
  const proximas = useMemo(
    () => proximasPendientes(citas, ahora).slice(0, 5),
    [citas, ahora]
  )

  return (
    <section className="tarjeta">
      <div className="inicio__panel-titulo">
        <h2 className="tarjeta__titulo">Próximas citas</h2>
        <Link className="inicio__ver-agenda" to="/citas">
          Ver la agenda
        </Link>
      </div>

      {proximas.length === 0 ? (
        <EstadoVacio
          icono="citas"
          titulo="No quedan citas pendientes por hoy."
          detalle="Las que se agenden para hoy aparecerán aquí."
          className="inicio__vacio-panel"
        />
      ) : (
        <ul className="inicio__proximas">
          {proximas.map((cita) => (
            <li key={cita.id} className="inicio__cita">
              <span className="inicio__cita-hora">
                {horaCorta(cita.fechaHoraInicio)}
              </span>
              <span
                className={`avatar ${tonoAvatar(quienDeLaCita(cita))}`}
                aria-hidden="true"
              >
                {inicialesDe(quienDeLaCita(cita))}
              </span>
              <span className="inicio__cita-persona">
                <span className="inicio__cita-nombre">
                  {quienDeLaCita(cita)}
                  {cita.pacienteNuevo && <EtiquetaNuevo className="inicio__nuevo" />}
                </span>
                <span className="inicio__cita-meta">
                  {cita.paciente?.codigo}
                  {mostrarEspecialista &&
                    ` · ${nombreEspecialista(cita.especialista)}`}
                </span>
              </span>
              <span className="etiqueta inicio__estado inicio__estado--pendiente">
                Pendiente
              </span>
            </li>
          ))}
        </ul>
      )}
    </section>
  )
}

/**
 * Los especialistas activos de la sede con su día: cuántas citas tienen,
 * cuántas ya atendieron y a qué hora es la siguiente. Todo sale de las citas
 * ya cargadas para el turno; no hay una consulta más.
 */
function PanelEspecialistas({ especialistas, citas, ahora, idSede }) {
  const filas = useMemo(() => {
    const porEspecialista = new Map()
    for (const cita of citas) {
      const id = cita.especialista?.id
      if (id == null) continue
      const fila = porEspecialista.get(id) ?? {
        citas: 0,
        atendidas: 0,
        propias: [],
      }
      if (cita.estado !== 'DISPONIBLE') fila.citas += 1
      if (cita.estado === 'ATENDIDO') fila.atendidas += 1
      fila.propias.push(cita)
      porEspecialista.set(id, fila)
    }
    return especialistas
      .filter((especialista) => especialista.activo)
      .map((especialista) => {
        const dia = porEspecialista.get(especialista.id) ?? {
          citas: 0,
          atendidas: 0,
          propias: [],
        }
        return {
          especialista,
          citas: dia.citas,
          atendidas: dia.atendidas,
          enConsulta: citaEnConsulta(dia.propias),
          siguiente: proximasPendientes(dia.propias, ahora)[0] ?? null,
        }
      })
      .sort((a, b) =>
        nombreEspecialista(a.especialista).localeCompare(
          nombreEspecialista(b.especialista)
        )
      )
  }, [especialistas, citas, ahora])

  return (
    <section className="tarjeta listado inicio__especialistas">
      <div className="inicio__panel-titulo inicio__panel-titulo--listado">
        <h2 className="tarjeta__titulo">Especialistas en consulta</h2>
        <Link className="inicio__ver-agenda" to="/citas">
          Ver la agenda
        </Link>
      </div>
      {filas.length === 0 ? (
        <EstadoVacio
          icono="especialistas"
          titulo="Esta sede no tiene especialistas activos."
          detalle="Sin ellos no se pueden agendar citas."
          className="inicio__vacio--listado"
        />
      ) : (
        <div className="listado__desplazable">
          <table className="tabla">
            <thead>
              <tr>
                <th scope="col">Especialista</th>
                <th scope="col">Citas hoy</th>
                <th scope="col">Atendidas</th>
                <th scope="col">Siguiente</th>
              </tr>
            </thead>
            <tbody>
              {filas.map(
                ({
                  especialista,
                  citas: total,
                  atendidas,
                  enConsulta,
                  siguiente,
                }) => (
                  <tr key={especialista.id}>
                    <th scope="row">
                      {/* Lo que se pulsa es la persona: abre su columna en la Agenda. */}
                      <Link
                        className="tabla__persona inicio__ir-columna"
                        to={`/citas?idSede=${idSede}&idEspecialista=${especialista.id}`}
                      >
                        <span
                          className={`avatar avatar--sm ${tonoAvatar(nombreEspecialista(especialista))}`}
                          aria-hidden="true"
                        >
                          {inicialesDe(nombreEspecialista(especialista))}
                        </span>
                        <span className="inicio__cita-persona">
                          <span className="tabla__nombre">
                            {nombreEspecialista(especialista)}
                          </span>
                          <span className="inicio__cita-meta">
                            {especialista.especialidades?.join(' · ') ||
                              'Sin especialidad'}
                          </span>
                        </span>
                      </Link>
                    </th>
                    <td>{total}</td>
                    <td>{atendidas}</td>
                    <td>
                      {enConsulta ? (
                        <span className="inicio__en-consulta">
                          En consulta con {quienDeLaCita(enConsulta)}{' '}
                          desde las {horaCorta(enConsulta.enConsultaDesde)}
                        </span>
                      ) : siguiente ? (
                        <>
                          <strong>
                            {horaCorta(siguiente.fechaHoraInicio)}
                          </strong>{' '}
                          · {quienDeLaCita(siguiente)}
                        </>
                      ) : (
                        <span className="inicio__cita-meta">
                          Sin más citas hoy
                        </span>
                      )}
                    </td>
                  </tr>
                )
              )}
            </tbody>
          </table>
        </div>
      )}
    </section>
  )
}

/** Registrar paciente, buscar historia clínica y subir documento (tareas de Recepción/Administración). */
function PanelAccesosRapidos() {
  return (
    <section className="tarjeta">
      <h2 className="tarjeta__titulo">Accesos rápidos</h2>
      <ul className="inicio__accesos">
        {ACCESOS_RAPIDOS.map((acceso) => (
          <li key={acceso.titulo}>
            <Link className="inicio__acceso" to={acceso.to}>
              <span className="indicador__icono" aria-hidden="true">
                <Icono nombre={acceso.icono} tamano={18} />
              </span>
              <span className="inicio__acceso-texto">
                <span className="inicio__acceso-titulo">{acceso.titulo}</span>
                <span className="inicio__acceso-detalle">{acceso.detalle}</span>
              </span>
              <Icono nombre="flecha" tamano={16} />
            </Link>
          </li>
        ))}
      </ul>
    </section>
  )
}

/** Recepción y Administración: turno de una sede, con selector si es Administrador. */
function VistaTurno({ soloLectura = false }) {
  const { usuario, token } = useAuth()
  const esAdministrador = usuario.roles.includes(ROL_ADMINISTRADOR)
  const ahora = useAhora()

  const [hoy] = useState(hoyLocal)
  // `undefined` = todavia no eligio: cae a la primera sede. `''` es "Elige una
  // sede" elegida a proposito y debe respetarse (mismo centinela que la Agenda).
  const [sedeElegida, setSedeElegida] = useState(undefined)

  // El Administrador no figura en usuario_sede (ADR-055): sus sedes se piden.
  const consultaSedes = useConsulta(
    (senal) => listarSedes(token, senal),
    [token],
    {
      activa: esAdministrador,
      traducir: describirError,
    }
  )
  const sedes = esAdministrador ? (consultaSedes.datos ?? []) : usuario.sedes
  const errorSedes = consultaSedes.error
  // Sin eleccion explicita, la primera sede disponible.
  const idSede = sedeElegida === undefined ? (sedes[0]?.id ?? '') : sedeElegida
  const haySede = idSede !== ''

  const consultaEspecialistas = useConsulta(
    (senal) => listarEspecialistas({ idSede }, token, senal),
    [idSede, token],
    { activa: haySede }
  )
  const consultaResumen = useConsulta(
    (senal) =>
      obtenerResumenDelDia(
        { idSede, desde: inicioDelDia(hoy), hasta: finDelDia(hoy) },
        token,
        senal
      ),
    [idSede, hoy, token],
    { activa: haySede }
  )
  const consultaCitas = useConsulta(
    (senal) =>
      buscarCitasPorSede(
        {
          idSede,
          desde: inicioDelDia(hoy),
          hasta: finDelDia(hoy),
          tamano: TAMANO_DIA,
        },
        token,
        senal
      ),
    [idSede, hoy, token],
    { activa: haySede }
  )
  // Los avisos son un complemento del panel, no su contenido principal: si
  // fallan, el panel se muestra igual sin ellos. Caja no los ve (tarea de
  // gestión): no hace falta pedirlos.
  const consultaAvisos = useConsulta(
    (senal) =>
      obtenerAvisosDelDia(
        { idSede, desde: inicioDelDia(hoy), hasta: finDelDia(hoy) },
        token,
        senal
      ),
    [idSede, hoy, token],
    { activa: haySede && !soloLectura }
  )

  const especialistas = consultaEspecialistas.datos ?? []
  const resumen = consultaResumen.datos
  // Las cifras y las citas son el contenido del panel: si fallan, se dice.
  const errorTurno =
    consultaResumen.error ?? consultaCitas.error ?? consultaEspecialistas.error
  const avisos = consultaAvisos.datos
  const sedeActual = sedes.find((sede) => String(sede.id) === String(idSede))
  const citas = consultaCitas.datos?.contenido ?? []
  const semana = useSemana(
    hoy,
    (rango, senal) => obtenerResumenDelDia({ idSede, ...rango }, token, senal),
    [idSede, token],
    haySede
  )

  return (
    <div className="pagina inicio">
      <Bienvenida
        usuario={usuario}
        subtitulo={`${fechaCompleta(hoy)}${sedeActual ? ` · Sede ${sedeActual.nombre}` : ''}`}
        resumen={haySede ? resumen : null}
        citas={citas}
        ahora={ahora}
      >
        {(esAdministrador || sedes.length > 1) && (
          <select
            className="selector"
            aria-label="Sede"
            value={idSede}
            onChange={(evento) => setSedeElegida(evento.target.value)}
          >
            <option value="">Elige una sede</option>
            {sedes.map((sede) => (
              <option key={sede.id} value={sede.id}>
                {sede.codigo} · {sede.nombre}
              </option>
            ))}
          </select>
        )}
        {!soloLectura && (
          <Link className="boton boton--claro" to="/citas/nueva">
            <Icono nombre="mas" />
            Nueva cita
          </Link>
        )}
      </Bienvenida>

      {errorSedes && (
        <Alerta titulo="No se pudieron cargar las sedes" {...errorSedes} />
      )}

      {!errorSedes && !haySede && (
        <EstadoVacio icono="sedes" titulo="Elige una sede para ver su turno." />
      )}

      {haySede && errorTurno && (
        <Alerta titulo="No se pudo cargar el turno" {...errorTurno} />
      )}

      {haySede && (
        <>
          <TarjetasCifras
            resumen={resumen}
            citas={citas}
            ahora={ahora}
            detalleCitasHoy={
              especialistas.length > 0
                ? `${especialistas.length} ${
                    especialistas.length === 1
                      ? 'especialista'
                      : 'especialistas'
                  }`
                : null
            }
          />

          <div className="area">
            <div className="inicio__principal">
              <PanelProximasCitas
                citas={citas}
                ahora={ahora}
                mostrarEspecialista
              />
              <PanelSemana dias={semana} hoy={hoy} />
              <PanelEspecialistas
                especialistas={especialistas}
                citas={citas}
                ahora={ahora}
                idSede={idSede}
              />
            </div>

            <aside className="panel">
              {!soloLectura && <PanelAccesosRapidos />}
              <PanelDia
                citas={citas}
                incompleto={Boolean(
                  consultaCitas.datos && consultaCitas.datos.totalPaginas > 1
                )}
                descripcion={
                  (citas.length === 1
                    ? 'cita en la sede'
                    : 'citas en la sede') +
                  (sedeActual ? ` ${sedeActual.nombre}` : '')
                }
              />
              {!soloLectura && <PanelAvisos avisos={avisos} />}
            </aside>
          </div>
        </>
      )}
    </div>
  )
}

/** Especialista: solo sus propias citas de hoy (RB-25, ADR-041). */
function VistaPropia() {
  const { usuario, token } = useAuth()
  const ahora = useAhora()
  const [hoy] = useState(hoyLocal)

  const consultaResumen = useConsulta(
    (senal) =>
      obtenerResumenPropioDelDia(
        { desde: inicioDelDia(hoy), hasta: finDelDia(hoy) },
        token,
        senal
      ),
    [hoy, token]
  )
  const consultaCitas = useConsulta(
    (senal) =>
      buscarCitasPropias(
        { desde: inicioDelDia(hoy), hasta: finDelDia(hoy), tamano: TAMANO_DIA },
        token,
        senal
      ),
    [hoy, token]
  )

  const resumen = consultaResumen.datos
  const citas = consultaCitas.datos?.contenido ?? []
  const errorTurno = consultaResumen.error ?? consultaCitas.error
  const semana = useSemana(
    hoy,
    (rango, senal) => obtenerResumenPropioDelDia(rango, token, senal),
    [token]
  )

  return (
    <div className="pagina inicio">
      <Bienvenida
        usuario={usuario}
        subtitulo={fechaCompleta(hoy)}
        resumen={resumen}
        citas={citas}
        ahora={ahora}
      />

      {errorTurno && (
        <Alerta titulo="No se pudo cargar el turno" {...errorTurno} />
      )}

      <TarjetasCifras resumen={resumen} citas={citas} ahora={ahora} />

      <div className="area">
        <div className="inicio__principal">
          <PanelProximasCitas
            citas={citas}
            ahora={ahora}
            mostrarEspecialista={false}
          />
          <PanelSemana dias={semana} hoy={hoy} />
        </div>

        <aside className="panel">
          <PanelDia
            citas={citas}
            incompleto={Boolean(
              consultaCitas.datos && consultaCitas.datos.totalPaginas > 1
            )}
            descripcion={
              citas.length === 1 ? 'cita tuya hoy' : 'citas tuyas hoy'
            }
          />
        </aside>
      </div>
    </div>
  )
}
