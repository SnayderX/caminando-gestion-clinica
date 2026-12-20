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
import PaginaEditarUsuario from './PaginaEditarUsuario.jsx'

const ROLES = [
  { id: 1, nombre: 'ADMINISTRADOR' },
  { id: 2, nombre: 'RECEPCION' },
]
const SEDES = [
  { id: 1, codigo: 'AM', nombre: 'América' },
  { id: 2, codigo: 'CH', nombre: 'Chorrillos' },
]

const LUIS = {
  id: 5,
  identificadorAcceso: 'lmendoza',
  nombres: 'Luis',
  apellidos: 'Mendoza',
  activo: true,
  roles: [ROLES[1]],
  sedes: [SEDES[0]],
}

function reglasBase(extra = []) {
  return [
    { ruta: '/api/usuarios/5', cuerpo: LUIS },
    { ruta: '/api/roles', cuerpo: ROLES },
    { ruta: '/api/sedes', cuerpo: SEDES },
    ...extra,
  ]
}

function renderizar(usuario = ADMINISTRADOR) {
  return renderizarConSesion(
    <Routes>
      <Route path="/usuarios/:id/editar" element={<PaginaEditarUsuario />} />
    </Routes>,
    { usuario, ruta: '/usuarios/5/editar' }
  )
}

describe('PaginaEditarUsuario', () => {
  it('precarga el nombre, los roles y las sedes de la cuenta', async () => {
    simularApi(reglasBase())

    renderizar()

    expect(screen.getByText('Cargando el usuario…')).toBeInTheDocument()
    expect(await screen.findByLabelText('Nombres')).toHaveValue('Luis')
    expect(screen.getByLabelText('Apellidos')).toHaveValue('Mendoza')
    expect(screen.getByLabelText('RECEPCION')).toBeChecked()
    expect(screen.getByLabelText('ADMINISTRADOR')).not.toBeChecked()
    expect(screen.getByLabelText('AM · América')).toBeChecked()
    expect(screen.getByLabelText('CH · Chorrillos')).not.toBeChecked()
    expect(
      screen.getByText(/Identificador de acceso: lmendoza/)
    ).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Cancelar' })).toHaveAttribute(
      'href',
      '/usuarios/5'
    )
  })

  it('envia los cambios sin las credenciales y vuelve al detalle', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi(
      reglasBase([{ metodo: 'PUT', ruta: '/api/usuarios/5', cuerpo: LUIS }])
    )

    renderizar()
    await usuario.type(await screen.findByLabelText('Nombres'), ' Alberto')
    await usuario.click(screen.getByLabelText('ADMINISTRADOR'))
    await usuario.click(screen.getByLabelText('AM · América'))
    await usuario.click(screen.getByRole('button', { name: 'Guardar cambios' }))

    await waitFor(() =>
      expect(screen.getByTestId('ubicacion')).toHaveTextContent('/usuarios/5')
    )
    const edicion = llamadas.find((l) => l.metodo === 'PUT')
    expect(edicion.ruta).toBe('/api/usuarios/5')
    expect(edicion.cuerpo).toEqual({
      nombres: 'Luis Alberto',
      apellidos: 'Mendoza',
      idsRoles: [2, 1],
      idsSedes: [],
    })
  })

  it('no deja guardar una cuenta sin ningun rol', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi(reglasBase())

    renderizar()
    await usuario.click(await screen.findByLabelText('RECEPCION'))
    await usuario.click(screen.getByRole('button', { name: 'Guardar cambios' }))

    expect(screen.getByText('Elige al menos un rol.')).toBeInTheDocument()
    expect(llamadas.filter((l) => l.metodo === 'PUT')).toHaveLength(0)
    expect(screen.getByTestId('ubicacion')).toHaveTextContent(
      '/usuarios/5/editar'
    )
  })

  it('muestra el rechazo del backend al guardar y se queda en el formulario', async () => {
    const usuario = userEvent.setup()
    simularApi(
      reglasBase([
        {
          metodo: 'PUT',
          ruta: '/api/usuarios/5',
          ...errorApi(404, 'rol_no_encontrado', 'x'),
        },
      ])
    )

    renderizar()
    await screen.findByLabelText('Nombres')
    await usuario.click(screen.getByRole('button', { name: 'Guardar cambios' }))

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Alguno de los roles elegidos ya no existe.'
    )
    expect(screen.getByTestId('ubicacion')).toHaveTextContent(
      '/usuarios/5/editar'
    )
    expect(
      screen.getByRole('button', { name: 'Guardar cambios' })
    ).toBeEnabled()
  })

  it('a quien no es Administrador le muestra el rechazo del backend en vez del formulario (RB-17)', async () => {
    simularApi([
      { ruta: '/api/usuarios/5', ...errorApi(403, 'acceso_denegado', 'x') },
      { ruta: '/api/roles', cuerpo: ROLES },
      { ruta: '/api/sedes', cuerpo: SEDES },
    ])

    renderizar(RECEPCION)

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Tu usuario no tiene permisos para esta operación.'
    )
    expect(screen.queryByLabelText('Nombres')).not.toBeInTheDocument()
    expect(screen.getByRole('link', { name: /Usuarios/ })).toHaveAttribute(
      'href',
      '/usuarios'
    )
  })
})
