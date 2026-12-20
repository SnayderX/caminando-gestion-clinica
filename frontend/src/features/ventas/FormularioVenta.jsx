import { useState } from 'react'
import Alerta from '../../shared/Alerta.jsx'
import SeleccionarPaciente from '../citas/SeleccionarPaciente.jsx'
import { registrarVenta } from './api.js'
import { describirError } from './errores.js'
import SelectorMetodoPago from './SelectorMetodoPago.jsx'
import LineasDeProductos from './LineasDeProductos.jsx'
import { VENTA_VACIA, formatearPrecio, sinElCampo, totalDe, validarVenta, ventaParaApi } from './ventas.js'
import './ventas.css'

/**
 * Registro de una venta de productos (CU-21): comprador, lineas y metodo de
 * pago. Lo usan Ventas y, desde el 2026-12-16, el cobro de la cita, para que
 * Recepcion venda lo que el paciente lleva sin salir de ella. Es la misma
 * venta de siempre, con su propio pago: no se suma al pago de la cita.
 */
export default function FormularioVenta({
  idSede,
  inicial = null,
  productos,
  token,
  onRegistrada,
  onCancelar,
  titulo = 'Nueva venta',
  descripcion = null,
  incrustado = false,
}) {
  // Dentro de otra tarjeta (la de la cita) no se dibuja como tarjeta propia
  // y su titulo baja un nivel.
  const Titulo = incrustado ? 'h3' : 'h2'
  const [datos, setDatos] = useState(() =>
    inicial
      ? { ...VENTA_VACIA, paciente: inicial.paciente, lineas: inicial.lineas ?? VENTA_VACIA.lineas }
      : VENTA_VACIA
  )
  const [errores, setErrores] = useState({})
  const [error, setError] = useState(null)
  const [enviando, setEnviando] = useState(false)
  const total = totalDe(datos.lineas, productos)

  function cambiar(clave, valor) {
    setDatos((previos) => ({ ...previos, [clave]: valor }))
    setErrores((previos) => sinElCampo(previos, clave))
  }

  async function alEnviar(evento) {
    evento.preventDefault()
    const problemas = validarVenta(datos)
    setErrores(problemas)
    if (Object.keys(problemas).length > 0) return
    setError(null)
    setEnviando(true)
    try {
      const venta = await registrarVenta(ventaParaApi(datos, idSede), token)
      onRegistrada(venta)
    } catch (causa) {
      setError(describirError(causa))
      setEnviando(false)
    }
  }

  return (
    <form
      className={incrustado ? 'ventas__formulario ventas__formulario--incrustado' : 'tarjeta ventas__formulario'}
      onSubmit={alEnviar}
      noValidate
    >
      {titulo && <Titulo className="tarjeta__titulo">{titulo}</Titulo>}
      {descripcion && <p className="tarjeta__descripcion">{descripcion}</p>}
      <p className="tarjeta__descripcion">
        El pago ya se cobró fuera del sistema; aquí solo se registra. El precio es el del catálogo en este
        momento.
      </p>
      {error && <Alerta titulo="No se pudo registrar" {...error} />}

      <div className="campo">
        <span className="campo__etiqueta">Comprador</span>
        <SeleccionarPaciente
          token={token}
          paciente={datos.paciente}
          alElegir={(paciente) => cambiar('paciente', paciente)}
        />
        {!datos.paciente && <p className="campo__ayuda">Opcional: puede comprar alguien sin ficha.</p>}
      </div>

      <LineasDeProductos
        lineas={datos.lineas}
        productos={productos}
        alCambiar={(lineas) => cambiar('lineas', lineas)}
        deshabilitado={enviando}
        error={errores.lineas}
      />

      <div className="ventas__campos">
        <SelectorMetodoPago
          valor={datos.metodoPago}
          alCambiar={(valor) => cambiar('metodoPago', valor)}
          deshabilitado={enviando}
          error={errores.metodoPago}
        />
      </div>

      <div className="ventas__total">
        <span>Total a cobrar</span>
        <span className="ventas__total-cifra">{formatearPrecio(total)}</span>
      </div>

      <div className="ventas__pie-formulario">
        <button type="button" className="boton boton--secundario" disabled={enviando} onClick={onCancelar}>
          Cancelar
        </button>
        <button aria-busy={enviando || undefined} type="submit" className="boton" disabled={enviando || productos.length === 0}>
          {enviando ? 'Registrando…' : 'Registrar venta'}
        </button>
      </div>
    </form>
  )
}
