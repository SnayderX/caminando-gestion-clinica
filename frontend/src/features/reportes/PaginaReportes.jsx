import { useId, useState } from 'react'
import { useConsulta } from '../../lib/useConsulta.js'
import Alerta from '../../shared/Alerta.jsx'
import Icono from '../../shared/Icono.jsx'
import { esAdministrador } from '../auth/roles.js'
import { useAuth } from '../auth/useAuth.js'
import { listarEspecialistas } from '../especialistas/api.js'
import { listarSedes } from '../pacientes/api.js'
import { descargarReporte, obtenerReporte } from './api.js'
import { describirError } from './errores.js'
import {
  ATAJOS_RANGO,
  GRAFICO,
  REPORTES,
  anchoGrafico,
  barrasDeSerie,
  entregarArchivo,
  esNumerico,
  formatearFecha,
  formatearValor,
  hoyLocal,
  rangoEsteMes,
} from './reportes.js'
import './reportes.css'

/**
 * Reportes (RF-19, RF-20; decisiones del equipo del 2026-09-13, puntos 11 y
 * 12; ADR-116): Ingresos, Atenciones, Citas, Ventas y Biomecánica, con
 * filtro por rango de fechas y sede, en pantalla con totales, y exportables
 * a CSV y a PDF con membrete. Los ve Caja y Administración.
 */
export default function PaginaReportes() {
  const { usuario, token } = useAuth()
  const administrador = esAdministrador(usuario)
  const idCampo = useId()
  const [pestana, setPestana] = useState(REPORTES[0].nombre)
  const [idSedeElegida, setIdSede] = useState(undefined)
  const [{ desde, hasta }, setRango] = useState(() => rangoEsteMes())
  const [idEspecialista, setIdEspecialista] = useState('')

  const consultaSedes = useConsulta((senal) => listarSedes(token, senal), [token], {
    activa: administrador,
    traducir: describirError,
  })
  const sedes = administrador ? (consultaSedes.datos ?? []) : usuario.sedes
  const idSede =
    idSedeElegida === undefined ? (administrador ? '' : (sedes[0]?.id ?? '')) : idSedeElegida
  const hoy = hoyLocal()
  const rangoValido = Boolean(desde && hasta && desde <= hasta)

  const consultaEspecialistas = useConsulta(
    (senal) => listarEspecialistas(token, senal),
    [token],
    { activa: pestana === 'atenciones' }
  )
  const especialistas = consultaEspecialistas.datos ?? []

  return (
    <div className="pagina reportes">
      <header className="pagina__encabezado">
        <h1 className="pagina__titulo">Reportes</h1>
        <p className="pagina__subtitulo">
          Ingresos, atenciones, citas, ventas y Biomecánica, filtrados por fecha y sede, con
          totales en pantalla y exportables a CSV y a PDF.
        </p>
      </header>

      <div className="reportes__herramientas">
        <select
          className="selector"
          aria-label="Sede"
          value={idSede}
          onChange={(evento) => setIdSede(evento.target.value)}
        >
          {administrador && <option value="">Todas las sedes</option>}
          {sedes.map((sede) => (
            <option key={sede.id} value={sede.id}>
              {sede.codigo} · {sede.nombre}
            </option>
          ))}
        </select>

        <span className="reportes__fecha">
          <label htmlFor={`${idCampo}-desde`}>Desde</label>
          <input
            id={`${idCampo}-desde`}
            type="date"
            value={desde}
            max={hasta || hoy}
            onChange={(evento) =>
              evento.target.value && setRango((actual) => ({ ...actual, desde: evento.target.value }))
            }
          />
        </span>
        <span className="reportes__fecha">
          <label htmlFor={`${idCampo}-hasta`}>Hasta</label>
          <input
            id={`${idCampo}-hasta`}
            type="date"
            value={hasta}
            min={desde}
            max={hoy}
            onChange={(evento) =>
              evento.target.value && setRango((actual) => ({ ...actual, hasta: evento.target.value }))
            }
          />
        </span>

        <span className="reportes__atajos">
          {ATAJOS_RANGO.map((atajo) => (
            <button
              key={atajo.etiqueta}
              type="button"
              className="boton boton--fantasma"
              onClick={() => setRango(atajo.calcular())}
            >
              {atajo.etiqueta}
            </button>
          ))}
        </span>

        {pestana === 'atenciones' && (
          <select
            className="selector"
            aria-label="Especialista"
            value={idEspecialista}
            onChange={(evento) => setIdEspecialista(evento.target.value)}
          >
            <option value="">Todos los especialistas</option>
            {especialistas.map((especialista) => (
              <option key={especialista.id} value={especialista.id}>
                {especialista.nombre}
              </option>
            ))}
          </select>
        )}
      </div>

      <div className="pestanas" role="tablist" aria-label="Reportes">
        {REPORTES.map((reporte) => (
          <button
            key={reporte.nombre}
            type="button"
            role="tab"
            className="pestana"
            aria-selected={pestana === reporte.nombre}
            onClick={() => setPestana(reporte.nombre)}
          >
            {reporte.etiqueta}
          </button>
        ))}
      </div>

      {consultaSedes.error && (
        <Alerta titulo="No se pudieron cargar las sedes" {...consultaSedes.error} />
      )}
      {!rangoValido && (
        <p className="reportes__vacio">Elige un rango de fechas válido: hasta no puede ser anterior a desde.</p>
      )}

      {rangoValido && (
        <ContenidoReporte
          nombre={pestana}
          idSede={idSede}
          desde={desde}
          hasta={hasta}
          idEspecialista={pestana === 'atenciones' ? idEspecialista : ''}
          token={token}
        />
      )}
    </div>
  )
}

