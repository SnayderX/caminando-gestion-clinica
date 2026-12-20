import { fireEvent, screen, waitFor, within } from '@testing-library/react'
import { describe, expect, it, vi } from 'vitest'
import {
  ADMINISTRADOR,
  CAJA,
  errorApi,
  renderizarConSesion,
  simularApi,
} from '../../pruebas/utilidades.jsx'
import { hoyLocal } from './caja.js'
import PaginaCaja from './PaginaCaja.jsx'

const AMERICA = { id: 1, codigo: 'AM', nombre: 'América', activa: true }
const HOY = hoyLocal()

const TOTALES = {
  cantidadPagos: 2,
  importeOriginal: 130.0,
  descuentos: 10.0,
  totalCobrado: 120.0,
  efectivoEsperado: 70.0,
  porMetodo: [
    { metodo: 'EFECTIVO', etiqueta: 'Efectivo', cantidad: 1, monto: 70.0 },
    { metodo: 'YAPE', etiqueta: 'Yape', cantidad: 1, monto: 50.0 },
  ],
  porTipo: [
    { tipo: 'VENTA', etiqueta: 'Venta', cantidad: 1, importeOriginal: 50.0, descuento: 0, monto: 50.0 },
    { tipo: 'ATENCION', etiqueta: 'Atención', cantidad: 1, importeOriginal: 80.0, descuento: 10.0, monto: 70.0 },
  ],
  cantidadAnulados: 1,
  montoAnulado: 20.0,
  pagos: [
    {
      id: 7,
      tipo: 'ATENCION',
      importeOriginal: 80.0,
      descuento: 10.0,
      motivoDescuento: 'Promoción',
      monto: 70.0,
      metodo: 'EFECTIVO',
      concepto: 'Atención · Cita 3 · AM-000001 Ana Quispe',
      estado: 'REGISTRADO',
      registradoPor: 'Rocío Vargas',
      registradoEn: `${HOY}T14:05:00Z`,
    },
  ],
}

const ABIERTA = { sede: AMERICA, fecha: HOY, cerrado: false, cierre: null, totales: TOTALES }

const CIERRE = {
  id: 4,
  sede: AMERICA,
  fecha: HOY,
  efectivoEsperado: 70.0,
  efectivoContado: 65.0,
  diferencia: -5.0,
  totalCobrado: 120.0,
  observaciones: 'Faltó el vuelto de la mañana',
  cerradoPor: 'Marta Caja',
  cerradoEn: `${HOY}T23:10:00Z`,
  totales: TOTALES,
}

function renderizarComoCaja() {
  return renderizarConSesion(<PaginaCaja />, { usuario: CAJA, ruta: '/caja' })
}

