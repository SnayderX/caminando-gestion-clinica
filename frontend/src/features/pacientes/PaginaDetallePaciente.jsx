import { useState } from 'react'
import { Link, useParams, useSearchParams } from 'react-router-dom'
import { formatearCelular } from '../../lib/texto.js'
import { tonoAvatar } from '../../lib/avatar.js'
import { useConsulta } from '../../lib/useConsulta.js'
import Alerta from '../../shared/Alerta.jsx'
import EstadoVacio from '../../shared/EstadoVacio.jsx'
import EtiquetaNuevo from '../../shared/EtiquetaNuevo.jsx'
import { BotonCopiar, EnlaceWhatsapp } from '../../shared/AtajosContacto.jsx'
import Icono from '../../shared/Icono.jsx'
import { useAuth } from '../auth/useAuth.js'
import {
  esAdministracion,
  puedeGestionarCitas,
  puedeGestionarPacientes,
  puedeVerCobranza,
  puedeVerHistoriaClinica,
} from '../auth/roles.js'
import {
  claseDeEstado,
  etiquetaDeEstado,
  formatearFechaHora,
  inicialesDe,
  nombreEspecialista,
} from '../citas/citas.js'
import { listarDocumentos } from '../documentos/api.js'
import ListaDocumentos from '../documentos/ListaDocumentos.jsx'
import SubirDocumento from '../documentos/SubirDocumento.jsx'
import EvaluacionFisioterapeutica from '../fisioterapia/EvaluacionFisioterapeutica.jsx'
import PlanTratamiento from '../fisioterapia/PlanTratamiento.jsx'
import { listarPlanes } from '../fisioterapia/api.js'
import { describirError as describirErrorFisioterapia } from '../fisioterapia/errores.js'
import Antecedentes from '../historia-clinica/Antecedentes.jsx'
import EvaluacionPodologica from '../historia-clinica/EvaluacionPodologica.jsx'
import { obtenerCatalogoHistoria, obtenerHistoriaClinica } from '../historia-clinica/api.js'
import '../historia-clinica/historia.css'
import PaquetesDelPaciente from '../paquetes/PaquetesDelPaciente.jsx'
import { formatearPrecio } from '../procedimientos/datosProcedimiento.js'
import RecordatoriosDelPaciente from '../recordatorios/RecordatoriosDelPaciente.jsx'
import { listarCitasDePaciente, marcarProblematico, obtenerPaciente } from './api.js'
import HistorialAnterior from './HistorialAnterior.jsx'
import { codigosArchivoAnterior, documentoDe, edadDesde, tipoDocumento } from './datosPaciente.js'
import { describirError } from './errores.js'
import './pacientes.css'

/** Datos de la persona que cuentan para saber si su ficha esta completa. */
const DATOS_DE_LA_FICHA = [
  'nombres',
  'apellidos',
  'dni',
  'fechaNacimiento',
  'telefono',
  'celular',
  'email',
  'domicilio',
]

const TAB_HISTORIA = 'historia'
const TAB_DATOS = 'datos'
const TAB_CITAS = 'citas'
const TAB_PAQUETES = 'paquetes'
const TAB_ANTERIOR = 'anterior'
const TABS = [
  { valor: TAB_HISTORIA, etiqueta: 'Historia clínica' },
  { valor: TAB_DATOS, etiqueta: 'Datos personales' },
  { valor: TAB_CITAS, etiqueta: 'Citas' },
  // Paquetes en cuotas y recordatorios (reunion del 2026-10-08, ADR-125): cobranza.
  { valor: TAB_PAQUETES, etiqueta: 'Paquetes y recordatorios' },
  // Lo que tuvo antes de Caminando (ADR-129): misma puerta que la historia.
  { valor: TAB_ANTERIOR, etiqueta: 'Historial del sistema anterior' },
]

/**
 * Ficha del paciente (CU-06): encabezado con sus datos principales y
 * pestañas (Historia clínica, Datos personales, Citas, ...) sobre la misma
 * consulta inicial, en vez de pantallas separadas para cada una.
 *
 * El código y la sede de registro se muestran como datos fijos: no se editan
 * nunca (ADR-025, ADR-065, ADR-067).
 */
