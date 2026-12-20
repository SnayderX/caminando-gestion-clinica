import { useId, useState } from 'react'
import { useConsulta } from '../../lib/useConsulta.js'
import { formatearPrecio } from '../procedimientos/datosProcedimiento.js'
import { listarProductos } from '../productos/api.js'
import Icono from '../../shared/Icono.jsx'
import LineasDeProductos from '../ventas/LineasDeProductos.jsx'
import MetodoDelPago from '../ventas/MetodoDelPago.jsx'
import SelectorMetodoPago from '../ventas/SelectorMetodoPago.jsx'
import {
  LINEA_VACIA,
  METODOS_PAGO,
  productosVendibles,
  totalDe,
  validarVenta,
  ventaParaApi,
} from '../ventas/ventas.js'
import { anularPagoCita, obtenerProductosCobrados, registrarPagoCita } from './api.js'
import { describirError } from './errores.js'
import { claseDeCobro, etiquetaDeCobro, formatearFechaHora, precioCambiado } from './citas.js'
import { QuienLoHace } from './RecorridoCita.jsx'

const COBRABLES = new Set(['PENDIENTE_DE_COBRO', 'PAGO_ANULADO'])

/**
 * Tarjeta «Pago» del detalle de la cita (RF-17; decisiones del equipo del
 * 2026-09-13, ADR-114): en que va el cobro, cuanto se cobra y, para quien
 * gestiona la agenda, el formulario de cobro con descuento opcional y la
 * anulacion con motivo. El importe lo decide el backend: la atencion
 * registrada o, en una cita de Biomecanica sin atender, el anticipo.
 *
 * @param {boolean} puedeCobrar Recepcion o Administracion; Caja solo lee
 * @param {(accion: () => Promise<object>) => Promise<void>} ejecutar
 *     ejecuta la accion y reemplaza la cita con la respuesta
 */