describe('PaginaCaja', () => {
  it('muestra la caja del dia de la sede de Caja: indicadores, tablas y pagos con su descuento', async () => {
    const { llamadas } = simularApi([{ ruta: '/api/caja/resumen', cuerpo: ABIERTA }])

    renderizarComoCaja()

    expect(await screen.findByText('2 pagos vigentes')).toBeInTheDocument()
    expect(llamadas[0].ruta).toBe(`/api/caja/resumen?idSede=1&fecha=${HOY}`)
    expect(screen.getByText('2 pagos vigentes')).toBeInTheDocument()
    expect(screen.getAllByText('Efectivo esperado')).toHaveLength(2)
    expect(screen.getAllByText('S/ 70.00').length).toBeGreaterThan(0)
    expect(screen.getByText('Por método de pago')).toBeInTheDocument()
    expect(screen.getByText('Yape')).toBeInTheDocument()
    expect(screen.getByText('Por concepto')).toBeInTheDocument()
    expect(screen.getByText(/descuento S\/ 10.00: Promoción/)).toBeInTheDocument()
    expect(screen.getByText('Registrado')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: /Cerrar caja/ })).toBeInTheDocument()
  })

  it('cierra la caja tras confirmar, con el cuerpo exacto y la diferencia explicada', async () => {
    const { llamadas } = simularApi([
      {
        ruta: '/api/caja/resumen',
        responder: () => ({
          cuerpo: llamadas.some((l) => l.metodo === 'POST')
            ? { ...ABIERTA, cerrado: true, cierre: CIERRE }
            : ABIERTA,
        }),
      },
      { ruta: '/api/caja/cierres', metodo: 'POST', estado: 201, cuerpo: CIERRE },
    ])

    renderizarComoCaja()
    await screen.findByText('2 pagos vigentes')

    fireEvent.change(screen.getByLabelText('Efectivo contado (S/)'), {
      target: { value: '65' },
    })
    expect(screen.getByText('Faltan S/ 5.00')).toBeInTheDocument()
    fireEvent.change(screen.getByLabelText('Observaciones'), {
      target: { value: 'Faltó el vuelto de la mañana' },
    })
    fireEvent.click(screen.getByRole('button', { name: /Cerrar caja/ }))

    const confirmacion = screen.getByRole('group', { name: 'Confirmar el cierre' })
    expect(confirmacion).toHaveTextContent('no se podrá registrar ni anular pagos')
    fireEvent.click(within(confirmacion).getByRole('button', { name: 'Confirmar cierre' }))

    await waitFor(() => expect(llamadas.some((l) => l.metodo === 'POST')).toBe(true))
    expect(llamadas.find((l) => l.metodo === 'POST').cuerpo).toEqual({
      idSede: 1,
      fecha: HOY,
      efectivoContado: 65,
      observaciones: 'Faltó el vuelto de la mañana',
    })
    expect(await screen.findByText('Caja cerrada')).toBeInTheDocument()
    expect(screen.getByText(/Cerrada por Marta Caja/)).toBeInTheDocument()
    expect(screen.getByRole('button', { name: /Abrir PDF/ })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: /Descargar CSV/ })).toBeInTheDocument()
  })

  it('no manda nada sin efectivo contado y muestra el error del backend al cerrar', async () => {
    const { llamadas } = simularApi([
      { ruta: '/api/caja/resumen', cuerpo: ABIERTA },
      {
        ruta: '/api/caja/cierres',
        metodo: 'POST',
        ...errorApi(409, 'cierre_ya_existe', 'Ya cerrada.'),
      },
    ])

    renderizarComoCaja()
    await screen.findByText('2 pagos vigentes')

    fireEvent.click(screen.getByRole('button', { name: /Cerrar caja/ }))
    expect(screen.getByText('Indica cuánto efectivo hay en caja.')).toBeInTheDocument()
    expect(llamadas.filter((l) => l.metodo === 'POST')).toHaveLength(0)

    fireEvent.change(screen.getByLabelText('Efectivo contado (S/)'), {
      target: { value: '70' },
    })
    expect(screen.getByText('Cuadra')).toBeInTheDocument()
    fireEvent.click(screen.getByRole('button', { name: /Cerrar caja/ }))
    fireEvent.click(screen.getByRole('button', { name: 'Confirmar cierre' }))

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'La caja de ese día ya estaba cerrada.'
    )
  })

  it('navega por dias y traduce el error de carga', async () => {
    simularApi([
      {
        ruta: '/api/caja/resumen',
        ...errorApi(403, 'acceso_sede_denegado', 'Sin acceso.'),
      },
    ])

    renderizarComoCaja()

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'No tienes acceso a esa sede. Elige una de las tuyas.'
    )
    expect(screen.getByRole('button', { name: 'Día siguiente' })).toBeDisabled()
    expect(screen.getByRole('button', { name: 'Hoy' })).toBeDisabled()
    fireEvent.click(screen.getByRole('button', { name: 'Día anterior' }))
    expect(screen.getByRole('button', { name: 'Hoy' })).toBeEnabled()
  })

  it('la pestaña Cierres lista el historial del mes con la diferencia y las descargas', async () => {
    const { llamadas } = simularApi([
      { ruta: '/api/caja/resumen', cuerpo: ABIERTA },
      { ruta: '/api/caja/cierres', cuerpo: [CIERRE] },
      { ruta: /\/api\/caja\/cierres\/4\/csv$/, cuerpo: 'csv' },
    ])
    vi.stubGlobal('URL', { ...URL, createObjectURL: vi.fn(() => 'blob:x'), revokeObjectURL: vi.fn() })

    renderizarComoCaja()
    await screen.findByText('2 pagos vigentes')
    fireEvent.click(screen.getByRole('tab', { name: 'Cierres' }))

    expect(await screen.findByText('Faltan S/ 5.00')).toBeInTheDocument()
    expect(llamadas[1].ruta).toBe(
      `/api/caja/cierres?idSede=1&desde=${HOY.slice(0, 7)}-01&hasta=${HOY}`
    )
    expect(screen.getByText('Marta Caja')).toBeInTheDocument()

    fireEvent.click(screen.getByRole('button', { name: /Descargar CSV/ }))
    await waitFor(() =>
      expect(llamadas.some((l) => l.ruta === '/api/caja/cierres/4/csv')).toBe(true)
    )
    vi.unstubAllGlobals()
  })

  it('al Administrador le ofrece todas las sedes y arranca en la primera', async () => {
    const { llamadas } = simularApi([
      { ruta: '/api/sedes', cuerpo: [AMERICA, { id: 2, codigo: 'KI', nombre: 'Kids', activa: true }] },
      { ruta: '/api/caja/resumen', cuerpo: ABIERTA },
    ])

    renderizarConSesion(<PaginaCaja />, { usuario: ADMINISTRADOR, ruta: '/caja' })

    expect(await screen.findByText('2 pagos vigentes')).toBeInTheDocument()
    expect(screen.getByLabelText('Sede')).toHaveValue('1')
    expect(screen.getByRole('option', { name: 'KI · Kids' })).toBeInTheDocument()
    expect(llamadas.map((l) => l.ruta.split('?')[0])).toEqual(['/api/sedes', '/api/caja/resumen'])
  })
})