export default function PaginaDetallePaciente() {
  const { id } = useParams()
  const { usuario, token } = useAuth()
  const [parametros, setParametros] = useSearchParams()

  // Caja no entra a la historia clinica ni a los documentos (RF-21, ADR-117):
  // la pestaña ni se ofrece ni se pide.
  const puedeVerHistoria = puedeVerHistoriaClinica(usuario)
  // El Especialista no ve cobranza (ADR-091, ADR-125).
  const veCobranza = puedeVerCobranza(usuario)
  const tabsDisponibles = TABS.filter(
    (t) =>
      (![TAB_HISTORIA, TAB_ANTERIOR].includes(t.valor) || puedeVerHistoria) &&
      (t.valor !== TAB_PAQUETES || veCobranza)
  )

  const tabPedida = parametros.get('tab')
  const tab = tabsDisponibles.some((t) => t.valor === tabPedida) ? tabPedida : tabsDisponibles[0].valor

  // Las tres consultas viajan juntas: la ficha no tiene nada que mostrar
  // hasta tener paciente, historia y documentos.
  const { datos, error, cargando, actualizar } = useConsulta(
    (senal) =>
      puedeVerHistoria
        ? Promise.all([
            obtenerPaciente(id, token, senal),
            obtenerHistoriaClinica(id, token, senal),
            listarDocumentos(id, token, senal),
          ]).then(([paciente, historia, documentos]) => ({
            paciente,
            historia,
            documentos,
          }))
        : obtenerPaciente(id, token, senal).then((paciente) => ({
            paciente,
            historia: null,
            documentos: null,
          })),
    [token, id, puedeVerHistoria],
    { traducir: describirError }
  )

  function cambiarTab(valor) {
    setParametros(valor === TAB_HISTORIA ? {} : { tab: valor })
  }

  // Subir o eliminar ya devuelven lo necesario: se ajusta la lista en memoria
  // en vez de volver a pedir la ficha entera.
  function alSubirDocumento(documento) {
    actualizar((previos) => ({
      ...previos,
      documentos: [documento, ...previos.documentos],
    }))
  }

  function alEliminarDocumento(idDocumento) {
    actualizar((previos) => ({
      ...previos,
      documentos: previos.documentos.filter((d) => d.id !== idDocumento),
    }))
  }

  // Antecedentes y evaluacion devuelven el bloque guardado: se pisa en la
  // historia en memoria, sin volver a pedir la ficha (Fase 2, ADR-097).
  function alGuardarAntecedentes(antecedentes) {
    actualizar((previos) => ({
      ...previos,
      historia: { ...previos.historia, antecedentes },
    }))
  }

  function alGuardarEvaluacion(evaluacionPodologica) {
    actualizar((previos) => ({
      ...previos,
      historia: { ...previos.historia, evaluacionPodologica },
    }))
  }

  function alGuardarEvaluacionFisioterapeutica(evaluacionFisioterapeutica) {
    actualizar((previos) => ({
      ...previos,
      historia: { ...previos.historia, evaluacionFisioterapeutica },
    }))
  }

  // La marca de problematico devuelve el paciente completo: se pisa en memoria.
  function alCambiarMarca(paciente) {
    actualizar((previos) => ({ ...previos, paciente }))
  }

  if (cargando) {
    return (
      <div className="pagina pacientes">
        <p className="pacientes__vacio">Cargando el paciente…</p>
      </div>
    )
  }

  if (error) {
    return (
      <div className="pagina pacientes">
        <Link className="pacientes__volver" to="/pacientes">
          ← Pacientes
        </Link>
        <Alerta titulo="No se pudo abrir" {...error} />
      </div>
    )
  }

  const { paciente, historia, documentos } = datos
  const nombre =
    [paciente.nombres, paciente.apellidos].filter(Boolean).join(' ') ||
    'Paciente sin nombre registrado'
  const edad = edadDesde(paciente.fechaNacimiento)
  // La marca de problemático la cambia la administración (ADR-123).
  const esAdministrador = esAdministracion(usuario)

  return (
    <div className="pagina pacientes">
      <header className="perfil">
        <div className="perfil__banda" aria-hidden="true" />
        <div className="perfil__cuerpo">
          <span
            className={`avatar perfil__avatar ${tonoAvatar(nombre)}`}
            aria-hidden="true"
          >
            {inicialesDe(nombre)}
          </span>
          <div className="pacientes__ficha-titulo">
            <div className="pacientes__ficha-nombre-fila">
              <h1 className="pagina__titulo">{nombre}</h1>
              {paciente.nuevo && <EtiquetaNuevo texto="Paciente nuevo" />}
              <span className="etiqueta etiqueta--primaria">
                {paciente.codigo}
              </span>
              {paciente.codigoArchivo && (
                <span className="etiqueta" title="Código de archivo de Caminando">
                  Archivo {paciente.codigoArchivo}
                </span>
              )}
              {paciente.problematico && (
                <span className="etiqueta etiqueta--error">
                  Paciente problemático
                </span>
              )}
              {historia?.inasistenciasRecurrentes && (
                <span
                  className="etiqueta etiqueta--aviso"
                  title={`${historia.inasistenciasRecientes} inasistencias en ${historia.mesesInasistencias} meses`}
                >
                  Inasistencias recurrentes
                </span>
              )}
              {(historia?.antecedentes.condiciones ?? []).map((condicion) => (
                <span
                  key={condicion.codigo}
                  className="etiqueta etiqueta--aviso"
                >
                  {condicion.nombre}
                </span>
              ))}
            </div>
            {/* El codigo de las carpetas de antes (decision del 2026-12-12): destacado. */}
            {codigosArchivoAnterior(paciente.codigoArchivoAnterior).length > 0 && (
              <p className="pacientes__archivo-anterior">
                <Icono nombre="documentos" tamano={18} />
                <span className="pacientes__archivo-anterior-etiqueta">Archivo en el sistema anterior</span>
                {codigosArchivoAnterior(paciente.codigoArchivoAnterior).map(({ codigo, sede }) => (
                  <span key={codigo + sede} className="pacientes__archivo-anterior-codigo">
                    {codigo}
                    {sede && <span className="pacientes__archivo-anterior-sede"> · {sede}</span>}
                  </span>
                ))}
              </p>
            )}
            <ul className="perfil__datos">
              {paciente.dni && (
                <DatoPerfil icono="identidad">{documentoDe(paciente)}</DatoPerfil>
              )}
              {edad !== null && (
                <DatoPerfil icono="edad">{edad} años</DatoPerfil>
              )}
              {paciente.celular && (
                <CelularPerfil celular={paciente.celular} nombre={nombre} />
              )}
              {paciente.especialistaPreferido && (
                <DatoPerfil icono="especialistas">
                  Prefiere a{' '}
                  {nombreEspecialista(paciente.especialistaPreferido)}
                </DatoPerfil>
              )}
              <DatoPerfil icono="sede">
                Registrada en <strong>{paciente.sedeRegistro.nombre}</strong>
              </DatoPerfil>
            </ul>
          </div>
          <div className="pagina__acciones">
            {puedeGestionarPacientes(usuario) && (
              <Link
                className="boton boton--secundario"
                to={`/pacientes/${id}/editar`}
              >
                Editar
              </Link>
            )}
            {puedeGestionarCitas(usuario) && (
              <Link className="boton" to={`/citas/nueva?idPaciente=${id}`}>
                <Icono nombre="mas" />
                Nueva cita
              </Link>
            )}
          </div>
        </div>
      </header>

      {/* Paciente nuevo (decision del 2026-12-08): que se vea antes que nada. */}
      {paciente.nuevo && (
        <div className="pacientes__aviso-nuevo" role="note">
          <span className="pacientes__aviso-nuevo-icono" aria-hidden="true">
            <Icono nombre="nuevo" tamano={22} />
          </span>
          <p>
            <strong>Primera vez en la clínica.</strong> No tiene ninguna atención
            registrada, ni en Caminando ni en el sistema anterior.
          </p>
        </div>
      )}

      <MarcaProblematico
        paciente={paciente}
        esAdministrador={esAdministrador}
        token={token}
        alCambiar={alCambiarMarca}
      />

      <div className="pestanas pacientes__pestanas" role="tablist">
        {tabsDisponibles.map((t) => (
          <button
            key={t.valor}
            type="button"
            role="tab"
            aria-selected={tab === t.valor}
            className="pestana"
            onClick={() => cambiarTab(t.valor)}
          >
            {t.etiqueta}
          </button>
        ))}
      </div>

      {tab === TAB_HISTORIA && puedeVerHistoria && (
        <SeccionHistoria
          idPaciente={id}
          historia={historia}
          documentos={documentos}
          token={token}
          roles={usuario.roles}
          alSubir={alSubirDocumento}
          alEliminar={alEliminarDocumento}
          alGuardarAntecedentes={alGuardarAntecedentes}
          alGuardarEvaluacion={alGuardarEvaluacion}
          alGuardarEvaluacionFisioterapeutica={alGuardarEvaluacionFisioterapeutica}
        />
      )}
      {tab === TAB_DATOS && (
        <SeccionDatos paciente={paciente} puedeEditar={puedeGestionarPacientes(usuario)} />
      )}
      {tab === TAB_CITAS && <SeccionCitas idPaciente={id} token={token} />}
      {tab === TAB_PAQUETES && veCobranza && (
        <div className="pacientes__cobranza">
          <PaquetesDelPaciente idPaciente={Number(id)} usuario={usuario} token={token} />
          <RecordatoriosDelPaciente idPaciente={Number(id)} usuario={usuario} token={token} />
        </div>
      )}
      {tab === TAB_ANTERIOR && puedeVerHistoria && <HistorialAnterior idPaciente={id} token={token} />}
    </div>
  )
}