function ContenidoReporte({ nombre, idSede, desde, hasta, idEspecialista, token }) {
  const filtros = {
    nombre,
    idSede: idSede || undefined,
    desde,
    hasta,
    idEspecialista: idEspecialista || undefined,
  }
  const { datos, error, cargando } = useConsulta(
    (senal) => obtenerReporte(filtros, token, senal),
    [nombre, idSede, desde, hasta, idEspecialista, token],
    { traducir: describirError }
  )

  if (error) return <Alerta titulo="No se pudo cargar el reporte" {...error} />
  if (cargando || !datos) return <p className="reportes__vacio">Cargando el reporte…</p>

  const sinDatos =
    datos.indicadores.every((indicador) => !indicador.valor) &&
    datos.secciones.every((seccion) => seccion.filas.length === 0)

  return (
    <>
      <Descargas nombre={nombre} filtros={filtros} token={token} />

      {sinDatos ? (
        <p className="reportes__vacio">Sin datos para ese rango y esa sede.</p>
      ) : (
        <>
          <div className="reportes__indicadores">
            {datos.indicadores.map((indicador) => (
              <Indicador key={indicador.etiqueta} indicador={indicador} />
            ))}
          </div>

          {datos.serie.length > 0 && <Grafico etiqueta={datos.etiquetaSerie} serie={datos.serie} />}

          <div className="reportes__secciones">
            {datos.secciones.map((seccion) => (
              <TablaSeccion key={seccion.clave} seccion={seccion} />
            ))}
          </div>
        </>
      )}
    </>
  )
}

function Indicador({ indicador }) {
  return (
    <div className="indicador">
      <div>
        <p className="indicador__cifra">{formatearValor(indicador.valor, indicador.tipo)}</p>
        <p className="indicador__etiqueta">{indicador.etiqueta}</p>
        {indicador.detalle && <p className="indicador__detalle">{indicador.detalle}</p>}
      </div>
      <span className="indicador__icono" aria-hidden="true">
        <Icono nombre="reportes" tamano={18} />
      </span>
    </div>
  )
}

