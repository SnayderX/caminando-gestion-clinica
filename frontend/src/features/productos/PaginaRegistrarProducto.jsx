import { useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { useAvisos } from '../../shared/avisos.js'
import Alerta from '../../shared/Alerta.jsx'
import { useAuth } from '../auth/useAuth.js'
import CamposProducto from './CamposProducto.jsx'
import { crearProducto } from './api.js'
import { DATOS_VACIOS, datosParaApi, sinElCampo, validarDatosProducto } from './datosProducto.js'
import { describirError, erroresDeCampo } from './errores.js'
import './productos.css'

/** Alta de un producto del catalogo (CU-20). Solo el Administrador. */
export default function PaginaRegistrarProducto() {
  const { token } = useAuth()
  const navegar = useNavigate()
  const { avisar } = useAvisos()

  const [datos, setDatos] = useState(DATOS_VACIOS)
  const [errores, setErrores] = useState({})
  const [error, setError] = useState(null)
  const [enviando, setEnviando] = useState(false)

  function alCambiar(clave, valor) {
    setDatos((previos) => ({ ...previos, [clave]: valor }))
    setErrores((previos) => sinElCampo(previos, clave))
  }

  async function alEnviar(evento) {
    evento.preventDefault()
    const problemas = validarDatosProducto(datos)
    setErrores(problemas)
    if (Object.keys(problemas).length > 0) return

    setError(null)
    setEnviando(true)
    try {
      const creado = await crearProducto(datosParaApi(datos), token)
      avisar('Producto registrado')
      navegar(`/productos/${creado.id}`, { replace: true })
    } catch (causa) {
      setError(describirError(causa))
      setErrores((previos) => ({ ...previos, ...erroresDeCampo(causa) }))
    } finally {
      setEnviando(false)
    }
  }

  return (
    <div className="pagina productos">
      <header className="pagina__encabezado">
        <Link className="productos__volver" to="/productos">
          ← Productos
        </Link>
        <h1 className="pagina__titulo">Nuevo producto</h1>
        <p className="pagina__subtitulo">
          Los mínimos por sede se definen después, en la ficha del producto.
        </p>
      </header>

      <form className="tarjeta productos__formulario" onSubmit={alEnviar} noValidate>
        {error && <Alerta titulo="No se pudo registrar" {...error} />}

        <CamposProducto datos={datos} alCambiar={alCambiar} deshabilitado={enviando} errores={errores} />

        <div className="productos__pie-formulario">
          <Link className="boton boton--secundario" to="/productos">
            Cancelar
          </Link>
          <button aria-busy={enviando || undefined} type="submit" className="boton" disabled={enviando}>
            {enviando ? 'Registrando…' : 'Registrar producto'}
          </button>
        </div>
      </form>
    </div>
  )
}
