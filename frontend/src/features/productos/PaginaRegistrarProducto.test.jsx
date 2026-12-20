import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'
import {
  ADMINISTRADOR,
  errorApi,
  renderizarConSesion,
  simularApi,
} from '../../pruebas/utilidades.jsx'
import PaginaRegistrarProducto from './PaginaRegistrarProducto.jsx'

function renderizar() {
  return renderizarConSesion(<PaginaRegistrarProducto />, {
    usuario: ADMINISTRADOR,
    ruta: '/productos/nuevo',
  })
}

describe('PaginaRegistrarProducto', () => {
  it('no envia nada hasta que hay nombre y unidad', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi([])

    renderizar()
    await usuario.click(
      screen.getByRole('button', { name: 'Registrar producto' })
    )

    expect(
      screen.getByText('Escribe el nombre del producto.')
    ).toBeInTheDocument()
    expect(
      screen.getByText(/Indica en qué unidad se cuenta/)
    ).toBeInTheDocument()
    expect(screen.getByLabelText('Nombre')).toHaveAttribute(
      'aria-invalid',
      'true'
    )
    expect(llamadas).toHaveLength(0)

    // El error desaparece en cuanto se corrige el campo.
    await usuario.type(screen.getByLabelText('Nombre'), 'Guantes')
    expect(
      screen.queryByText('Escribe el nombre del producto.')
    ).not.toBeInTheDocument()
  })

  it('pide el precio de venta solo cuando el producto se vende', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi([])

    renderizar()
    expect(
      screen.queryByLabelText('Precio de venta (S/)')
    ).not.toBeInTheDocument()

    await usuario.selectOptions(screen.getByLabelText('Uso'), 'VENTA')
    expect(screen.getByLabelText('Precio de venta (S/)')).toBeInTheDocument()

    await usuario.type(screen.getByLabelText('Nombre'), 'Crema')
    await usuario.type(screen.getByLabelText('Unidad'), 'frasco')
    await usuario.click(
      screen.getByRole('button', { name: 'Registrar producto' })
    )

    expect(
      screen.getByText('Un producto que se vende necesita precio de venta.')
    ).toBeInTheDocument()
    expect(llamadas).toHaveLength(0)

    await usuario.selectOptions(screen.getByLabelText('Uso'), 'INSUMO')
    expect(
      screen.queryByLabelText('Precio de venta (S/)')
    ).not.toBeInTheDocument()
  })

  it('registra un producto que se vende con su precio y abre su ficha', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi([
      {
        metodo: 'POST',
        ruta: '/api/productos',
        estado: 201,
        cuerpo: { id: 7 },
      },
    ])

    renderizar()
    await usuario.type(screen.getByLabelText('Nombre'), ' Crema hidratante ')
    await usuario.type(screen.getByLabelText('Unidad'), 'frasco')
    await usuario.selectOptions(screen.getByLabelText('Uso'), 'AMBOS')
    await usuario.type(screen.getByLabelText('Precio de venta (S/)'), '12.5')
    await usuario.click(
      screen.getByRole('button', { name: 'Registrar producto' })
    )

    await waitFor(() =>
      expect(screen.getByTestId('ubicacion')).toHaveTextContent('/productos/7')
    )
    expect(llamadas).toHaveLength(1)
    expect(llamadas[0].cuerpo).toEqual({
      nombre: 'Crema hidratante',
      unidad: 'frasco',
      uso: 'AMBOS',
      precioVenta: 12.5,
    })
  })

  it('un insumo viaja sin precio de venta (ADR-104)', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi([
      {
        metodo: 'POST',
        ruta: '/api/productos',
        estado: 201,
        cuerpo: { id: 8 },
      },
    ])

    renderizar()
    await usuario.type(screen.getByLabelText('Nombre'), 'Guantes')
    await usuario.type(screen.getByLabelText('Unidad'), 'par')
    await usuario.click(
      screen.getByRole('button', { name: 'Registrar producto' })
    )

    await waitFor(() =>
      expect(screen.getByTestId('ubicacion')).toHaveTextContent('/productos/8')
    )
    expect(llamadas[0].cuerpo).toEqual({
      nombre: 'Guantes',
      unidad: 'par',
      uso: 'INSUMO',
      precioVenta: null,
    })
  })

  it('el nombre duplicado se muestra como aviso y sobre el campo', async () => {
    const usuario = userEvent.setup()
    simularApi([
      {
        metodo: 'POST',
        ruta: '/api/productos',
        ...errorApi(409, 'producto_duplicado', 'x'),
      },
    ])

    renderizar()
    await usuario.type(screen.getByLabelText('Nombre'), 'Guantes')
    await usuario.type(screen.getByLabelText('Unidad'), 'par')
    await usuario.click(
      screen.getByRole('button', { name: 'Registrar producto' })
    )

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Ya existe un producto con ese nombre.'
    )
    expect(screen.getByLabelText('Nombre')).toHaveAttribute(
      'aria-invalid',
      'true'
    )
    expect(
      screen.getAllByText('Ya existe un producto con ese nombre.')
    ).toHaveLength(2)
    expect(screen.getByTestId('ubicacion')).toHaveTextContent(
      '/productos/nuevo'
    )
  })
})
