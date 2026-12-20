import { useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { useAvisos } from '../../shared/avisos.js'
import { useConsulta } from '../../lib/useConsulta.js'
import Alerta from '../../shared/Alerta.jsx'
import { useAuth } from '../auth/useAuth.js'
import CamposProducto from './CamposProducto.jsx'
import {
  activarProducto,
  definirMinimos,
  desactivarProducto,
  editarProducto,
  obtenerProducto,
} from './api.js'
import {
  DATOS_VACIOS,
  datosDesdeProducto,
  datosParaApi,
  minimosDesdeExistencias,
  minimosParaApi,
  sinElCampo,
  validarDatosProducto,
} from './datosProducto.js'
import { describirError, erroresDeCampo } from './errores.js'
import './productos.css'

/**
 * Ficha de un producto (CU-20): edicion, activar/desactivar y los minimos
 * por sede (RB-30) junto a su existencia actual. No hay eliminacion: los
 * movimientos y las atenciones pasadas lo referencian.
 */
export default function PaginaEditarProducto() {
  const { id } = useParams()
  const { token } = useAuth()
  const navegar = useNavigate()
  const { avisar } = useAvisos()

  const [datos, setDatos] = useState(DATOS_VACIOS)
  const [minimos, setMinimos] = useState({})
  const [errores, setErrores] = useState({})
  const [errorAlGuardar, setErrorAlGuardar] = useState(null)
  const [enviando, setEnviando] = useState(false)
  const [mensaje, setMensaje] = useState(null)

  const {
    datos: producto,
    error,
    cargando,
    actualizar,
  } = useConsulta(
    (senal) =>
      obtenerProducto(id, token, senal).then((cargado) => {
        // Precarga en el mismo lote que la respuesta, para que el formulario
        // nunca se pinte vacio entre la carga y el relleno.
        setDatos(datosDesdeProducto(cargado))
        setMinimos(minimosDesdeExistencias(cargado.existencias))
        return cargado
      }),
    [id, token],
    { traducir: describirError }
  )

  function alCambiar(clave, valor) {
    setDatos((previos) => ({ ...previos, [clave]: valor }))
    setErrores((previos) => sinElCampo(previos, clave))
  }

  async function ejecutar(accion, exito) {
    setErrorAlGuardar(null)
    setMensaje(null)
    setEnviando(true)
    try {
      const actualizado = await accion()
      actualizar(actualizado)
      setMinimos(minimosDesdeExistencias(actualizado.existencias))
      if (exito) setMensaje(exito)
    } catch (causa) {
      setErrorAlGuardar(describirError(causa))
      setErrores((previos) => ({ ...previos, ...erroresDeCampo(causa) }))
    } finally {
      setEnviando(false)
    }
  }

  async function alEnviar(evento) {
    evento.preventDefault()
    const problemas = validarDatosProducto(datos)
    setErrores(problemas)
    if (Object.keys(problemas).length > 0) return
    setErrorAlGuardar(null)
    setEnviando(true)
    try {
      await editarProducto(id, datosParaApi(datos), token)
      avisar('Cambios del producto guardados')
      navegar('/productos', { replace: true })
    } catch (causa) {
      setErrorAlGuardar(describirError(causa))
      setErrores((previos) => ({ ...previos, ...erroresDeCampo(causa) }))
    } finally {
      setEnviando(false)
    }
  }

  if (cargando) {
    return (
      <div className="pagina productos">
        <p className="productos__vacio">Cargando el producto…</p>
      </div>
    )
  }

  if (error) {
    return (
      <div className="pagina productos">
        <Link className="productos__volver" to="/productos">
          ← Productos
        </Link>
        <Alerta titulo="No se pudo abrir" {...error} />
      </div>
    )
  }

  return (
    <div className="pagina productos">
      <header className="pagina__encabezado">
        <Link className="productos__volver" to="/productos">
          ← Productos
        </Link>
        <span className={`etiqueta ${producto.activo ? 'etiqueta--exito' : 'etiqueta--error'}`}>
          {producto.activo ? 'Activo' : 'Inactivo'}
        </span>
        <h1 className="pagina__titulo">{producto.nombre}</h1>
        <p className="pagina__subtitulo">
          {producto.activo
            ? 'Disponible para procedimientos, atenciones y movimientos de inventario.'
            : 'Inactivo: ya no se ofrece; lo registrado antes lo conserva.'}
        </p>
      </header>

      {errorAlGuardar && <Alerta titulo="No se pudo guardar" {...errorAlGuardar} />}
      {mensaje && <p className="campo__ayuda">{mensaje}</p>}

      <form className="tarjeta productos__formulario" onSubmit={alEnviar} noValidate>
        <CamposProducto datos={datos} alCambiar={alCambiar} deshabilitado={enviando} errores={errores} />

        <div className="productos__pie-formulario">
          <button
            type="button"
            className="boton boton--fantasma"
            disabled={enviando}
            onClick={() =>
              ejecutar(
                () => (producto.activo ? desactivarProducto(id, token) : activarProducto(id, token)),
                null
              )
            }
          >
            {producto.activo ? 'Desactivar' : 'Activar'}
          </button>
          <Link className="boton boton--secundario" to="/productos">
            Cancelar
          </Link>
          <button aria-busy={enviando || undefined} type="submit" className="boton" disabled={enviando}>
            {enviando ? 'Guardando…' : 'Guardar cambios'}
          </button>
        </div>
      </form>

      <section className="tarjeta productos__minimos">
        <h2 className="tarjeta__titulo">Existencias y mínimos por sede</h2>
        <p className="tarjeta__descripcion">
          Por debajo del mínimo, el producto aparece en los avisos de la sede. Las existencias
          cambian solo con movimientos, desde Inventario.
        </p>
        <div className="listado__desplazable">
          <table className="tabla">
            <thead>
              <tr>
                <th scope="col">Sede</th>
                <th scope="col">Existencia</th>
                <th scope="col">Stock mínimo</th>
              </tr>
            </thead>
            <tbody>
              {producto.existencias.map((existencia) => (
                <tr key={existencia.sede.id}>
                  <th scope="row">{existencia.sede.nombre}</th>
                  <td className={existencia.cantidad < 0 ? 'productos__negativo' : undefined}>
                    {existencia.cantidad} {producto.unidad}
                  </td>
                  <td>
                    <input
                      className="campo__control"
                      type="number"
                      min={0}
                      aria-label={`Stock mínimo en ${existencia.sede.nombre}`}
                      value={minimos[String(existencia.sede.id)] ?? ''}
                      disabled={enviando}
                      onChange={(evento) =>
                        setMinimos((previos) => ({
                          ...previos,
                          [String(existencia.sede.id)]: evento.target.value,
                        }))
                      }
                    />
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
        <div className="productos__pie-formulario">
          <button
            type="button"
            className="boton boton--secundario"
            disabled={enviando}
            onClick={() =>
              ejecutar(() => definirMinimos(id, minimosParaApi(minimos), token), 'Mínimos guardados.')
            }
          >
            Guardar mínimos
          </button>
        </div>
      </section>
    </div>
  )
}