function SeccionHistoria({
  idPaciente,
  historia,
  documentos,
  token,
  roles,
  alSubir,
  alEliminar,
  alGuardarAntecedentes,
  alGuardarEvaluacion,
  alGuardarEvaluacionFisioterapeutica,
}) {
  const [mostrarSubida, setMostrarSubida] = useState(false)
  // Las listas fijas solo hacen falta para editar: si tardan, la ficha ya se ve.
  const catalogo = useConsulta((senal) => obtenerCatalogoHistoria(token, senal), [token], {
    traducir: describirError,
  })
  // Los planes de Fisioterapia van aparte de la historia (Fase 2, RF-25); su
  // respuesta ya dice si el usuario es fisioterapeuta y puede gestionarlos.
  const planes = useConsulta((senal) => listarPlanes(idPaciente, token, senal), [token, idPaciente], {
    traducir: describirErrorFisioterapia,
  })
  const puedeGestionarFisioterapia = planes.datos?.puedeGestionar ?? false
  const esEspecialista = roles.includes('ESPECIALISTA')
  // Caja consulta la historia pero no la escribe; el backend lo exige igual.
  const puedeEditarAntecedentes = roles.some((rol) =>
    ['ESPECIALISTA', 'RECEPCION', 'ADMINISTRADOR', 'JEFE_AREA'].includes(rol)
  )

  return (
    <div className="area">
      <div className="pacientes__ficha-principal">
        <Antecedentes
          idPaciente={idPaciente}
          antecedentes={historia.antecedentes}
          catalogo={catalogo.datos}
          token={token}
          puedeEditar={puedeEditarAntecedentes}
          alGuardar={alGuardarAntecedentes}
        />

        <EvaluacionPodologica
          idPaciente={idPaciente}
          evaluacion={historia.evaluacionPodologica}
          catalogo={catalogo.datos}
          token={token}
          puedeEditar={esEspecialista}
          alGuardar={alGuardarEvaluacion}
        />

        <EvaluacionFisioterapeutica
          idPaciente={idPaciente}
          evaluacion={historia.evaluacionFisioterapeutica}
          token={token}
          puedeEditar={puedeGestionarFisioterapia}
          alGuardar={alGuardarEvaluacionFisioterapeutica}
        />

        {planes.error ? (
          <section className="tarjeta">
            <h2 className="tarjeta__titulo">Plan de tratamiento</h2>
            <Alerta titulo="No se pudo cargar" {...planes.error} />
          </section>
        ) : (
          <PlanTratamiento
            idPaciente={idPaciente}
            planes={planes.datos}
            cargando={planes.cargando}
            evaluacion={historia.evaluacionFisioterapeutica}
            token={token}
            alCambiar={planes.actualizar}
          />
        )}

        <section className="tarjeta">
          <div className="pacientes__tarjeta-cabecera">
            <h2 className="tarjeta__titulo">Atenciones</h2>
            <span className="etiqueta">
              {historia.atenciones.length}{' '}
              {historia.atenciones.length === 1 ? 'registrada' : 'registradas'}
            </span>
          </div>
          {historia.atenciones.length === 0 ? (
            <p className="historia__vacio">Todavía no hay atenciones registradas.</p>
          ) : (
            <ul className="historia__atenciones">
              {historia.atenciones.map((atencion) => (
                <li key={atencion.id} className="historia__atencion">
                  <p className="historia__atencion-titulo">
                    {atencion.motivo || 'Consulta'}
                    <span className="historia__atencion-meta">
                      {formatearFechaHora(atencion.fechaCita)} ·{' '}
                      {atencion.especialista.nombre}
                    </span>
                  </p>
                  {atencion.procedimientos.length > 0 && (
                    <p className="historia__atencion-cuerpo">
                      <strong>Procedimientos:</strong> {atencion.procedimientos.join(', ')}
                    </p>
                  )}
                  {atencion.diagnostico && (
                    <p className="historia__atencion-cuerpo">
                      <strong>Diagnóstico:</strong> {atencion.diagnostico}
                    </p>
                  )}
                  {atencion.importeTotal != null && Number(atencion.importeTotal) > 0 && (
                    <p className="historia__atencion-cuerpo">
                      <strong>Importe:</strong> {formatearPrecio(atencion.importeTotal)}
                    </p>
                  )}
                  {atencion.observacion && (
                    <p className="historia__atencion-cuerpo">{atencion.observacion}</p>
                  )}
                </li>
              ))}
            </ul>
          )}
        </section>

        <section className="tarjeta">
          <div className="pacientes__tarjeta-cabecera">
            <h2 className="tarjeta__titulo">Documentos</h2>
            <button
              type="button"
              className="boton boton--secundario"
              onClick={() => setMostrarSubida((actual) => !actual)}
            >
              <Icono nombre="mas" tamano={16} />
              Subir documento
            </button>
          </div>
          {mostrarSubida && (
            <SubirDocumento
              idPaciente={idPaciente}
              token={token}
              alSubir={(documento) => {
                alSubir(documento)
                setMostrarSubida(false)
              }}
            />
          )}
          {documentos.length === 0 ? (
            <p className="historia__vacio">
              Todavía no hay documentos en esta historia clínica.
            </p>
          ) : (
            <ListaDocumentos
              idPaciente={idPaciente}
              documentos={documentos}
              token={token}
              alEliminar={alEliminar}
            />
          )}
        </section>
      </div>

      <aside className="panel">
        <section className="tarjeta">
          <h2 className="tarjeta__titulo">Última cita</h2>
          {historia.ultimaCita ? (
            <dl className="lista-datos">
              <div>
                <dt>Fecha</dt>
                <dd>{formatearFechaHora(historia.ultimaCita.fechaHoraInicio)}</dd>
              </div>
              <div>
                <dt>Podólogo</dt>
                <dd>{nombreEspecialista(historia.ultimaCita.especialista)}</dd>
              </div>
              <div>
                <dt>Estado</dt>
                <dd>
                  <span className={`etiqueta ${claseDeEstado(historia.ultimaCita.estado)}`}>
                    {etiquetaDeEstado(historia.ultimaCita.estado)}
                  </span>
                </dd>
              </div>
              <div>
                <dt>Sede</dt>
                <dd>{historia.ultimaCita.sede.nombre}</dd>
              </div>
            </dl>
          ) : (
            <p className="historia__vacio">Todavía no tiene ninguna cita.</p>
          )}
        </section>

        <section className="tarjeta">
          <h2 className="tarjeta__titulo">Sedes donde se atendió</h2>
          {historia.sedesDondeSeAtendio.length === 0 ? (
            <p className="historia__vacio">Todavía no fue atendido en ninguna.</p>
          ) : (
            <div className="pacientes__sedes-atendio">
              {historia.sedesDondeSeAtendio.map((sede) => (
                <span key={sede.id} className="etiqueta">
                  {sede.nombre}
                </span>
              ))}
            </div>
          )}
          <p className="campo__ayuda">
            Se derivan de sus citas. La sede de registro no cambia.
          </p>
        </section>

        <section className="tarjeta">
          <h2 className="tarjeta__titulo">Asistencia</h2>
          <div className="indicador">
            <div>
              <p className="indicador__cifra">{historia.inasistenciasRecientes}</p>
              <p className="indicador__etiqueta">
                {historia.inasistenciasRecientes === 1
                  ? 'inasistencia'
                  : 'inasistencias'}{' '}
                en {historia.mesesInasistencias} meses
              </p>
            </div>
          </div>
        </section>
      </aside>
    </div>
  )
}

