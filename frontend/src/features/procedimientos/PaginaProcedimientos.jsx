import { useId, useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import { coincide, ordenarPorNombreYActivo } from '../../lib/texto.js'
import { useConsulta } from '../../lib/useConsulta.js'
import Alerta from '../../shared/Alerta.jsx'
import EsqueletoListado from '../../shared/EsqueletoListado.jsx'
import EstadoVacio from '../../shared/EstadoVacio.jsx'
import Icono from '../../shared/Icono.jsx'
import {
  esAdministracion,
  esAdministrador as esAdministradorGeneral,
} from '../auth/roles.js'
import { useAuth } from '../auth/useAuth.js'
import { listarProcedimientos } from './api.js'
import { formatearPrecio } from './datosProcedimiento.js'
import { describirError } from './errores.js'
import './procedimientos.css'


/**
 * Catalogo de procedimientos (RF-23; CU-17). Solo el Administrador lo
 * gestiona (RB-17); el backend es quien lo exige de verdad.
 *
 * Los inactivos se muestran con su estado en vez de ocultarse: las
 * atenciones pasadas los referencian. El buscador y el filtro por
 * especialidad actuan sobre lo ya cargado: el catalogo es corto.
 */
export default function PaginaProcedimientos() {
  const { usuario, token } = useAuth()
  // El Jefe de área lo consulta: es de todas las sedes (ADR-123).
  const esAdministrador = esAdministracion(usuario)
  const puedeEditar = esAdministradorGeneral(usuario)
  const idCampo = useId()
  const [mostrarInactivos, setMostrarInactivos] = useState(false)
  const [busqueda, setBusqueda] = useState('')
  const [especialidad, setEspecialidad] = useState('')

  const { datos, error, cargando } = useConsulta(
    (senal) =>
      listarProcedimientos(
        { incluirInactivos: mostrarInactivos },
        token,
        senal
      ),
    [token, mostrarInactivos],
    { activa: esAdministrador, traducir: describirError }
  )

  const procedimientos = useMemo(
    () => ordenarPorNombreYActivo(datos ?? [], (uno) => uno.nombre),
    [datos]
  )
  // Las especialidades que se ofrecen son las que ejercen los procedimientos cargados, no todo el catalogo.
  const especialidades = useMemo(
    () =>
      [
        ...new Set(
          procedimientos.flatMap((uno) =>
            uno.especialidades.map((una) => una.nombre)
          )
        ),
      ].sort((a, b) => a.localeCompare(b, 'es')),
    [procedimientos]
  )
  const visibles = useMemo(
    () =>
      procedimientos.filter(
        (uno) =>
          (!especialidad ||
            uno.especialidades.some((una) => una.nombre === especialidad)) &&
          coincide(
            busqueda,
            uno.nombre,
            uno.especialidades.map((una) => una.nombre)
          )
      ),
    [procedimientos, busqueda, especialidad]
  )

  if (!esAdministrador) {
    return (
      <div className="pagina procedimientos">
        <header className="pagina__encabezado">
          <h1 className="pagina__titulo">Procedimientos</h1>
        </header>
        <EstadoVacio icono="candado" titulo="Tu usuario no tiene acceso a la gestión de procedimientos." />
      </div>
    )
  }

  const hayFiltro = Boolean(busqueda || especialidad)

  return (
    <div className="pagina procedimientos">
      <header className="procedimientos__cabecera">
        <div className="pagina__encabezado">
          <h1 className="pagina__titulo">Procedimientos</h1>
          <p className="pagina__subtitulo">
            {cargando
              ? 'Cargando el catálogo…'
              : `${procedimientos.length} ${procedimientos.length === 1 ? 'procedimiento' : 'procedimientos'}.`}
          </p>
        </div>
        <div className="pagina__acciones">
          <label className="casilla">
            <input
              type="checkbox"
              checked={mostrarInactivos}
              onChange={(evento) => setMostrarInactivos(evento.target.checked)}
            />
            Mostrar inactivos
          </label>
          {puedeEditar && (
            <Link className="boton" to="/procedimientos/nuevo">
              <Icono nombre="mas" />
              Nuevo procedimiento
            </Link>
          )}
        </div>
      </header>

      {!error && procedimientos.length > 0 && (
        <div className="listado-herramientas">
          <label className="solo-lectores" htmlFor={`${idCampo}-busqueda`}>
            Buscar procedimientos
          </label>
          <span className="buscador">
            <Icono nombre="buscar" className="buscador__icono" tamano={18} />
            <input
              id={`${idCampo}-busqueda`}
              className="buscador__control"
              type="search"
              placeholder="Buscar por nombre o especialidad"
              value={busqueda}
              onChange={(evento) => setBusqueda(evento.target.value)}
            />
          </span>
          <select
            className="selector"
            aria-label="Especialidad"
            value={especialidad}
            onChange={(evento) => setEspecialidad(evento.target.value)}
          >
            <option value="">Todas las especialidades</option>
            {especialidades.map((nombre) => (
              <option key={nombre} value={nombre}>
                {nombre}
              </option>
            ))}
          </select>
          {hayFiltro && (
            <span className="listado-herramientas__recuento">
              {visibles.length} de {procedimientos.length}
            </span>
          )}
        </div>
      )}

      {error && <Alerta titulo="No se pudo cargar" {...error} />}

      {!error && cargando && <EsqueletoListado />}

      {!error && !cargando && procedimientos.length === 0 && (
        <EstadoVacio icono="procedimientos" titulo="Todavía no hay procedimientos. Sin catálogo, la atención solo registra texto libre." />
      )}

      {!error &&
        !cargando &&
        procedimientos.length > 0 &&
        visibles.length === 0 && (
          <EstadoVacio busqueda titulo="Ningún procedimiento coincide con los filtros." />
        )}

      {!error && !cargando && visibles.length > 0 && (
        <section className="listado">
          <div className="listado__desplazable">
            <table className="tabla">
              <thead>
                <tr>
                  <th scope="col">Procedimiento</th>
                  <th scope="col">Especialidades</th>
                  <th scope="col">Duración sugerida</th>
                  <th scope="col">Precio de referencia</th>
                  <th scope="col">Insumos</th>
                  <th scope="col">Estado</th>
                  <th scope="col">
                    <span className="solo-lectores">Abrir</span>
                  </th>
                </tr>
              </thead>
              <tbody>
                {visibles.map((fila) => {
                  const insumos = fila.insumos?.length ?? 0
                  return (
                    <tr key={fila.id}>
                      <th scope="row">
                        {puedeEditar ? (
                          <Link className="tabla__persona" to={`/procedimientos/${fila.id}`}>
                            <span className="tabla__nombre">{fila.nombre}</span>
                          </Link>
                        ) : (
                          <span className="tabla__persona">
                            <span className="tabla__nombre">{fila.nombre}</span>
                          </span>
                        )}
                      </th>
                      <td>
                        {fila.especialidades
                          .map((una) => una.nombre)
                          .join(' · ')}
                      </td>
                      <td>
                        {fila.duracionSugeridaMinutos == null
                          ? '—'
                          : `${fila.duracionSugeridaMinutos} min`}
                      </td>
                      <td>{formatearPrecio(fila.precioReferencia)}</td>
                      <td>
                        {/* Cuantos insumos descuenta del stock al atender (RB-28); "—" si no consume ninguno. */}
                        {insumos === 0 ? (
                          <span className="procedimientos__sin-insumos">—</span>
                        ) : (
                          <span className="etiqueta etiqueta--primaria">
                            {insumos} {insumos === 1 ? 'insumo' : 'insumos'}
                          </span>
                        )}
                      </td>
                      <td>
                        <span
                          className={`etiqueta ${fila.activo ? 'etiqueta--exito' : 'etiqueta--error'}`}
                        >
                          {fila.activo ? 'Activo' : 'Inactivo'}
                        </span>
                      </td>
                      <td className="tabla__ir">
                        <Icono nombre="despues" tamano={18} />
                      </td>
                    </tr>
                  )
                })}
              </tbody>
            </table>
          </div>
        </section>
      )}
    </div>
  )
}