export default function PagoCita({ cita, token, puedeCobrar, ocupado, ejecutar }) {
  const pago = cita.pago
  // Sin atencion y con importe, lo que se cobra es el anticipo de Biomecanica.
  const esAnticipo =
    pago?.tipo === 'ANTICIPO' ||
    (cita.estado !== 'ATENDIDO' && cita.estadoCobro === 'PENDIENTE_DE_COBRO')
  const titulo = esAnticipo ? 'Anticipo de Biomecánica' : 'Pago'
  const cobrable = puedeCobrar && COBRABLES.has(cita.estadoCobro)

  // Productos que el paciente lleva, sumados al cobro (pedido del 2026-12-16).
  // El catalogo se pide solo al marcar la casilla.
  const [conProductos, setConProductos] = useState(false)
  const [lineas, setLineas] = useState([LINEA_VACIA])
  const [errorProductos, setErrorProductos] = useState(null)
  const catalogo = useConsulta(
    (senal) => listarProductos({}, token, senal).then(productosVendibles),
    [token],
    { activa: cobrable && conProductos, traducir: describirError }
  )
  const productos = catalogo.datos ?? []
  const deProductos = conProductos ? totalDe(lineas, productos) : 0

  // Lo que ya se cobro con la atencion; cambia con el pago (cobro o anulacion).
  const pagoVigente = pago?.estado === 'REGISTRADO'
  const cobrados = useConsulta(
    (senal) => obtenerProductosCobrados(cita.id, token, senal),
    [cita.id, pago?.id, pago?.estado, token],
    { activa: pagoVigente, traducir: describirError }
  )
  const ventasCobradas = pagoVigente ? (cobrados.datos ?? []) : []
  const totalProductosCobrados = ventasCobradas.reduce((suma, venta) => suma + Number(venta.total), 0)

  function cobrar(datosCobro) {
    let lineasParaApi = []
    if (conProductos) {
      const problema = validarVenta({ lineas, metodoPago: 'EFECTIVO' }).lineas
      setErrorProductos(problema ?? null)
      if (problema) return
      lineasParaApi = ventaParaApi({ lineas, paciente: null, metodoPago: null }, 0).lineas
    }
    ejecutar(() =>
      registrarPagoCita(
        cita.id,
        lineasParaApi.length > 0 ? { ...datosCobro, productos: lineasParaApi } : datosCobro,
        token
      )
    )
  }

  const datos = [
    ['Importe', cita.importeACobrar == null ? null : formatearPrecio(cita.importeACobrar)],
    ['Método', pago ? <MetodoDelPago pago={conLosProductos(pago, ventasCobradas)} /> : null],
    [
      'Descuento',
      pago && Number(pago.descuento) > 0 && pago.motivoDescuento
        ? `${formatearPrecio(pago.descuento)} · ${pago.motivoDescuento}`
        : null,
    ],
    ['Precio cambiado', pago && precioCambiado(pago) ? precioCambiado(pago) : null],
    [ventasCobradas.length > 0 ? 'Cobrado por la atención' : 'Cobrado', pago ? formatearPrecio(pago.monto) : null],
    [
      'Productos',
      ventasCobradas.length > 0 ? (
        <ul className="citas__productos-cobrados">
          {ventasCobradas.flatMap((venta) =>
            venta.lineas.map((linea) => (
              <li key={`${venta.id}-${linea.producto.id}`}>
                {linea.producto.nombre} × {linea.cantidad} · {formatearPrecio(linea.importe)}
              </li>
            ))
          )}
        </ul>
      ) : null,
    ],
    [
      'Total cobrado',
      ventasCobradas.length > 0 ? (
        <strong>{formatearPrecio(Number(pago.monto) + totalProductosCobrados)}</strong>
      ) : null,
    ],
    [
      'Registrado',
      pago ? `${formatearFechaHora(pago.registradoEn)} por ${pago.registradoPor}` : null,
    ],
    [
      'Anulado',
      pago?.estado === 'ANULADO'
        ? `${formatearFechaHora(pago.anuladoEn)} por ${pago.anuladoPor} · ${pago.motivoAnulacion}`
        : null,
    ],
  ].filter(([, valor]) => valor)

  return (
    <section className="tarjeta citas__acciones">
      <div className="citas__tarjeta-cabecera">
        <h2 className="tarjeta__titulo">{titulo}</h2>
        <span className="citas__cabecera-marcas">
          {/* Cobra Recepcion (o Administracion); Caja lo consulta (ADR-114). */}
          <QuienLoHace quien={['recepcion']} />
          <span className={`etiqueta ${claseDeCobro(cita.estadoCobro)}`}>
            {etiquetaDeCobro(cita.estadoCobro)}
          </span>
        </span>
      </div>

      {cita.estadoCobro === 'SIN_IMPORTE' && (
        <p className="tarjeta__descripcion">
          Se cobra cuando la atención esté registrada: el importe sale de los
          procedimientos realizados.
        </p>
      )}
      {esAnticipo && cita.estadoCobro === 'PENDIENTE_DE_COBRO' && (
        <p className="tarjeta__descripcion">
          Una cita de Biomecánica se cobra completa al agendarla, en la sede que
          la registró. La atención queda cubierta con este anticipo.
        </p>
      )}

      {datos.length > 0 && (
        <dl className="citas__atencion-datos">
          {datos.map(([etiqueta, valor]) => (
            <div key={etiqueta}>
              <dt>{etiqueta}</dt>
              <dd>{valor}</dd>
            </div>
          ))}
        </dl>
      )}

      {cobrable && (
        <FormularioCobro
          importe={Number(cita.importeACobrar)}
          dividible
          precioEditable
          adicional={deProductos}
          textoEnviar={esAnticipo ? 'Registrar anticipo' : 'Registrar cobro'}
          ocupado={ocupado}
          onEnviar={cobrar}
          contenidoAdicional={
            <>
              <div className="campo">
                <span className="campo__etiqueta">Productos</span>
                <label className="casilla">
                  <input
                    type="checkbox"
                    checked={conProductos}
                    disabled={ocupado}
                    onChange={(evento) => setConProductos(evento.target.checked)}
                  />
                  El paciente lleva productos
                </label>
                <p className="campo__ayuda">
                  Se suman al total a precio de catálogo y salen del inventario de {cita.sede.nombre}.
                </p>
              </div>
              {conProductos && catalogo.cargando && <p className="campo__ayuda">Cargando los productos…</p>}
              {conProductos && catalogo.error && <p className="campo__error">{catalogo.error.mensaje}</p>}
              {conProductos && catalogo.datos && (
                <LineasDeProductos
                  lineas={lineas}
                  productos={productos}
                  alCambiar={(nuevas) => {
                    setLineas(nuevas)
                    setErrorProductos(null)
                  }}
                  deshabilitado={ocupado}
                  error={errorProductos}
                  leyenda="Productos que lleva"
                />
              )}
            </>
          }
        />
      )}

      {puedeCobrar && cita.estadoCobro === 'PAGADA' && (
        <FormularioAnulacion
          ocupado={ocupado}
          onEnviar={(motivo) => ejecutar(() => anularPagoCita(cita.id, motivo, token))}
        />
      )}
    </section>
  )
}

