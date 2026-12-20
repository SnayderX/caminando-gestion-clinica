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
import PaginaEditarSede from './PaginaEditarSede.jsx'

const AMERICA = {
  id: 1,
  codigo: 'AM',
  nombre: 'América',
  direccion: 'Av. América Norte 1200',
  telefono: null,
  activa: true,
  compartePacientesCon: [{ id: 2, codigo: 'KI', nombre: 'Kids', activa: true }],
}

function renderizar() {
  return renderizarConSesion(
    <Routes>
      <Route path="/sedes/:id" element={<PaginaEditarSede />} />
    </Routes>,
    { usuario: ADMINISTRADOR, ruta: '/sedes/1' }
  )
}

describe('PaginaEditarSede', () => {
  it('muestra el estado de carga, precarga el formulario y guarda con nulos en lo vacio', async () => {
    const { llamadas } = simularApi([
      { ruta: '/api/sedes/1', cuerpo: AMERICA },
      {
        metodo: 'PUT',
        ruta: '/api/sedes/1',
        cuerpo: { ...AMERICA, nombre: 'América Norte' },
      },
    ])
    const usuario = userEvent.setup()

    renderizar()

    expect(screen.getByText('Cargando la sede…')).toBeInTheDocument()
    expect(
      await screen.findByRole('heading', { name: 'América' })
    ).toBeInTheDocument()
    expect(screen.getByText(/Código: AM/)).toBeInTheDocument()
    expect(
      screen.getByText('Comparte pacientes con Kids. No se modifica.')
    ).toBeInTheDocument()
    expect(screen.getByText('Activa')).toBeInTheDocument()
    expect(screen.getByLabelText('Nombre')).toHaveValue('América')
    expect(screen.getByLabelText('Dirección')).toHaveValue(
      'Av. América Norte 1200'
    )
    expect(screen.getByLabelText('Teléfono')).toHaveValue('')

    await usuario.clear(screen.getByLabelText('Nombre'))
    await usuario.type(screen.getByLabelText('Nombre'), 'América Norte')
    await usuario.clear(screen.getByLabelText('Dirección'))
    await usuario.click(screen.getByRole('button', { name: 'Guardar cambios' }))

    await waitFor(() =>
      expect(screen.getByTestId('ubicacion')).toHaveTextContent('/sedes')
    )
    const envio = llamadas.find((llamada) => llamada.metodo === 'PUT')
    expect(envio.ruta).toBe('/api/sedes/1')
    expect(envio.cuerpo).toEqual({
      nombre: 'América Norte',
      direccion: null,
      telefono: null,
    })
  })

  it('desactiva y activa la sede desde la misma pantalla y avisa de lo que implica', async () => {
    const { llamadas } = simularApi([
      { ruta: '/api/sedes/1', cuerpo: AMERICA },
      {
        metodo: 'PUT',
        ruta: '/api/sedes/1/desactivar',
        cuerpo: { ...AMERICA, activa: false },
      },
      { metodo: 'PUT', ruta: '/api/sedes/1/activar', cuerpo: AMERICA },
    ])
    const usuario = userEvent.setup()

    renderizar()
    await usuario.click(
      await screen.findByRole('button', { name: 'Desactivar sede' })
    )

    expect(await screen.findByText('Inactiva')).toBeInTheDocument()
    expect(screen.getByText('Sede desactivada')).toBeInTheDocument()
    expect(
      screen.getByText(/no recibe citas ni pacientes nuevos/)
    ).toBeInTheDocument()

    await usuario.click(screen.getByRole('button', { name: 'Activar sede' }))

    expect(await screen.findByText('Activa')).toBeInTheDocument()
    expect(screen.queryByText('Sede desactivada')).not.toBeInTheDocument()
    expect(
      llamadas.filter((llamada) => llamada.metodo === 'PUT').map((l) => l.ruta)
    ).toEqual(['/api/sedes/1/desactivar', '/api/sedes/1/activar'])
  })

  it('exige el nombre sin enviar nada', async () => {
    const { llamadas } = simularApi([{ ruta: '/api/sedes/1', cuerpo: AMERICA }])
    const usuario = userEvent.setup()

    renderizar()
    await usuario.clear(await screen.findByLabelText('Nombre'))
    await usuario.click(screen.getByRole('button', { name: 'Guardar cambios' }))

    expect(screen.getByText('Escribe el nombre de la sede.')).toBeInTheDocument()
    expect(llamadas.filter((llamada) => llamada.metodo === 'PUT')).toHaveLength(0)
  })

  it('traduce el error de carga y ofrece volver al listado', async () => {
    simularApi([
      {
        ruta: '/api/sedes/1',
        ...errorApi(404, 'sede_no_encontrada', 'No existe.'),
      },
    ])

    renderizar()

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Esta sede ya no existe.'
    )
    expect(screen.getByRole('link', { name: /Sedes/ })).toHaveAttribute(
      'href',
      '/sedes'
    )
    expect(screen.queryByLabelText('Nombre')).not.toBeInTheDocument()
  })

  it('muestra el error al guardar sin salir del formulario', async () => {
    simularApi([
      { ruta: '/api/sedes/1', cuerpo: AMERICA },
      {
        metodo: 'PUT',
        ruta: '/api/sedes/1',
        ...errorApi(403, 'acceso_denegado', 'Sin permisos.'),
      },
    ])
    const usuario = userEvent.setup()

    renderizar()
    await screen.findByLabelText('Nombre')
    await usuario.click(screen.getByRole('button', { name: 'Guardar cambios' }))

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Tu usuario no tiene permisos para esta operación.'
    )
    expect(screen.getByTestId('ubicacion')).toHaveTextContent('/sedes/1')
  })
})
