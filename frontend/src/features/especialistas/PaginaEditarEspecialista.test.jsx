import { screen, waitFor } from '@testing-library/react'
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
import PaginaEditarEspecialista from './PaginaEditarEspecialista.jsx'

const SEDES = [
  { id: 1, codigo: 'AM', nombre: 'América' },
  { id: 2, codigo: 'CH', nombre: 'Chorrillos' },
]
const ESPECIALIDADES = [
  { id: 1, nombre: 'Podología' },
  { id: 2, nombre: 'Terapia general' },
]

const LUIS = {
  id: 3,
  idUsuario: 8,
  identificadorAcceso: 'lmendoza',
  nombre: 'Luis Mendoza',
  nombres: 'Luis',
  apellidos: 'Mendoza',
  activo: true,
  sedes: [SEDES[0]],
  especialidades: [ESPECIALIDADES[0]],
}

function reglasBase(extra = []) {
  return [
    { ruta: '/api/especialistas/3', cuerpo: LUIS },
    { ruta: '/api/sedes', cuerpo: SEDES },
    { ruta: '/api/especialidades', cuerpo: ESPECIALIDADES },
    ...extra,
  ]
}

function renderizar(usuario = ADMINISTRADOR) {
  return renderizarConSesion(
    <Routes>
      <Route
        path="/especialistas/:id/editar"
        element={<PaginaEditarEspecialista />}
      />
    </Routes>,
    { usuario, ruta: '/especialistas/3/editar' }
  )
}

describe('PaginaEditarEspecialista', () => {
  it('precarga el nombre, las sedes y las especialidades del especialista', async () => {
    simularApi(reglasBase())

    renderizar()

    expect(screen.getByText('Cargando el especialista…')).toBeInTheDocument()
    expect(await screen.findByLabelText('Nombres')).toHaveValue('Luis')
    expect(screen.getByLabelText('Apellidos')).toHaveValue('Mendoza')
    expect(screen.getByLabelText('AM · América')).toBeChecked()
    expect(screen.getByLabelText('CH · Chorrillos')).not.toBeChecked()
    expect(screen.getByLabelText('Podología')).toBeChecked()
    expect(screen.getByLabelText('Terapia general')).not.toBeChecked()
    expect(
      screen.getByText(/Identificador de acceso: lmendoza/)
    ).toBeInTheDocument()
    expect(screen.getByRole('link', { name: /Luis Mendoza/ })).toHaveAttribute(
      'href',
      '/especialistas/3'
    )
  })

  it('envia los cambios sin las credenciales y vuelve al detalle', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi(
      reglasBase([
        { metodo: 'PUT', ruta: '/api/especialistas/3', cuerpo: LUIS },
      ])
    )

    renderizar()
    await usuario.clear(await screen.findByLabelText('Apellidos'))
    await usuario.click(screen.getByLabelText('CH · Chorrillos'))
    await usuario.click(screen.getByLabelText('Terapia general'))
    await usuario.click(screen.getByRole('button', { name: 'Guardar cambios' }))

    await waitFor(() =>
      expect(screen.getByTestId('ubicacion')).toHaveTextContent(
        '/especialistas/3'
      )
    )
    const edicion = llamadas.find((l) => l.metodo === 'PUT')
    expect(edicion.ruta).toBe('/api/especialistas/3')
    expect(edicion.cuerpo).toEqual({
      nombres: 'Luis',
      apellidos: null,
      idsSedes: [1, 2],
      idsEspecialidades: [1, 2],
    })
  })

  it('no deja guardar un especialista sin ninguna sede (RB-05)', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi(reglasBase())

    renderizar()
    await usuario.click(await screen.findByLabelText('AM · América'))
    await usuario.click(screen.getByRole('button', { name: 'Guardar cambios' }))

    expect(screen.getByText('Elige al menos una sede.')).toBeInTheDocument()
    expect(llamadas.filter((l) => l.metodo === 'PUT')).toHaveLength(0)
    expect(screen.getByTestId('ubicacion')).toHaveTextContent(
      '/especialistas/3/editar'
    )
  })

  it('muestra el rechazo del backend al guardar y se queda en el formulario', async () => {
    const usuario = userEvent.setup()
    simularApi(
      reglasBase([
        {
          metodo: 'PUT',
          ruta: '/api/especialistas/3',
          ...errorApi(404, 'especialidad_no_encontrada', 'x'),
        },
      ])
    )

    renderizar()
    await screen.findByLabelText('Nombres')
    await usuario.click(screen.getByRole('button', { name: 'Guardar cambios' }))

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Alguna de las especialidades elegidas ya no existe.'
    )
    expect(screen.getByTestId('ubicacion')).toHaveTextContent(
      '/especialistas/3/editar'
    )
    expect(
      screen.getByRole('button', { name: 'Guardar cambios' })
    ).toBeEnabled()
  })

  it('a quien no es Administrador le muestra el rechazo del backend en vez del formulario (RB-17)', async () => {
    simularApi([
      {
        ruta: '/api/especialistas/3',
        ...errorApi(403, 'acceso_denegado', 'x'),
      },
      { ruta: '/api/sedes', cuerpo: SEDES },
      { ruta: '/api/especialidades', cuerpo: ESPECIALIDADES },
    ])

    renderizar(RECEPCION)

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Tu usuario no tiene permisos para esta operación.'
    )
    expect(screen.queryByLabelText('Nombres')).not.toBeInTheDocument()
    expect(screen.getByRole('link', { name: /Especialistas/ })).toHaveAttribute(
      'href',
      '/especialistas'
    )
  })
})
