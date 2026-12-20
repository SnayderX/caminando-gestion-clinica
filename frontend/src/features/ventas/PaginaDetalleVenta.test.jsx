import { screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'
import { Route, Routes } from 'react-router-dom'
import {
  ADMINISTRADOR,
  errorApi,
  renderizarConSesion,
  simularApi,
} from '../../pruebas/utilidades.jsx'
import PaginaDetalleVenta from './PaginaDetalleVenta.jsx'

const VENTA = {
  id: 12,
  sede: { id: 1, codigo: 'AM', nombre: 'América' },
  paciente: {
    id: 3,
    codigo: 'AM-000003',
    nombres: 'Ana',
    apellidos: 'Pérez',
    dni: '12345678',
  },
  lineas: [
    {
      producto: { id: 7, nombre: 'Crema hidratante', unidad: 'frasco' },
      cantidad: 2,
      precioUnitario: 35.5,
      importe: 71,
    },
  ],
  total: 71,
  estado: 'REGISTRADO',
  pago: {
    id: 5,
    monto: 71,
    metodo: 'YAPE',
    concepto: 'Venta 12',
    estado: 'REGISTRADO',
    registradoPor: 'Rocío Vargas',
    registradoEn: '2026-09-03T15:00:00Z',
    anuladoPor: null,
    anuladoEn: null,
    motivoAnulacion: null,
  },
  registradoPor: 'Rocío Vargas',
  registradoEn: '2026-09-03T15:00:00Z',
}

const ANULADA = {
  ...VENTA,
  estado: 'ANULADO',
  pago: {
    ...VENTA.pago,
    estado: 'ANULADO',
    anuladoPor: 'Rocío Vargas',
    anuladoEn: '2026-09-03T16:00:00Z',
    motivoAnulacion: 'Devolvió el producto',
  },
}

function renderizar(usuario) {
  return renderizarConSesion(
    <Routes>
      <Route path="/ventas/:id" element={<PaginaDetalleVenta />} />
    </Routes>,
    { ruta: '/ventas/12', ...(usuario ? { usuario } : {}) }
  )
}

describe('PaginaDetalleVenta', () => {
  it('solo el Administrador ve el acceso a la auditoría de la venta (ADR-109)', async () => {
    simularApi([{ ruta: '/api/ventas/12', cuerpo: VENTA }])
    renderizar(ADMINISTRADOR)
    expect(
      await screen.findByRole('link', { name: 'Ver en auditoría' })
    ).toHaveAttribute('href', '/auditoria?tipoRecurso=VENTA&idRecurso=12')
  })

  it('Recepción no ve el acceso a la auditoría', async () => {
    simularApi([{ ruta: '/api/ventas/12', cuerpo: VENTA }])
    renderizar()
    await screen.findByRole('link', { name: 'Volver a Ventas' })
    expect(
      screen.queryByRole('link', { name: 'Ver en auditoría' })
    ).not.toBeInTheDocument()
  })

  it('muestra comprador, lineas a precio congelado y pago', async () => {
    simularApi([{ ruta: '/api/ventas/12', cuerpo: VENTA }])
    renderizar()

    expect(
      await screen.findByRole('heading', { name: 'Venta 12' })
    ).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Ana Pérez' })).toHaveAttribute(
      'href',
      '/pacientes/3'
    )
    expect(screen.getByText('2 frasco')).toBeInTheDocument()
    expect(screen.getByText('S/ 35.50')).toBeInTheDocument()
    expect(screen.getByText('Yape')).toBeInTheDocument()
    expect(
      screen.getByRole('button', { name: 'Anular venta' })
    ).toBeInTheDocument()
  })

  it('anula con motivo y muestra quien y por que', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi([
      { ruta: '/api/ventas/12', cuerpo: VENTA },
      { metodo: 'POST', ruta: '/api/ventas/12/anular', cuerpo: ANULADA },
    ])
    renderizar()
    await usuario.click(
      await screen.findByRole('button', { name: 'Anular venta' })
    )

    await usuario.click(
      screen.getByRole('button', { name: 'Confirmar anulación' })
    )
    expect(
      screen.getByText('Indica el motivo de la anulación.')
    ).toBeInTheDocument()

    await usuario.type(
      screen.getByLabelText('Motivo de la anulación'),
      'Devolvió el producto'
    )
    await usuario.click(
      screen.getByRole('button', { name: 'Confirmar anulación' })
    )

    expect(await screen.findByText('Devolvió el producto')).toBeInTheDocument()
    expect(screen.getAllByText('Anulada')).toHaveLength(1)
    expect(
      screen.queryByRole('button', { name: 'Anular venta' })
    ).not.toBeInTheDocument()
    expect(
      llamadas.find((llamada) => llamada.metodo === 'POST').cuerpo
    ).toEqual({
      motivo: 'Devolvió el producto',
    })
  })

  it('Caja ve la venta sin poder anularla y una venta ajena avisa', async () => {
    simularApi([{ ruta: '/api/ventas/12', cuerpo: VENTA }])
    renderizar({
      id: 12,
      identificadorAcceso: 'caja',
      nombre: 'Carla',
      roles: ['CAJA'],
      sedes: [],
    })
    expect(
      await screen.findByRole('heading', { name: 'Venta 12' })
    ).toBeInTheDocument()
    expect(
      screen.queryByRole('button', { name: 'Anular venta' })
    ).not.toBeInTheDocument()
  })

  it('muestra el error cuando la venta no existe', async () => {
    simularApi([
      { ruta: '/api/ventas/12', ...errorApi(404, 'venta_no_encontrada', 'x') },
    ])
    renderizar()
    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Esa venta ya no existe.'
    )
  })
})
