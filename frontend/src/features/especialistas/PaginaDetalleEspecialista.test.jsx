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
import PaginaDetalleEspecialista from './PaginaDetalleEspecialista.jsx'

const LUIS = {
  id: 3,
  idUsuario: 8,
  identificadorAcceso: 'lmendoza',
  nombre: 'Luis Mendoza',
  nombres: 'Luis',
  apellidos: 'Mendoza',
  activo: true,
  sedes: [
    { id: 1, codigo: 'AM', nombre: 'América' },
    { id: 2, codigo: 'CH', nombre: 'Chorrillos' },
  ],
  especialidades: [{ id: 1, nombre: 'Podología' }],
}

function renderizar(usuario = ADMINISTRADOR) {
  return renderizarConSesion(
    <Routes>
      <Route
        path="/especialistas/:id"
        element={<PaginaDetalleEspecialista />}
      />
    </Routes>,
    { usuario, ruta: '/especialistas/3' }
  )
}

describe('PaginaDetalleEspecialista', () => {
  it('muestra el estado de carga y luego al especialista con sus especialidades, sedes y enlaces', async () => {
    simularApi([{ ruta: '/api/especialistas/3', cuerpo: LUIS }])

    renderizar()

    expect(screen.getByText('Cargando el especialista…')).toBeInTheDocument()
    expect(
      await screen.findByRole('heading', { name: 'Luis Mendoza' })
    ).toBeInTheDocument()
    expect(
      screen.getByText('Identificador de acceso: lmendoza')
    ).toBeInTheDocument()
    expect(screen.getByText('Activo')).toBeInTheDocument()
    expect(screen.getByText('Podología')).toBeInTheDocument()
    expect(
      screen.getByText('AM · América, CH · Chorrillos')
    ).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Ver su cuenta' })).toHaveAttribute(
      'href',
      '/usuarios/8'
    )
    expect(screen.getByRole('link', { name: 'Editar' })).toHaveAttribute(
      'href',
      '/especialistas/3/editar'
    )
    expect(screen.getByRole('link', { name: /Especialistas/ })).toHaveAttribute(
      'href',
      '/especialistas'
    )
  })

  it('sin especialidad lo dice, porque su asignacion sigue pendiente (ADR-060)', async () => {
    simularApi([
      { ruta: '/api/especialistas/3', cuerpo: { ...LUIS, especialidades: [] } },
    ])

    renderizar()

    expect(
      await screen.findByText('Sin especialidad asignada todavía.')
    ).toBeInTheDocument()
  })

  it('desactiva y vuelve a activar con la respuesta del backend, explicando el efecto de la baja', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi([
      { ruta: '/api/especialistas/3', cuerpo: LUIS },
      {
        metodo: 'PUT',
        ruta: '/api/especialistas/3/desactivar',
        cuerpo: { ...LUIS, activo: false },
      },
      { metodo: 'PUT', ruta: '/api/especialistas/3/activar', cuerpo: LUIS },
    ])

    renderizar()
    await usuario.click(
      await screen.findByRole('button', { name: 'Desactivar' })
    )

    expect(await screen.findByText('Inactivo')).toBeInTheDocument()
    expect(
      screen.getByText(
        /Mientras esté inactivo no puede iniciar sesión ni recibir citas/
      )
    ).toBeInTheDocument()
    await usuario.click(screen.getByRole('button', { name: 'Activar' }))

    expect(await screen.findByText('Activo')).toBeInTheDocument()
    expect(screen.queryByText(/Mientras esté inactivo/)).not.toBeInTheDocument()
    expect(llamadas.map((l) => `${l.metodo} ${l.ruta}`)).toEqual([
      'GET /api/especialistas/3',
      'PUT /api/especialistas/3/desactivar',
      'PUT /api/especialistas/3/activar',
    ])
  })

  it('si el cambio de estado falla lo avisa y conserva el estado anterior', async () => {
    const usuario = userEvent.setup()
    simularApi([
      { ruta: '/api/especialistas/3', cuerpo: LUIS },
      {
        metodo: 'PUT',
        ruta: '/api/especialistas/3/desactivar',
        ...errorApi(404, 'especialista_no_encontrado', 'x'),
      },
    ])

    renderizar()
    await usuario.click(
      await screen.findByRole('button', { name: 'Desactivar' })
    )

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Este especialista ya no existe.'
    )
    expect(screen.getByText('Activo')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Desactivar' })).toBeEnabled()
  })

  it('a quien no es Administrador le muestra el rechazo del backend con enlace de vuelta (RB-17)', async () => {
    simularApi([
      {
        ruta: '/api/especialistas/3',
        ...errorApi(403, 'acceso_denegado', 'x'),
      },
    ])

    renderizar(RECEPCION)

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Tu usuario no tiene permisos para esta operación.'
    )
    expect(screen.getByRole('link', { name: /Especialistas/ })).toHaveAttribute(
      'href',
      '/especialistas'
    )
    expect(
      screen.queryByRole('button', { name: 'Desactivar' })
    ).not.toBeInTheDocument()
  })
})
