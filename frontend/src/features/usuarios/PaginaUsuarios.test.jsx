import { fireEvent, screen, waitFor, within } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import {
  ADMINISTRADOR,
  RECEPCION,
  errorApi,
  renderizarConSesion,
  simularApi,
} from '../../pruebas/utilidades.jsx'
import PaginaUsuarios from './PaginaUsuarios.jsx'

const AMERICA = { id: 1, codigo: 'AM', nombre: 'América' }

const ROCIO = {
  id: 10,
  identificadorAcceso: 'rvargas',
  nombreParaMostrar: 'Rocío Vargas',
  activo: true,
  roles: [{ id: 2, nombre: 'RECEPCION' }],
  sedes: [AMERICA],
}

const ANTIGUO = {
  id: 12,
  identificadorAcceso: 'antiguo',
  nombreParaMostrar: 'Cuenta Antigua',
  activo: false,
  roles: [{ id: 3, nombre: 'ESPECIALISTA' }],
  sedes: [],
}

function renderizarComoAdministrador() {
  return renderizarConSesion(<PaginaUsuarios />, {
    usuario: ADMINISTRADOR,
    ruta: '/usuarios',
  })
}

describe('PaginaUsuarios', () => {
  it('muestra el identificador bajo el nombre, ordena con los inactivos al final y filtra por texto, rol y estado', async () => {
    simularApi([{ ruta: '/api/usuarios', cuerpo: [ANTIGUO, ROCIO] }])

    renderizarComoAdministrador()
    await screen.findByText('2 cuentas.')

    const nombres = () =>
      within(screen.getByRole('table'))
        .getAllByRole('rowheader')
        .map((celda) => celda.querySelector('.tabla__nombre').textContent)
    // Activos primero aunque "Cuenta Antigua" vaya antes alfabeticamente; el identificador acompaña al nombre.
    expect(nombres()).toEqual(['Rocío Vargas', 'Cuenta Antigua'])
    expect(screen.getByText('rvargas')).toBeInTheDocument()

    fireEvent.change(screen.getByLabelText('Rol'), {
      target: { value: 'ESPECIALISTA' },
    })
    expect(nombres()).toEqual(['Cuenta Antigua'])
    expect(screen.getByText('1 de 2')).toBeInTheDocument()

    fireEvent.change(screen.getByLabelText('Rol'), { target: { value: '' } })
    fireEvent.change(screen.getByLabelText('Estado'), {
      target: { value: 'activos' },
    })
    expect(nombres()).toEqual(['Rocío Vargas'])

    fireEvent.change(screen.getByLabelText('Estado'), { target: { value: '' } })
    fireEvent.change(screen.getByLabelText('Buscar cuentas'), {
      target: { value: 'antiguo' },
    })
    expect(nombres()).toEqual(['Cuenta Antigua'])
  })

  it('muestra el estado de carga y luego cada cuenta con su enlace, roles y sedes', async () => {
    simularApi([{ ruta: '/api/usuarios', cuerpo: [ROCIO] }])

    renderizarComoAdministrador()

    expect(screen.getByText('Cargando el listado…')).toBeInTheDocument()
    expect(
      await screen.findByRole('link', { name: /Rocío Vargas/ })
    ).toHaveAttribute('href', '/usuarios/10')
    expect(screen.getByText('1 cuenta.')).toBeInTheDocument()
    expect(
      within(screen.getByRole('table')).getByText('RECEPCION')
    ).toBeInTheDocument()
    expect(screen.getByText('AM')).toBeInTheDocument()
    expect(screen.getByText('Activo')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: /Nuevo usuario/ })).toHaveAttribute(
      'href',
      '/usuarios/nuevo'
    )
  })

  it('marca las cuentas inactivas y muestra un guion cuando no tienen sede', async () => {
    simularApi([{ ruta: '/api/usuarios', cuerpo: [ROCIO, ANTIGUO] }])

    renderizarComoAdministrador()

    expect(await screen.findByText('2 cuentas.')).toBeInTheDocument()
    expect(screen.getByText('Inactivo')).toBeInTheDocument()
    expect(screen.getByText('—')).toBeInTheDocument()
  })

  it('sin ninguna cuenta lo dice en vez de pintar una tabla vacia', async () => {
    simularApi([{ ruta: '/api/usuarios', cuerpo: [] }])

    renderizarComoAdministrador()

    expect(
      await screen.findByText('Todavía no hay ninguna cuenta.')
    ).toBeInTheDocument()
    expect(screen.queryByRole('table')).not.toBeInTheDocument()
  })

  it('traduce el error del backend a un aviso legible', async () => {
    simularApi([
      {
        ruta: '/api/usuarios',
        ...errorApi(403, 'acceso_denegado', 'Sin permisos.'),
      },
    ])

    renderizarComoAdministrador()

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Tu usuario no tiene permisos para esta operación.'
    )
    await waitFor(() =>
      expect(screen.queryByText('Cargando el listado…')).not.toBeInTheDocument()
    )
  })

  it('a quien no es Administrador no le pide nada y se lo dice (RB-17)', () => {
    const { llamadas } = simularApi([])

    renderizarConSesion(<PaginaUsuarios />, {
      usuario: RECEPCION,
      ruta: '/usuarios',
    })

    expect(
      screen.getByText('Tu usuario no tiene acceso a la gestión de cuentas.')
    ).toBeInTheDocument()
    expect(
      screen.queryByRole('link', { name: /Nuevo usuario/ })
    ).not.toBeInTheDocument()
    expect(llamadas).toHaveLength(0)
  })
})
