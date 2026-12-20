import { useId, useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import { coincide, ordenarPorNombreYActivo } from '../../lib/texto.js'
import { useConsulta } from '../../lib/useConsulta.js'
import Alerta from '../../shared/Alerta.jsx'
import EsqueletoListado from '../../shared/EsqueletoListado.jsx'
import EstadoVacio from '../../shared/EstadoVacio.jsx'
import Icono from '../../shared/Icono.jsx'
import { esAdministracion } from '../auth/roles.js'
import { useAuth } from '../auth/useAuth.js'
import { listarEspecialistas } from './api.js'
import { inicialesDe } from './datosEspecialista.js'
import { describirError } from './errores.js'
import './especialistas.css'
import { tonoAvatar } from '../../lib/avatar.js'


/**
 * Listado de especialistas (RF-04; CU-04).
 *
 * Solo el Administrador los gestiona (RB-17); el backend es quien lo exige
 * de verdad (`acceso_denegado` si falta), esto solo evita mostrar una
 * pantalla que va a fallar en cada petición.
 *
 * Los inactivos se muestran con su estado en vez de ocultarse: su historial
 * de citas sigue existiendo (ADR-090). Buscador y filtro por sede actuan
 * sobre lo ya cargado; "Ver agenda" abre la Agenda de hoy con su columna.
 */
export default function PaginaEspecialistas() {
  const { usuario, token } = useAuth()
  // El Jefe de área gestiona los de su sede; el backend acota el listado (ADR-123).
  const esAdministrador = esAdministracion(usuario)
  const idCampo = useId()
  const [busqueda, setBusqueda] = useState('')
  const [idSede, setIdSede] = useState('')

  const { datos, error, cargando } = useConsulta(
    (senal) => listarEspecialistas(token, senal),
    [token],
    { activa: esAdministrador, traducir: describirError }
  )

  const especialistas = useMemo(
    () => ordenarPorNombreYActivo(datos ?? [], (uno) => uno.nombre),
    [datos]
  )
  // Las sedes que se ofrecen son las que tienen algun especialista cargado.
  const sedes = useMemo(() => {
    const porId = new Map()
    for (const uno of especialistas)
      for (const sede of uno.sedes) porId.set(sede.id, sede)
    return [...porId.values()].sort((a, b) => a.codigo.localeCompare(b.codigo))
  }, [especialistas])
  const visibles = useMemo(
    () =>
      especialistas.filter(
        (uno) =>
          (!idSede || uno.sedes.some((sede) => String(sede.id) === idSede)) &&
          coincide(
            busqueda,
            uno.nombre,
            uno.identificadorAcceso,
            uno.especialidades,
            uno.sedes.map((s) => s.codigo)
          )
      ),
    [especialistas, busqueda, idSede]
  )

  if (!esAdministrador) {
    return (
      <div className="pagina especialistas">
        <header className="pagina__encabezado">
          <h1 className="pagina__titulo">Especialistas</h1>
        </header>
        <EstadoVacio icono="candado" titulo="Tu usuario no tiene acceso a la gestión de especialistas." />
      </div>
    )
  }

  const activos = especialistas.filter((uno) => uno.activo).length
  const hayFiltro = Boolean(busqueda || idSede)

  /** La Agenda de hoy con su columna: en la sede filtrada si la hay, si no en la primera suya. */
  function rutaAgendaDe(especialista) {
    const sede =
      especialista.sedes.find((una) => String(una.id) === idSede) ??
      especialista.sedes[0]
    if (!sede) return null
    return `/citas?idSede=${sede.id}&idEspecialista=${especialista.id}`
  }

  return (
    <div className="pagina especialistas">
      <header className="especialistas__cabecera">
        <div className="pagina__encabezado">
          <h1 className="pagina__titulo">Especialistas</h1>
          <p className="pagina__subtitulo">
            {cargando
              ? 'Cargando el listado…'
              : `${activos} ${activos === 1 ? 'activo' : 'activos'} de ${especialistas.length}.`}
          </p>
        </div>
        <div className="pagina__acciones">
          <Link className="boton" to="/especialistas/nuevo">
            <Icono nombre="mas" />
            Nuevo especialista
          </Link>
        </div>
      </header>

      {!error && especialistas.length > 0 && (
        <div className="listado-herramientas">
          <label className="solo-lectores" htmlFor={`${idCampo}-busqueda`}>
            Buscar especialistas
          </label>
          <span className="buscador">
            <Icono nombre="buscar" className="buscador__icono" tamano={18} />
            <input
              id={`${idCampo}-busqueda`}
              className="buscador__control"
              type="search"
              placeholder="Buscar por nombre, identificador o especialidad"
              value={busqueda}
              onChange={(evento) => setBusqueda(evento.target.value)}
            />
          </span>
          <select
            className="selector"
            aria-label="Sede"
            value={idSede}
            onChange={(evento) => setIdSede(evento.target.value)}
          >
            <option value="">Todas las sedes</option>
            {sedes.map((sede) => (
              <option key={sede.id} value={sede.id}>
                {sede.codigo} · {sede.nombre}
              </option>
            ))}
          </select>
          {hayFiltro && (
            <span className="listado-herramientas__recuento">
              {visibles.length} de {especialistas.length}
            </span>
          )}
        </div>
      )}

      {error && <Alerta titulo="No se pudo cargar" {...error} />}

      {!error && cargando && <EsqueletoListado />}

      {!error && !cargando && especialistas.length === 0 && (
        <EstadoVacio icono="especialistas" titulo="Todavía no hay ningún especialista. Sin especialistas no se pueden agendar citas." />
      )}

      {!error &&
        !cargando &&
        especialistas.length > 0 &&
        visibles.length === 0 && (
          <EstadoVacio busqueda titulo="Ningún especialista coincide con los filtros." />
        )}

      {!error && !cargando && visibles.length > 0 && (
        <section className="listado">
          <div className="listado__desplazable">
            <table className="tabla">
              <thead>
                <tr>
                  <th scope="col">Especialista</th>
                  <th scope="col">Especialidades</th>
                  <th scope="col">Sedes</th>
                  <th scope="col">Estado</th>
                  <th scope="col">Agenda</th>
                  <th scope="col">
                    <span className="solo-lectores">Abrir</span>
                  </th>
                </tr>
              </thead>
              <tbody>
                {visibles.map((fila) => {
                  const rutaAgenda = fila.activo ? rutaAgendaDe(fila) : null
                  return (
                    <tr key={fila.id}>
                      <th scope="row">
                        <Link
                          className="tabla__persona"
                          to={`/especialistas/${fila.id}`}
                        >
                          <span
                            className={`avatar avatar--sm ${tonoAvatar(fila.nombre)}`}
                            aria-hidden="true"
                          >
                            {inicialesDe(fila.nombre)}
                          </span>
                          <span className="tabla__textos">
                            <span className="tabla__nombre">{fila.nombre}</span>
                            {fila.identificadorAcceso && (
                              <span className="tabla__detalle">
                                {fila.identificadorAcceso}
                              </span>
                            )}
                          </span>
                        </Link>
                      </th>
                      <td>
                        {fila.especialidades.length === 0
                          ? 'Sin especialidad'
                          : fila.especialidades.join(' · ')}
                      </td>
                      <td>
                        {fila.sedes.map((sede) => (
                          <span
                            key={sede.id}
                            className="etiqueta tabla__insignia"
                          >
                            {sede.codigo}
                          </span>
                        ))}
                      </td>
                      <td>
                        <span
                          className={`etiqueta ${fila.activo ? 'etiqueta--exito' : 'etiqueta--error'}`}
                        >
                          {fila.activo ? 'Activo' : 'Inactivo'}
                        </span>
                      </td>
                      <td>
                        {/* Un inactivo no recibe citas (ADR-094): no tiene columna que abrir. */}
                        {rutaAgenda ? (
                          <Link
                            className="especialistas__agenda"
                            to={rutaAgenda}
                            aria-label={`Ver la agenda de ${fila.nombre}`}
                          >
                            <Icono nombre="citas" tamano={16} />
                            Ver agenda
                          </Link>
                        ) : (
                          '—'
                        )}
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