/**
 * Marca de paciente problematico (reunion del 2026-09-04): todos la ven con
 * su motivo; solo Administracion la pone y la quita. El backend lo exige.
 */
function MarcaProblematico({ paciente, esAdministrador, token, alCambiar }) {
  const [editando, setEditando] = useState(false)
  const [motivo, setMotivo] = useState('')
  const [error, setError] = useState(null)
  const [enviando, setEnviando] = useState(false)

  if (!paciente.problematico && !esAdministrador) return null

  async function enviar(problematico) {
    setError(null)
    setEnviando(true)
    try {
      const actualizado = await marcarProblematico(paciente.id, { problematico, motivo }, token)
      alCambiar(actualizado)
      setEditando(false)
      setMotivo('')
    } catch (causa) {
      setError(describirError(causa))
    } finally {
      setEnviando(false)
    }
  }

  if (paciente.problematico) {
    return (
      <div className="alerta alerta--aviso pacientes__problematico" role="note">
        <Icono nombre="alerta" className="alerta__icono" />
        <div className="pacientes__problematico-cuerpo">
          <p className="alerta__titulo">Paciente problemático</p>
          <p>{paciente.motivoProblematico}</p>
          {error && <p className="campo__error">{error.mensaje}</p>}
        </div>
        {esAdministrador && (
          <button
            type="button"
            className="boton boton--secundario"
            disabled={enviando}
            onClick={() => enviar(false)}
          >
            Quitar marca
          </button>
        )}
      </div>
    )
  }

  if (!editando) {
    return (
      <div className="pacientes__marcar">
        <button type="button" className="boton boton--fantasma" onClick={() => setEditando(true)}>
          Marcar como problemático
        </button>
      </div>
    )
  }

  return (
    <form
      className="tarjeta pacientes__marcar-formulario"
      onSubmit={(evento) => {
        evento.preventDefault()
        if (motivo.trim() === '') {
          setError({ mensaje: 'Indica el motivo.', detalles: [] })
          return
        }
        enviar(true)
      }}
      noValidate
    >
      <div className="campo">
        <label className="campo__etiqueta" htmlFor="motivo-problematico">
          Motivo
        </label>
        <textarea
          id="motivo-problematico"
          className="campo__control"
          rows={2}
          maxLength={500}
          value={motivo}
          disabled={enviando}
          aria-invalid={error ? true : undefined}
          onChange={(evento) => {
            setMotivo(evento.target.value)
            setError(null)
          }}
        />
        {error ? (
          <p className="campo__error">{error.mensaje}</p>
        ) : (
          <p className="campo__ayuda">Lo verán todos los roles, en todas las sedes.</p>
        )}
      </div>
      <div className="pacientes__pie-formulario">
        <button
          type="button"
          className="boton boton--secundario"
          disabled={enviando}
          onClick={() => {
            setEditando(false)
            setMotivo('')
            setError(null)
          }}
        >
          Cancelar
        </button>
        <button aria-busy={enviando || undefined} type="submit" className="boton" disabled={enviando}>
          {enviando ? 'Guardando…' : 'Marcar como problemático'}
        </button>
      </div>
    </form>
  )
}

