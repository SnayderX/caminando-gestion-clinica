import { useConsulta } from '../../lib/useConsulta.js'
import Alerta from '../../shared/Alerta.jsx'
import { formatearPrecio } from '../procedimientos/datosProcedimiento.js'
import { listarHistorialAnterior } from './api.js'
import { describirError } from './errores.js'
import {
  estadoAnterior,
  fechaAnterior,
  horaAnterior,
  porAnio,
  resumenAnterior,
} from './historialAnterior.js'

/**
 * Pestaña «Historial del sistema anterior» de la ficha (ADR-129): las visitas
 * que el paciente tuvo antes de Caminando, de solo lectura. El especialista y
 * los servicios son textos tal como estaban; no enlazan a nada de Caminando.
 */
export default function HistorialAnterior({ idPaciente, token }) {
  const { datos, error, cargando } = useConsulta(
    (senal) => listarHistorialAnterior(idPaciente, token, senal),
    [token, idPaciente],
    { traducir: describirError }
  )

  const visitas = datos ?? []
  const resumen = resumenAnterior(visitas)

  return (
    <section className="tarjeta anterior">
      <div className="pacientes__tarjeta-cabecera">
        <div>
          <h2 className="tarjeta__titulo">Historial del sistema anterior</h2>
          <p className="tarjeta__descripcion">
            Citas y atenciones registradas antes de Caminando. Solo lectura.
          </p>
        </div>
        {resumen && (
          <span className="etiqueta">
            {resumen.total} {resumen.total === 1 ? 'visita' : 'visitas'}
          </span>
        )}
      </div>

      {error && <Alerta titulo="No se pudo cargar" {...error} />}
      {!error && cargando && <p className="pacientes__vacio">Cargando…</p>}
      {!error && !cargando && !resumen && (
        <p className="pacientes__vacio">
          Este paciente no tiene visitas en el sistema anterior.
        </p>
      )}

      {resumen && (
        <>
          <dl className="anterior__resumen">
            <div>
              <dt>Atendidas</dt>
              <dd>{resumen.atendidas}</dd>
            </div>
            <div>
              <dt>Primera visita</dt>
              <dd>{fechaAnterior(resumen.primera)}</dd>
            </div>
            <div>
              <dt>Última visita</dt>
              <dd>{fechaAnterior(resumen.ultima)}</dd>
            </div>
          </dl>

          {porAnio(visitas).map((grupo) => (
            <div key={grupo.anio} className="anterior__anio">
              <h3 className="anterior__anio-titulo">{grupo.anio}</h3>
              <ol className="anterior__visitas">
                {grupo.visitas.map((visita) => (
                  <Visita key={visita.id} visita={visita} />
                ))}
              </ol>
            </div>
          ))}
        </>
      )}
    </section>
  )
}

function Visita({ visita }) {
  const estado = estadoAnterior(visita.estado)
  const hora = horaAnterior(visita.hora)
  const detalle = [visita.sede.nombre, visita.especialista].filter(Boolean).join(' · ')

  return (
    <li className="anterior__visita">
      <div className="anterior__visita-cabecera">
        <p className="anterior__visita-fecha">
          {fechaAnterior(visita.fecha)}
          {hora && <span className="anterior__visita-hora">{hora}</span>}
        </p>
        <span
          className={`etiqueta ${estado.clase}`}
          title={visita.estadoOriginal ? `En el sistema anterior: ${visita.estadoOriginal}` : undefined}
        >
          {estado.etiqueta}
        </span>
      </div>
      <p className="anterior__visita-detalle">{detalle}</p>
      {visita.procedimiento && <p className="anterior__visita-texto">{visita.procedimiento}</p>}

      {visita.servicios.length > 0 && (
        <table className="anterior__servicios">
          <caption className="solo-lectores">Lo cobrado en la visita</caption>
          <tbody>
            {visita.servicios.map((servicio, indice) => (
              <tr key={indice}>
                <td>{servicio.descripcion}</td>
                <td className="anterior__cantidad">
                  {Number(servicio.cantidad) === 1 ? '' : `× ${Number(servicio.cantidad)}`}
                </td>
                <td className="anterior__importe">{formatearPrecio(servicio.importe)}</td>
              </tr>
            ))}
          </tbody>
          {visita.total != null && (
            <tfoot>
              <tr>
                <th scope="row" colSpan={2}>
                  Total
                </th>
                <td className="anterior__importe">{formatearPrecio(visita.total)}</td>
              </tr>
            </tfoot>
          )}
        </table>
      )}
      {visita.servicios.length === 0 && visita.total != null && Number(visita.total) > 0 && (
        <p className="anterior__visita-texto">Total: {formatearPrecio(visita.total)}</p>
      )}
      {visita.observaciones && (
        <p className="anterior__visita-nota">{visita.observaciones}</p>
      )}
    </li>
  )
}