function Grafico({ etiqueta, serie }) {
  const barras = barrasDeSerie(serie)
  const ancho = anchoGrafico(serie.length)
  const descripcion = serie
    .map((punto) => `${formatearFecha(punto.fecha)}: ${formatearValor(punto.valor, 'NUMERO')}`)
    .join(', ')

  return (
    <section className="tarjeta">
      <h2 className="tarjeta__titulo">{etiqueta}</h2>
      <div className="listado__desplazable">
        <svg
          className="grafico"
          viewBox={`0 0 ${ancho} ${GRAFICO.alto}`}
          role="img"
          aria-label={`${etiqueta}: ${descripcion}`}
        >
          {barras.map((barra) => (
            <rect
              key={barra.fecha}
              className="grafico__barra"
              x={barra.x}
              y={barra.y}
              width={barra.ancho}
              height={Math.max(barra.alto, 0)}
            >
              <title>{`${formatearFecha(barra.fecha)}: ${formatearValor(barra.valor, 'NUMERO')}`}</title>
            </rect>
          ))}
        </svg>
      </div>
      <table className="solo-lectores">
        <caption>{etiqueta}</caption>
        <thead>
          <tr>
            <th scope="col">Fecha</th>
            <th scope="col">Valor</th>
          </tr>
        </thead>
        <tbody>
          {serie.map((punto) => (
            <tr key={punto.fecha}>
              <td>{formatearFecha(punto.fecha)}</td>
              <td>{punto.valor}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </section>
  )
}

function TablaSeccion({ seccion }) {
  return (
    <section className="tarjeta">
      <h2 className="tarjeta__titulo">{seccion.titulo}</h2>
      {seccion.filas.length === 0 ? (
        <p className="reportes__vacio">{seccion.textoVacio}</p>
      ) : (
        <div className="listado__desplazable">
          <table className="tabla">
            <thead>
              <tr>
                {seccion.columnas.map((columna) => (
                  <th
                    key={columna.clave}
                    scope="col"
                    className={esNumerico(columna.tipo) ? 'reportes__cifra' : undefined}
                  >
                    {columna.etiqueta}
                  </th>
                ))}
              </tr>
            </thead>
            <tbody>
              {seccion.filas.map((fila, indice) => (
                <tr key={indice}>
                  {seccion.columnas.map((columna, indiceColumna) => {
                    const Celda = indiceColumna === 0 ? 'th' : 'td'
                    return (
                      <Celda
                        key={columna.clave}
                        {...(indiceColumna === 0 ? { scope: 'row' } : {})}
                        className={esNumerico(columna.tipo) ? 'reportes__cifra' : undefined}
                      >
                        {formatearValor(fila[columna.clave], columna.tipo)}
                      </Celda>
                    )
                  })}
                </tr>
              ))}
              {seccion.totales && Object.keys(seccion.totales).length > 0 && (
                <tr className="reportes__pie-tabla">
                  {seccion.columnas.map((columna, indiceColumna) => (
                    <td
                      key={columna.clave}
                      className={esNumerico(columna.tipo) ? 'reportes__cifra' : undefined}
                    >
                      {indiceColumna === 0
                        ? 'Total'
                        : columna.clave in seccion.totales
                          ? formatearValor(seccion.totales[columna.clave], columna.tipo)
                          : ''}
                    </td>
                  ))}
                </tr>
              )}
            </tbody>
          </table>
        </div>
      )}
    </section>
  )
}

function Descargas({ nombre, filtros, token }) {
  const [ocupado, setOcupado] = useState(null)
  const [error, setError] = useState(null)

  async function descargar(formato) {
    setOcupado(formato)
    setError(null)
    try {
      const contenido = await descargarReporte(nombre, formato, filtros, token)
      entregarArchivo(contenido, `reporte-${nombre}-${filtros.desde}-${filtros.hasta}.${formato}`, formato === 'pdf')
    } catch (causa) {
      setError(describirError(causa))
    } finally {
      setOcupado(null)
    }
  }

  return (
    <div className="reportes__descargas">
      {error && <Alerta titulo="No se pudo descargar" {...error} />}
      <button
        type="button"
        className="boton boton--secundario"
        onClick={() => descargar('pdf')}
        disabled={ocupado !== null}
      >
        <Icono nombre="documentos" tamano={18} />
        {ocupado === 'pdf' ? 'Abriendo…' : 'Abrir PDF'}
      </button>
      <button
        type="button"
        className="boton boton--secundario"
        onClick={() => descargar('csv')}
        disabled={ocupado !== null}
      >
        <Icono nombre="descargar" tamano={18} />
        {ocupado === 'csv' ? 'Descargando…' : 'Descargar CSV'}
      </button>
    </div>
  )
}