/** «19 de septiembre de 2004», sin que la zona horaria lo corra un dia. */
function fechaDeNacimiento(fecha) {
  return new Date(`${fecha}T00:00:00`).toLocaleDateString('es-PE', {
    day: 'numeric',
    month: 'long',
    year: 'numeric',
  })
}

/**
 * Datos personales en tres grupos (quien es, como ubicarla y su ficha en la
 * clinica), con atajos para copiar o escribir y un indicador de cuanto de
 * la ficha esta registrado. Lo que falta se ve como guion, no en blanco.
 */
function SeccionDatos({ paciente, puedeEditar }) {
  const nombre = [paciente.nombres, paciente.apellidos].filter(Boolean).join(' ')
  const registrados = DATOS_DE_LA_FICHA.filter((clave) => paciente[clave]).length
  const total = DATOS_DE_LA_FICHA.length
  const edad = edadDesde(paciente.fechaNacimiento)

  return (
    <section className="datos-personales" aria-labelledby="datos-personales-titulo">
      <header className="tarjeta datos-personales__cabecera">
        <div className="datos-personales__resumen">
          <h2 className="tarjeta__titulo" id="datos-personales-titulo">
            Datos personales
          </h2>
          <p className="campo__ayuda">
            {registrados === total
              ? 'La ficha tiene todos sus datos registrados.'
              : total - registrados === 1
                ? 'Falta 1 dato por registrar.'
                : `Faltan ${total - registrados} datos por registrar.`}
          </p>
        </div>
        <div
          className="datos-personales__avance"
          role="img"
          aria-label={`${registrados} de ${total} datos registrados`}
        >
          <span className="datos-personales__avance-cifra" aria-hidden="true">
            {registrados}/{total}
          </span>
          <span
            className={`datos-personales__avance-tramos${registrados === total ? ' datos-personales__avance-tramos--completa' : ''}`}
            aria-hidden="true"
          >
            {DATOS_DE_LA_FICHA.map((clave) => (
              <span
                key={clave}
                className={`datos-personales__tramo${paciente[clave] ? ' datos-personales__tramo--lleno' : ''}`}
              />
            ))}
          </span>
        </div>
        {puedeEditar && (
          <Link className="boton boton--secundario" to={`/pacientes/${paciente.id}/editar`}>
            Editar datos
          </Link>
        )}
      </header>

      <div className="datos-personales__grupos">
        <GrupoDatos icono="identidad" titulo="Identidad">
          <FilaDato etiqueta="Nombres" valor={paciente.nombres} />
          <FilaDato etiqueta="Apellidos" valor={paciente.apellidos} />
          <FilaDato
            etiqueta={tipoDocumento(paciente.tipoDocumento).etiqueta}
            valor={paciente.dni}
          >
            <BotonCopiar
              texto={paciente.dni}
              que={`el ${tipoDocumento(paciente.tipoDocumento).corta}`}
              aviso="Documento copiado"
            />
          </FilaDato>
          <FilaDato
            etiqueta="Fecha de nacimiento"
            valor={paciente.fechaNacimiento && fechaDeNacimiento(paciente.fechaNacimiento)}
            detalle={edad !== null ? `${edad} años` : null}
          />
        </GrupoDatos>

        <GrupoDatos icono="telefono" titulo="Contacto">
          <FilaDato etiqueta="Celular" valor={formatearCelular(paciente.celular)}>
            <BotonCopiar texto={paciente.celular} que="el celular" aviso="Celular copiado" />
            <EnlaceWhatsapp celular={paciente.celular} nombre={nombre} />
          </FilaDato>
          <FilaDato etiqueta="Teléfono" valor={paciente.telefono}>
            <BotonCopiar texto={paciente.telefono} que="el teléfono" aviso="Teléfono copiado" />
          </FilaDato>
          <FilaDato
            etiqueta="Email"
            valor={
              paciente.email && (
                <a className="datos-personales__enlace" href={`mailto:${paciente.email}`}>
                  {paciente.email}
                </a>
              )
            }
          >
            <BotonCopiar texto={paciente.email} que="el email" aviso="Email copiado" />
          </FilaDato>
          <FilaDato etiqueta="Domicilio" valor={paciente.domicilio} />
        </GrupoDatos>

        <GrupoDatos icono="historia" titulo="En la clínica">
          <FilaDato etiqueta="Código de paciente" valor={paciente.codigo}>
            <BotonCopiar texto={paciente.codigo} que="el código" aviso="Código copiado" />
          </FilaDato>
          <FilaDato
            etiqueta="Código de archivo"
            valor={paciente.codigoArchivo}
            vacio="Sin apellidos todavía"
          />
          {paciente.codigoArchivoAnterior && (
            <FilaDato
              etiqueta="Archivo en el sistema anterior"
              valor={paciente.codigoArchivoAnterior}
            />
          )}
          <FilaDato etiqueta="Sede de registro" valor={paciente.sedeRegistro?.nombre} />
          <FilaDato
            etiqueta="Especialista preferido"
            valor={
              paciente.especialistaPreferido && nombreEspecialista(paciente.especialistaPreferido)
            }
            vacio="Sin preferencia"
          />
        </GrupoDatos>
      </div>
    </section>
  )
}

