import { useEffect, useMemo, useRef, useState } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router-dom'
import { coincide, pluralDe } from '../../lib/texto.js'
import { useConsulta } from '../../lib/useConsulta.js'
import Alerta from '../../shared/Alerta.jsx'
import Icono from '../../shared/Icono.jsx'
import { useConfirmacion } from '../../shared/useConfirmacion.jsx'
import PanelLateral from '../../shared/PanelLateral.jsx'
import { useAuth } from '../auth/useAuth.js'
import { esAdministracion, esCaja, puedeGestionarCitas } from '../auth/roles.js'
import { listarSedes } from '../pacientes/api.js'
import { fechaCorta } from '../paquetes/datosPaquete.js'
import { formatearPrecio } from '../procedimientos/datosProcedimiento.js'
import DialogoAtajos from './DialogoAtajos.jsx'
import FiltroEspecialidades, { ESPECIALIDAD_PREDETERMINADA } from './FiltroEspecialidades.jsx'
import ListaDia from './ListaDia.jsx'
import { PanelCorrerCitas } from './MoverCitas.jsx'
import { moverCita } from './moverCita.js'
import PaginaDetalleCita from './PaginaDetalleCita.jsx'
import Rejilla from './Rejilla.jsx'
import {
  buscarCitasPorSede,
  buscarCitasPropias,
  listarEspecialistas,
  obtenerAvisosDelDia,
} from './api.js'
import {
  avisoDeCruce,
  fechaLarga,
  finDelDia,
  franjaHoraria,
  horaCorta,
  hoyLocal,
  inicialesDe,
  inicioDelDia,
  nombreEspecialista,
  nombrePaciente,
  numerarCitasDelDia,
  proximasPendientes,
  SIN_ASIGNAR,
  sumarDias,
} from './citas.js'
import { describirError } from './errores.js'
import { useAtajosAgenda } from './useAtajosAgenda.js'
import './citas.css'
import { tonoAvatar } from '../../lib/avatar.js'

const ROL_ADMINISTRADOR = 'ADMINISTRADOR'
const ROL_ESPECIALISTA = 'ESPECIALISTA'

/**
 * «Correr citas» se quito de la pantalla por el momento (decision del
 * 2026-12-16): el personal es nuevo y no lo usaba. `MoverCitas.jsx` sigue
 * en el codigo; para volver a ofrecerlo basta con poner esto en `true` (y
 * quitar el `skip` de sus pruebas).
 */
const MOSTRAR_CORRER_CITAS = false

/**
 * Orden y etiquetas del recuento de "El día" (RB-09), segun el mockup: lo ya
 * resuelto primero, lo libre al final. Distinto del orden de ESTADOS en
 * citas.js, que sigue el ciclo de vida de una cita y es el que usan las
 * etiquetas individuales de cada bloque.
 */
const RESUMEN_DIA = [
  { valor: 'ATENDIDO', etiqueta: 'Atendidas' },
  { valor: 'PENDIENTE', etiqueta: 'Pendientes' },
  { valor: 'NO_ASISTIO', etiqueta: 'No asistió' },
  { valor: 'CANCELADO', etiqueta: 'Canceladas' },
  { valor: 'DISPONIBLE', etiqueta: 'Libres' },
]

// Un dia completo cabe de sobra: la agenda se pide entera, no paginada, para
// poder contar los estados sin un endpoint de resumen que todavia no existe.
const TAMANO_DIA = 200

/**
 * Agenda de citas (RF-07; CU-07 a CU-09).
 *
 * La gestion global de la agenda es de Recepcion y Administracion (RB-25),
 * por sede (RB-07); el Especialista consulta sus propias citas mediante su
 * usuario (RB-25, ADR-041, ADR-091). La interfaz elige la vista segun el rol,
 * pero la autoridad es siempre el backend.
 */
/** Sin especialidades elegidas valen todas; si no, ejerce al menos una. */
function ejerceAlguna(especialista, nombres) {
  return nombres.length === 0 || (especialista.especialidades ?? []).some((una) => nombres.includes(una))
}

export default function PaginaAgenda() {
  const { usuario } = useAuth()
  const gestionaAgenda = puedeGestionarCitas(usuario)
  const esEspecialista = usuario.roles.includes(ROL_ESPECIALISTA)
  // Caja consulta la agenda de sus sedes, en solo lectura (RF-21, ADR-117).
  // Con Recepcion ademas (roles combinados, 2026-12-14), la gestiona.
  const soloConsultaAgenda = esCaja(usuario) && !gestionaAgenda

  if (gestionaAgenda || soloConsultaAgenda) {
    return <VistaAgendaSede soloLectura={soloConsultaAgenda} />
  }
  if (esEspecialista) return <VistaMisCitas />

  return (
    <div className="pagina citas">
      <header className="pagina__encabezado">
        <h1 className="pagina__titulo">Agenda</h1>
      </header>
      <p className="citas__vacio">Tu usuario no tiene acceso a la agenda.</p>
    </div>
  )
}

/**
 * Instante actual, refrescado cada minuto.
 *
 * Leer el reloj durante el render deja la pantalla congelada: la cita
 * "siguiente" no avanzaria sola aunque pasara la hora.
 */
function useAhora() {
  const [ahora, setAhora] = useState(() => Date.now())
  useEffect(() => {
    const reloj = setInterval(() => setAhora(Date.now()), 60000)
    return () => clearInterval(reloj)
  }, [])
  return ahora
}

/** `YYYY-MM-DD` tal cual si es una fecha bien formada; si no, nulo. */
function fechaValida(texto) {
  return texto &&
    /^\d{4}-\d{2}-\d{2}$/.test(texto) &&
    !Number.isNaN(Date.parse(`${texto}T12:00:00`))
    ? texto
    : null
}

/**
 * Navegacion por dias: anterior, hoy, siguiente, y un selector para saltar
 * directo a cualquier fecha. "Hoy" se apaga cuando ya se esta en hoy y la
 * fecha lo dice con una etiqueta.
 */
