import { useId, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { useConsulta } from '../../lib/useConsulta.js'
import Alerta from '../../shared/Alerta.jsx'
import Icono from '../../shared/Icono.jsx'
import { useAuth } from '../auth/useAuth.js'
import { formatearFechaHora } from '../citas/citas.js'
import { listarAuditoria, obtenerCatalogoAuditoria } from './api.js'
import {
  etiquetaDeAccion,
  etiquetaDeRecurso,
  filtrosParaApi,
  filtrosPorDefecto,
  rutaDelRecurso,
  tonoDeAccion,
} from './auditoria.js'
import { describirError } from './errores.js'
import './auditoria.css'

const ROL_ADMINISTRADOR = 'ADMINISTRADOR'
const TAMANO_PAGINA = 50

function filtrosIniciales(parametros) {
  const tipoRecurso = parametros.get('tipoRecurso') ?? ''
  const idRecurso = parametros.get('idRecurso') ?? ''
  if (!tipoRecurso && !idRecurso) return filtrosPorDefecto()
  return {
    ...filtrosPorDefecto(),
    desde: '',
    hasta: '',
    tipoRecurso,
    idRecurso,
  }
}

/**
 * Registro de auditoria (RF-22, CU-20; ADR-109): que hizo cada cuenta, cuando
 * y sobre que. Solo lectura y solo para el Administrador; el backend lo exige,
 * esto evita mostrar una pantalla que va a fallar.
 *
 * Los filtros se aplican al enviar el formulario, no al teclear: una consulta
 * por letra sobre el registro entero no tiene sentido.
 */
export default function PaginaAuditoria() {
  const { usuario, token } = useAuth()
  const esAdministrador = usuario.roles.includes(ROL_ADMINISTRADOR)
  const idCampo = useId()

  // Desde el detalle de una cita o de una venta se llega con el recurso en la
  // URL: entonces se busca todo lo que hay de el, sin acotar por fecha.
  const [parametros] = useSearchParams()
  const [borrador, setBorrador] = useState(() => filtrosIniciales(parametros))
  const [filtros, setFiltros] = useState(borrador)
  const [pagina, setPagina] = useState(0)

  const catalogo = useConsulta(
    (senal) => obtenerCatalogoAuditoria(token, senal),
    [token],
    {
      activa: esAdministrador,
      traducir: describirError,
    }
  )
  const registro = useConsulta(
    (senal) =>
      listarAuditoria(
        { ...filtrosParaApi(filtros), pagina, tamano: TAMANO_PAGINA },
        token,
        senal
      ),
    [filtros, pagina, token],
    { activa: esAdministrador, traducir: describirError }
  )

  if (!esAdministrador) {
    return (
      <div className="pagina auditoria">
        <header className="pagina__encabezado">
          <h1 className="pagina__titulo">Auditoría</h1>
        </header>
        <p className="auditoria__vacio">
          Tu usuario no tiene acceso al registro de auditoría.
        </p>
      </div>
    )
  }

  const filas = registro.datos?.contenido ?? []
  const total = registro.datos?.totalElementos ?? 0
  const cambiar = (campo) => (evento) =>
    setBorrador((actual) => ({ ...actual, [campo]: evento.target.value }))

  function aplicar(evento) {
    evento.preventDefault()
    setFiltros(borrador)
    setPagina(0)
  }

  function limpiar() {
    const iniciales = filtrosPorDefecto()
    setBorrador(iniciales)
    setFiltros(iniciales)
    setPagina(0)
  }

  return (
    <div className="pagina auditoria">
      <header className="pagina__encabezado">
        <h1 className="pagina__titulo">Auditoría</h1>
        <p className="pagina__subtitulo">
          Qué hizo cada cuenta, cuándo y sobre qué. El registro se escribe con
          cada acción relevante y no se modifica ni se borra.
        </p>
      </header>

      <form
        className="tarjeta auditoria__filtros"
        onSubmit={aplicar}
        aria-label="Filtros"
      >
        <div className="campo">
          <label className="campo__etiqueta" htmlFor={`${idCampo}-desde`}>
            Desde
          </label>
          <input
            id={`${idCampo}-desde`}
            className="campo__control"
            type="date"
            value={borrador.desde}
            max={borrador.hasta || undefined}
            onChange={cambiar('desde')}
          />
        </div>
        <div className="campo">
          <label className="campo__etiqueta" htmlFor={`${idCampo}-hasta`}>
            Hasta
          </label>
          <input
            id={`${idCampo}-hasta`}
            className="campo__control"
            type="date"
            value={borrador.hasta}
            min={borrador.desde || undefined}
            onChange={cambiar('hasta')}
          />
        </div>
        <div className="campo">
          <label className="campo__etiqueta" htmlFor={`${idCampo}-usuario`}>
            Usuario
          </label>
          <input
            id={`${idCampo}-usuario`}
            className="campo__control"
            type="search"
            placeholder="Identificador de acceso"
            value={borrador.identificadorAcceso}
            onChange={cambiar('identificadorAcceso')}
          />
        </div>
        <div className="campo">
          <label className="campo__etiqueta" htmlFor={`${idCampo}-recurso`}>
            Recurso
          </label>
          <select
            id={`${idCampo}-recurso`}
            className="campo__control"
            value={borrador.tipoRecurso}
            onChange={cambiar('tipoRecurso')}
          >
            <option value="">Todos</option>
            {(catalogo.datos?.tiposRecurso ?? []).map((tipo) => (
              <option key={tipo} value={tipo}>
                {etiquetaDeRecurso(tipo)}
              </option>
            ))}
          </select>
        </div>
        <div className="campo">
          <label className="campo__etiqueta" htmlFor={`${idCampo}-accion`}>
            Acción
          </label>
          <select
            id={`${idCampo}-accion`}
            className="campo__control"
            value={borrador.accion}
            onChange={cambiar('accion')}
          >
            <option value="">Todas</option>
            {(catalogo.datos?.acciones ?? []).map((accion) => (
              <option key={accion} value={accion}>
                {etiquetaDeAccion(accion)}
              </option>
            ))}
          </select>
        </div>
        <div className="campo auditoria__campo-id">
          <label className="campo__etiqueta" htmlFor={`${idCampo}-id`}>
            Nº de recurso
          </label>
          <input
            id={`${idCampo}-id`}
            className="campo__control"
            type="number"
            min="1"
            inputMode="numeric"
            value={borrador.idRecurso}
            onChange={cambiar('idRecurso')}
          />
        </div>
        <div className="auditoria__acciones-filtro">
          <button type="submit" className="boton">
            <Icono nombre="buscar" />
            Buscar
          </button>
          <button
            type="button"
            className="boton boton--fantasma"
            onClick={limpiar}
          >
            Limpiar
          </button>
        </div>
      </form>

      {catalogo.error && (
        <Alerta
          titulo="No se pudieron cargar los filtros"
          {...catalogo.error}
        />
      )}
      {registro.error && (
        <Alerta titulo="No se pudo cargar el registro" {...registro.error} />
      )}

      {!registro.error && (
        <section className="listado auditoria__listado">
          <div className="auditoria__herramientas">
            <span className="auditoria__recuento">
              {registro.cargando
                ? 'Cargando el registro…'
                : `${total} ${total === 1 ? 'acción' : 'acciones'}`}
            </span>
          </div>

          {!registro.cargando && filas.length === 0 && (
            <p className="auditoria__vacio">
              No hay acciones registradas con estos filtros.
            </p>
          )}

          {filas.length > 0 && (
            <div className="listado__desplazable">
              <table className="tabla auditoria__tabla">
                <thead>
                  <tr>
                    <th scope="col">Cuándo</th>
                    <th scope="col">Usuario</th>
                    <th scope="col">Acción</th>
                    <th scope="col">Recurso</th>
                    <th scope="col">Detalle</th>
                  </tr>
                </thead>
                <tbody>
                  {filas.map((fila) => {
                    const ruta = rutaDelRecurso(
                      fila.tipoRecurso,
                      fila.idRecurso
                    )
                    const recurso = `${etiquetaDeRecurso(fila.tipoRecurso)}${
                      fila.idRecurso != null ? ` #${fila.idRecurso}` : ''
                    }`
                    return (
                      <tr key={fila.id}>
                        <td className="auditoria__cuando">
                          {formatearFechaHora(fila.ocurridoEn)}
                        </td>
                        <td className="auditoria__usuario">
                          {fila.identificadorAcceso}
                        </td>
                        <td>
                          <span
                            className={`etiqueta ${tonoDeAccion(fila.accion)}`}
                          >
                            {etiquetaDeAccion(fila.accion)}
                          </span>
                        </td>
                        <td>
                          {ruta ? (
                            <Link className="auditoria__recurso" to={ruta}>
                              {recurso}
                            </Link>
                          ) : (
                            recurso
                          )}
                        </td>
                        <td className="auditoria__detalle">
                          {fila.detalle ?? '—'}
                        </td>
                      </tr>
                    )
                  })}
                </tbody>
              </table>
            </div>
          )}

          {registro.datos && registro.datos.totalPaginas > 1 && (
            <div className="auditoria__paginacion">
              <span>
                Página {registro.datos.pagina + 1} de{' '}
                {registro.datos.totalPaginas}
              </span>
              <button
                type="button"
                className="boton boton--secundario"
                disabled={pagina === 0}
                onClick={() => setPagina((actual) => actual - 1)}
              >
                Anterior
              </button>
              <button
                type="button"
                className="boton boton--secundario"
                disabled={
                  registro.datos.pagina + 1 >= registro.datos.totalPaginas
                }
                onClick={() => setPagina((actual) => actual + 1)}
              >
                Siguiente
              </button>
            </div>
          )}
        </section>
      )}
    </div>
  )
}
