import { useCallback, useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { formatearCelular } from '../../lib/texto.js'
import { useConsulta } from '../../lib/useConsulta.js'
import Alerta from '../../shared/Alerta.jsx'
import EsqueletoListado from '../../shared/EsqueletoListado.jsx'
import EstadoVacio from '../../shared/EstadoVacio.jsx'
import EtiquetaNuevo from '../../shared/EtiquetaNuevo.jsx'
import Icono from '../../shared/Icono.jsx'
import { useAuth } from '../auth/useAuth.js'
import { puedeGestionarPacientes } from '../auth/roles.js'
import { formatearFecha } from '../documentos/documentos.js'
import { buscarPacientes, listarSedes } from './api.js'
import { describirError } from './errores.js'
import { codigosArchivoAnterior, documentoDe } from './datosPaciente.js'
import './pacientes.css'
import { tonoAvatar } from '../../lib/avatar.js'

const TAMANO_PAGINA = 20
const PAGINAS_VISIBLES = 5

/** Iniciales para el avatar. Si el paciente no tiene nombre, sirve el codigo. */
function iniciales(paciente) {
  const partes = [paciente.nombres, paciente.apellidos].filter(Boolean)
  if (partes.length === 0) return paciente.codigo.slice(0, 2)
  return partes.map((parte) => parte.trim()[0]).join('').toUpperCase()
}

function nombreCompleto(paciente) {
  const partes = [paciente.nombres, paciente.apellidos].filter(Boolean)
  return partes.length > 0 ? partes.join(' ') : 'Sin nombre registrado'
}

/** Ventana de paginas alrededor de la actual, para no pintar cientos de botones. */
function ventanaPaginas(pagina, totalPaginas) {
  const mitad = Math.floor(PAGINAS_VISIBLES / 2)
  let desde = Math.max(0, pagina - mitad)
  const hasta = Math.min(totalPaginas, desde + PAGINAS_VISIBLES)
  desde = Math.max(0, hasta - PAGINAS_VISIBLES)
  return Array.from({ length: hasta - desde }, (_, i) => desde + i)
}

/**
 * Listado y busqueda de pacientes (CU-06).
 *
 * Un unico campo de texto que el backend compara contra codigo, DNI, nombres y
 * apellidos (ADR-069). El acceso no se restringe por sede: un paciente
 * registrado en otra sede debe poder encontrarse desde aqui (ADR-066). El
 * filtro por sede de registro es una comodidad del listado que elige quien
 * consulta; por defecto se ven las tres sedes.
 */
export default function PaginaPacientes() {
  const { usuario, token } = useAuth()

  const [texto, setTexto] = useState('')
  const [busqueda, setBusqueda] = useState('')
  // '' = todas las sedes.
  const [idSedeRegistro, setIdSedeRegistro] = useState('')
  const [pagina, setPagina] = useState(0)
  // null = orden por defecto (codigo). Bandera puntual para esta columna
  // (RB-18, ADR-033), no un mecanismo de orden general.
  const [ordenUltimaCita, setOrdenUltimaCita] = useState(null)

  // Si las sedes no cargan, el selector queda en "Todas" y el listado sigue
  // funcionando: el filtro es accesorio.
  const { datos: sedes } = useConsulta((senal) => listarSedes(token, senal), [token])

  const {
    datos: resultado,
    error,
    cargando,
  } = useConsulta(
    (senal) =>
      buscarPacientes(
        { busqueda, idSedeRegistro, pagina, tamano: TAMANO_PAGINA, ordenUltimaCita },
        token,
        senal
      ),
    [token, busqueda, idSedeRegistro, pagina, ordenUltimaCita],
    { traducir: describirError }
  )

  function alElegirSede(valor) {
    setPagina(0)
    setIdSedeRegistro(valor)
  }

  function alElegirOrden(valor) {
    setPagina(0)
    setOrdenUltimaCita(valor === '' ? null : valor)
  }

  const sedeElegida = (sedes ?? []).find((sede) => String(sede.id) === idSedeRegistro)

  // Se busca al escribir, con una pausa: el boton "Buscar" obligaba a un clic
  // por consulta y la lista ya se actualiza sola.
  useEffect(() => {
    const espera = setTimeout(() => {
      setPagina(0)
      setBusqueda(texto.trim())
    }, 350)
    return () => clearTimeout(espera)
  }, [texto])

  const alEnviar = useCallback((evento) => evento.preventDefault(), [])

  const total = resultado?.totalElementos ?? 0
  const totalPaginas = resultado?.totalPaginas ?? 0

  return (
    <div className="pagina pacientes">
      <header className="pacientes__cabecera">
        <div className="pagina__encabezado">
          <h1 className="pagina__titulo">Pacientes</h1>
          <p className="pagina__subtitulo">
            {cargando
              ? 'Cargando el listado…'
              : `${total.toLocaleString('es-PE')} ${
                  total === 1 ? 'paciente registrado' : 'pacientes registrados'
                } en ${sedeElegida ? sedeElegida.nombre : 'las tres sedes'}`}
          </p>
        </div>
        {puedeGestionarPacientes(usuario) && (
          <div className="pagina__acciones">
            <Link className="boton" to="/pacientes/nuevo">
              <Icono nombre="mas" />
              Registrar paciente
            </Link>
          </div>
        )}
      </header>

      <div className="pacientes__barra">
        <form className="pacientes__busqueda" onSubmit={alEnviar} role="search">
          <label className="solo-lectores" htmlFor="busqueda-pacientes">
            Buscar pacientes
          </label>
          <span className="buscador">
            <Icono nombre="buscar" className="buscador__icono" tamano={18} />
            <input
              id="busqueda-pacientes"
              className="buscador__control"
              type="search"
              placeholder="Buscar por código, archivo (nuevo o anterior), DNI, nombres o celular"
              value={texto}
              onChange={(evento) => setTexto(evento.target.value)}
            />
          </span>
        </form>

        <select
          className="selector"
          aria-label="Filtrar por sede de registro"
          value={idSedeRegistro}
          onChange={(evento) => alElegirSede(evento.target.value)}
        >
          <option value="">Todas las sedes</option>
          {(sedes ?? []).map((sede) => (
            <option key={sede.id} value={String(sede.id)}>
              {sede.codigo} · {sede.nombre}
            </option>
          ))}
        </select>

        <select
          className="selector"
          aria-label="Ordenar por última cita"
          value={ordenUltimaCita ?? ''}
          onChange={(evento) => alElegirOrden(evento.target.value)}
        >
          <option value="">Ordenar por última cita</option>
          <option value="desc">Última cita: más reciente primero</option>
          <option value="asc">Última cita: más antigua primero</option>
        </select>

        <p className="pacientes__recuento" aria-live="polite">
          {cargando
            ? 'Buscando…'
            : busqueda
              ? `${total} resultado${total === 1 ? '' : 's'} para «${busqueda}»${
                  sedeElegida ? ` en ${sedeElegida.nombre}` : ''
                }`
              : sedeElegida
                ? `${total} registrado${total === 1 ? '' : 's'} en ${sedeElegida.nombre}`
                : `Mostrando ${resultado?.contenido.length ?? 0} de ${total.toLocaleString('es-PE')}`}
        </p>
      </div>

      {error && <Alerta titulo="No se pudo cargar" {...error} />}

      {!error && cargando && <EsqueletoListado filas={8} />}

      {!error && !cargando && total === 0 && (
        <EstadoVacio
          className="tarjeta"
          icono="pacientes"
          busqueda={Boolean(busqueda)}
          titulo={
            busqueda
              ? 'Ningún paciente coincide con la búsqueda'
              : sedeElegida
                ? `Ningún paciente registrado en ${sedeElegida.nombre}`
                : 'Todavía no hay pacientes registrados'
          }
          detalle={
            busqueda
              ? 'Prueba con el código, el DNI o solo el apellido.'
              : sedeElegida
                ? 'Elige «Todas las sedes» para ver el listado completo.'
                : 'El primer paciente se registra desde el botón de arriba.'
          }
        />
      )}

      {!error && !cargando && total > 0 && (
        <section className="listado">
          <div className="listado__desplazable">
            <table className="tabla">
              <thead>
                <tr>
                  <th scope="col">Paciente</th>
                  <th scope="col">Código</th>
                  <th scope="col">Archivo</th>
                  <th scope="col">Documento</th>
                  <th scope="col">Celular</th>
                  <th scope="col">Sede de registro</th>
                  <th
                    scope="col"
                    aria-sort={
                      ordenUltimaCita === 'asc'
                        ? 'ascending'
                        : ordenUltimaCita === 'desc'
                          ? 'descending'
                          : 'none'
                    }
                  >
                    Última cita
                  </th>
                  <th scope="col">
                    <span className="solo-lectores">Abrir</span>
                  </th>
                </tr>
              </thead>
              <tbody>
                {resultado.contenido.map((paciente) => (
                  <tr key={paciente.id}>
                    <th scope="row">
                      <Link
                        className="tabla__persona"
                        to={`/pacientes/${paciente.id}`}
                      >
                        <span
                          className={`avatar avatar--sm ${tonoAvatar(nombreCompleto(paciente))}`}
                          aria-hidden="true"
                        >
                          {iniciales(paciente)}
                        </span>
                        <span className="tabla__nombre">
                          {nombreCompleto(paciente)}
                        </span>
                        {paciente.nuevo && <EtiquetaNuevo />}
                      </Link>
                    </th>
                    <td>
                      <span className="pacientes__codigo">
                        {paciente.codigo}
                      </span>
                    </td>
                    {/* El de Caminando y, debajo, el de las carpetas de antes (2026-12-12). */}
                    <td>
                      <span className="tabla__textos">
                        <span className="pacientes__codigo">{paciente.codigoArchivo ?? '—'}</span>
                        {codigosArchivoAnterior(paciente.codigoArchivoAnterior).length > 0 && (
                          <span className="pacientes__archivo-anterior-lista">
                            Antes{' '}
                            {codigosArchivoAnterior(paciente.codigoArchivoAnterior)
                              .map(({ codigo }) => codigo)
                              .join(' / ')}
                          </span>
                        )}
                      </span>
                    </td>
                    <td>{documentoDe(paciente) ?? '—'}</td>
                    <td>{formatearCelular(paciente.celular) ?? '—'}</td>
                    <td>
                      <span className="etiqueta">
                        {paciente.sedeRegistro.nombre}
                      </span>
                    </td>
                    <td>{formatearFecha(paciente.ultimaCita)}</td>
                    <td className="tabla__ir">
                      <Icono nombre="despues" tamano={18} />
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </section>
      )}

      {!error && totalPaginas > 1 && (
        <nav className="pacientes__paginacion" aria-label="Paginación">
          <button
            type="button"
            className="pacientes__paso"
            disabled={pagina === 0}
            onClick={() => setPagina((valor) => Math.max(0, valor - 1))}
          >
            <Icono nombre="antes" titulo="Página anterior" tamano={18} />
          </button>

          {ventanaPaginas(pagina, totalPaginas).map((numero) => (
            <button
              key={numero}
              type="button"
              className={`pacientes__pagina ${
                numero === pagina ? 'pacientes__pagina--actual' : ''
              }`}
              aria-current={numero === pagina ? 'page' : undefined}
              onClick={() => setPagina(numero)}
            >
              {numero + 1}
            </button>
          ))}

          <button
            type="button"
            className="pacientes__paso"
            disabled={pagina + 1 >= totalPaginas}
            onClick={() => setPagina((valor) => valor + 1)}
          >
            <Icono nombre="despues" titulo="Página siguiente" tamano={18} />
          </button>
        </nav>
      )}
    </div>
  )
}