function NavegadorFecha({ fecha, hoy, alCambiar }) {
  const esHoy = fecha === hoy
  return (
    <div className="citas__navegador">
      <button
        type="button"
        className="citas__paso"
        onClick={() => alCambiar(sumarDias(fecha, -1))}
      >
        <Icono nombre="antes" titulo="Día anterior" tamano={18} />
      </button>
      <button
        type="button"
        className="citas__hoy"
        disabled={esHoy}
        onClick={() => alCambiar(hoy)}
      >
        Hoy
      </button>
      <button
        type="button"
        className="citas__paso"
        onClick={() => alCambiar(sumarDias(fecha, 1))}
      >
        <Icono nombre="despues" titulo="Día siguiente" tamano={18} />
      </button>
      <input
        type="date"
        className="citas__ir-fecha"
        aria-label="Ir a la fecha"
        value={fecha}
        onChange={(evento) => {
          if (fechaValida(evento.target.value)) alCambiar(evento.target.value)
        }}
      />
      <p className="citas__fecha">
        {fechaLarga(fecha)}
        {esHoy && (
          <span className="etiqueta etiqueta--primaria citas__fecha-hoy">
            Hoy
          </span>
        )}
      </p>
    </div>
  )
}

/**
 * Cita abierta en el panel lateral de la agenda. Va en la URL (`?cita=5`):
 * Atras la cierra y el enlace se puede compartir. Si la abrio esta pantalla,
 * cerrarla vuelve atras en el historial, para no dejar un paso muerto.
 */
function useCitaEnPanel() {
  const [parametros, setParametros] = useSearchParams()
  const navegar = useNavigate()
  const abiertaAqui = useRef(false)

  const conCita = (id) => (actuales) => {
    const nuevos = new URLSearchParams(actuales)
    if (id == null) nuevos.delete('cita')
    else nuevos.set('cita', String(id))
    return nuevos
  }

  return {
    idAbierta: parametros.get('cita'),
    abrir(cita) {
      abiertaAqui.current = true
      setParametros(conCita(cita.id))
    },
    cerrar() {
      if (abiertaAqui.current) {
        abiertaAqui.current = false
        navegar(-1)
        return
      }
      setParametros(conCita(null), { replace: true })
    },
  }
}

/** El detalle de la cita sin salir de la agenda; `alCambiar` la redibuja detras. */
function PanelCita({ id, alCerrar, alCambiar }) {
  return (
    <PanelLateral
      titulo="Detalle de la cita"
      alCerrar={alCerrar}
      acciones={
        <Link className="boton boton--secundario" to={`/citas/${id}`}>
          <Icono nombre="expandir" tamano={18} />
          Página completa
        </Link>
      }
    >
      <PaginaDetalleCita id={id} enPanel alCambiar={alCambiar} />
    </PanelLateral>
  )
}

/**
 * Densidad de la rejilla y ayuda de atajos. La densidad solo cambia la vista
 * en columnas: en filas cada cita ya ocupa una linea.
 */
function HerramientasAgenda({ conDensidad, densidad, alCambiarDensidad, alAbrirAyuda }) {
  return (
    <>
      {conDensidad && (
        <div className="citas__vistas" role="group" aria-label="Tamaño de la agenda">
          {[
            // «Normal / Pequeño» (2026-12-16): «Cómoda / Compacta» no se entendia.
            { valor: 'comoda', etiqueta: 'Normal' },
            { valor: 'compacta', etiqueta: 'Pequeño' },
          ].map((opcion) => (
            <button
              key={opcion.valor}
              type="button"
              className={`citas__vista${densidad === opcion.valor ? ' citas__vista--activa' : ''}`}
              aria-pressed={densidad === opcion.valor}
              onClick={() => alCambiarDensidad(opcion.valor)}
            >
              {opcion.etiqueta}
            </button>
          ))}
        </div>
      )}
      {/* Con texto y no solo el icono de teclado (2026-12-16): abre la ayuda
          de quien hace que, los pasos de una cita y los atajos. */}
      <button
        type="button"
        className="boton boton--secundario citas__ayuda"
        title="Cómo se usa la agenda (?)"
        onClick={alAbrirAyuda}
      >
        <Icono nombre="ayuda" tamano={18} />
        Ayuda
      </button>
    </>
  )
}

/** Recuento por estado del dia. Se calcula de las citas ya cargadas. */
export function PanelDia({ citas, incompleto, descripcion }) {
  const conteo = RESUMEN_DIA.map((estado) => ({
    ...estado,
    total: citas.filter((cita) => cita.estado === estado.valor).length,
  }))

  return (
    <section className="tarjeta citas__panel-dia">
      <div className="citas__panel-titulo">
        <h2 className="tarjeta__titulo">El día</h2>
        <span className="citas__total">{citas.length}</span>
      </div>
      <p className="tarjeta__descripcion">{descripcion}</p>
      <ul className="citas__conteo">
        {conteo.map((estado) => (
          <li key={estado.valor} className="citas__conteo-fila">
            <span
              className={`citas__punto citas__punto--${estado.valor.toLowerCase()}`}
            />
            <span>{estado.etiqueta}</span>
            <span className="citas__conteo-total">{estado.total}</span>
          </li>
        ))}
      </ul>
      {incompleto && (
        <p className="campo__ayuda citas__aviso-corte">
          Hay más citas de las que caben en una carga. El recuento solo cubre
          las mostradas.
        </p>
      )}
    </section>
  )
}

/**
 * Avisos sobre los pacientes con cita hoy en la sede (RB-13): inasistencias
 * recurrentes y ausencia de documentos en la historia clínica.
 *
 * El umbral de inasistencias lo fija el Administrador en Parámetros
 * (ADR-112); el texto lo redacta este panel a partir de lo que devuelve el
 * backend, para no repetir el numero en dos lugares. Lo usan tambien Inicio.
 */
