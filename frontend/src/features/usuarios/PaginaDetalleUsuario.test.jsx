import { screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { Route, Routes } from 'react-router-dom'
import { describe, expect, it } from 'vitest'
import {
  ADMINISTRADOR,
  RECEPCION,
  errorApi,
  renderizarConSesion,
  simularApi,
} from '../../pruebas/utilidades.jsx'
import PaginaDetalleUsuario from './PaginaDetalleUsuario.jsx'

const LUIS = {
  id: 5,
  identificadorAcceso: 'lmendoza',
  nombres: 'Luis',
  apellidos: 'Mendoza',
  activo: true,
  roles: [{ id: 2, nombre: 'RECEPCION' }],
  sedes: [{ id: 1, codigo: 'AM', nombre: 'América' }],
}

function renderizar(usuario = ADMINISTRADOR) {
  return renderizarConSesion(
    <Routes>
      <Route path="/usuarios/:id" element={<PaginaDetalleUsuario />} />
    </Routes>,
    { usuario, ruta: '/usuarios/5' }
  )
}

describe('PaginaDetalleUsuario', () => {
  it('muestra el estado de carga y luego la cuenta con sus roles, sedes y acciones', async () => {
    simularApi([{ ruta: '/api/usuarios/5', cuerpo: LUIS }])

    renderizar()

    expect(screen.getByText('Cargando el usuario…')).toBeInTheDocument()
    expect(
      await screen.findByRole('heading', { name: 'Luis Mendoza' })
    ).toBeInTheDocument()
    expect(
      screen.getByText('Identificador de acceso: lmendoza')
    ).toBeInTheDocument()
    expect(screen.getByText('Activo')).toBeInTheDocument()
    expect(screen.getByText('RECEPCION')).toBeInTheDocument()
    expect(screen.getByText('AM · América')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Editar' })).toHaveAttribute(
      'href',
      '/usuarios/5/editar'
    )
    expect(screen.getByRole('link', { name: /Usuarios/ })).toHaveAttribute(
      'href',
      '/usuarios'
    )
  })

  it('sin nombre usa el identificador como titulo y explica la ausencia de sedes', async () => {
    simularApi([
      {
        ruta: '/api/usuarios/5',
        cuerpo: {
          ...LUIS,
          nombres: null,
          apellidos: null,
          roles: [{ id: 1, nombre: 'ADMINISTRADOR' }],
          sedes: [],
        },
      },
    ])

    renderizar()

    expect(
      await screen.findByRole('heading', { name: 'lmendoza' })
    ).toBeInTheDocument()
    expect(
      screen.getByText('Ninguna (accede a todas si es Administrador).')
    ).toBeInTheDocument()
  })

  it('desactiva y vuelve a activar la cuenta con la respuesta del backend, sin recargarla', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi([
      { ruta: '/api/usuarios/5', cuerpo: LUIS },
      {
        metodo: 'PUT',
        ruta: '/api/usuarios/5/desactivar',
        cuerpo: { ...LUIS, activo: false },
      },
      { metodo: 'PUT', ruta: '/api/usuarios/5/activar', cuerpo: LUIS },
    ])

    renderizar()
    await usuario.click(
      await screen.findByRole('button', { name: 'Desactivar' })
    )

    expect(await screen.findByText('Inactivo')).toBeInTheDocument()
    await usuario.click(screen.getByRole('button', { name: 'Activar' }))

    expect(await screen.findByText('Activo')).toBeInTheDocument()
    expect(llamadas.map((l) => `${l.metodo} ${l.ruta}`)).toEqual([
      'GET /api/usuarios/5',
      'PUT /api/usuarios/5/desactivar',
      'PUT /api/usuarios/5/activar',
    ])
  })

  it('una cuenta bloqueada por intentos fallidos se desbloquea desde su detalle', async () => {
    const usuario = userEvent.setup()
    const bloqueadoHasta = new Date(2026, 11, 12, 10, 45).toISOString()
    const { llamadas } = simularApi([
      { ruta: '/api/usuarios/5', cuerpo: { ...LUIS, bloqueadoHasta } },
      { metodo: 'PUT', ruta: '/api/usuarios/5/desbloquear', cuerpo: { ...LUIS, bloqueadoHasta: null } },
    ])

    renderizar()

    expect(await screen.findByText('Acceso bloqueado')).toBeInTheDocument()
    expect(screen.getByText(/Podrá volver a intentarlo a las 10:45/)).toBeInTheDocument()
    await usuario.click(screen.getByRole('button', { name: 'Desbloquear' }))

    expect(await screen.findByRole('button', { name: 'Desactivar' })).toBeInTheDocument()
    expect(screen.queryByText('Acceso bloqueado')).not.toBeInTheDocument()
    expect(llamadas.map((l) => `${l.metodo} ${l.ruta}`)).toContain('PUT /api/usuarios/5/desbloquear')
  })

  it('sin bloqueo no muestra el aviso ni el botón de desbloquear', async () => {
    simularApi([{ ruta: '/api/usuarios/5', cuerpo: { ...LUIS, bloqueadoHasta: null } }])

    renderizar()

    expect(await screen.findByRole('button', { name: 'Desactivar' })).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Desbloquear' })).not.toBeInTheDocument()
  })

  it('si el cambio de estado falla lo avisa y conserva el estado anterior', async () => {
    const usuario = userEvent.setup()
    simularApi([
      { ruta: '/api/usuarios/5', cuerpo: LUIS },
      {
        metodo: 'PUT',
        ruta: '/api/usuarios/5/desactivar',
        ...errorApi(404, 'usuario_no_encontrado', 'x'),
      },
    ])

    renderizar()
    await usuario.click(
      await screen.findByRole('button', { name: 'Desactivar' })
    )

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Este usuario ya no existe.'
    )
    expect(screen.getByText('Activo')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Desactivar' })).toBeEnabled()
  })

  it('restablece la contraseña con la nueva escrita dos veces y lo confirma (ADR-113)', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi([
      { ruta: '/api/usuarios/5', cuerpo: LUIS },
      { metodo: 'PUT', ruta: '/api/usuarios/5/contrasena', estado: 204 },
    ])

    renderizar()
    await usuario.click(
      await screen.findByRole('button', { name: 'Restablecer contraseña' })
    )
    await usuario.type(screen.getByLabelText('Contraseña nueva'), 'nueva-1234')
    await usuario.type(
      screen.getByLabelText('Repite la contraseña nueva'),
      'nueva-1234'
    )
    await usuario.click(
      screen.getByRole('button', { name: 'Guardar contraseña nueva' })
    )

    expect(await screen.findByRole('status')).toHaveTextContent(
      'Contraseña restablecida. Ya puede entrar con la nueva.'
    )
    expect(llamadas.at(-1)).toMatchObject({
      metodo: 'PUT',
      ruta: '/api/usuarios/5/contrasena',
      cuerpo: { contrasenaNueva: 'nueva-1234' },
    })
    // El formulario se pliega y vuelve el boton de partida.
    expect(
      screen.getByRole('button', { name: 'Restablecer contraseña' })
    ).toBeInTheDocument()
    expect(screen.queryByLabelText('Contraseña nueva')).not.toBeInTheDocument()
  })

  it('no restablece si la contraseña es corta o no coincide, y traduce el error del backend', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi([
      { ruta: '/api/usuarios/5', cuerpo: LUIS },
      {
        metodo: 'PUT',
        ruta: '/api/usuarios/5/contrasena',
        ...errorApi(404, 'usuario_no_encontrado', 'x'),
      },
    ])

    renderizar()
    await usuario.click(
      await screen.findByRole('button', { name: 'Restablecer contraseña' })
    )
    await usuario.type(screen.getByLabelText('Contraseña nueva'), 'corta')
    await usuario.type(screen.getByLabelText('Repite la contraseña nueva'), 'otra')
    await usuario.click(
      screen.getByRole('button', { name: 'Guardar contraseña nueva' })
    )

    expect(screen.getByText('Debe tener al menos 8 caracteres.')).toBeInTheDocument()
    expect(screen.getByText('No coincide con la nueva.')).toBeInTheDocument()
    expect(llamadas.map((l) => l.metodo)).toEqual(['GET'])

    await usuario.clear(screen.getByLabelText('Contraseña nueva'))
    await usuario.type(screen.getByLabelText('Contraseña nueva'), 'nueva-1234')
    await usuario.clear(screen.getByLabelText('Repite la contraseña nueva'))
    await usuario.type(
      screen.getByLabelText('Repite la contraseña nueva'),
      'nueva-1234'
    )
    await usuario.click(
      screen.getByRole('button', { name: 'Guardar contraseña nueva' })
    )

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Este usuario ya no existe.'
    )
    expect(screen.getByLabelText('Contraseña nueva')).toHaveValue('nueva-1234')
  })

  it('a quien no es Administrador le muestra el rechazo del backend con enlace de vuelta (RB-17)', async () => {
    simularApi([
      { ruta: '/api/usuarios/5', ...errorApi(403, 'acceso_denegado', 'x') },
    ])

    renderizar(RECEPCION)

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Tu usuario no tiene permisos para esta operación.'
    )
    expect(screen.getByRole('link', { name: /Usuarios/ })).toHaveAttribute(
      'href',
      '/usuarios'
    )
    expect(
      screen.queryByRole('button', { name: 'Desactivar' })
    ).not.toBeInTheDocument()
  })
})
