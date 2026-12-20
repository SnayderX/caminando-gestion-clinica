import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { Route, Routes } from 'react-router-dom'
import { describe, expect, it } from 'vitest'
import {
  ADMINISTRADOR,
  errorApi,
  renderizarConSesion,
  simularApi,
} from '../../pruebas/utilidades.jsx'
import PaginaEditarProducto from './PaginaEditarProducto.jsx'

const AMERICA = { id: 1, codigo: 'AM', nombre: 'América' }
const LIMA = { id: 2, codigo: 'LM', nombre: 'Lima' }

const GUANTES = {
  id: 5,
  nombre: 'Guantes',
  unidad: 'par',
  uso: 'AMBOS',
  precioVenta: 3.5,
  activo: true,
  existencias: [
    { sede: AMERICA, cantidad: 12, stockMinimo: 5 },
    { sede: LIMA, cantidad: -1, stockMinimo: 0 },
  ],
}

function renderizar() {
  return renderizarConSesion(
    <Routes>
      <Route path="/productos/:id" element={<PaginaEditarProducto />} />
    </Routes>,
    { usuario: ADMINISTRADOR, ruta: '/productos/5' }
  )
}

describe('PaginaEditarProducto', () => {
  it('carga la ficha con el formulario relleno y las existencias por sede', async () => {
    simularApi([{ ruta: '/api/productos/5', cuerpo: GUANTES }])

    renderizar()

    expect(screen.getByText('Cargando el producto…')).toBeInTheDocument()
    expect(
      await screen.findByRole('heading', { name: 'Guantes' })
    ).toBeInTheDocument()
    expect(screen.getByText('Activo')).toBeInTheDocument()
    expect(screen.getByLabelText('Nombre')).toHaveValue('Guantes')
    expect(screen.getByLabelText('Unidad')).toHaveValue('par')
    expect(screen.getByLabelText('Uso')).toHaveValue('AMBOS')
    expect(screen.getByLabelText('Precio de venta (S/)')).toHaveValue(3.5)
    expect(screen.getByText('12 par')).toBeInTheDocument()
    expect(screen.getByText('-1 par')).toBeInTheDocument()
    expect(screen.getByLabelText('Stock mínimo en América')).toHaveValue(5)
    expect(screen.getByLabelText('Stock mínimo en Lima')).toHaveValue(0)
  })

  it('si el producto ya no existe lo dice y ofrece volver al catalogo', async () => {
    simularApi([
      {
        ruta: '/api/productos/5',
        ...errorApi(404, 'producto_no_encontrado', 'x'),
      },
    ])

    renderizar()

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Este producto ya no existe.'
    )
    expect(screen.getByRole('link', { name: '← Productos' })).toHaveAttribute(
      'href',
      '/productos'
    )
    expect(screen.queryByLabelText('Nombre')).not.toBeInTheDocument()
  })

  it('guarda los cambios con el cuerpo completo y vuelve al catalogo', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi([
      { ruta: '/api/productos/5', cuerpo: GUANTES },
      {
        metodo: 'PUT',
        ruta: '/api/productos/5',
        cuerpo: { ...GUANTES, nombre: 'Guantes de nitrilo' },
      },
    ])

    renderizar()
    const nombre = await screen.findByLabelText('Nombre')
    await usuario.clear(nombre)
    await usuario.type(nombre, 'Guantes de nitrilo')
    await usuario.click(screen.getByRole('button', { name: 'Guardar cambios' }))

    await waitFor(() =>
      expect(screen.getByTestId('ubicacion')).toHaveTextContent('/productos')
    )
    const edicion = llamadas.find((l) => l.metodo === 'PUT')
    expect(edicion.ruta).toBe('/api/productos/5')
    expect(edicion.cuerpo).toEqual({
      nombre: 'Guantes de nitrilo',
      unidad: 'par',
      uso: 'AMBOS',
      precioVenta: 3.5,
    })
  })

  it('un producto que se vende no se guarda sin precio', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi([
      { ruta: '/api/productos/5', cuerpo: GUANTES },
    ])

    renderizar()
    await usuario.clear(await screen.findByLabelText('Precio de venta (S/)'))
    await usuario.click(screen.getByRole('button', { name: 'Guardar cambios' }))

    expect(
      screen.getByText('Un producto que se vende necesita precio de venta.')
    ).toBeInTheDocument()
    expect(llamadas.some((l) => l.metodo === 'PUT')).toBe(false)
    expect(screen.getByTestId('ubicacion')).toHaveTextContent('/productos/5')
  })

  it('guarda los minimos de todas las sedes y confirma', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi([
      { ruta: '/api/productos/5', cuerpo: GUANTES },
      {
        metodo: 'PUT',
        ruta: '/api/productos/5/minimos',
        cuerpo: {
          ...GUANTES,
          existencias: [
            { sede: AMERICA, cantidad: 12, stockMinimo: 8 },
            { sede: LIMA, cantidad: -1, stockMinimo: 0 },
          ],
        },
      },
    ])

    renderizar()
    const minimoAmerica = await screen.findByLabelText(
      'Stock mínimo en América'
    )
    await usuario.clear(minimoAmerica)
    await usuario.type(minimoAmerica, '8')
    await usuario.clear(screen.getByLabelText('Stock mínimo en Lima'))
    await usuario.click(screen.getByRole('button', { name: 'Guardar mínimos' }))

    expect(await screen.findByText('Mínimos guardados.')).toBeInTheDocument()
    const minimos = llamadas.find((l) => l.ruta === '/api/productos/5/minimos')
    expect(minimos.metodo).toBe('PUT')
    expect(minimos.cuerpo).toEqual({
      minimos: [
        { idSede: 1, stockMinimo: 8 },
        { idSede: 2, stockMinimo: 0 },
      ],
    })
    expect(screen.getByLabelText('Stock mínimo en América')).toHaveValue(8)
    expect(screen.getByTestId('ubicacion')).toHaveTextContent('/productos/5')
  })

  it('desactiva el producto sin salir de la ficha', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi([
      { ruta: '/api/productos/5', cuerpo: GUANTES },
      {
        metodo: 'PUT',
        ruta: '/api/productos/5/desactivar',
        cuerpo: { ...GUANTES, activo: false },
      },
    ])

    renderizar()
    await usuario.click(
      await screen.findByRole('button', { name: 'Desactivar' })
    )

    expect(
      await screen.findByRole('button', { name: 'Activar' })
    ).toBeInTheDocument()
    expect(screen.getByText('Inactivo')).toBeInTheDocument()
    expect(screen.getByText(/Inactivo: ya no se ofrece/)).toBeInTheDocument()
    expect(llamadas.find((l) => l.metodo === 'PUT').ruta).toBe(
      '/api/productos/5/desactivar'
    )
    expect(screen.getByTestId('ubicacion')).toHaveTextContent('/productos/5')
  })
})