export function PanelAvisos({ avisos }) {
  const stock = avisos?.stockBajoMinimo ?? []
  // Cobranza (ADR-125): solo llega a quien la ve; el resto recibe listas vacias.
  const cuotas = avisos?.cuotas ?? []
  const recordatorios = avisos?.recordatorios ?? []
  if (
    !avisos ||
    (avisos.avisos.length === 0 && stock.length === 0 && cuotas.length === 0 && recordatorios.length === 0)
  )
    return null

  const porTipo = (tipo) => avisos.avisos.filter((aviso) => aviso.tipo === tipo)
  const paciente = (aviso) => (
    <Link className="citas__aviso-quien" to={`/pacientes/${aviso.paciente.id}`}>
      {nombrePaciente(aviso.paciente)}
    </Link>
  )
  // Cuotas y recordatorios llevan a la pestaña donde se cobran o se marcan hechos.
  const pacienteCobranza = (aviso) => (
    <Link className="citas__aviso-quien" to={`/pacientes/${aviso.paciente.id}?tab=paquetes`}>
      {nombrePaciente(aviso.paciente)}
    </Link>
  )
  const cuota = (aviso) => ({
    clave: `${aviso.idPaquete}-${aviso.numero}`,
    contenido: (
      <>
        {pacienteCobranza(aviso)}: cuota {aviso.numero} de {aviso.cuotas} de {aviso.paquete},{' '}
        {formatearPrecio(aviso.importe)}, {aviso.estado === 'VENCIDA' ? 'venció' : 'vence'} el{' '}
        {fechaCorta(aviso.venceEl)}.
      </>
    ),
  })

  // Un grupo por tipo, del mas urgente al mas rutinario. Un dia con mucha
  // actividad puede traer decenas de "sin documentos": agrupados y plegados
  // dejan de tapar los dos o tres avisos que si cambian como se atiende hoy.
  const grupos = [
    {
      clave: 'problematicos',
      tono: 'error',
      icono: 'alerta',
      titulo: 'Pacientes problemáticos',
      elementos: porTipo('PROBLEMATICO').map((aviso) => ({
        clave: aviso.paciente.id,
        contenido: (
          <>
            {paciente(aviso)} está marcado como paciente problemático:{' '}
            {aviso.paciente.motivoProblematico}
          </>
        ),
      })),
    },
    {
      clave: 'cuotas-vencidas',
      tono: 'error',
      icono: 'pagos',
      titulo: 'Cuotas vencidas',
      elementos: cuotas.filter((aviso) => aviso.estado === 'VENCIDA').map(cuota),
    },
    {
      clave: 'recordatorios',
      tono: 'aviso',
      icono: 'reloj',
      titulo: 'Recordatorios',
      elementos: recordatorios.map((aviso) => ({
        clave: aviso.id,
        contenido: (
          <>
            {pacienteCobranza(aviso)}: {aviso.texto}
          </>
        ),
      })),
    },
    {
      clave: 'inasistencias',
      tono: 'aviso',
      icono: 'alerta',
      titulo: 'Inasistencias recurrentes',
      elementos: porTipo('INASISTENCIAS_RECURRENTES').map((aviso) => ({
        clave: aviso.paciente.id,
        contenido: (
          <>
            {paciente(aviso)} acumula {aviso.cantidad} inasistencias en{' '}
            {avisos.mesesInasistencias} meses.
          </>
        ),
      })),
    },
    {
      clave: 'cuotas-por-vencer',
      tono: 'aviso',
      icono: 'pagos',
      titulo: 'Cuotas por vencer',
      elementos: cuotas.filter((aviso) => aviso.estado !== 'VENCIDA').map(cuota),
    },
    {
      clave: 'stock',
      tono: 'aviso',
      icono: 'inventario',
      titulo: 'Stock bajo mínimo',
      elementos: stock.map((aviso) => ({
        clave: aviso.producto.id,
        contenido: (
          <>
            <strong className="citas__aviso-quien">
              {aviso.producto.nombre}
            </strong>{' '}
            está bajo mínimo: quedan {aviso.cantidad}{' '}
            {pluralDe(aviso.producto.unidad, aviso.cantidad)} de{' '}
            {aviso.stockMinimo}.
          </>
        ),
      })),
    },
    {
      clave: 'documentos',
      tono: 'neutro',
      icono: 'documentos',
      titulo: 'Sin documentos en la historia',
      elementos: porTipo('SIN_DOCUMENTOS').map((aviso) => ({
        clave: aviso.paciente.id,
        // El titulo del grupo ya lo dice: a la vista solo el nombre, la frase
        // completa queda para quien lee con lector de pantalla.
        contenido: (
          <>
            {paciente(aviso)}
            <span className="solo-lectores">
              {' '}
              no tiene documentos en su historia clínica.
            </span>
          </>
        ),
      })),
    },
  ].filter((grupo) => grupo.elementos.length > 0)

  return (
    <section className="tarjeta citas__avisos">
      <div className="citas__panel-titulo">
        <Icono nombre="alerta" tamano={18} />
        <h2 className="tarjeta__titulo">Avisos</h2>
      </div>
      {grupos.map((grupo) => (
        <GrupoAvisos key={grupo.clave} {...grupo} />
      ))}
    </section>
  )
}

/** Cuantos avisos de un grupo se ven antes de tener que desplegarlo. */
const AVISOS_VISIBLES = 4

function GrupoAvisos({ tono, icono, titulo, elementos }) {
  const [desplegado, setDesplegado] = useState(false)
  const ocultos = elementos.length - AVISOS_VISIBLES
  const visibles =
    desplegado || ocultos <= 0 ? elementos : elementos.slice(0, AVISOS_VISIBLES)

  return (
    <div className={`citas__aviso-grupo citas__aviso-grupo--${tono}`}>
      <h3 className="citas__aviso-grupo-titulo">
        <Icono nombre={icono} tamano={16} />
        {titulo}
        <span className="citas__aviso-grupo-cuenta">{elementos.length}</span>
      </h3>
      <ul className="citas__avisos-lista">
        {visibles.map((elemento) => (
          <li key={elemento.clave} className="citas__aviso">
            {elemento.contenido}
          </li>
        ))}
      </ul>
      {ocultos > 0 && (
        <button
          type="button"
          className="boton boton--fantasma citas__aviso-mas"
          onClick={() => setDesplegado((valor) => !valor)}
        >
          {desplegado ? 'Ver menos' : `Ver ${ocultos} más`}
        </button>
      )}
    </div>
  )
}

/**
 * Proxima cita pendiente. Solo tiene sentido si el dia mostrado es hoy.
 *
 * El boton dice "Atender" a quien puede registrar la atencion: el
 * Especialista y, cuando no esta usando la aplicacion, Recepcion y
 * Administracion (nota de dominio "Actores"). Caja solo consulta: «Ver cita»
 * (2026-12-16). Abre el mismo panel lateral que la agenda, sin salir de ella.
 */