function GrupoDatos({ icono, titulo, children }) {
  return (
    <section className="tarjeta datos-personales__grupo">
      <h3 className="datos-personales__grupo-titulo">
        <span className="datos-personales__grupo-icono" aria-hidden="true">
          <Icono nombre={icono} tamano={18} />
        </span>
        {titulo}
      </h3>
      <dl className="datos-personales__lista">{children}</dl>
    </section>
  )
}

/** Una fila: etiqueta, valor (o guion si falta) y sus atajos a la derecha. */
function FilaDato({ etiqueta, valor, detalle = null, vacio = '—', children }) {
  const falta = valor === null || valor === undefined || valor === ''
  return (
    <div className="datos-personales__fila">
      <dt>{etiqueta}</dt>
      <dd className={falta ? 'datos-personales__falta' : undefined}>
        <span className="datos-personales__valor">
          {falta ? vacio : valor}
          {!falta && detalle && <span className="datos-personales__detalle">{detalle}</span>}
        </span>
        {!falta && children && <span className="datos-personales__atajos">{children}</span>}
      </dd>
    </div>
  )
}

/** La pestaña muestra las citas más recientes del paciente, sin paginador propio. */
const TAMANO_CITAS = 20

/** Un dato de la cabecera del paciente, con su icono. */
function DatoPerfil({ icono, children }) {
  return (
    <li className="perfil__dato">
      <Icono nombre={icono} tamano={16} />
      <span>{children}</span>
    </li>
  )
}

