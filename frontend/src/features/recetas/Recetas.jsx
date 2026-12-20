import { useId, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { useConsulta } from '../../lib/useConsulta.js'
import Alerta from '../../shared/Alerta.jsx'
import Icono from '../../shared/Icono.jsx'
import { formatearFechaHora, nombreEspecialista } from '../citas/citas.js'
import { descargarDocumento } from '../documentos/api.js'
import { listarProductos } from '../productos/api.js'
import { productosVendibles } from '../ventas/ventas.js'
import { emitirReceta, listarRecetas } from './api.js'
import { describirError } from './errores.js'
import {
  LINEA_VACIA,
  RECETA_VACIA,
  cambiarLinea,
  describirLinea,
  motivoDeRechazo,
  productosDeLaReceta,
  quitarLinea,
  recetaParaApi,
} from './recetas.js'
import './recetas.css'

const CAMPOS_LINEA = [
  { clave: 'dosis', etiqueta: 'Dosis' },
  { clave: 'frecuencia', etiqueta: 'Frecuencia' },
  { clave: 'duracion', etiqueta: 'Duración' },
]

/**
 * Recetas de la atencion (Fase 2, ADR-101; RF-16, CU-14): las emitidas, con
 * su PDF para imprimir o descargar, y el formulario para emitir otra. Una
 * receta no se edita ni se elimina (RB-33): corregir es emitir de nuevo.
 *
 * El PDF no puede abrirse con un enlace normal porque el token viaja en la
 * cabecera (ADR-054): se pide con fetch y se entrega al navegador desde
 * memoria, en una pestana nueva para imprimir o como descarga.
 *
 * @param {boolean} puedeEmitir si el rol permite emitir; el backend ademas
 *     exige que un especialista sea el de la cita
 * @param {boolean} puedeVender Recepcion o Administracion: una receta con
 *     productos de venta abre Ventas con ellos ya cargados (decision del
 *     2026-12-10)
 */
export default function Recetas({ cita, token, puedeEmitir, puedeVender = false }) {
  const navegar = useNavigate()
  const { datos, error, cargando, actualizar } = useConsulta(
    (senal) => listarRecetas(cita.id, token, senal),
    [cita.id, token],
    { traducir: describirError }
  )
  const [emitiendo, setEmitiendo] = useState(false)
  const [errorAccion, setErrorAccion] = useState(null)
  const [ocupado, setOcupado] = useState(null)

  async function pdf(receta, modo) {
    setErrorAccion(null)
    setOcupado(receta.id)
    try {
      const contenido = await descargarDocumento(receta.idPaciente, receta.idDocumento, token)
      const url = URL.createObjectURL(contenido)
      if (modo === 'abrir') {
        window.open(url, '_blank', 'noopener')
      } else {
        const enlace = document.createElement('a')
        enlace.href = url
        enlace.download = receta.nombreArchivo
        enlace.click()
      }
      // La pestana nueva ya tomo el contenido; se libera al cabo de un momento.
      setTimeout(() => URL.revokeObjectURL(url), 60_000)
    } catch (causa) {
      setErrorAccion(describirError(causa))
    } finally {
      setOcupado(null)
    }
  }

  const recetas = datos ?? []

  return (
    <div className="recetas">
      <div className="citas__tarjeta-cabecera">
        <h3 className="tarjeta__titulo">Recetas</h3>
        {puedeEmitir && !emitiendo && (
          <button type="button" className="boton boton--secundario" onClick={() => setEmitiendo(true)}>
            <Icono nombre="mas" tamano={16} />
            Emitir receta
          </button>
        )}
      </div>

      {error && <Alerta titulo="No se pudieron cargar las recetas" {...error} />}
      {errorAccion && <Alerta titulo="No se pudo completar" {...errorAccion} />}

      {emitiendo && (
        <FormularioReceta
          idCita={cita.id}
          token={token}
          onEmitida={(receta) => {
            actualizar((previas) => [receta, ...(previas ?? [])])
            setEmitiendo(false)
          }}
          onCancelar={() => setEmitiendo(false)}
        />
      )}

      {!error && cargando && <p className="citas__vacio">Cargando…</p>}
      {!error && !cargando && recetas.length === 0 && !emitiendo && (
        <p className="citas__vacio">
          Sin recetas. Una receta emitida no se edita: para corregirla se emite otra.
        </p>
      )}
      {recetas.length > 0 && (
        <ul className="recetas__lista">
          {recetas.map((receta) => (
            <li key={receta.id} className="recetas__receta">
              <div className="recetas__cabecera">
                <p className="recetas__meta">
                  <strong>{formatearFechaHora(receta.emitidaEn)}</strong> ·{' '}
                  {nombreEspecialista(receta.especialista)}
                  {receta.emitidaPor !== receta.especialista.nombre
                    ? ` · cargada por ${receta.emitidaPor}`
                    : ''}
                </p>
                <div className="recetas__acciones">
                  {puedeVender && productosDeLaReceta(receta).length > 0 && (
                    <button
                      type="button"
                      className="boton"
                      onClick={() =>
                        navegar('/ventas', {
                          state: {
                            ventaDeReceta: {
                              idSede: cita.sede.id,
                              paciente: cita.paciente,
                              lineas: productosDeLaReceta(receta),
                            },
                          },
                        })
                      }
                    >
                      <Icono nombre="pagos" tamano={16} />
                      Vender productos
                    </button>
                  )}
                  <button
                    type="button"
                    className="boton boton--secundario"
                    disabled={ocupado === receta.id}
                    onClick={() => pdf(receta, 'abrir')}
                  >
                    Abrir PDF
                  </button>
                  <button
                    type="button"
                    className="boton boton--fantasma"
                    disabled={ocupado === receta.id}
                    onClick={() => pdf(receta, 'descargar')}
                  >
                    <Icono nombre="descargar" tamano={16} />
                    Descargar
                  </button>
                </div>
              </div>
              <ol className="recetas__medicamentos">
                {receta.lineas.map((linea, indice) => (
                  <li key={indice}>{describirLinea(linea)}</li>
                ))}
              </ol>
              {receta.indicaciones && (
                <p className="recetas__indicaciones">{receta.indicaciones}</p>
              )}
              {receta.recomendaciones && (
                <p className="recetas__indicaciones">
                  <strong>Recomendaciones:</strong> {receta.recomendaciones}
                </p>
              )}
            </li>
          ))}
        </ul>
      )}
    </div>
  )
}

function FormularioReceta({ idCita, token, onEmitida, onCancelar }) {
  const [datos, setDatos] = useState(RECETA_VACIA)
  // Productos de venta para recetar (decision del 2026-12-10).
  const catalogo = useConsulta((senal) => listarProductos({}, token, senal), [token], {
    traducir: describirError,
  })
  const productos = productosVendibles(catalogo.datos)

  function cambiar(indice, clave, valor) {
    setDatos((previos) => ({
      ...previos,
      lineas: cambiarLinea(previos.lineas, indice, clave, valor),
    }))
  }
  const [error, setError] = useState(null)
  const [enviando, setEnviando] = useState(false)
  const idCampo = useId()

  async function alEnviar(evento) {
    evento.preventDefault()
    const motivo = motivoDeRechazo(datos)
    if (motivo) {
      setError({ mensaje: motivo, detalles: [] })
      return
    }
    setError(null)
    setEnviando(true)
    try {
      onEmitida(await emitirReceta(idCita, recetaParaApi(datos, productos), token))
    } catch (causa) {
      setError(describirError(causa))
    } finally {
      setEnviando(false)
    }
  }

  return (
    <form className="recetas__formulario" onSubmit={alEnviar} noValidate>
      {error && <Alerta titulo="No se pudo emitir" {...error} />}
      <p className="tarjeta__descripcion">
        Un producto de venta del catálogo lleva su cantidad: Recepción lo ve en la receta y lo vende con un clic.
      </p>
      <div className="recetas__lineas">
        {datos.lineas.map((linea, indice) => (
          <div key={indice} className="recetas__linea">
            <div className="campo">
              <label className="campo__etiqueta" htmlFor={`${idCampo}-${indice}-producto`}>
                Producto de venta
              </label>
              <select
                id={`${idCampo}-${indice}-producto`}
                className="campo__control"
                value={linea.idProducto}
                disabled={enviando}
                onChange={(evento) => cambiar(indice, 'idProducto', evento.target.value)}
              >
                <option value="">No, escribir medicamento</option>
                {productos.map((producto) => (
                  <option key={producto.id} value={producto.id}>
                    {producto.nombre}
                  </option>
                ))}
              </select>
            </div>
            {linea.idProducto === '' ? (
              <div className="campo">
                <label className="campo__etiqueta" htmlFor={`${idCampo}-${indice}-medicamento`}>
                  Medicamento
                </label>
                <input
                  id={`${idCampo}-${indice}-medicamento`}
                  className="campo__control"
                  type="text"
                  maxLength={200}
                  value={linea.medicamento}
                  disabled={enviando}
                  onChange={(evento) => cambiar(indice, 'medicamento', evento.target.value)}
                />
              </div>
            ) : (
              <div className="campo">
                <label className="campo__etiqueta" htmlFor={`${idCampo}-${indice}-cantidad`}>
                  Cantidad
                </label>
                <input
                  id={`${idCampo}-${indice}-cantidad`}
                  className="campo__control"
                  type="number"
                  min={1}
                  step={1}
                  inputMode="numeric"
                  value={linea.cantidad}
                  disabled={enviando}
                  onChange={(evento) => cambiar(indice, 'cantidad', evento.target.value)}
                />
              </div>
            )}
            {CAMPOS_LINEA.map((campo) => (
              <div key={campo.clave} className="campo">
                <label className="campo__etiqueta" htmlFor={`${idCampo}-${indice}-${campo.clave}`}>
                  {campo.etiqueta}
                </label>
                <input
                  id={`${idCampo}-${indice}-${campo.clave}`}
                  className="campo__control"
                  type="text"
                  maxLength={200}
                  value={linea[campo.clave]}
                  disabled={enviando}
                  onChange={(evento) => cambiar(indice, campo.clave, evento.target.value)}
                />
              </div>
            ))}
            <button
              type="button"
              className="recetas__quitar"
              title="Quitar medicamento"
              disabled={enviando}
              onClick={() =>
                setDatos((previos) => ({ ...previos, lineas: quitarLinea(previos.lineas, indice) }))
              }
            >
              <Icono nombre="cerrar" titulo="Quitar medicamento" tamano={16} />
            </button>
          </div>
        ))}
      </div>
      <div>
        <button
          type="button"
          className="boton boton--fantasma"
          disabled={enviando}
          onClick={() =>
            setDatos((previos) => ({ ...previos, lineas: [...previos.lineas, LINEA_VACIA] }))
          }
        >
          <Icono nombre="mas" tamano={16} />
          Añadir medicamento
        </button>
      </div>
      <div className="campo">
        <label className="campo__etiqueta" htmlFor={`${idCampo}-indicaciones`}>
          Indicaciones generales
        </label>
        <textarea
          id={`${idCampo}-indicaciones`}
          className="campo__control citas__observacion"
          rows={3}
          maxLength={2000}
          value={datos.indicaciones}
          disabled={enviando}
          onChange={(evento) => setDatos((previos) => ({ ...previos, indicaciones: evento.target.value }))}
        />
      </div>
      <div className="campo">
        <label className="campo__etiqueta" htmlFor={`${idCampo}-recomendaciones`}>
          Recomendaciones
        </label>
        <p className="campo__ayuda">Cuidados generales, aparte de cómo tomar los medicamentos.</p>
        <textarea
          id={`${idCampo}-recomendaciones`}
          className="campo__control citas__observacion"
          rows={3}
          maxLength={2000}
          value={datos.recomendaciones}
          disabled={enviando}
          onChange={(evento) => setDatos((previos) => ({ ...previos, recomendaciones: evento.target.value }))}
        />
      </div>
      <div className="citas__pie-formulario">
        <button type="button" className="boton boton--secundario" disabled={enviando} onClick={onCancelar}>
          Cancelar
        </button>
        <button aria-busy={enviando || undefined} type="submit" className="boton" disabled={enviando}>
          {enviando ? 'Emitiendo…' : 'Emitir receta'}
        </button>
      </div>
    </form>
  )
}