function PanelSiguiente({ citas, fecha, hoy, alAbrir }) {
  const { usuario } = useAuth()
  const atiende = puedeGestionarCitas(usuario) || usuario.roles.includes(ROL_ESPECIALISTA)
  const ahora = useAhora()
  const siguiente = useMemo(() => {
    if (fecha !== hoy) return null
    return proximasPendientes(citas, ahora)[0] ?? null
  }, [citas, fecha, hoy, ahora])

  if (!siguiente) return null

  return (
    <section className="tarjeta citas__siguiente">
      <div className="citas__panel-titulo">
        <Icono nombre="citas" tamano={18} />
        <h2 className="tarjeta__titulo">Siguiente</h2>
      </div>
      <div className="citas__siguiente-encabezado">
        <span
          className={`avatar avatar--lg ${tonoAvatar(nombrePaciente(siguiente.paciente))}`}
          aria-hidden="true"
        >
          {inicialesDe(nombrePaciente(siguiente.paciente))}
        </span>
        <div>
          <p className="citas__siguiente-paciente">
            {nombrePaciente(siguiente.paciente)}
          </p>
          {siguiente.paciente?.codigo && (
            <p className="citas__siguiente-codigo">
              {siguiente.paciente.codigo}
            </p>
          )}
        </div>
      </div>
      <dl className="lista-datos">
        <div>
          <dt>Hora</dt>
          <dd>
            {horaCorta(siguiente.fechaHoraInicio)} –{' '}
            {horaCorta(siguiente.fechaHoraFin)}
          </dd>
        </div>
        <div>
          <dt>Especialista</dt>
          <dd>{nombreEspecialista(siguiente.especialista)}</dd>
        </div>
        {siguiente.motivo && (
          <div>
            <dt>Motivo</dt>
            <dd>{siguiente.motivo}</dd>
          </div>
        )}
      </dl>
      <button type="button" className="boton boton--bloque" onClick={() => alAbrir(siguiente)}>
        {atiende ? 'Atender' : 'Ver cita'}
      </button>
    </section>
  )
}

/**
 * Que significa cada color de la rejilla (ADR-110). El color nunca va solo
 * (RB-09): cada chip lleva su texto, y la leyenda no sustituye la pildora
 * de cada tarjeta, solo enseña a leerlas de un vistazo.
 */
const LEYENDA_COLORES = [
  { clave: 'pendiente', texto: 'Pendiente' },
  { clave: 'confirmado', texto: 'Confirmado' },
  { clave: 'en_consulta', texto: 'En consulta' },
  { clave: 'atendido', texto: 'Atendido' },
  { clave: 'no_asistio', texto: 'No asistió' },
  { clave: 'sin_registrar', texto: 'Pasó sin registrar' },
  { clave: 'disponible', texto: 'Libre' },
  // Dos citas del mismo especialista a la misma hora (pedido del 2026-12-15).
  { clave: 'cruzada', texto: 'Se cruza' },
]

function LeyendaColores() {
  return (
    <ul className="citas__colores" aria-label="Leyenda de colores">
      {LEYENDA_COLORES.map((item) => (
        <li
          key={item.clave}
          className={`citas__color citas__color--${item.clave}`}
        >
          {item.texto}
        </li>
      ))}
    </ul>
  )
}

// Clave nueva desde que Filas es la vista de siempre (2026-12-12): lo guardado
// antes con Columnas de entrada no cuenta, y todos arrancan en Filas.
const CLAVE_VISTA = 'caminando.agenda.vista-2'

/** La vista pedida en la URL manda; si no, la ultima que se uso en este navegador; si no, filas. */
function vistaGuardada(deLaUrl) {
  if (deLaUrl === 'filas' || deLaUrl === 'columnas') return deLaUrl
  try {
    const guardada = window.localStorage.getItem(CLAVE_VISTA)
    return guardada === 'columnas' ? 'columnas' : 'filas'
  } catch {
    return 'filas'
  }
}

function guardarVista(vista) {
  try {
    window.localStorage.setItem(CLAVE_VISTA, vista)
  } catch {
    // Sin almacenamiento (modo privado, bloqueo del navegador) la preferencia dura la sesion.
  }
}

const CLAVE_DENSIDAD = 'caminando.agenda.densidad'

/** Como la vista, la densidad es de quien mira y se recuerda en su navegador. */
function densidadGuardada() {
  try {
    return window.localStorage.getItem(CLAVE_DENSIDAD) === 'compacta' ? 'compacta' : 'comoda'
  } catch {
    return 'comoda'
  }
}

function useDensidad() {
  const [densidad, setDensidad] = useState(densidadGuardada)
  const cambiar = (nueva) => {
    setDensidad(nueva)
    try {
      window.localStorage.setItem(CLAVE_DENSIDAD, nueva)
    } catch {
      // Igual que la vista: sin almacenamiento dura la sesion.
    }
  }
  return [densidad, cambiar]
}

// «Solo citas» o «Con horas libres» en Filas (pedido del 2026-12-16): en un
// dia con pocas citas las filas «Libre» las tapaban. De quien mira, como la
// vista; arranca con horas libres, que es lo de siempre.
const CLAVE_HORAS_LIBRES = 'caminando.agenda.horas-libres'

function useHorasLibres() {
  const [conLibres, setConLibres] = useState(() => {
    try {
      return window.localStorage.getItem(CLAVE_HORAS_LIBRES) !== 'no'
    } catch {
      return true
    }
  })
  const cambiar = (valor) => {
    setConLibres(valor)
    try {
      window.localStorage.setItem(CLAVE_HORAS_LIBRES, valor ? 'si' : 'no')
    } catch {
      // Sin almacenamiento dura la sesion.
    }
  }
  return [conLibres, cambiar]
}

