import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { Route, Routes } from 'react-router-dom'
import { describe, expect, it } from 'vitest'
import { errorApi, renderizarConSesion, simularApi } from '../../pruebas/utilidades.jsx'
import PaginaEditarPaciente from './PaginaEditarPaciente.jsx'

const ANA = {
  id: 3,
  codigo: 'AM-000001',
  sedeRegistro: { id: 1, codigo: 'AM', nombre: 'América' },
  nombres: 'Ana',
  apellidos: 'Quispe',
  dni: '74372817',
  domicilio: null,
  telefono: null,
  celular: '987654321',
  email: null,
  fechaNacimiento: '1990-05-15',
}

// Para el selector de especialista preferido (reunion del 2026-09-04).
const ESPECIALISTAS = [{ id: 1, nombre: 'Luis Mendoza', activo: true, sedes: [], especialidades: [] }]

function renderizar(extra = []) {
  const api = simularApi([
    { ruta: '/api/pacientes/3', cuerpo: ANA },
    { ruta: '/api/especialistas', cuerpo: ESPECIALISTAS },
    ...extra,
  ])
  const resultado = renderizarConSesion(
    <Routes>
      <Route path="/pacientes/:id/editar" element={<PaginaEditarPaciente />} />
    </Routes>,
    { ruta: '/pacientes/3/editar' }
  )
  return { ...resultado, ...api }
}

describe('PaginaEditarPaciente', () => {
  it('precarga el formulario con el paciente y fija el código y la sede (ADR-067)', async () => {
    renderizar()

    expect(screen.getByText('Cargando el paciente…')).toBeInTheDocument()
    expect(await screen.findByRole('heading', { level: 1, name: 'Editar paciente' })).toBeInTheDocument()
    expect(screen.getByLabelText('Nombres')).toHaveValue('Ana')
    expect(screen.getByLabelText('Apellidos')).toHaveValue('Quispe')
    expect(screen.getByLabelText('Documento')).toHaveValue('74372817')
    expect(screen.getByLabelText('Celular')).toHaveValue('987654321')
    expect(screen.getByLabelText('Fecha de nacimiento')).toHaveValue('1990-05-15')
    expect(screen.getByLabelText('Email')).toHaveValue('')

    // Codigo y sede se muestran como datos fijos, no como campos.
    expect(screen.getAllByText('AM-000001')).not.toHaveLength(0)
    expect(screen.getByText('AM · América')).toBeInTheDocument()
    expect(screen.queryByLabelText('Sede de registro')).not.toBeInTheDocument()
    expect(screen.getByRole('link', { name: '← Detalle del paciente' })).toHaveAttribute(
      'href',
      '/pacientes/3'
    )
  })

  it('envía solo los datos personales, con los vacíos como nulos, y vuelve a la ficha', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = renderizar([
      { metodo: 'PUT', ruta: '/api/pacientes/3', cuerpo: { ...ANA, celular: '912345678' } },
    ])
    await screen.findByRole('heading', { level: 1, name: 'Editar paciente' })

    const celular = screen.getByLabelText('Celular')
    await usuario.clear(celular)
    await usuario.type(celular, '912345678')
    await usuario.type(screen.getByLabelText('Email'), 'ana@correo.pe')
    await usuario.click(screen.getByRole('button', { name: 'Guardar cambios' }))

    await waitFor(() => expect(screen.getByTestId('ubicacion')).toHaveTextContent('/pacientes/3'))
    expect(screen.getByTestId('ubicacion')).not.toHaveTextContent('/editar')
    const guardado = llamadas.find((l) => l.metodo === 'PUT')
    expect(guardado.cuerpo).toEqual({
      nombres: 'Ana',
      apellidos: 'Quispe',
      dni: '74372817',
      tipoDocumento: 'DNI',
      domicilio: null,
      telefono: null,
      celular: '912345678',
      email: 'ana@correo.pe',
      fechaNacimiento: '1990-05-15',
      idEspecialistaPreferido: null,
    })
  })

  it('no envía nada mientras haya un campo mal escrito (ADR-072)', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = renderizar()
    await screen.findByRole('heading', { level: 1, name: 'Editar paciente' })

    const dni = screen.getByLabelText('Documento')
    await usuario.clear(dni)
    await usuario.type(dni, '12')
    await usuario.click(screen.getByRole('button', { name: 'Guardar cambios' }))

    expect(screen.getByText('El DNI debe tener 8 dígitos.')).toBeInTheDocument()
    expect(dni).toHaveAttribute('aria-invalid', 'true')
    expect(llamadas.filter((l) => l.metodo === 'PUT')).toHaveLength(0)
    expect(screen.getByTestId('ubicacion')).toHaveTextContent('/pacientes/3/editar')
  })

  it('traduce el error al abrir y ofrece volver al listado', async () => {
    simularApi([{ ruta: '/api/pacientes/3', ...errorApi(404, 'paciente_no_encontrado', 'x') }])

    renderizarConSesion(
      <Routes>
        <Route path="/pacientes/:id/editar" element={<PaginaEditarPaciente />} />
      </Routes>,
      { ruta: '/pacientes/3/editar' }
    )

    expect(await screen.findByRole('alert')).toHaveTextContent('Este paciente ya no existe.')
    expect(screen.getByRole('link', { name: '← Pacientes' })).toHaveAttribute('href', '/pacientes')
    expect(screen.queryByRole('button', { name: 'Guardar cambios' })).not.toBeInTheDocument()
  })

  it('muestra el rechazo del backend junto al campo y sigue en la edición', async () => {
    const usuario = userEvent.setup()
    renderizar([{ metodo: 'PUT', ruta: '/api/pacientes/3', ...errorApi(409, 'dni_duplicado', 'x') }])
    await screen.findByRole('heading', { level: 1, name: 'Editar paciente' })

    await usuario.click(screen.getByRole('button', { name: 'Guardar cambios' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Ya existe otro paciente con ese DNI.')
    expect(screen.getByLabelText('Documento')).toHaveAttribute('aria-invalid', 'true')
    expect(screen.getByTestId('ubicacion')).toHaveTextContent('/pacientes/3/editar')
    expect(screen.getByRole('button', { name: 'Guardar cambios' })).toBeEnabled()
  })
})
