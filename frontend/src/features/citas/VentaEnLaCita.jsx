import { useState } from 'react'
import { Link } from 'react-router-dom'
import { useConsulta } from '../../lib/useConsulta.js'
import Alerta from '../../shared/Alerta.jsx'
import Icono from '../../shared/Icono.jsx'
import { listarProductos } from '../productos/api.js'
import FormularioVenta from '../ventas/FormularioVenta.jsx'
import { formatearPrecio, productosVendibles } from '../ventas/ventas.js'
import { describirError } from './errores.js'
import { QuienLoHace } from './RecorridoCita.jsx'

/**
 * Vender productos desde una cita ya cobrada (pedido de la clinica del
 * 2026-12-16). Antes de cobrar, los productos se suman al cobro (PagoCita);
 * si el paciente pide algo despues, se vende aparte aqui, con el paciente y
 * la sede de la cita ya puestos y su propio pago. El catalogo se pide solo
 * al abrir el formulario.
 */
export default function VentaEnLaCita({ cita, token }) {
  const [abierta, setAbierta] = useState(false)
  const [vendidas, setVendidas] = useState([])

  return (
    <section className="tarjeta">
      <div className="citas__tarjeta-cabecera">
        <h2 className="tarjeta__titulo">Vender algo más</h2>
        <QuienLoHace quien={['recepcion']} />
      </div>
      {vendidas.length > 0 && (
        <ul className="citas__ventas-hechas" role="status">
          {vendidas.map((venta) => (
            <li key={venta.id}>
              <Icono nombre="verificado" tamano={16} />
              <span>
                Venta registrada por <strong>{formatearPrecio(venta.total)}</strong>.
              </span>
              <Link to={`/ventas/${venta.id}`}>Ver la venta</Link>
            </li>
          ))}
        </ul>
      )}
      {abierta ? (
        <FormularioDeLaCita
          cita={cita}
          token={token}
          alRegistrar={(venta) => {
            setVendidas((previas) => [...previas, venta])
            setAbierta(false)
          }}
          alCancelar={() => setAbierta(false)}
        />
      ) : (
        <>
          <p className="tarjeta__descripcion">
            La cita ya se cobró. Si el paciente pide algo más, véndelo aquí: es una venta aparte, con su propio
            método de pago.
          </p>
          <div className="citas__accion">
            <button type="button" className="boton boton--secundario" onClick={() => setAbierta(true)}>
              <Icono nombre="mas" tamano={16} />
              {vendidas.length > 0 ? 'Registrar otra venta' : 'Registrar una venta'}
            </button>
          </div>
        </>
      )}
    </section>
  )
}

function FormularioDeLaCita({ cita, token, alRegistrar, alCancelar }) {
  const productos = useConsulta((senal) => listarProductos({}, token, senal), [token], {
    traducir: describirError,
  })
  if (productos.cargando) return <p className="citas__vacio">Cargando los productos…</p>
  if (productos.error) return <Alerta titulo="No se pudo cargar el catálogo" {...productos.error} />
  return (
    <FormularioVenta
      idSede={cita.sede.id}
      inicial={{ paciente: cita.paciente }}
      productos={productosVendibles(productos.datos)}
      token={token}
      titulo={null}
      descripcion={`Se descuentan del inventario de ${cita.sede.nombre}.`}
      onRegistrada={alRegistrar}
      onCancelar={alCancelar}
      incrustado
    />
  )
}