/** Centimos, para sumar soles sin errores de coma flotante. */
function centimos(valor) {
  return Math.round(Number(valor) * 100)
}

/** Cada parte del pago, S/ 1.00 o mas y en decimos (decision del 2026-12-12). */
function esMontoDeParteValido(valor) {
  const exacto = Number(valor) * 100
  const enCentimos = Math.round(exacto)
  return Math.abs(exacto - enCentimos) < 1e-6 && enCentimos >= 100 && enCentimos % 10 === 0
}

/**
 * Metodo (RB-26), descuento opcional con motivo y el total a cobrar calculado
 * en pantalla. Lo reutiliza el cobro de cuotas de paquete (ADR-125).
 *
 * Con `dividible` (solo el cobro de la cita, decision del 2026-12-10) el pago
 * puede repartirse entre varios metodos: cada parte con su monto y, entre
 * todas, el total a cobrar.
 */
export function FormularioCobro({
  importe,
  textoEnviar,
  ocupado,
  onEnviar,
  dividible = false,
  precioEditable = false,
  adicional = 0,
  contenidoAdicional = null,
}) {
  const idCampo = useId()
  const [metodoPago, setMetodoPago] = useState('EFECTIVO')
  const [dividido, setDividido] = useState(false)
  const [partes, setPartes] = useState([
    { metodo: 'EFECTIVO', monto: '' },
    { metodo: 'TRANSFERENCIA', monto: '' },
  ])
  const [conDescuento, setConDescuento] = useState(false)
  const [descuento, setDescuento] = useState('')
  const [motivoDescuento, setMotivoDescuento] = useState('')
  // El precio a cobrar, que Recepcion puede subir o bajar sin motivo (2026-12-15).
  const [precio, setPrecio] = useState(() => importe.toFixed(2))
  const [errores, setErrores] = useState({})

  const rebaja = conDescuento && descuento !== '' ? Number(descuento) : 0
  const precioValido = precio !== '' && Number.isFinite(Number(precio)) && Number(precio) >= 0
  const total = precioEditable
    ? precioValido
      ? Number(precio)
      : 0
    : Math.max(importe - (Number.isFinite(rebaja) ? rebaja : 0), 0)
  const cambiaElPrecio = precioEditable && precioValido && centimos(precio) !== centimos(importe)
  // Lo que se cobra en total: la atencion y, si los hay, los productos (2026-12-16).
  const totalCobro = (centimos(total) + centimos(adicional)) / 100
  const asignado = partes.reduce(
    (suma, parte) => suma + (parte.monto === '' ? 0 : centimos(parte.monto) || 0),
    0
  )
  const falta = centimos(totalCobro) - asignado

  function cambiarParte(indice, clave, valor) {
    setPartes((actuales) =>
      actuales.map((parte, i) => (i === indice ? { ...parte, [clave]: valor } : parte))
    )
  }

  function agregarParte() {
    const libre = METODOS_PAGO.find((metodo) => !partes.some((parte) => parte.metodo === metodo.valor))
    if (!libre) return
    // La parte nueva propone lo que falta, para no tener que restar a mano.
    setPartes((actuales) => [
      ...actuales,
      { metodo: libre.valor, monto: falta > 0 ? (falta / 100).toFixed(2) : '' },
    ])
  }

  function alEnviar(evento) {
    evento.preventDefault()
    const problemas = {}
    if (precioEditable && !precioValido) {
      problemas.precio = 'Indica el precio en soles: cero o más.'
    }
    if (conDescuento) {
      if (descuento === '' || !Number.isFinite(rebaja) || rebaja < 0) {
        problemas.descuento = 'Indica el descuento en soles.'
      } else if (rebaja > importe) {
        problemas.descuento = 'El descuento no puede superar el importe.'
      }
      if (!motivoDescuento.trim()) {
        problemas.motivoDescuento = 'Un descuento necesita su motivo.'
      }
    }
    if (dividido) {
      const metodos = new Set(partes.map((parte) => parte.metodo))
      if (partes.some((parte) => !(Number(parte.monto) > 0))) {
        problemas.partes = 'Cada método necesita su monto, mayor que cero.'
      } else if (partes.some((parte) => !esMontoDeParteValido(parte.monto))) {
        problemas.partes = 'Cada parte es de S/ 1.00 o más, en décimos (1.10, 1.20, 1.30…).'
      } else if (metodos.size !== partes.length) {
        problemas.partes = 'Cada método va una sola vez: junta sus montos.'
      } else if (falta !== 0) {
        problemas.partes = `Las partes suman ${formatearPrecio(asignado / 100)} y el total es ${formatearPrecio(totalCobro)}.`
      }
    }
    setErrores(problemas)
    if (Object.keys(problemas).length > 0) return
    onEnviar({
      ...(dividido
        ? { partes: partes.map((parte) => ({ metodo: parte.metodo, monto: Number(parte.monto) })) }
        : { metodoPago }),
      descuento: conDescuento ? rebaja : null,
      motivoDescuento: conDescuento ? motivoDescuento.trim() : null,
      ...(cambiaElPrecio ? { precio: Number(precio) } : {}),
    })
  }

  return (
    <form className="citas__accion" onSubmit={alEnviar} noValidate>
      {/* Primero lo que se cobra (los productos suman), luego como se paga. */}
      {contenidoAdicional}
      <div className="citas__campos">
        {!dividido && (
          <SelectorMetodoPago
            valor={metodoPago}
            alCambiar={setMetodoPago}
            deshabilitado={ocupado}
            ayuda="Lo que el paciente ya pagó fuera del sistema."
          />
        )}
        {dividible && (
          <div className="campo">
            <span className="campo__etiqueta">Varios métodos</span>
            <label className="casilla">
              <input
                type="checkbox"
                checked={dividido}
                disabled={ocupado}
                onChange={(evento) => setDividido(evento.target.checked)}
              />
              Dividir el pago
            </label>
          </div>
        )}
        {precioEditable ? (
          <div className="campo">
            <label className="campo__etiqueta" htmlFor={`${idCampo}-precio`}>
              Precio a cobrar (S/)
            </label>
            <input
              id={`${idCampo}-precio`}
              className="campo__control"
              type="number"
              min={0}
              step="0.10"
              inputMode="decimal"
              value={precio}
              disabled={ocupado}
              aria-describedby={`${idCampo}-precio-ayuda`}
              onChange={(evento) => setPrecio(evento.target.value)}
            />
            <p className="campo__ayuda" id={`${idCampo}-precio-ayuda`}>
              {cambiaElPrecio
                ? `Precio de lista: ${formatearPrecio(importe)}.`
                : 'Puedes subirlo o bajarlo.'}
            </p>
            {errores.precio && <p className="campo__error">{errores.precio}</p>}
          </div>
        ) : (
        <div className="campo">
          <span className="campo__etiqueta">Descuento</span>
          <label className="casilla">
            <input
              type="checkbox"
              checked={conDescuento}
              disabled={ocupado}
              onChange={(evento) => setConDescuento(evento.target.checked)}
            />
            Aplicar descuento
          </label>
        </div>
        )}
      </div>

      {conDescuento && (
        <div className="citas__campos">
          <div className="campo">
            <label className="campo__etiqueta" htmlFor={`${idCampo}-descuento`}>
              Descuento (S/)
            </label>
            <input
              id={`${idCampo}-descuento`}
              className="campo__control"
              type="number"
              min={0}
              max={importe}
              step="0.01"
              value={descuento}
              disabled={ocupado}
              onChange={(evento) => setDescuento(evento.target.value)}
            />
            {errores.descuento && <p className="campo__error">{errores.descuento}</p>}
          </div>
          <div className="campo">
            <label className="campo__etiqueta" htmlFor={`${idCampo}-motivo`}>
              Motivo del descuento
            </label>
            <input
              id={`${idCampo}-motivo`}
              className="campo__control"
              type="text"
              maxLength={2000}
              value={motivoDescuento}
              disabled={ocupado}
              onChange={(evento) => setMotivoDescuento(evento.target.value)}
            />
            {errores.motivoDescuento && (
              <p className="campo__error">{errores.motivoDescuento}</p>
            )}
          </div>
        </div>
      )}

      {dividido && (
        <fieldset
          className="campo pago-partes"
          aria-describedby={`${idCampo}-partes-estado`}
          aria-invalid={errores.partes ? true : undefined}
        >
          <legend className="campo__etiqueta">Cuánto con cada método</legend>
          {partes.map((parte, indice) => (
            <div key={indice} className="pago-partes__fila">
              <select
                className="campo__control"
                aria-label={`Método ${indice + 1}`}
                value={parte.metodo}
                disabled={ocupado}
                onChange={(evento) => cambiarParte(indice, 'metodo', evento.target.value)}
              >
                {METODOS_PAGO.map((metodo) => (
                  <option key={metodo.valor} value={metodo.valor}>
                    {metodo.etiqueta}
                  </option>
                ))}
              </select>
              <input
                className="campo__control"
                type="number"
                min={1}
                step="0.10"
                inputMode="decimal"
                aria-label={`Monto en soles del método ${indice + 1}`}
                value={parte.monto}
                disabled={ocupado}
                onChange={(evento) => cambiarParte(indice, 'monto', evento.target.value)}
              />
              <button
                type="button"
                className="boton boton--secundario pago-partes__quitar"
                aria-label={`Quitar el método ${indice + 1}`}
                disabled={ocupado || partes.length <= 2}
                onClick={() => setPartes((actuales) => actuales.filter((_, i) => i !== indice))}
              >
                <Icono nombre="cerrar" tamano={16} />
              </button>
            </div>
          ))}
          <div className="pago-partes__pie">
            <button
              type="button"
              className="boton boton--secundario"
              disabled={ocupado || partes.length >= METODOS_PAGO.length}
              onClick={agregarParte}
            >
              <Icono nombre="mas" tamano={16} />
              Añadir método
            </button>
            <p
              className={`pago-partes__estado${falta === 0 ? ' pago-partes__estado--cuadra' : ''}`}
              id={`${idCampo}-partes-estado`}
              aria-live="polite"
            >
              {falta === 0
                ? 'Las partes suman el total.'
                : falta > 0
                  ? `Falta asignar ${formatearPrecio(falta / 100)}.`
                  : `Sobran ${formatearPrecio(-falta / 100)}.`}
            </p>
          </div>
          {errores.partes && <p className="campo__error">{errores.partes}</p>}
        </fieldset>
      )}

      <div className="citas__pie-formulario">
        <p className="citas__cobro-total">
          Total a cobrar: <strong>{formatearPrecio(totalCobro)}</strong>
          {adicional > 0 && (
            <span className="citas__cobro-desglose">
              {' '}
              (atención {formatearPrecio(total)} + productos {formatearPrecio(adicional)})
            </span>
          )}
        </p>
        <button aria-busy={ocupado || undefined} type="submit" className="boton" disabled={ocupado}>
          {ocupado ? 'Guardando…' : textoEnviar}
        </button>
      </div>
    </form>
  )
}