/**
 * Celular del paciente con dos atajos: copiarlo y abrir el chat de WhatsApp.
 * El enlace solo aparece con un celular peruano de 9 digitos que empieza en
 * 9; con otro formato no se adivina el prefijo.
 */
function CelularPerfil({ celular, nombre }) {
  return (
    <li className="perfil__dato">
      <Icono nombre="telefono" tamano={16} />
      <span>{formatearCelular(celular)}</span>
      <BotonCopiar texto={celular} que={`el celular de ${nombre}`} aviso="Celular copiado" />
      <EnlaceWhatsapp celular={celular} nombre={nombre} />
    </li>
  )
}

function SeccionCitas({ idPaciente, token }) {
  const { datos, error, cargando } = useConsulta(
    (senal) =>
      listarCitasDePaciente(idPaciente, { tamano: TAMANO_CITAS }, token, senal),
    [token, idPaciente],
    { traducir: describirError }
  )

  const citas = datos?.contenido ?? []
  const incompleto = (datos?.totalElementos ?? 0) > citas.length

  return (
    <section className="tarjeta pacientes__citas">
      {error && <Alerta titulo="No se pudo cargar" {...error} />}
      {!error && cargando && <p className="pacientes__vacio">Cargando…</p>}
      {!error && !cargando && citas.length === 0 && (
        <EstadoVacio icono="citas" titulo="Todavía no tiene ninguna cita." />
      )}
      {!error && !cargando && citas.length > 0 && (
        <>
          {/* Linea de tiempo, de la mas reciente a la mas antigua: el punto
              lleva el color del estado y la tarjeta lo dice escrito. */}
          <ol className="linea-tiempo">
            {citas.map((cita) => (
              <li
                key={cita.id}
                className={`linea-tiempo__item linea-tiempo__item--${cita.estado.toLowerCase()}`}
              >
                <span className="linea-tiempo__punto" aria-hidden="true" />
                <div className="linea-tiempo__tarjeta">
                  <div className="linea-tiempo__cabecera">
                    <Link
                      className="linea-tiempo__fecha"
                      to={`/citas/${cita.id}`}
                    >
                      {formatearFechaHora(cita.fechaHoraInicio)}
                    </Link>
                    <span className={`etiqueta ${claseDeEstado(cita.estado)}`}>
                      {etiquetaDeEstado(cita.estado)}
                    </span>
                  </div>
                  <p className="linea-tiempo__detalle">
                    <span>{nombreEspecialista(cita.especialista)}</span>
                    <span
                      className="linea-tiempo__separador"
                      aria-hidden="true"
                    >
                      ·
                    </span>
                    <span>{cita.sede.nombre}</span>
                  </p>
                  {(cita.procedimientoPrevisto || cita.motivo) && (
                    <p className="linea-tiempo__detalle">
                      {cita.procedimientoPrevisto && (
                        <span>{cita.procedimientoPrevisto.nombre}</span>
                      )}
                      {cita.procedimientoPrevisto && cita.motivo && (
                        <span
                          className="linea-tiempo__separador"
                          aria-hidden="true"
                        >
                          ·
                        </span>
                      )}
                      {cita.motivo && <span>{cita.motivo}</span>}
                    </p>
                  )}
                </div>
              </li>
            ))}
          </ol>
          {incompleto && (
            <p className="campo__ayuda">
              Mostrando las {TAMANO_CITAS} citas más recientes.
            </p>
          )}
        </>
      )}
    </section>
  )
}
