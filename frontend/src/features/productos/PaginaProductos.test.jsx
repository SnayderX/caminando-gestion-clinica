import { fireEvent, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'
import {
  ADMINISTRADOR,
  RECEPCION,
  errorApi,
  renderizarConSesion,
  simularApi,
} from '../../pruebas/utilidades.jsx'
import PaginaProductos from './PaginaProductos.jsx'

const GUANTES = {
  id: 1,
  nombre: 'Guantes',
  unidad: 'par',
  uso: 'INSUMO',
  precioVenta: null,
  activo: true,
}
const CREMA = {
  id: 2,
  nombre: 'Crema hidratante',
  unidad: 'frasco',
  uso: 'AMBOS',
  precioVenta: 12.5,
  activo: true,
}
const ANTIGUO = {
  id: 3,
  nombre: 'Antiguo',
  unidad: 'caja',
  uso: 'VENTA',
  precioVenta: 3,
  activo: false,
}

describe('PaginaProductos', () => {
  it('ordena por nombre con los inactivos al final, busca al escribir y enlaza al inventario', async () => {
    simularApi([{ ruta: '/api/productos', cuerpo: [GUANTES, CREMA, ANTIGUO] }])

    renderizarConSesion(<PaginaProductos />, {
      usuario: ADMINISTRADOR,
      ruta: '/productos',
    })
    await screen.findByRole('link', { name: 'Guantes' })

    const nombres = () =>
      within(screen.getByRole('table'))
        .getAllByRole('rowheader')
        .map((celda) => celda.textContent)
    expect(nombres()).toEqual(['Crema hidratante', 'Guantes', 'Antiguo'])
    expect(
      screen.getByRole('link', { name: 'Ver Crema hidratante en inventario' })
    ).toHaveAttribute('href', '/inventario?idProducto=2')

    fireEvent.change(screen.getByLabelText('Buscar productos'), {
      target: { value: 'crema' },
    })
    expect(nombres()).toEqual(['Crema hidratante'])
    expect(screen.getByText('1 de 3')).toBeInTheDocument()

    fireEvent.change(screen.getByLabelText('Buscar productos'), {
      target: { value: 'zzz' },
    })
    expect(
      screen.getByText('Ningún producto coincide con «zzz».')
    ).toBeInTheDocument()
  })

  it('lista el catalogo con unidad, uso, precio en soles y estado', async () => {
    simularApi([{ ruta: '/api/productos', cuerpo: [GUANTES, CREMA] }])

    renderizarConSesion(<PaginaProductos />, {
      usuario: ADMINISTRADOR,
      ruta: '/productos',
    })

    expect(screen.getByText('Cargando el catálogo…')).toBeInTheDocument()
    expect(
      await screen.findByRole('link', { name: 'Guantes' })
    ).toHaveAttribute('href', '/productos/1')
    expect(
      screen.getByRole('link', { name: 'Crema hidratante' })
    ).toHaveAttribute('href', '/productos/2')
    expect(screen.getByText('Insumo')).toBeInTheDocument()
    expect(screen.getByText('Insumo y venta')).toBeInTheDocument()
    expect(screen.getByText('S/ 12.50')).toBeInTheDocument()
    expect(screen.getByText('—')).toBeInTheDocument()
    expect(screen.getAllByText('Activo')).toHaveLength(2)
    expect(
      screen.getByText('2 productos. Las existencias se ven en Inventario.')
    ).toBeInTheDocument()
    expect(
      screen.getByRole('link', { name: 'Nuevo producto' })
    ).toHaveAttribute('href', '/productos/nuevo')
  })

  it('los inactivos solo se piden al marcar la casilla', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi([
      {
        ruta: '/api/productos',
        responder: ({ ruta }) => ({
          cuerpo: ruta.includes('incluirInactivos=true')
            ? [GUANTES, ANTIGUO]
            : [GUANTES],
        }),
      },
    ])

    renderizarConSesion(<PaginaProductos />, {
      usuario: ADMINISTRADOR,
      ruta: '/productos',
    })
    await screen.findByText('Guantes')
    expect(screen.queryByText('Antiguo')).not.toBeInTheDocument()
    expect(llamadas[0].ruta).toBe('/api/productos')

    await usuario.click(screen.getByLabelText('Mostrar inactivos'))

    expect(await screen.findByText('Antiguo')).toBeInTheDocument()
    expect(screen.getByText('Inactivo')).toBeInTheDocument()
    expect(screen.getByText('S/ 3.00')).toBeInTheDocument()
    await waitFor(() =>
      expect(llamadas.at(-1).ruta).toContain('incluirInactivos=true')
    )
  })

  it('sin catalogo explica que los procedimientos no pueden declarar insumos', async () => {
    simularApi([{ ruta: '/api/productos', cuerpo: [] }])

    renderizarConSesion(<PaginaProductos />, {
      usuario: ADMINISTRADOR,
      ruta: '/productos',
    })

    expect(
      await screen.findByText(/Todavía no hay productos/)
    ).toBeInTheDocument()
    expect(
      screen.getByText('0 productos. Las existencias se ven en Inventario.')
    ).toBeInTheDocument()
    expect(screen.queryByRole('table')).not.toBeInTheDocument()
  })

  it('traduce el error del backend a un aviso legible', async () => {
    simularApi([
      {
        ruta: '/api/productos',
        ...errorApi(403, 'acceso_denegado', 'Sin permisos.'),
      },
    ])

    renderizarConSesion(<PaginaProductos />, {
      usuario: ADMINISTRADOR,
      ruta: '/productos',
    })

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Tu usuario no tiene permisos para esta operación.'
    )
    expect(
      screen.queryByText(/Todavía no hay productos/)
    ).not.toBeInTheDocument()
  })

  it('a quien no es Administrador no le pide nada y se lo dice', () => {
    const { llamadas } = simularApi([])

    renderizarConSesion(<PaginaProductos />, {
      usuario: RECEPCION,
      ruta: '/productos',
    })

    expect(
      screen.getByText('Tu usuario no tiene acceso a la gestión de productos.')
    ).toBeInTheDocument()
    expect(
      screen.queryByRole('link', { name: 'Nuevo producto' })
    ).not.toBeInTheDocument()
    expect(llamadas).toHaveLength(0)
  })
})