/**
 * Con productos cobrados (2026-12-16) el metodo dice lo que el paciente pago
 * en total con cada uno: suma las partes del pago de la atencion y las de
 * los productos.
 */
function conLosProductos(pago, ventas) {
  if (ventas.length === 0) return pago
  const porMetodo = new Map()
  const sumar = (metodo, monto) => porMetodo.set(metodo, (porMetodo.get(metodo) ?? 0) + Number(monto))
  const partesDe = (unPago) =>
    unPago.partes?.length > 0 ? unPago.partes : [{ metodo: unPago.metodo, monto: unPago.monto }]
  partesDe(pago).forEach((parte) => sumar(parte.metodo, parte.monto))
  ventas
    .filter((venta) => venta.pago)
    .forEach((venta) => partesDe(venta.pago).forEach((parte) => sumar(parte.metodo, parte.monto)))
  const partes = [...porMetodo].map(([metodo, monto]) => ({ metodo, monto }))
  return { ...pago, metodo: partes.length === 1 ? partes[0].metodo : null, partes }
}

/** Anulacion del pago con motivo; `descripcion` dice que queda cobrable de nuevo. */
export function FormularioAnulacion({
  ocupado,
  onEnviar,
  descripcion = 'Anular el pago exige motivo, se hace una sola vez y deja la cita cobrable de nuevo. Queda auditado.',
}) {
  const idCampo = useId()
  const [motivo, setMotivo] = useState('')
  const [error, setError] = useState(null)

  function alEnviar(evento) {
    evento.preventDefault()
    if (!motivo.trim()) {
      setError('Indica por qué se anula el pago.')
      return
    }
    setError(null)
    onEnviar(motivo.trim())
  }

  return (
    <form className="citas__accion" onSubmit={alEnviar} noValidate>
      <p className="tarjeta__descripcion">{descripcion}</p>
      <div className="campo">
        <label className="campo__etiqueta" htmlFor={`${idCampo}-anulacion`}>
          Motivo de la anulación
        </label>
        <input
          id={`${idCampo}-anulacion`}
          className="campo__control"
          type="text"
          maxLength={2000}
          value={motivo}
          disabled={ocupado}
          onChange={(evento) => setMotivo(evento.target.value)}
        />
        {error && <p className="campo__error">{error}</p>}
      </div>
      <div className="citas__pie-formulario">
        <button type="submit" className="boton boton--secundario" disabled={ocupado}>
          Anular pago
        </button>
      </div>
    </form>
  )
}
