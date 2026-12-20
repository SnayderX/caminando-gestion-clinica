import { useId, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { coincide, formatearCelular } from '../../lib/texto.js'
import { useConsulta } from '../../lib/useConsulta.js'
import Alerta from '../../shared/Alerta.jsx'
import { BotonCopiar, EnlaceWhatsapp } from '../../shared/AtajosContacto.jsx'
import { useConfirmacion } from '../../shared/useConfirmacion.jsx'
import Icono from '../../shared/Icono.jsx'
import { useAuth } from '../auth/useAuth.js'
import { esAdministracion, puedeGestionarCitas, puedeVerHistoriaClinica } from '../auth/roles.js'
import ListaDocumentos from '../documentos/ListaDocumentos.jsx'
import SubirDocumento from '../documentos/SubirDocumento.jsx'
import { listarPlanes } from '../fisioterapia/api.js'
import {
  ESPECIALIDAD_FISIOTERAPIA,
  planActivoDe,
  siguienteSesionDe,
} from '../fisioterapia/fisioterapia.js'
import '../fisioterapia/fisioterapia.css'
import SelectorInsumos from '../inventario/SelectorInsumos.jsx'
import {
  describirInsumo,
  insumosDesdeApi,
  insumosParaApi,
  motivoDeRechazoInsumos,
  sumarInsumosDe,
} from '../inventario/inventario.js'
import { listarProcedimientos } from '../procedimientos/api.js'
import { formatearPrecio } from '../procedimientos/datosProcedimiento.js'
import { listarProductos } from '../productos/api.js'
import Recetas from '../recetas/Recetas.jsx'
import PagoCita from './PagoCita.jsx'
import MarcaSolicitado from './MarcaSolicitado.jsx'
import SeleccionarPaciente from './SeleccionarPaciente.jsx'
import {
  asignarPaciente,
  cancelarCita,
  deshacerNoAsistio,
  pasarAConsulta,
  quitarDeConsulta,
  editarAtencion,
  listarEspecialistas,
  marcarNoAsistio,
  obtenerAtencion,
  obtenerCita,
  obtenerHistorialCita,
  obtenerProcedimientosSugeridos,
  registrarAtencion,
  registrarConfirmacion,
  terminarCita,
} from './api.js'
import {
  archivoDe,
  confirmacionDe,
  diaLocalDe,
  formatearFechaHora,
  horaCorta,
  hoyLocal,
  nombreEspecialista,
  nombrePaciente,
  sePuedeTerminar,
  sugerirProcedimientos,
  situacionDe,
  tituloDeCita,
} from './citas.js'
import RecorridoCita, { QuienLoHace } from './RecorridoCita.jsx'
import VentaEnLaCita from './VentaEnLaCita.jsx'
import CambiarEspecialista from './CambiarEspecialista.jsx'
import { describirError } from './errores.js'
import './citas.css'

const ROL_ADMINISTRADOR = 'ADMINISTRADOR'
const ROL_ESPECIALISTA = 'ESPECIALISTA'

const ATENCION_VACIA = {
  observacion: '',
  diagnostico: '',
  indicaciones: '',
  dolorInicio: '',
  proximaCitaDias: '',
  idsProcedimientos: [],
  // Nulo = "no decidido": se propone marcado si el paciente tiene un plan
  // de tratamiento activo (Fase 2, RF-25) y quien registra puede desmarcarlo.
  vincularAlPlan: null,
  evolucion: '',
  // Insumos consumidos (RB-28): se proponen desde los procedimientos hasta
  // que el especialista los toca; despues manda lo que escribio.
  insumos: [],
  insumosAjustados: false,
}

/**
 * Detalle de una cita (CU-07 a CU-10), con las acciones de su ciclo de vida
 * (RB-09, RB-10): asignar paciente, reprogramar, cancelar, registrar
 * inasistencia y registrar o corregir la atención (Fase 2, ADR-097).
 */
/**
 * Detalle de una cita. Se abre como pagina (`/citas/:id`) o dentro del panel
 * lateral de la agenda, que pasa `id` y `enPanel`: ahi sobra el enlace de
 * vuelta y `alCambiar` avisa a la agenda de cada cambio para que se
 * redibuje detras del panel.
 */
export default function PaginaDetalleCita({ id: idDelPanel, enPanel = false, alCambiar }) {
  const { id: idDeLaRuta } = useParams()
  const id = idDelPanel ?? idDeLaRuta
  const { usuario, token } = useAuth()

  const gestionaAgenda = puedeGestionarCitas(usuario)
  const esEspecialista = usuario.roles.includes(ROL_ESPECIALISTA)
  // Caja consulta la cita pero no lo clinico: sin atencion ni recetas (RF-21, ADR-117).
  const puedeVerAtencion = puedeVerHistoriaClinica(usuario)

  const {
    datos: cita,
    error: errorCarga,
    cargando,
    actualizar: actualizarCita,
  } = useConsulta((senal) => obtenerCita(id, token, senal), [id, token], {
    traducir: describirError,
  })
  const [error, setError] = useState(null)
  const [ocupado, setOcupado] = useState(false)
  // Recepcion registra la atencion solo a proposito: el formulario va detras de un boton.
  const [registrandoAtencion, setRegistrandoAtencion] = useState(false)
  // La hora al abrir la cita basta para ofrecer «Terminar ahora»: el backend
  // la vuelve a comprobar al pulsarlo.
  const [abiertaEn] = useState(() => Date.now())
  const [dialogo, confirmar] = useConfirmacion()

  // Cada accion devuelve la cita ya actualizada: se reemplaza sin volver a pedirla.
  async function ejecutar(accion) {
    setError(null)
    setOcupado(true)
    try {
      actualizarCita(await accion())
      alCambiar?.()
    } catch (causa) {
      setError(describirError(causa))
    } finally {
      setOcupado(false)
    }
  }

  if (cargando) {
    return (
      <div className="pagina citas citas--detalle">
        <p className="citas__vacio">Cargando la cita…</p>
      </div>
    )
  }

  if (errorCarga) {
    return (
      <div className="pagina citas citas--detalle">
        {!enPanel && (
          <Link className="citas__volver" to="/citas">
            ← Citas y agenda
          </Link>
        )}
        <Alerta titulo="No se pudo abrir" {...errorCarga} />
      </div>
    )
  }

  return (
    <div className="pagina citas citas--detalle">
      <header className="pagina__encabezado">
        {!enPanel && (
          <Link className="citas__volver" to="/citas">
            ← Citas y agenda
          </Link>
        )}
        {/* El registro de auditoria es solo del Administrador (ADR-109). */}
        {usuario.roles.includes(ROL_ADMINISTRADOR) && (
          <Link
            className="citas__volver citas__auditoria"
            to={`/auditoria?tipoRecurso=CITA&idRecurso=${cita.id}`}
          >
            Ver en auditoría
          </Link>
        )}
        {/* Una sola etiqueta, como en la agenda (2026-12-14): En consulta, Sin
            registrar, Confirmado o Pendiente, o el estado final. */}
        <span className={`etiqueta ${situacionDe(cita, abiertaEn).clase}`}>
          {situacionDe(cita, abiertaEn).etiqueta}
        </span>
        <h1 className="pagina__titulo">{tituloDeCita(cita)}</h1>
        {/* Registrar la atencion termina la cita a esa hora (2026-12-10). */}
        {cita.estado === 'ATENDIDO' && (
          <p className="pagina__subtitulo citas__termino">
            <Icono nombre="reloj" tamano={16} />
            Terminó a las <strong>{horaCorta(cita.fechaHoraFin)}</strong>
          </p>
        )}
        {/* Quien, con quien y donde, cada dato con su nombre (2026-12-16):
            «AM · América — Luis — Ana» obligaba a adivinar que era cada uno. */}
        <dl className="citas__quienes">
          <div>
            <dt>Paciente</dt>
            <dd>
              {cita.paciente ? (
                <Link to={`/pacientes/${cita.paciente.id}`}>{nombrePaciente(cita.paciente)}</Link>
              ) : (
                nombrePaciente(cita.paciente)
              )}
              {cita.paciente?.codigoArchivo && (
                <>
                  {' · Archivo '}
                  <strong className="cita__archivo">{archivoDe(cita.paciente, cita.sede?.id)}</strong>
                </>
              )}
            </dd>
          </div>
          <div>
            <dt>Atiende</dt>
            <dd>{nombreEspecialista(cita.especialista)}</dd>
          </div>
          <div>
            <dt>Sede</dt>
            <dd>
              {cita.sede.codigo} · {cita.sede.nombre}
            </dd>
          </div>
          {cita.motivo && (
            <div>
              <dt>Motivo</dt>
              <dd>{cita.motivo}</dd>
            </div>
          )}
        </dl>
        {/* Copiar el celular o escribir por WhatsApp (pedido del 2026-12-14). */}
        {cita.paciente?.celular && (
          <p className="pagina__subtitulo citas__celular">
            <Icono nombre="telefono" tamano={16} />
            <strong className="cita__celular">{formatearCelular(cita.paciente.celular)}</strong>
            <BotonCopiar
              texto={cita.paciente.celular}
              que={`el celular de ${nombrePaciente(cita.paciente)}`}
              aviso="Celular copiado"
            />
            <EnlaceWhatsapp celular={cita.paciente.celular} nombre={nombrePaciente(cita.paciente)} />
          </p>
        )}
        {cita.especialistaSolicitado && (
          <p className="pagina__subtitulo">
            <MarcaSolicitado conTexto />
          </p>
        )}
        {cita.procedimientoPrevisto && (
          <p className="pagina__subtitulo">
            Procedimiento previsto:{' '}
            <strong>{cita.procedimientoPrevisto.nombre}</strong>
            {cita.estado === 'PENDIENTE'
              ? ' · el especialista lo confirma o cambia al atender.'
              : ''}
          </p>
        )}
      </header>

      {error && <Alerta titulo="No se pudo completar" {...error} />}

      <RecorridoCita cita={cita} ahora={abiertaEn} usuario={usuario} />

      {/* En el orden del recorrido (2026-12-16): antes de la cita (paciente,
          confirmacion, cambios), el dia de la cita (consulta, atencion, cobro)
          y despues lo que sale del camino (no vino, error). */}
      {/* «Acciones» se partio en tarjetas con nombre y con quien las hace
          (2026-12-16): una sola tarjeta con todo costaba de leer. */}
      {gestionaAgenda && cita.estado === 'DISPONIBLE' && (
        <section className="tarjeta">
          <div className="citas__tarjeta-cabecera">
            <h2 className="tarjeta__titulo">Asignar paciente</h2>
            <QuienLoHace quien={['recepcion']} />
          </div>
          <p className="tarjeta__descripcion">
            Esta hora está libre. Busca al paciente para reservarla a su nombre.
          </p>
          <SeleccionarPaciente
            token={token}
            paciente={null}
            alElegir={(seleccionado) => {
              if (!seleccionado) return
              ejecutar(() => asignarPaciente(cita.id, seleccionado.id, token))
            }}
          />
        </section>
      )}

      {/* Llamada al paciente (reunion del 2026-09-04): toda Pendiente se
          confirma desde la decision del 2026-12-14, tambien las que nacieron
          sin confirmacion antes. La cita se atiende igual sin confirmar. */}
      {gestionaAgenda && cita.estado === 'PENDIENTE' && (
        <section className="tarjeta">
          <div className="citas__tarjeta-cabecera">
            <h2 className="tarjeta__titulo">Confirmación por teléfono</h2>
            <QuienLoHace quien={['recepcion']} />
          </div>
          <p className="tarjeta__descripcion">
            {!cita.confirmacion || cita.confirmacion === 'PENDIENTE_CONFIRMACION'
              ? 'Falta llamar al paciente para confirmar la cita. Se atiende igual aunque no se confirme.'
              : `La cita está ${confirmacionDe(cita).etiqueta.toLowerCase()}. Se puede cambiar tras volver a llamar.`}
          </p>
          <div className="citas__pie-formulario">
            {cita.confirmacion !== 'CONFIRMADO' && (
              <button
                type="button"
                className="boton boton--secundario"
                disabled={ocupado}
                onClick={() => ejecutar(() => registrarConfirmacion(cita.id, 'CONFIRMADO', token))}
              >
                Confirmar cita
              </button>
            )}
            {cita.confirmacion !== 'NO_CONFIRMADO' && (
              <button
                type="button"
                className="boton boton--secundario"
                disabled={ocupado}
                onClick={() => ejecutar(() => registrarConfirmacion(cita.id, 'NO_CONFIRMADO', token))}
              >
                Marcar No confirmado
              </button>
            )}
          </div>
        </section>
      )}

      {gestionaAgenda && (cita.estado === 'DISPONIBLE' || cita.estado === 'PENDIENTE') && (
        <section className="tarjeta citas__acciones">
          <div className="citas__tarjeta-cabecera">
            <h2 className="tarjeta__titulo">Cambiar o cancelar la cita</h2>
            <QuienLoHace quien={['recepcion']} />
          </div>
          <CambiarEspecialista cita={cita} token={token} ocupado={ocupado} ejecutar={ejecutar} confirmar={confirmar} />
          <div className="citas__accion">
            <p className="tarjeta__descripcion">
              Para cambiar el día, la hora o la duración, reprograma. Al cancelar, la hora queda libre.
            </p>
            <div className="citas__pie-formulario">
              <Link className="boton boton--secundario" to={`/citas/${cita.id}/reprogramar`}>
                Modificar / reprogramar
              </Link>
              <button
                type="button"
                className="boton boton--secundario"
                disabled={ocupado}
                onClick={async () => {
                  const cancelar = await confirmar({
                    titulo: '¿Cancelar esta cita?',
                    mensaje: 'La cita queda como Cancelada y su horario se libera.',
                    accion: 'Cancelar cita',
                    peligro: true,
                  })
                  if (!cancelar) return
                  ejecutar(() => cancelarCita(cita.id, token))
                }}
              >
                Cancelar cita
              </button>
            </div>
          </div>
        </section>
      )}

      {/* «En consulta» manual (pedido de la clinica del 2026-12-14): lo marcan
          Recepcion o el especialista al hacer pasar al paciente, el dia de la
          cita a cualquier hora, confirmada o no. Dura hasta registrar la
          atencion; si se marco por error, se quita. */}
      {(gestionaAgenda || esEspecialista) &&
        cita.estado === 'PENDIENTE' &&
        diaLocalDe(cita.fechaHoraInicio) === hoyLocal() && (
          <section className="tarjeta">
            <div className="citas__tarjeta-cabecera">
              <h2 className="tarjeta__titulo">Consulta</h2>
              <QuienLoHace quien={['recepcion', 'especialista']} />
            </div>
            <p className="tarjeta__descripcion">
              {cita.enConsultaDesde
                ? `En consulta desde las ${horaCorta(cita.enConsultaDesde)}. Sale de consulta al registrar la atención.`
                : 'Cuando el paciente pase con el especialista, márcala en consulta.'}
            </p>
            <div className="citas__accion">
              {cita.enConsultaDesde ? (
                <button
                  type="button"
                  className="boton boton--secundario"
                  disabled={ocupado}
                  onClick={() => ejecutar(() => quitarDeConsulta(cita.id, token))}
                >
                  Quitar de consulta
                </button>
              ) : (
                <button
                  type="button"
                  className="boton"
                  disabled={ocupado}
                  onClick={() => ejecutar(() => pasarAConsulta(cita.id, token))}
                >
                  Pasar a consulta
                </button>
              )}
            </div>
          </section>
        )}

      {/* Terminar ahora (reunion del 2026-10-08, ADR-122): la atencion acabo
          antes y el resto del horario queda libre. Tambien el Especialista,
          solo en sus citas; Caja no. */}
      {(gestionaAgenda || esEspecialista) && sePuedeTerminar(cita, abiertaEn) && (
        <section className="tarjeta">
          <div className="citas__tarjeta-cabecera">
            <h2 className="tarjeta__titulo">En curso</h2>
            <QuienLoHace quien={['recepcion', 'especialista']} />
          </div>
          <p className="tarjeta__descripcion">
            Prevista hasta las {horaCorta(cita.fechaHoraFin)}. Si la atención ya
            terminó, el resto del horario queda libre para otra cita.
          </p>
          <div className="citas__accion">
            <button
              type="button"
              className="boton boton--secundario"
              disabled={ocupado}
              onClick={async () => {
                const terminar = await confirmar({
                  titulo: '¿Terminar la cita ahora?',
                  mensaje: 'El resto del horario quedará libre para otra cita.',
                  accion: 'Terminar ahora',
                })
                if (!terminar) return
                ejecutar(() => terminarCita(cita.id, token))
              }}
            >
              Terminar ahora
            </button>
          </div>
        </section>
      )}

      {/* Sin asignar (decision del 2026-12-10): la toma el podologo que la
          atiende; Recepcion no la registra sin antes decir quien. */}
      {!esEspecialista && gestionaAgenda && cita.estado === 'PENDIENTE' && !cita.especialista && (
        <section className="tarjeta">
          <div className="citas__tarjeta-cabecera">
            <h2 className="tarjeta__titulo">Atención</h2>
            <QuienLoHace quien={['especialista']} />
          </div>
          <p className="tarjeta__descripcion">
            La cita está sin asignar: la toma el podólogo que quede libre al registrar la atención desde su
            usuario. Si la registras tú, primero asígnale quien la atendió.
          </p>
          <div className="citas__accion">
            <Link className="boton boton--secundario" to={`/citas/${cita.id}/reprogramar`}>
              Asignar especialista
            </Link>
          </div>
        </section>
      )}

      {!esEspecialista &&
        gestionaAgenda &&
        cita.estado === 'PENDIENTE' &&
        cita.especialista &&
        !registrandoAtencion && (
          <section className="tarjeta">
            <div className="citas__tarjeta-cabecera">
              <h2 className="tarjeta__titulo">Atención</h2>
              <QuienLoHace quien={['especialista']} />
            </div>
            <p className="tarjeta__descripcion">
              La registra el especialista de la cita. Recepción y Administración
              pueden hacerlo en su nombre cuando él no está usando la
              aplicación; queda auditado quién la registró.
            </p>
            <div className="citas__accion">
              <button
                type="button"
                className="boton boton--secundario"
                onClick={() => setRegistrandoAtencion(true)}
              >
                Registrar atención en nombre del especialista
              </button>
            </div>
          </section>
        )}

      {(esEspecialista || registrandoAtencion) &&
        cita.estado === 'PENDIENTE' && (
          <FormularioAtencion
            cita={cita}
            token={token}
            // El procedimiento previsto al agendar (ADR-103) llega marcado; el especialista lo confirma o cambia.
            inicial={{
              ...ATENCION_VACIA,
              idsProcedimientos: cita.procedimientoPrevisto
                ? [cita.procedimientoPrevisto.id]
                : [],
            }}
            titulo="Registrar atención"
            aviso={
              cita.especialista
                ? 'Al registrarla, la cita termina a esta hora y el especialista queda libre desde ahora.'
                : 'La cita está sin asignar: al registrarla queda a tu nombre, termina a esta hora y quedas libre desde ahora.'
            }
            textoEnviar="Registrar atención"
            ocupado={ocupado}
            onEnviar={(datos) =>
              ejecutar(() =>
                registrarAtencion(cita.id, datos, token).then(() =>
                  obtenerCita(cita.id, token)
                )
              )
            }
          />
        )}

      {cita.estado === 'ATENDIDO' && puedeVerAtencion && (
        <AtencionRegistrada
          cita={cita}
          token={token}
          puedeEmitirReceta={esEspecialista || gestionaAgenda}
          puedeVenderReceta={gestionaAgenda}
        />
      )}

      {/* Corregir quien la atendio (pedido de la clinica del 2026-12-16):
          Recepcion el mismo dia; los dias pasados, Administracion (RB-35). */}
      {gestionaAgenda &&
        cita.estado === 'ATENDIDO' &&
        (esAdministracion(usuario) || diaLocalDe(cita.fechaHoraInicio) === hoyLocal()) && (
          <section className="tarjeta">
            <div className="citas__tarjeta-cabecera">
              <h2 className="tarjeta__titulo">¿La atendió otro especialista?</h2>
              <QuienLoHace quien={['recepcion']} />
            </div>
            <CambiarEspecialista
              cita={cita}
              token={token}
              ocupado={ocupado}
              ejecutar={ejecutar}
              confirmar={confirmar}
              atendida
            />
          </section>
        )}

      {/* Cobro de la cita (ADR-114): el Especialista no accede a pagos (ADR-091);
          Caja lo consulta; Recepcion y Administracion cobran y anulan. Una franja
          libre no tiene a quien cobrar. */}
      {!esEspecialista && cita.estado !== 'DISPONIBLE' && (
        <PagoCita
          cita={cita}
          token={token}
          puedeCobrar={gestionaAgenda}
          ocupado={ocupado}
          ejecutar={ejecutar}
        />
      )}

      {/* Antes de cobrar, los productos se suman al cobro (2026-12-16). Con la
          cita ya cobrada, lo que el paciente pida despues se vende aparte. */}
      {gestionaAgenda &&
        cita.paciente &&
        cita.estadoCobro === 'PAGADA' && (
          <VentaEnLaCita cita={cita} token={token} />
        )}

      {gestionaAgenda && cita.estado === 'PENDIENTE' && (
        <section className="tarjeta">
          <div className="citas__tarjeta-cabecera">
            <h2 className="tarjeta__titulo">Si el paciente no vino</h2>
            <QuienLoHace quien={['recepcion']} />
          </div>
          <FormularioInasistencia
            ocupado={ocupado}
            onEnviar={(observacion) => ejecutar(() => marcarNoAsistio(cita.id, observacion, token))}
          />
        </section>
      )}

      {cita.estado === 'NO_ASISTIO' && cita.observacionInasistencia && (
        <section className="tarjeta">
          <h2 className="tarjeta__titulo">Observación de la inasistencia</h2>
          <p>{cita.observacionInasistencia}</p>
        </section>
      )}

      {/* «No asistio» marcado por error (decision del 2026-12-14): se deshace
          hoy o en citas proximas, no en las de dias anteriores; el backend lo
          vuelve a comprobar. Las fechas AAAA-MM-DD se comparan como texto. */}
      {!esEspecialista &&
        gestionaAgenda &&
        cita.estado === 'NO_ASISTIO' &&
        diaLocalDe(cita.fechaHoraInicio) >= hoyLocal() && (
          <section className="tarjeta">
            <div className="citas__tarjeta-cabecera">
              <h2 className="tarjeta__titulo">¿Se marcó por error?</h2>
              <QuienLoHace quien={['recepcion']} />
            </div>
            <p className="tarjeta__descripcion">
              Si el paciente sí vino, la cita vuelve a Pendiente y desde ahí registras la atención.
              Se puede hasta el día de la cita; en citas de días anteriores ya no.
            </p>
            <div className="citas__accion">
              <button
                type="button"
                className="boton boton--secundario"
                disabled={ocupado}
                onClick={async () => {
                  const deshacer = await confirmar({
                    titulo: '¿Deshacer el «No asistió»?',
                    mensaje:
                      'La cita vuelve a Pendiente y deja de contar como inasistencia. Queda registrado quién lo deshizo.',
                    accion: 'Deshacer',
                  })
                  if (!deshacer) return
                  ejecutar(() => deshacerNoAsistio(cita.id, token))
                }}
              >
                Deshacer «No asistió»
              </button>
            </div>
          </section>
        )}

      {/* Se vuelve a pedir si la cita cambia de hora o de especialista. */}
      <HistorialCambios
        key={`${cita.fechaHoraInicio}-${cita.especialista?.id}-${cita.duracionMinutos}`}
        idCita={cita.id}
        token={token}
      />
      {dialogo}
    </div>
  )
}

/**
 * Cada vez que la cita se movio, con su motivo (reunion del 2026-10-08,
 * ADR-124): reprogramar, arrastrar en la rejilla o correr un bloque. Sin
 * cambios no se muestra; si falla, la cita sigue siendo util sin el.
 */
function HistorialCambios({ idCita, token }) {
  const { datos, error } = useConsulta(
    (senal) => obtenerHistorialCita(idCita, token, senal),
    [idCita, token],
    { traducir: describirError }
  )

  if (error) return <Alerta titulo="No se pudo cargar el historial de cambios" {...error} />
  if (!datos || datos.length === 0) return null

  return (
    <section className="tarjeta">
      <h2 className="tarjeta__titulo">Historial de cambios</h2>
      <ol className="citas__historial">
        {datos.map((cambio) => {
          // Sin anterior cuando la cita estaba «Sin asignar» (V39): leer su id
          // dejaba la pantalla en blanco (cita de B-1118, 2026-12-14).
          const mismoEspecialista =
            (cambio.especialistaAnterior?.id ?? null) === (cambio.especialistaNuevo?.id ?? null)
          return (
            <li key={cambio.id} className="citas__historial-cambio">
              <p className="citas__historial-que">
                {formatearFechaHora(cambio.inicioAnterior)}
                {mismoEspecialista ? '' : ` con ${nombreEspecialista(cambio.especialistaAnterior)}`}
                {' → '}
                <strong>
                  {formatearFechaHora(cambio.inicioNuevo)}
                  {mismoEspecialista ? '' : ` con ${nombreEspecialista(cambio.especialistaNuevo)}`}
                </strong>
                {cambio.duracionAnterior !== cambio.duracionNueva &&
                  ` · ${cambio.duracionAnterior} → ${cambio.duracionNueva} min`}
              </p>
              {cambio.motivo && <p className="citas__historial-motivo">{cambio.motivo}</p>}
              <p className="campo__ayuda">
                {cambio.realizadoPor} · {formatearFechaHora(cambio.realizadoEn)}
              </p>
            </li>
          )
        })}
      </ol>
    </section>
  )
}

function FormularioInasistencia({ ocupado, onEnviar }) {
  const [observacion, setObservacion] = useState('')

  return (
    <div className="citas__accion">
      <p className="tarjeta__descripcion">
        Regístralo para que la hora quede como «No asistió». Puedes anotar el motivo.
      </p>
      <div className="citas__buscador-fila">
        <input
          className="campo__control"
          type="text"
          placeholder="Motivo o comentario (opcional)"
          aria-label="Observación de la inasistencia (opcional)"
          value={observacion}
          onChange={(evento) => setObservacion(evento.target.value)}
        />
        <button
          type="button"
          className="boton boton--secundario"
          disabled={ocupado}
          onClick={() => onEnviar(observacion)}
        >
          Registrar inasistencia
        </button>
      </div>
    </div>
  )
}

/**
 * Lo que la atencion necesita saber del especialista de la cita: los
 * procedimientos que puede registrar (los activos de alguna de sus
 * especialidades, RB-27) y si es de Fisioterapia, porque entonces la
 * atencion puede ser una sesion del plan de tratamiento (RF-25). El backend
 * valida ambas cosas igual; aqui solo se ofrece lo que va a aceptar.
 */
function useContextoDeLaCita(cita, token) {
  const consulta = useConsulta(
    (senal) =>
      Promise.all([
        listarProcedimientos({}, token, senal),
        // Todos, no solo los de la sede: el especialista de apoyo es de otra
        // (2026-12-14) y sin el no se ofrecia ningun procedimiento (2026-12-15).
        listarEspecialistas({}, token, senal),
        listarProductos({ uso: 'INSUMO' }, token, senal),
        // Solo ordena el catalogo: si falla, se ofrece en orden alfabetico.
        obtenerProcedimientosSugeridos(cita.id, token, senal).catch(() => null),
      ]).then(([procedimientos, especialistas, productos, sugeridos]) => {
        // Sin asignar, la atiende cualquiera de la sede: el backend valida con quien la toma.
        const deLaSede = especialistas.filter((uno) =>
          (uno.sedes ?? []).some((sede) => String(sede.id) === String(cita.sede.id))
        )
        const especialidades = cita.especialista
          ? (especialistas.find((uno) => uno.id === cita.especialista.id)?.especialidades ?? [])
          : [...new Set(deLaSede.flatMap((uno) => uno.especialidades ?? []))]
        return {
          procedimientos: procedimientos.filter((procedimiento) =>
            // RB-27 desde la reunion del 2026-09-04: basta con que compartan una especialidad.
            procedimiento.especialidades.some((especialidad) =>
              especialidades.includes(especialidad.nombre)
            )
          ),
          esDeFisioterapia: especialidades.includes(ESPECIALIDAD_FISIOTERAPIA),
          // Insumos activos, para ajustar lo que la atencion consumio (RB-28).
          productos,
          sugeridos,
        }
      }),
    [cita.id, cita.sede.id, cita.especialista?.id, token],
    { traducir: describirError }
  )
  return consulta
}

/**
 * Registro o correccion de la atencion (RF-10; ADR-097): procedimientos,
 * diagnostico, indicaciones, dolor, proxima cita sugerida y observacion.
 * Si el especialista es de Fisioterapia y el paciente tiene plan activo,
 * propone registrarla como la siguiente sesion, con su evolucion (RF-25).
 *
 * @param {object} sesion la sesion a la que ya pertenece la atencion al
 *     corregirla, o nula; una atencion vinculada no se desvincula
 */
function FormularioAtencion({
  cita,
  token,
  inicial,
  sesion = null,
  titulo,
  aviso = null,
  textoEnviar,
  ocupado,
  onEnviar,
  onCancelar,
}) {
  const [datos, setDatos] = useState(inicial)
  const idCampo = useId()
  const contexto = useContextoDeLaCita(cita, token)
  const esDeFisioterapia = contexto.datos?.esDeFisioterapia ?? false
  // El plan solo hace falta para proponer la sesion de una atencion nueva.
  const planes = useConsulta(
    (senal) => listarPlanes(cita.paciente.id, token, senal),
    [cita.paciente?.id, token],
    {
      activa: esDeFisioterapia && !sesion && Boolean(cita.paciente),
      traducir: describirError,
    }
  )
  const planActivo = sesion ? null : planActivoDe(planes.datos?.planes)
  const vincular =
    Boolean(sesion) || (datos.vincularAlPlan ?? Boolean(planActivo))

  function cambiar(clave, valor) {
    setDatos((previos) => ({ ...previos, [clave]: valor }))
  }

  const [errorInsumos, setErrorInsumos] = useState(null)
  const lista = contexto.datos?.procedimientos ?? []
  // Filtro por nombre (pedido de la clinica del 2026-12-15); los ya marcados
  // siguen a la vista para poder desmarcarlos.
  const [filtroProcedimientos, setFiltroProcedimientos] = useState('')
  const listaFiltrada = lista.filter(
    (procedimiento) =>
      datos.idsProcedimientos.includes(procedimiento.id) ||
      coincide(filtroProcedimientos, procedimiento.nombre)
  )
  const { sugeridos, resto } = sugerirProcedimientos(listaFiltrada, {
    idPrevisto: cita.procedimientoPrevisto?.id,
    ...contexto.datos?.sugeridos,
  })
  const casillaDe = (procedimiento, motivo = null) => (
    <label key={procedimiento.id} className="casilla">
      <input
        type="checkbox"
        checked={datos.idsProcedimientos.includes(procedimiento.id)}
        disabled={ocupado}
        onChange={() => alternarProcedimiento(procedimiento.id)}
      />
      {procedimiento.nombre}
      {/* El espacio separa el nombre de la marca para quien usa lector de pantalla. */}
      {motivo && ' '}
      {motivo && <span className="casilla__marca">{motivo}</span>}
    </label>
  )
  const productos = contexto.datos?.productos ?? []

  /** La propuesta de consumo es la suma de los insumos de los procedimientos elegidos (RB-28). */
  function propuestaPara(idsProcedimientos) {
    return sumarInsumosDe(
      lista.filter((procedimiento) =>
        idsProcedimientos.includes(procedimiento.id)
      )
    )
  }

  // Mientras el especialista no toque los insumos, lo que se muestra es la
  // propuesta derivada de los procedimientos marcados (incluido el previsto
  // al agendar, que llega marcado antes de que cargue el catalogo).
  const insumosMostrados = datos.insumosAjustados
    ? datos.insumos
    : propuestaPara(datos.idsProcedimientos)

  function alternarProcedimiento(idProcedimiento) {
    setDatos((previos) => ({
      ...previos,
      idsProcedimientos: previos.idsProcedimientos.includes(idProcedimiento)
        ? previos.idsProcedimientos.filter(
            (actual) => actual !== idProcedimiento
          )
        : [...previos.idsProcedimientos, idProcedimiento],
    }))
  }

  function cambiarInsumos(insumos) {
    setErrorInsumos(null)
    setDatos((previos) => ({ ...previos, insumos, insumosAjustados: true }))
  }

  function volverAProponer() {
    setErrorInsumos(null)
    setDatos((previos) => ({
      ...previos,
      insumos: [],
      insumosAjustados: false,
    }))
  }

  function alEnviar(evento) {
    evento.preventDefault()
    const problema = motivoDeRechazoInsumos(insumosMostrados)
    if (problema) {
      setErrorInsumos({ mensaje: problema, detalles: [] })
      return
    }
    onEnviar({
      observacion: datos.observacion.trim() || null,
      diagnostico: datos.diagnostico.trim() || null,
      indicaciones: datos.indicaciones.trim() || null,
      dolorInicio: datos.dolorInicio === '' ? null : Number(datos.dolorInicio),
      proximaCitaDias:
        datos.proximaCitaDias === '' ? null : Number(datos.proximaCitaDias),
      idsProcedimientos: datos.idsProcedimientos,
      vincularAlPlan: vincular && (Boolean(sesion) || Boolean(planActivo)),
      evolucion: datos.evolucion.trim() || null,
      insumos: insumosParaApi(insumosMostrados),
    })
  }

  const muestraSesion =
    Boolean(sesion) || (esDeFisioterapia && Boolean(cita.paciente))

  return (
    <form className="tarjeta citas__acciones" onSubmit={alEnviar} noValidate>
      <h2 className="tarjeta__titulo">{titulo}</h2>
      {aviso && <p className="tarjeta__descripcion">{aviso}</p>}
      {contexto.error && (
        <Alerta titulo="No se pudo cargar el catálogo" {...contexto.error} />
      )}

      <fieldset className="campo">
        <legend className="campo__etiqueta">Procedimientos realizados</legend>
        {contexto.cargando && (
          <p className="campo__ayuda">Cargando el catálogo…</p>
        )}
        {!contexto.cargando && lista.length === 0 && (
          <p className="campo__ayuda">
            No hay procedimientos activos para la especialidad de{' '}
            {nombreEspecialista(cita.especialista)}.
          </p>
        )}
        {lista.length > 0 && (
          <input
            type="search"
            className="campo__control citas__filtro-procedimientos"
            aria-label="Filtrar procedimientos"
            placeholder="Filtrar procedimientos por nombre"
            value={filtroProcedimientos}
            disabled={ocupado}
            onChange={(evento) => setFiltroProcedimientos(evento.target.value)}
          />
        )}
        {lista.length > 0 && listaFiltrada.length === 0 && (
          <p className="campo__ayuda">Ningún procedimiento coincide con «{filtroProcedimientos.trim()}».</p>
        )}
        {sugeridos.length > 0 && (
          <div role="group" aria-label="Sugeridos">
            <p className="citas__grupo-procedimientos">Sugeridos</p>
            <div className="casillas">
              {sugeridos.map(({ procedimiento, motivo }) => casillaDe(procedimiento, motivo))}
            </div>
          </div>
        )}
        {resto.length > 0 && (
          <div role="group" aria-label={sugeridos.length > 0 ? 'Todos los demás' : 'Procedimientos'}>
            {sugeridos.length > 0 && <p className="citas__grupo-procedimientos">Todos los demás</p>}
            <div className="casillas">{resto.map((procedimiento) => casillaDe(procedimiento))}</div>
          </div>
        )}
      </fieldset>

      <fieldset className="campo">
        <div className="insumos__propuesta">
          <legend className="campo__etiqueta">Insumos consumidos</legend>
          {datos.insumosAjustados && (
            <button
              type="button"
              className="boton boton--fantasma"
              disabled={ocupado}
              onClick={volverAProponer}
            >
              Volver a proponer desde los procedimientos
            </button>
          )}
        </div>
        {errorInsumos && (
          <Alerta titulo="Revisa los insumos" {...errorInsumos} />
        )}
        <SelectorInsumos
          insumos={insumosMostrados}
          productos={productos}
          deshabilitado={ocupado}
          ayuda="Se proponen al elegir procedimientos; ajusta las cantidades. Se descuentan de la sede de la cita."
          alCambiar={cambiarInsumos}
        />
      </fieldset>

      {muestraSesion && (
        <div className="fisioterapia__sesion-formulario">
          {sesion && (
            <p className="campo__etiqueta">
              Sesión {sesion.numero} de {sesion.sesionesPrevistas} del plan de
              tratamiento
            </p>
          )}
          {!sesion && planes.error && (
            <Alerta titulo="No se pudo comprobar el plan" {...planes.error} />
          )}
          {!sesion && !planes.error && planActivo && (
            <label className="casilla">
              <input
                type="checkbox"
                checked={vincular}
                disabled={ocupado}
                onChange={(evento) =>
                  cambiar('vincularAlPlan', evento.target.checked)
                }
              />
              Registrar como sesión {siguienteSesionDe(planActivo)} de{' '}
              {planActivo.sesionesPrevistas} del plan de tratamiento
            </label>
          )}
          {!sesion && !planes.error && !planActivo && (
            <p className="campo__ayuda">
              {planes.cargando
                ? 'Comprobando el plan de tratamiento…'
                : 'El paciente no tiene un plan de tratamiento activo: la atención no será una sesión.'}
            </p>
          )}
          {vincular && (sesion || planActivo) && (
            <div className="campo">
              <label
                className="campo__etiqueta"
                htmlFor={`${idCampo}-evolucion`}
              >
                Evolución de la sesión
              </label>
              <textarea
                id={`${idCampo}-evolucion`}
                className="campo__control citas__observacion"
                rows={3}
                maxLength={4000}
                value={datos.evolucion}
                disabled={ocupado}
                onChange={(evento) => cambiar('evolucion', evento.target.value)}
              />
              <p className="campo__ayuda">
                El dolor al inicio de abajo es el que dibuja la curva del plan.
              </p>
            </div>
          )}
        </div>
      )}

      <div className="citas__campos">
        <div className="campo">
          <label className="campo__etiqueta" htmlFor={`${idCampo}-dolor`}>
            Dolor al inicio (0 a 10)
          </label>
          <input
            id={`${idCampo}-dolor`}
            className="campo__control"
            type="number"
            min={0}
            max={10}
            value={datos.dolorInicio}
            disabled={ocupado}
            onChange={(evento) => cambiar('dolorInicio', evento.target.value)}
          />
        </div>
        <div className="campo">
          <label className="campo__etiqueta" htmlFor={`${idCampo}-proxima`}>
            Próxima cita sugerida (días)
          </label>
          <input
            id={`${idCampo}-proxima`}
            className="campo__control"
            type="number"
            min={1}
            value={datos.proximaCitaDias}
            disabled={ocupado}
            onChange={(evento) =>
              cambiar('proximaCitaDias', evento.target.value)
            }
          />
          <p className="campo__ayuda">
            Recepción lo ve al agendar la siguiente cita.
          </p>
        </div>
      </div>

      <div className="campo">
        <label className="campo__etiqueta" htmlFor={`${idCampo}-diagnostico`}>
          Diagnóstico
        </label>
        <textarea
          id={`${idCampo}-diagnostico`}
          className="campo__control citas__observacion"
          rows={2}
          maxLength={4000}
          value={datos.diagnostico}
          disabled={ocupado}
          onChange={(evento) => cambiar('diagnostico', evento.target.value)}
        />
      </div>
      <div className="campo">
        <label className="campo__etiqueta" htmlFor={`${idCampo}-indicaciones`}>
          Indicaciones / plan de tratamiento
        </label>
        <textarea
          id={`${idCampo}-indicaciones`}
          className="campo__control citas__observacion"
          rows={3}
          maxLength={4000}
          value={datos.indicaciones}
          disabled={ocupado}
          onChange={(evento) => cambiar('indicaciones', evento.target.value)}
        />
      </div>
      <div className="campo">
        <label className="campo__etiqueta" htmlFor={`${idCampo}-observacion`}>
          Observación
        </label>
        <textarea
          id={`${idCampo}-observacion`}
          className="campo__control citas__observacion"
          rows={3}
          maxLength={4000}
          value={datos.observacion}
          disabled={ocupado}
          onChange={(evento) => cambiar('observacion', evento.target.value)}
        />
      </div>

      <div className="citas__pie-formulario">
        {onCancelar && (
          <button
            type="button"
            className="boton boton--secundario"
            disabled={ocupado}
            onClick={onCancelar}
          >
            Cancelar
          </button>
        )}
        <button aria-busy={ocupado || undefined} type="submit" className="boton" disabled={ocupado}>
          {ocupado ? 'Guardando…' : textoEnviar}
        </button>
      </div>
    </form>
  )
}

function datosDesdeAtencion(atencion) {
  return {
    observacion: atencion.observacion ?? '',
    diagnostico: atencion.diagnostico ?? '',
    indicaciones: atencion.indicaciones ?? '',
    dolorInicio:
      atencion.dolorInicio == null ? '' : String(atencion.dolorInicio),
    proximaCitaDias:
      atencion.proximaCitaDias == null ? '' : String(atencion.proximaCitaDias),
    idsProcedimientos: atencion.procedimientos.map(
      (procedimiento) => procedimiento.id
    ),
    vincularAlPlan: atencion.sesion != null,
    evolucion: atencion.sesion?.evolucion ?? '',
    insumos: insumosDesdeApi(atencion.insumos),
    // Lo registrado ya es lo consumido de verdad: no se vuelve a proponer solo.
    insumosAjustados: true,
  }
}

/**
 * La atencion ya registrada, con sus fotos, sus recetas (RF-16) y la
 * correccion si el rol lo permite (RB-32).
 */
function AtencionRegistrada({ cita, token, puedeEmitirReceta, puedeVenderReceta }) {
  const {
    datos: atencion,
    error,
    actualizar,
  } = useConsulta(
    (senal) => obtenerAtencion(cita.id, token, senal),
    [cita.id, token],
    {
      traducir: describirError,
    }
  )
  const [editando, setEditando] = useState(false)
  const [mostrarSubida, setMostrarSubida] = useState(false)
  const [errorAlGuardar, setErrorAlGuardar] = useState(null)
  const [ocupado, setOcupado] = useState(false)

  async function guardar(datos) {
    setErrorAlGuardar(null)
    setOcupado(true)
    try {
      actualizar(await editarAtencion(cita.id, datos, token))
      setEditando(false)
    } catch (causa) {
      setErrorAlGuardar(describirError(causa))
    } finally {
      setOcupado(false)
    }
  }

  if (error) {
    return (
      <section className="tarjeta">
        <h2 className="tarjeta__titulo">Atención</h2>
        <Alerta titulo="No se pudo cargar la atención" {...error} />
      </section>
    )
  }
  if (!atencion) {
    return (
      <section className="tarjeta">
        <h2 className="tarjeta__titulo">Atención</h2>
        <p className="citas__vacio">Cargando…</p>
      </section>
    )
  }

  if (editando) {
    return (
      <>
        {errorAlGuardar && (
          <Alerta titulo="No se pudo guardar" {...errorAlGuardar} />
        )}
        <FormularioAtencion
          cita={cita}
          token={token}
          inicial={datosDesdeAtencion(atencion)}
          sesion={atencion.sesion}
          titulo="Corregir atención"
          textoEnviar="Guardar cambios"
          ocupado={ocupado}
          onEnviar={guardar}
          onCancelar={() => setEditando(false)}
        />
      </>
    )
  }

  const datos = [
    [
      'Plan de tratamiento',
      atencion.sesion
        ? `Sesión ${atencion.sesion.numero} de ${atencion.sesion.sesionesPrevistas}`
        : null,
    ],
    ['Evolución de la sesión', atencion.sesion?.evolucion],
    [
      'Procedimientos',
      atencion.procedimientos
        // Lo que cubre un paquete dice su sesion y no se cobra aparte (ADR-125).
        .map((p) =>
          p.paquete
            ? `${p.nombre} (${p.paquete.nombre}${p.paquete.numero ? `, sesión ${p.paquete.numero} de ${p.paquete.sesiones}` : ''})`
            : `${p.nombre} (${formatearPrecio(p.precio)})`
        )
        .join(', '),
    ],
    [
      'Insumos consumidos',
      (atencion.insumos ?? []).map(describirInsumo).join(', '),
    ],
    // Solo los procedimientos se cobran; los insumos son costo del tratamiento (ADR-104).
    [
      'Importe de la cita',
      atencion.importeTotal == null
        ? null
        : formatearPrecio(atencion.importeTotal),
    ],
    ['Diagnóstico', atencion.diagnostico],
    ['Indicaciones', atencion.indicaciones],
    [
      'Dolor al inicio',
      atencion.dolorInicio == null ? null : `${atencion.dolorInicio} / 10`,
    ],
    [
      'Próxima cita sugerida',
      atencion.proximaCitaDias == null
        ? null
        : `en ${atencion.proximaCitaDias} días`,
    ],
    ['Observación', atencion.observacion],
  ].filter(([, valor]) => valor)

  return (
    <section className="tarjeta">
      <div className="citas__tarjeta-cabecera">
        <h2 className="tarjeta__titulo">Atención</h2>
        {atencion.editablePorUsuarioActual && (
          <button
            type="button"
            className="boton boton--secundario"
            onClick={() => setEditando(true)}
          >
            Corregir
          </button>
        )}
      </div>
      <p className="citas__vacio">
        Registrada el {formatearFechaHora(atencion.registradaEn)}
        {atencion.registradaPor ? ` por ${atencion.registradaPor}` : ''}
        {atencion.modificadaEn
          ? `. Corregida el ${formatearFechaHora(atencion.modificadaEn)} por ${atencion.modificadaPor}`
          : ''}
        .
      </p>
      {datos.length === 0 ? (
        <p>Sin detalle registrado.</p>
      ) : (
        <dl className="citas__atencion-datos">
          {datos.map(([etiqueta, valor]) => (
            <div key={etiqueta}>
              <dt>{etiqueta}</dt>
              <dd>{valor}</dd>
            </div>
          ))}
        </dl>
      )}

      {cita.paciente && (
        <div className="citas__fotos">
          <div className="citas__tarjeta-cabecera">
            <h3 className="tarjeta__titulo">Fotos de la atención</h3>
            <button
              type="button"
              className="boton boton--secundario"
              onClick={() => setMostrarSubida((actual) => !actual)}
            >
              <Icono nombre="mas" tamano={16} />
              Subir foto
            </button>
          </div>
          {mostrarSubida && (
            <SubirDocumento
              idPaciente={cita.paciente.id}
              idAtencion={atencion.id}
              tipoFijo="FOTOGRAFIA"
              token={token}
              alSubir={(documento) => {
                actualizar((previa) => ({
                  ...previa,
                  fotos: [documento, ...previa.fotos],
                }))
                setMostrarSubida(false)
              }}
            />
          )}
          {atencion.fotos.length === 0 ? (
            <p className="citas__vacio">
              Sin fotos. Quedan también en la historia clínica del paciente.
            </p>
          ) : (
            <ListaDocumentos
              idPaciente={cita.paciente.id}
              documentos={atencion.fotos}
              token={token}
              alEliminar={(idDocumento) =>
                actualizar((previa) => ({
                  ...previa,
                  fotos: previa.fotos.filter((foto) => foto.id !== idDocumento),
                }))
              }
            />
          )}
        </div>
      )}

      {cita.paciente && (
        <Recetas
          cita={cita}
          token={token}
          puedeEmitir={puedeEmitirReceta}
          puedeVender={puedeVenderReceta}
        />
      )}
    </section>
  )
}
