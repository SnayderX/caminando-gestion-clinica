import { fireEvent, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'
import {
  ADMINISTRADOR,
  errorApi,
  renderizarConSesion,
  simularApi,
} from '../../pruebas/utilidades.jsx'
import PaginaRegistrarPaciente from './PaginaRegistrarPaciente.jsx'

const SEDES = [
  { id: 1, codigo: 'AM', nombre: 'América' },
  { id: 2, codigo: 'SI', nombre: 'San Isidro' },
]

// El alta pide los especialistas para el selector de preferido (reunion del
// 2026-09-04); el inactivo no se ofrece.
const ESPECIALISTAS = {
  ruta: '/api/especialistas',
  cuerpo: [
    { id: 1, nombre: 'Luis Mendoza', activo: true, sedes: [], especialidades: [] },
    { id: 4, nombre: 'Prueba Inactiva', activo: false, sedes: [], especialidades: [] },
  ],
}

/** Las llamadas del formulario en si, sin la carga del selector de especialistas. */
function sinEspecialistas(llamadas) {
  return llamadas.filter((l) => !l.ruta.startsWith('/api/especialistas'))
}

function renderizar(opciones = {}) {
  return renderizarConSesion(<PaginaRegistrarPaciente />, { ruta: '/pacientes/nuevo', ...opciones })
}

describe('PaginaRegistrarPaciente', () => {
  it('Recepción elige entre las sedes de su sesión sin pedirlas al backend', () => {
    const { llamadas } = simularApi([ESPECIALISTAS,])

    renderizar()

    expect(screen.getByRole('heading', { level: 1, name: 'Registrar paciente' })).toBeInTheDocument()
    const sede = screen.getByLabelText('Sede de registro')
    expect(sede).toHaveValue('')
    expect(screen.getByRole('option', { name: 'AM · América' })).toBeInTheDocument()
    expect(screen.getByText('Solo aparecen las sedes a las que tienes acceso.')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Registrar paciente' })).toBeEnabled()
    expect(sinEspecialistas(llamadas)).toHaveLength(0)
  })

  it('el Administrador recibe las sedes del backend (ADR-071)', async () => {
    simularApi([ESPECIALISTAS,{ ruta: '/api/sedes', cuerpo: SEDES }])

    renderizar({ usuario: ADMINISTRADOR })

    expect(await screen.findByRole('option', { name: 'SI · San Isidro' })).toBeInTheDocument()
    expect(screen.getByRole('option', { name: 'AM · América' })).toBeInTheDocument()
    expect(screen.getByText('Como Administrador puedes registrar en cualquier sede.')).toBeInTheDocument()
    expect(screen.queryByText(/No tienes ninguna sede disponible/)).not.toBeInTheDocument()
  })

  it('avisa por cada campo mal escrito, exige la sede y no envía nada', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi([ESPECIALISTAS,])

    renderizar()
    await usuario.type(screen.getByLabelText('Documento'), '123')
    await usuario.type(screen.getByLabelText('Celular'), '123456789')
    await usuario.type(screen.getByLabelText('Email'), 'sin-arroba')
    fireEvent.change(screen.getByLabelText('Fecha de nacimiento'), { target: { value: '2999-01-01' } })
    await usuario.click(screen.getByRole('button', { name: 'Registrar paciente' }))

    expect(screen.getByText('Elige la sede donde se registra el paciente.')).toBeInTheDocument()
    expect(screen.getByLabelText('Sede de registro')).toHaveAttribute('aria-invalid', 'true')
    expect(screen.getByText('El DNI debe tener 8 dígitos.')).toBeInTheDocument()
    expect(screen.getByLabelText('Documento')).toHaveAttribute('aria-invalid', 'true')
    expect(screen.getByText('El celular debe tener 9 dígitos y empezar por 9; si es extranjero, empieza por + y el código de país.')).toBeInTheDocument()
    expect(screen.getByText('El email no tiene un formato válido.')).toBeInTheDocument()
    expect(screen.getByText('No puede ser posterior a hoy.')).toBeInTheDocument()
    expect(sinEspecialistas(llamadas)).toHaveLength(0)

    // El aviso desaparece en cuanto se corrige el campo.
    await usuario.type(screen.getByLabelText('Documento'), '4')
    expect(screen.queryByText('El DNI debe tener 8 dígitos.')).not.toBeInTheDocument()
    expect(screen.getByText('El celular debe tener 9 dígitos y empezar por 9; si es extranjero, empieza por + y el código de país.')).toBeInTheDocument()
  })

  it('registra con lo escrito, los vacíos como nulos, y abre la ficha creada', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi([ESPECIALISTAS,
      { metodo: 'POST', ruta: '/api/pacientes', estado: 201, cuerpo: { id: 42, codigo: 'AM-000042' } },
    ])

    renderizar()
    await usuario.selectOptions(screen.getByLabelText('Sede de registro'), '1')
    await usuario.type(screen.getByLabelText('Nombres'), '  Ana ')
    await usuario.type(screen.getByLabelText('Apellidos'), 'Quispe')
    await usuario.type(screen.getByLabelText('Documento'), '74372817')
    await usuario.type(screen.getByLabelText('Celular'), '987654321')
    fireEvent.change(screen.getByLabelText('Fecha de nacimiento'), { target: { value: '1990-05-15' } })
    // El especialista preferido (reunion del 2026-09-04) es opcional y viaja como id.
    const preferido = await screen.findByLabelText('Especialista preferido')
    expect(screen.queryByRole('option', { name: 'Prueba Inactiva' })).not.toBeInTheDocument()
    await usuario.selectOptions(preferido, '1')
    await usuario.click(screen.getByRole('button', { name: 'Registrar paciente' }))

    await waitFor(() => expect(screen.getByTestId('ubicacion')).toHaveTextContent('/pacientes/42'))
    const envios = sinEspecialistas(llamadas)
    expect(envios).toHaveLength(1)
    expect(envios[0].cuerpo).toEqual({
      idSedeRegistro: 1,
      nombres: 'Ana',
      apellidos: 'Quispe',
      dni: '74372817',
      tipoDocumento: 'DNI',
      domicilio: null,
      telefono: null,
      celular: '987654321',
      email: null,
      fechaNacimiento: '1990-05-15',
      idEspecialistaPreferido: 1,
    })
  })

  it('el DNI duplicado se muestra en la alerta y junto al campo, sin salir del alta (ADR-073)', async () => {
    const usuario = userEvent.setup()
    simularApi([ESPECIALISTAS,
      { metodo: 'POST', ruta: '/api/pacientes', ...errorApi(409, 'dni_duplicado', 'x') },
    ])

    renderizar()
    await usuario.selectOptions(screen.getByLabelText('Sede de registro'), '1')
    await usuario.type(screen.getByLabelText('Documento'), '74372817')
    await usuario.click(screen.getByRole('button', { name: 'Registrar paciente' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Ya existe otro paciente con ese DNI.')
    expect(screen.getAllByText('Ya existe otro paciente con ese DNI.')).toHaveLength(2)
    expect(screen.getByLabelText('Documento')).toHaveAttribute('aria-invalid', 'true')
    expect(screen.getByTestId('ubicacion')).toHaveTextContent('/pacientes/nuevo')
    expect(screen.getByRole('button', { name: 'Registrar paciente' })).toBeEnabled()
  })

  it('si al Administrador le fallan las sedes, lo avisa y no deja registrar', async () => {
    simularApi([ESPECIALISTAS,{ ruta: '/api/sedes', ...errorApi(403, 'acceso_denegado', 'x') }])

    renderizar({ usuario: ADMINISTRADOR })

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Tu usuario no tiene permisos para esta operación.'
    )
    expect(screen.getByText(/No tienes ninguna sede disponible/)).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Registrar paciente' })).toBeDisabled()
  })
})
