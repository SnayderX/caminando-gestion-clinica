import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'
import { errorApi, renderizarConSesion, simularApi } from '../../pruebas/utilidades.jsx'
import PaginaVentas from './PaginaVentas.jsx'

const PRODUCTOS = [
  { id: 7, nombre: 'Crema hidratante', unidad: 'frasco', uso: 'VENTA', precioVenta: 35.5, activo: true },
  { id: 9, nombre: 'Guantes', unidad: 'par', uso: 'INSUMO', precioVenta: null, activo: true },
]

const VENTA = {
  id: 12,
  paciente: { id: 3, codigo: 'AM-000003', nombres: 'Ana', apellidos: 'Pérez' },
  cantidadProductos: 2,
  total: 71,
  metodoPago: 'YAPE',
  estado: 'REGISTRADO',
  registradoPor: 'Rocío Vargas',
  registradoEn: '2026-09-03T15:00:00Z',
}

function paginaVentas(contenido) {
  return { contenido, pagina: 0, tamano: 20, totalElementos: contenido.length, totalPaginas: 1 }
}

const CAJA = {
  id: 12,
  identificadorAcceso: 'caja',
  nombre: 'Carla Caja',
  roles: ['CAJA'],
  sedes: [{ id: 1, codigo: 'AM', nombre: 'América' }],
}

describe('PaginaVentas', () => {
  it('lista las ventas de la sede con comprador, total, metodo y estado', async () => {
    simularApi([
      { ruta: '/api/ventas', cuerpo: paginaVentas([VENTA, { ...VENTA, id: 13, paciente: null, estado: 'ANULADO' }]) },
      { ruta: '/api/productos', cuerpo: PRODUCTOS },
    ])
    renderizarConSesion(<PaginaVentas />)

    expect(await screen.findByRole('link', { name: 'Ana Pérez' })).toHaveAttribute('href', '/ventas/12')
    expect(screen.getByRole('link', { name: 'Sin ficha' })).toHaveAttribute('href', '/ventas/13')
    expect(screen.getAllByText('S/ 71.00')).toHaveLength(2)
    expect(screen.getAllByText('Yape')).toHaveLength(2)
    expect(screen.getByText('Registrada')).toBeInTheDocument()
    expect(screen.getByText('Anulada')).toBeInTheDocument()
    expect(screen.getByText('2 ventas')).toBeInTheDocument()
  })

  it('distingue no hay ventas todavia y muestra el error de carga', async () => {
    simularApi([
      { ruta: '/api/ventas', cuerpo: paginaVentas([]) },
      { ruta: '/api/productos', cuerpo: PRODUCTOS },
    ])
    renderizarConSesion(<PaginaVentas />)
    expect(await screen.findByText('Todavía no hay ventas en esta sede.')).toBeInTheDocument()
  })

  it('Caja consulta pero no puede registrar (Fase 2, punto D)', async () => {
    simularApi([{ ruta: '/api/ventas', cuerpo: paginaVentas([VENTA]) }])
    renderizarConSesion(<PaginaVentas />, { usuario: CAJA })
    expect(await screen.findByRole('link', { name: 'Ana Pérez' })).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /Nueva venta/ })).not.toBeInTheDocument()
  })

  it('registra una venta sin ficha con el total del catalogo y navega a su detalle', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi([
      { ruta: '/api/ventas', cuerpo: paginaVentas([]) },
      { ruta: '/api/productos', cuerpo: PRODUCTOS },
      { metodo: 'POST', ruta: '/api/ventas', estado: 201, cuerpo: { id: 40 } },
    ])
    renderizarConSesion(<PaginaVentas />)
    await screen.findByText('Todavía no hay ventas en esta sede.')

    await usuario.click(screen.getByRole('button', { name: /Nueva venta/ }))
    // Solo se ofrece lo vendible: el insumo no aparece.
    const selector = screen.getByLabelText('Producto')
    expect(selector).toHaveTextContent('Crema hidratante')
    expect(selector).not.toHaveTextContent('Guantes')
    await usuario.selectOptions(selector, '7')
    await usuario.clear(screen.getByLabelText('Cantidad'))
    await usuario.type(screen.getByLabelText('Cantidad'), '2')
    expect(screen.getByText('Total a cobrar').nextSibling).toHaveTextContent('S/ 71.00')
    await usuario.click(screen.getByRole('radio', { name: 'Yape' }))
    await usuario.click(screen.getByRole('button', { name: 'Registrar venta' }))

    await waitFor(() => expect(screen.getByTestId('ubicacion')).toHaveTextContent('/ventas/40'))
    const alta = llamadas.find((llamada) => llamada.metodo === 'POST')
    expect(alta.cuerpo).toEqual({
      idSede: 1,
      idPaciente: null,
      lineas: [{ idProducto: 7, cantidad: 2 }],
      metodoPago: 'YAPE',
    })
  })

  // «Vender productos» desde la receta (decision del 2026-12-10).
  it('llega desde la receta con el paciente y los productos ya cargados', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi([
      { ruta: '/api/ventas', cuerpo: paginaVentas([]) },
      { ruta: '/api/productos', cuerpo: PRODUCTOS },
      { metodo: 'POST', ruta: '/api/ventas', estado: 201, cuerpo: { id: 41 } },
    ])
    renderizarConSesion(<PaginaVentas />, {
      ruta: {
        pathname: '/ventas',
        state: {
          ventaDeReceta: {
            idSede: 1,
            paciente: VENTA.paciente,
            lineas: [{ idProducto: '7', cantidad: '2' }],
          },
        },
      },
    })

    expect(await screen.findByText(/Con los productos de la receta/)).toBeInTheDocument()
    expect(screen.getByLabelText('Producto')).toHaveValue('7')
    expect(screen.getByLabelText('Cantidad')).toHaveValue(2)
    await usuario.click(screen.getByRole('button', { name: 'Registrar venta' }))

    await waitFor(() => expect(screen.getByTestId('ubicacion')).toHaveTextContent('/ventas/41'))
    expect(llamadas.find((llamada) => llamada.metodo === 'POST').cuerpo).toMatchObject({
      idSede: 1,
      idPaciente: 3,
      lineas: [{ idProducto: 7, cantidad: 2 }],
    })
  })

  it('no envia sin producto y muestra el rechazo del backend con su mensaje', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi([
      { ruta: '/api/ventas', cuerpo: paginaVentas([]) },
      { ruta: '/api/productos', cuerpo: PRODUCTOS },
      {
        metodo: 'POST',
        ruta: '/api/ventas',
        ...errorApi(400, 'venta_invalida', 'El producto Crema hidratante está desactivado.'),
      },
    ])
    renderizarConSesion(<PaginaVentas />)
    await screen.findByText('Todavía no hay ventas en esta sede.')
    await usuario.click(screen.getByRole('button', { name: /Nueva venta/ }))

    await usuario.click(screen.getByRole('button', { name: 'Registrar venta' }))
    expect(screen.getByText('Añade al menos un producto.')).toBeInTheDocument()
    expect(llamadas.filter((llamada) => llamada.metodo === 'POST')).toHaveLength(0)

    await usuario.selectOptions(screen.getByLabelText('Producto'), '7')
    await usuario.click(screen.getByRole('button', { name: 'Registrar venta' }))
    expect(await screen.findByRole('alert')).toHaveTextContent('El producto Crema hidratante está desactivado.')
    expect(screen.getByTestId('ubicacion')).toHaveTextContent('/')
  })
})
