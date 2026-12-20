import { fireEvent, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'
import {
  ADMINISTRADOR,
  JEFE_AREA,
  RECEPCION,
  renderizarConSesion,
  simularApi,
} from '../../pruebas/utilidades.jsx'
import PaginaProcedimientos from './PaginaProcedimientos.jsx'

const QUIROPODIA = {
  id: 1,
  nombre: 'Quiropodia',
  especialidades: [{ id: 1, nombre: 'Podología' }],
  duracionSugeridaMinutos: 45,
  precioReferencia: 60,
  activo: true,
}
const ANTIGUO = {
  ...QUIROPODIA,
  id: 2,
  nombre: 'Antiguo',
  duracionSugeridaMinutos: null,
  precioReferencia: null,
  activo: false,
}

describe('PaginaProcedimientos', () => {
  it('filtra por especialidad y por texto, y dice cuántos insumos consume cada uno', async () => {
    const VENDAJE = {
      ...QUIROPODIA,
      id: 3,
      nombre: 'Vendaje',
      especialidades: [{ id: 2, nombre: 'Terapia general' }],
      insumos: [
        { producto: { id: 1, nombre: 'Gasas' }, cantidad: 2 },
        { producto: { id: 2, nombre: 'Venda' }, cantidad: 1 },
      ],
    }
    simularApi([{ ruta: '/api/procedimientos', cuerpo: [QUIROPODIA, VENDAJE] }])

    renderizarConSesion(<PaginaProcedimientos />, {
      usuario: ADMINISTRADOR,
      ruta: '/procedimientos',
    })
    await screen.findByRole('link', { name: 'Quiropodia' })

    const filas = () =>
      within(screen.getByRole('table'))
        .getAllByRole('rowheader')
        .map((c) => c.textContent)
    expect(filas()).toEqual(['Quiropodia', 'Vendaje'])
    // Quiropodia no declara insumos; Vendaje consume dos.
    expect(screen.getByText('2 insumos')).toBeInTheDocument()

    fireEvent.change(screen.getByLabelText('Especialidad'), {
      target: { value: 'Terapia general' },
    })
    expect(filas()).toEqual(['Vendaje'])
    expect(screen.getByText('1 de 2')).toBeInTheDocument()

    fireEvent.change(screen.getByLabelText('Especialidad'), {
      target: { value: '' },
    })
    fireEvent.change(screen.getByLabelText('Buscar procedimientos'), {
      target: { value: 'quiro' },
    })
    expect(filas()).toEqual(['Quiropodia'])
  })

  it('lista el catalogo con duracion, precio en soles y estado', async () => {
    simularApi([{ ruta: '/api/procedimientos', cuerpo: [QUIROPODIA] }])

    renderizarConSesion(<PaginaProcedimientos />, {
      usuario: ADMINISTRADOR,
      ruta: '/procedimientos',
    })

    expect(
      await screen.findByRole('link', { name: 'Quiropodia' })
    ).toHaveAttribute('href', '/procedimientos/1')
    expect(screen.getByText('45 min')).toBeInTheDocument()
    expect(screen.getByText('S/ 60.00')).toBeInTheDocument()
    expect(screen.getByText('Activo')).toBeInTheDocument()
    expect(screen.getByText('1 procedimiento.')).toBeInTheDocument()
  })

  it('el Jefe de área consulta el catálogo sin crear ni abrir para editar (ADR-123)', async () => {
    simularApi([{ ruta: '/api/procedimientos', cuerpo: [QUIROPODIA] }])

    renderizarConSesion(<PaginaProcedimientos />, {
      usuario: JEFE_AREA,
      ruta: '/procedimientos',
    })

    expect(await screen.findByText('Quiropodia')).toBeInTheDocument()
    expect(screen.queryByRole('link', { name: 'Quiropodia' })).not.toBeInTheDocument()
    expect(screen.queryByRole('link', { name: /Nuevo procedimiento/ })).not.toBeInTheDocument()
  })

  it('los inactivos solo se piden al marcar la casilla', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi([
      {
        ruta: '/api/procedimientos',
        responder: ({ ruta }) => ({
          cuerpo: ruta.includes('incluirInactivos=true')
            ? [QUIROPODIA, ANTIGUO]
            : [QUIROPODIA],
        }),
      },
    ])

    renderizarConSesion(<PaginaProcedimientos />, {
      usuario: ADMINISTRADOR,
      ruta: '/procedimientos',
    })
    await screen.findByText('Quiropodia')
    expect(screen.queryByText('Antiguo')).not.toBeInTheDocument()

    await usuario.click(screen.getByLabelText('Mostrar inactivos'))

    expect(await screen.findByText('Antiguo')).toBeInTheDocument()
    expect(screen.getByText('Inactivo')).toBeInTheDocument()
    await waitFor(() =>
      expect(llamadas.at(-1).ruta).toContain('incluirInactivos=true')
    )
  })

  it('a quien no es Administrador no le pide nada y se lo dice', () => {
    const { llamadas } = simularApi([])

    renderizarConSesion(<PaginaProcedimientos />, {
      usuario: RECEPCION,
      ruta: '/procedimientos',
    })

    expect(
      screen.getByText(/no tiene acceso a la gestión de procedimientos/)
    ).toBeInTheDocument()
    expect(llamadas).toHaveLength(0)
  })
})