function VistaAgendaSede({ soloLectura = false }) {
  const { usuario, token } = useAuth()
  const navegar = useNavigate()
  const esAdministrador = usuario.roles.includes(ROL_ADMINISTRADOR)
  // Un día pasado lo regularizan el Administrador y el Jefe de área en su sede (RB-35, ADR-123).
  const regularizaDiasPasados = esAdministracion(usuario)
  const ahora = useAhora()

  // Nueva cita y Reprogramar vuelven aqui con la sede, el dia de la cita y su
  // id, para abrir la agenda justo donde quedo y resaltarla.
  const [parametros] = useSearchParams()
  const resaltar = parametros.get('resaltar')

  const [idSedeElegida, setIdSede] = useState(
    parametros.get('idSede') ?? undefined
  )
  // Columnas (rejilla) o filas (lista por hora), ADR-110. Se recuerda en el
  // navegador: es una preferencia de quien mira, no un dato de la agenda.
  const [vista, setVista] = useState(() =>
    vistaGuardada(parametros.get('vista'))
  )
  const cambiarVista = (nueva) => {
    setVista(nueva)
    guardarVista(nueva)
  }
  // Especialidades elegidas; null es la de siempre (Podologia, 2026-12-12).
  // Si Inicio enlaza a un especialista, arranca con todas para no esconderlo.
  const [especialidadesElegidas, setEspecialidadesElegidas] = useState(() =>
    parametros.get('idEspecialista') ? [] : null
  )
  // Inicio enlaza a la columna de un especialista: llega en la URL.
  const [idEspecialista, setIdEspecialista] = useState(
    parametros.get('idEspecialista') ?? ''
  )
  const [hoy] = useState(hoyLocal)
  const [fecha, setFecha] = useState(
    () => fechaValida(parametros.get('fecha')) ?? hoy
  )
  const [densidad, cambiarDensidad] = useDensidad()
  const [conLibres, cambiarConLibres] = useHorasLibres()
  const panel = useCitaEnPanel()
  const atajos = useAtajosAgenda({
    anterior: () => setFecha((actual) => sumarDias(actual, -1)),
    siguiente: () => setFecha((actual) => sumarDias(actual, 1)),
    hoy: () => setFecha(hoy),
    nueva: soloLectura ? null : () => navegar(rutaNuevaCita),
  })

  const consultaSedes = useConsulta(
    (senal) => listarSedes(token, senal),
    [token],
    { activa: esAdministrador, traducir: describirError }
  )
  const sedes = esAdministrador ? (consultaSedes.datos ?? []) : usuario.sedes
  const errorSedes = consultaSedes.error

  // Se arranca en la primera sede disponible (para el Administrador, en
  // cuanto cargan); despues manda lo que elija el usuario, aunque sea volver
  // a "Elige una sede".
  const idSede =
    idSedeElegida === undefined ? (sedes[0]?.id ?? '') : idSedeElegida
  // «Nueva cita» abre en la sede que se esta mirando.
  const rutaNuevaCita = idSede ? `/citas/nueva?idSede=${idSede}` : '/citas/nueva'

  // Si fallan, la lista queda vacia: no hay agenda que dibujar sin ellos.
  const consultaEspecialistas = useConsulta(
    (senal) => listarEspecialistas({ idSede }, token, senal),
    [idSede, token],
    { activa: Boolean(idSede) }
  )
  const deLaSede = useMemo(
    () => consultaEspecialistas.datos ?? [],
    [consultaEspecialistas.datos]
  )

  const {
    datos: pagina,
    error,
    cargando,
    recargar,
  } = useConsulta(
    (senal) =>
      buscarCitasPorSede(
        {
          idSede,
          desde: inicioDelDia(fecha),
          hasta: finDelDia(fecha),
          tamano: TAMANO_DIA,
        },
        token,
        senal
      ),
    [idSede, fecha, token],
    // Tras una accion se recarga sin «Cargando…»: la agenda se queda donde
    // estaba y no vuelve a la primera hora (pedido del 2026-12-16).
    { activa: Boolean(idSede), conservarAlRecargar: true, traducir: describirError }
  )

  // Los avisos son un complemento de la Agenda, no su contenido principal:
  // si fallan, la agenda sigue siendo util sin ellos.
  const { datos: avisos } = useConsulta(
    (senal) =>
      obtenerAvisosDelDia(
        { idSede, desde: inicioDelDia(fecha), hasta: finDelDia(fecha) },
        token,
        senal
      ),
    [idSede, fecha, token],
    { activa: Boolean(idSede) }
  )

  const citas = useMemo(() => pagina?.contenido ?? [], [pagina])

  // De apoyo (decision del 2026-12-14): un especialista de otra sede con cita
  // aqui este dia tiene su columna, solo ese dia. Se piden todos los
  // especialistas solo cuando hay alguno asi.
  const idsDeApoyo = useMemo(() => {
    const propios = new Set(deLaSede.map((uno) => uno.id))
    return [
      ...new Set(
        citas
          .filter((cita) => cita.especialista && String(cita.sede?.id) === String(idSede))
          .map((cita) => cita.especialista.id)
          .filter((id) => !propios.has(id))
      ),
    ]
  }, [citas, deLaSede, idSede])
  const consultaTodos = useConsulta(
    (senal) => listarEspecialistas({}, token, senal),
    [token],
    { activa: consultaEspecialistas.datos != null && idsDeApoyo.length > 0 }
  )
  const especialistas = useMemo(() => {
    if (idsDeApoyo.length === 0) return deLaSede
    const deApoyo = (consultaTodos.datos ?? [])
      .filter((uno) => idsDeApoyo.includes(uno.id))
      .map((uno) => ({ ...uno, deApoyo: true }))
    return [...deLaSede, ...deApoyo]
  }, [deLaSede, idsDeApoyo, consultaTodos.datos])
  const incompleto = (pagina?.totalElementos ?? 0) > citas.length

  // Pacientes del dia con inasistencias recurrentes (RB-13): la tarjeta de su
  // cita lo marca (reunion del 2026-09-04). La marca de problematico ya viene
  // en el propio resumen del paciente.
  const conInasistencias = useMemo(
    () =>
      new Set(
        (avisos?.avisos ?? [])
          .filter((aviso) => aviso.tipo === 'INASISTENCIAS_RECURRENTES')
          .map((aviso) => aviso.paciente.id)
      ),
    [avisos]
  )

  // Filtros de la agenda (reunion con el cliente del 2026-09-04): por
  // especialidad y, dentro de ella, por especialista. Las especialidades
  // salen de los propios especialistas de la sede: no tiene sentido ofrecer
  // una que nadie ejerce aqui.
  const especialidades = useMemo(
    () =>
      [
        ...new Set(especialistas.flatMap((uno) => uno.especialidades ?? [])),
      ].sort((a, b) => a.localeCompare(b, 'es')),
    [especialistas]
  )
  // La predeterminada solo si alguien la ejerce en la sede; si no, todas.
  const elegidas = useMemo(
    () =>
      (especialidadesElegidas ??
        (especialidades.includes(ESPECIALIDAD_PREDETERMINADA) ? [ESPECIALIDAD_PREDETERMINADA] : [])
      ).filter((una) => especialidades.includes(una)),
    [especialidadesElegidas, especialidades]
  )
  const deLaEspecialidad = useMemo(
    () => especialistas.filter((uno) => ejerceAlguna(uno, elegidas)),
    [especialistas, elegidas]
  )
  const elegidosEspecialistas = useMemo(
    () =>
      idEspecialista
        ? deLaEspecialidad.filter((uno) => String(uno.id) === idEspecialista)
        : deLaEspecialidad,
    [deLaEspecialidad, idEspecialista]
  )

  const hayFiltro = Boolean(elegidas.length > 0 || idEspecialista)
  // Buscar un paciente del dia (pedido de la clinica del 2026-12-14): por el
  // codigo de archivo nuevo («R-128»), el del sistema anterior, el codigo,
  // el DNI o el nombre. Mientras se busca no hay huecos libres que ofrecer.
  const [busqueda, setBusqueda] = useState('')
  const buscando = busqueda.trim() !== ''
  const filtradas = useMemo(() => {
    if (!hayFiltro) return citas
    const ids = new Set(elegidosEspecialistas.map((uno) => uno.id))
    // Las sin asignar son de cualquiera: siguen a la vista salvo si se elige un especialista.
    return citas.filter((cita) => (cita.especialista ? ids.has(cita.especialista.id) : !idEspecialista))
  }, [citas, elegidosEspecialistas, hayFiltro, idEspecialista])
  // La busqueda solo acota lo que se dibuja: los paneles siguen contando el dia.
  const visibles = useMemo(() => {
    return filtradas
      .filter(
        (cita) =>
          !buscando ||
          (cita.paciente &&
            coincide(
              busqueda,
              cita.paciente.codigoArchivo,
              cita.paciente.codigoArchivoAnterior,
              cita.paciente.codigo,
              cita.paciente.dni,
              `${cita.paciente.nombres ?? ''} ${cita.paciente.apellidos ?? ''}`
            ))
      )
  }, [filtradas, buscando, busqueda])
  // La agenda trae tambien las citas de Biomecanica de otras sedes del mismo
  // especialista (reunion del 2026-09-04); son de su sede, no de esta.
  const propias = useMemo(
    () => filtradas.filter((cita) => String(cita.sede?.id) === String(idSede)),
    [filtradas, idSede]
  )
  // Numeradas por hora entre los especialistas que se ven (2026-12-15); la
  // busqueda no las renumera.
  const numeros = useMemo(() => numerarCitasDelDia(propias), [propias])

  const columnas = useMemo(() => {
    // Las citas de «cualquier podologo» (decision del 2026-12-10) van en su
    // propia columna, primera, solo el dia que las hay.
    const sinAsignar = visibles.filter((cita) => !cita.especialista)
    return [
      ...(sinAsignar.length > 0 ? [{ especialista: SIN_ASIGNAR, citas: sinAsignar }] : []),
      ...elegidosEspecialistas
        // Un especialista inactivo ya no recibe citas (ADR-094): su columna
        // solo aparece los dias en que todavia tiene alguna.
        .filter(
          (uno) =>
            uno.activo ||
            visibles.some((cita) => cita.especialista?.id === uno.id)
        )
        .map((especialista) => ({
          especialista,
          citas: visibles.filter(
            (cita) => cita.especialista?.id === especialista.id
          ),
        }))
        .filter((columna) => !buscando || columna.citas.length > 0),
    ]
  }, [elegidosEspecialistas, visibles, buscando])

  const cambiarEspecialidades = (nuevas) => {
    setEspecialidadesElegidas(nuevas)
    // El especialista elegido deja de tener sentido si no ejerce ninguna de las nuevas.
    const sigue = especialistas.some(
      (uno) => String(uno.id) === idEspecialista && ejerceAlguna(uno, nuevas)
    )
    if (!sigue) setIdEspecialista('')
  }

  const franja = franjaHoraria(visibles)
  // Agendar desde un hueco de la rejilla o desde «Libres» en Filas. Un dia
  // pasado solo lo regulariza el Administrador (RB-35); Caja no crea citas
  // (RF-21, ADR-117).
  const alCrear =
    !soloLectura && (fecha >= hoy || regularizaDiasPasados)
      ? (especialista, hora, duracion) =>
          navegar(
            `/citas/nueva?idSede=${idSede}&idEspecialista=${especialista.id}&fecha=${fecha}&hora=${hora}&duracion=${duracion}`
          )
      : null
  // Mover citas (reunion del 2026-10-08, ADR-124): arrastrar en la rejilla
  // la mueve al instante, sin motivo, con «Deshacer» (pedido del 2026-12-14);
  // «Correr citas» mueve un bloque. El backend valida lo mismo que al agendar.
  const [moviendo, setMoviendo] = useState(false)
  const [errorMover, setErrorMover] = useState(null)
  const [correrAbierto, setCorrerAbierto] = useState(false)
  const [hecho, setHecho] = useState(null)
  const [dialogoMover, confirmarMover] = useConfirmacion()
  // A la columna «Sin asignar» no se suelta: quitarle el especialista a una
  // cita no se hace arrastrando. Sacar una de ahi a un podologo la asigna.
  const alMover = alCrear
    ? async (cita, especialista, hora) => {
        if (especialista.sinAsignar || moviendo) return
        setHecho(null)
        setErrorMover(null)
        setCorrerAbierto(false)
        setMoviendo(true)
        try {
          let movida
          try {
            movida = await moverCita({ cita, especialista, hora, fecha, token })
          } catch (causa) {
            // Horario ocupado: se mueve igual solo si lo confirman (2026-12-15).
            if (causa?.codigo !== 'cita_superpuesta') throw causa
            if (!(await confirmarMover(avisoDeCruce(especialista)))) return
            movida = await moverCita({ cita, especialista, hora, fecha, token, permitirCruce: true })
          }
          setHecho({ mensaje: movida.mensaje, deshacer: movida.deshacer })
          recargar()
        } catch (causa) {
          setErrorMover(describirError(causa))
        } finally {
          setMoviendo(false)
        }
      }
    : null
  async function deshacerMovimiento() {
    const { deshacer } = hecho
    setHecho(null)
    try {
      await deshacer()
      setHecho({ mensaje: 'Se deshizo el movimiento.' })
    } catch (causa) {
      setErrorMover(describirError(causa))
    }
    recargar()
  }
  const terminarMovimiento = (mensaje) => {
    setCorrerAbierto(false)
    setHecho({ mensaje })
    recargar()
  }

  const sedeActual = sedes.find((sede) => String(sede.id) === String(idSede))
  const enConsulta = deLaSede.filter((uno) => uno.activo).length

  return (
    <div className="pagina citas">
      <header className="citas__cabecera">
        <div className="pagina__encabezado">
          <h1 className="pagina__titulo">Agenda</h1>
          <p className="pagina__subtitulo">
            {sedeActual ? `Sede ${sedeActual.nombre} · ` : ''}
            {enConsulta} {enConsulta === 1 ? 'especialista' : 'especialistas'}{' '}
            en consulta
          </p>
        </div>
        <div className="pagina__acciones">
          {/* Quien tiene varias sedes (Recepcion de America y Kids, 2026-12-16) elige cual mirar. */}
          {(esAdministrador || sedes.length > 1) && (
            <select
              className="selector"
              aria-label="Sede"
              value={idSede}
              onChange={(evento) => {
                setIdSede(evento.target.value)
                setEspecialidadesElegidas(null)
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
          )}
          {MOSTRAR_CORRER_CITAS && alCrear && idSede !== '' && columnas.length > 0 && (
            <button
              type="button"
              className="boton boton--secundario"
              aria-expanded={correrAbierto}
              onClick={() => {
                setHecho(null)
                setCorrerAbierto((abierto) => !abierto)
              }}
            >
              <Icono nombre="reprogramar" />
              Correr citas
            </button>
          )}
          {!soloLectura && (
            <Link className="boton" to={rutaNuevaCita}>
              <Icono nombre="mas" />
              Nueva cita
            </Link>
          )}
        </div>
      </header>

      {errorSedes && (
        <Alerta titulo="No se pudieron cargar las sedes" {...errorSedes} />
      )}

      <div className="citas__controles">
        <NavegadorFecha fecha={fecha} hoy={hoy} alCambiar={setFecha} />
        <div className="citas__filtros-agenda">
          <span className="buscador citas__buscar">
            <Icono nombre="buscar" className="buscador__icono" tamano={18} />
            <input
              className="buscador__control"
              type="search"
              aria-label="Buscar paciente en la agenda"
              placeholder="Archivo, anterior o nombre"
              value={busqueda}
              disabled={!idSede}
              onChange={(evento) => setBusqueda(evento.target.value)}
            />
          </span>
          <FiltroEspecialidades
            especialidades={especialidades}
            elegidas={elegidas}
            deshabilitado={!idSede}
            alCambiar={cambiarEspecialidades}
          />
          <select
            className="selector citas__filtro"
            aria-label="Especialista"
            value={idEspecialista}
            disabled={!idSede}
            onChange={(evento) => setIdEspecialista(evento.target.value)}
          >
            <option value="">Todos los especialistas</option>
            {deLaEspecialidad.map((especialista) => (
              <option key={especialista.id} value={especialista.id}>
                {nombreEspecialista(especialista)}
              </option>
            ))}
          </select>
          <div
            className="citas__vistas"
            role="group"
            aria-label="Modo de vista"
          >
            {/* Filas primero: es la vista de siempre (2026-12-12). */}
            <button
              type="button"
              className={`citas__vista${vista === 'filas' ? ' citas__vista--activa' : ''}`}
              aria-pressed={vista === 'filas'}
              onClick={() => cambiarVista('filas')}
            >
              <Icono nombre="menu" tamano={16} />
              Filas
            </button>
            <button
              type="button"
              className={`citas__vista${vista === 'columnas' ? ' citas__vista--activa' : ''}`}
              aria-pressed={vista === 'columnas'}
              onClick={() => cambiarVista('columnas')}
            >
              <Icono nombre="citas" tamano={16} />
              Columnas
            </button>
          </div>
          {vista === 'filas' && (
            <div className="citas__vistas" role="group" aria-label="Qué mostrar en filas">
              {[
                { valor: false, etiqueta: 'Solo citas' },
                { valor: true, etiqueta: 'Con horas libres' },
              ].map((opcion) => (
                <button
                  key={opcion.etiqueta}
                  type="button"
                  className={`citas__vista${conLibres === opcion.valor ? ' citas__vista--activa' : ''}`}
                  aria-pressed={conLibres === opcion.valor}
                  onClick={() => cambiarConLibres(opcion.valor)}
                >
                  {opcion.etiqueta}
                </button>
              ))}
            </div>
          )}
          <HerramientasAgenda
            conDensidad={vista === 'columnas'}
            densidad={densidad}
            alCambiarDensidad={cambiarDensidad}
            alAbrirAyuda={atajos.abrirAyuda}
          />
        </div>
      </div>

      {vista === 'columnas' && idSede !== '' && <LeyendaColores />}

      {error && <Alerta titulo="No se pudo cargar la agenda" {...error} />}

      {hecho && (
        <p className="mensaje-exito citas__mover" role="status">
          <Icono nombre="verificado" tamano={18} />
          {hecho.mensaje}
          {hecho.deshacer && (
            <button type="button" className="boton boton--secundario citas__deshacer" onClick={deshacerMovimiento}>
              Deshacer
            </button>
          )}
        </p>
      )}
      {errorMover && <Alerta titulo="No se pudo mover la cita" {...errorMover} />}
      {dialogoMover}
      {correrAbierto && (
        <PanelCorrerCitas
          especialistas={columnas
            .map((columna) => columna.especialista)
            .filter((especialista) => !especialista.sinAsignar)}
          idEspecialistaInicial={idEspecialista || undefined}
          idSede={idSede}
          fecha={fecha}
          token={token}
          alTerminar={terminarMovimiento}
          alCancelar={() => setCorrerAbierto(false)}
        />
      )}

      {!error && cargando && (
        <p className="citas__vacio">Cargando la agenda…</p>
      )}

      {!error && !cargando && idSede === '' && (
        <p className="citas__vacio">Elige una sede para ver su agenda.</p>
      )}

      {!error && !cargando && idSede !== '' && (
        <div className="area">
          {buscando && visibles.length === 0 ? (
            <div className="tarjeta citas__sin-columnas">
              <p className="citas__vacio-titulo">Ninguna cita coincide con «{busqueda.trim()}»</p>
              <p className="tarjeta__descripcion">
                Busca por código de archivo (nuevo o anterior), código, DNI o nombre del paciente,
                o cambia de día.
              </p>
            </div>
          ) : columnas.length === 0 ? (
            <div className="tarjeta citas__sin-columnas">
              <p className="citas__vacio-titulo">
                Esta sede no tiene especialistas asignados
              </p>
              <p className="tarjeta__descripcion">
                Sin especialistas no se pueden agendar citas.
              </p>
            </div>
          ) : vista === 'filas' ? (
            <div className="citas__lista-caja">
              <ListaDia
                citas={visibles}
                columnas={columnas}
                numeros={numeros}
                franja={buscando || !conLibres ? null : franja}
                ahora={ahora}
                resaltar={resaltar}
                puedeReprogramar={!soloLectura}
                conInasistencias={conInasistencias}
                idSedeVista={idSede}
                alSeleccionar={panel.abrir}
                alCrear={alCrear}
              />
            </div>
          ) : (
            <Rejilla
              columnas={columnas}
              numeros={numeros}
              franja={franja}
              ahora={ahora}
              esHoy={fecha === hoy}
              resaltar={resaltar}
              puedeReprogramar={!soloLectura}
              conInasistencias={conInasistencias}
              idSedeVista={idSede}
              alSeleccionar={panel.abrir}
              alCrear={alCrear}
              alMover={alMover}
              densidad={densidad}
            />
          )}

          <aside className="panel">
            {/* Los paneles cuentan y atienden solo lo de esta sede: la cita de
                Biomecanica de otra sede se ve en la rejilla, pero la cobra y
                atiende la sede que la registro (reunion del 2026-09-04). */}
            <PanelSiguiente citas={propias} fecha={fecha} hoy={hoy} alAbrir={panel.abrir} />
            <PanelDia
              citas={propias}
              incompleto={incompleto}
              descripcion={
                (propias.length === 1
                  ? 'cita en la sede'
                  : 'citas en la sede') +
                (sedeActual ? ` ${sedeActual.nombre}` : '')
              }
            />
            <PanelAvisos avisos={avisos} />
          </aside>
        </div>
      )}

      {panel.idAbierta && (
        <PanelCita
          key={panel.idAbierta}
          id={panel.idAbierta}
          alCerrar={panel.cerrar}
          alCambiar={recargar}
        />
      )}
      {atajos.ayudaAbierta && (
        <DialogoAtajos conNueva={!soloLectura} alCerrar={atajos.cerrarAyuda} />
      )}
    </div>
  )
}

/** El especialista solo ve su propia agenda del dia (ADR-091). */
function VistaMisCitas() {
  const { usuario, token } = useAuth()
  const ahora = useAhora()
  const [hoy] = useState(hoyLocal)
  const [fecha, setFecha] = useState(hoy)
  const [densidad, cambiarDensidad] = useDensidad()
  const panel = useCitaEnPanel()
  const atajos = useAtajosAgenda({
    anterior: () => setFecha((actual) => sumarDias(actual, -1)),
    siguiente: () => setFecha((actual) => sumarDias(actual, 1)),
    hoy: () => setFecha(hoy),
  })

  const {
    datos: pagina,
    error,
    cargando,
    recargar,
  } = useConsulta(
    (senal) =>
      buscarCitasPropias(
        {
          desde: inicioDelDia(fecha),
          hasta: finDelDia(fecha),
          tamano: TAMANO_DIA,
        },
        token,
        senal
      ),
    [fecha, token],
    { conservarAlRecargar: true, traducir: describirError }
  )
  const citas = pagina?.contenido ?? []
  const franja = franjaHoraria(citas)

  // Una sola columna: la suya. El nombre sale de su propia sesion.
  const columnas = [
    {
      especialista: {
        id: usuario.id,
        nombre: usuario.nombre,
        especialidades: null,
      },
      citas,
    },
  ]

  return (
    <div className="pagina citas">
      <header className="citas__cabecera">
        <div className="pagina__encabezado">
          <h1 className="pagina__titulo">Mi agenda</h1>
          <p className="pagina__subtitulo">
            Tus citas del día. Ábrelas para pasar al paciente a consulta y
            registrar la atención. Para agendar o cambiar una hora, avisa a Recepción.
          </p>
        </div>
      </header>

      <div className="citas__controles">
        <NavegadorFecha fecha={fecha} hoy={hoy} alCambiar={setFecha} />
        <div className="citas__filtros-agenda">
          <HerramientasAgenda
            conDensidad
            densidad={densidad}
            alCambiarDensidad={cambiarDensidad}
            alAbrirAyuda={atajos.abrirAyuda}
          />
        </div>
      </div>

      {error && <Alerta titulo="No se pudo cargar tu agenda" {...error} />}
      {!error && cargando && <p className="citas__vacio">Cargando…</p>}

      {!error && !cargando && (
        <div className="area">
          <Rejilla
            columnas={columnas}
            franja={franja}
            ahora={ahora}
            esHoy={fecha === hoy}
            alSeleccionar={panel.abrir}
            densidad={densidad}
          />
          <aside className="panel">
            <PanelSiguiente citas={citas} fecha={fecha} hoy={hoy} alAbrir={panel.abrir} />
            <PanelDia
              citas={citas}
              incompleto={false}
              descripcion={
                citas.length === 1 ? 'cita tuya hoy' : 'citas tuyas hoy'
              }
            />
          </aside>
        </div>
      )}

      {panel.idAbierta && (
        <PanelCita
          key={panel.idAbierta}
          id={panel.idAbierta}
          alCerrar={panel.cerrar}
          alCambiar={recargar}
        />
      )}
      {atajos.ayudaAbierta && <DialogoAtajos alCerrar={atajos.cerrarAyuda} />}
    </div>
  )
}
