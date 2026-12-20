import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'
import {
  ADMINISTRADOR,
  RECEPCION,
  errorApi,
  renderizarConSesion,
  simularApi,
} from '../../pruebas/utilidades.jsx'
import PaginaRegistrarEspecialista from './PaginaRegistrarEspecialista.jsx'

const SEDES = [
  { id: 1, codigo: 'AM', nombre: 'América' },
  { id: 2, codigo: 'CH', nombre: 'Chorrillos' },
]
const ESPECIALIDADES = [
  { id: 1, nombre: 'Podología' },
  { id: 2, nombre: 'Terapia general' },
]

const CONTRASENA_DE_PRUEBA = 'clave-de-prueba-123'

function reglasBase(extra = []) {
  return [
    { ruta: '/api/sedes', cuerpo: SEDES },
    { ruta: '/api/especialidades', cuerpo: ESPECIALIDADES },
    ...extra,
  ]
}

function renderizar(usuario = ADMINISTRADOR) {
  return renderizarConSesion(<PaginaRegistrarEspecialista />, {
    usuario,
    ruta: '/especialistas/nuevo',
  })
}

/** Lo minimo para un alta valida: credenciales y una sede. La especialidad es opcional (ADR-060). */
async function completarFormulario(usuario) {
  await usuario.type(
    screen.getByLabelText('Identificador de acceso'),
    'nuevo.especialista'
  )
  await usuario.type(screen.getByLabelText('Contraseña'), CONTRASENA_DE_PRUEBA)
  await usuario.type(screen.getByLabelText('Nombres'), 'Nuevo')
  await usuario.click(await screen.findByLabelText('AM · América'))
}

describe('PaginaRegistrarEspecialista', () => {
  it('ofrece las sedes y las especialidades que devuelve la API, sin pedir rol', async () => {
    simularApi(reglasBase())

    renderizar()

    expect(await screen.findByLabelText('AM · América')).not.toBeChecked()
    expect(screen.getByLabelText('CH · Chorrillos')).not.toBeChecked()
    expect(screen.getByLabelText('Podología')).not.toBeChecked()
    expect(screen.getByLabelText('Terapia general')).not.toBeChecked()
    expect(screen.queryByText('Roles')).not.toBeInTheDocument()
    expect(
      screen.getByText('Opcional. Se puede completar después.')
    ).toBeInTheDocument()
  })

  it('avisa campo por campo sin enviar nada cuando faltan credenciales o sede', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi(reglasBase())

    renderizar()
    await screen.findByLabelText('AM · América')
    await usuario.type(screen.getByLabelText('Contraseña'), 'corta')
    await usuario.click(
      screen.getByRole('button', { name: 'Registrar especialista' })
    )

    expect(
      screen.getByText('Elige un identificador de acceso.')
    ).toBeInTheDocument()
    expect(
      screen.getByText('Debe tener al menos 8 caracteres.')
    ).toBeInTheDocument()
    expect(screen.getByText('Elige al menos una sede.')).toBeInTheDocument()
    expect(llamadas.filter((l) => l.metodo === 'POST')).toHaveLength(0)

    // Elegir una sede quita su aviso sin tocar el resto.
    await usuario.click(screen.getByLabelText('AM · América'))
    expect(
      screen.queryByText('Elige al menos una sede.')
    ).not.toBeInTheDocument()
    expect(
      screen.getByText('Elige un identificador de acceso.')
    ).toBeInTheDocument()
  })

  it('crea la cuenta y el perfil a la vez con una sola lista de sedes y navega al detalle (ADR-090, ADR-094)', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi(
      reglasBase([
        {
          metodo: 'POST',
          ruta: '/api/especialistas',
          estado: 201,
          cuerpo: { id: 12 },
        },
      ])
    )

    renderizar()
    await completarFormulario(usuario)
    await usuario.click(screen.getByLabelText('CH · Chorrillos'))
    await usuario.click(screen.getByLabelText('Podología'))
    await usuario.click(
      screen.getByRole('button', { name: 'Registrar especialista' })
    )

    await waitFor(() =>
      expect(screen.getByTestId('ubicacion')).toHaveTextContent(
        '/especialistas/12'
      )
    )
    const alta = llamadas.find((l) => l.metodo === 'POST')
    expect(alta.ruta).toBe('/api/especialistas')
    expect(alta.cuerpo).toEqual({
      identificadorAcceso: 'nuevo.especialista',
      contrasena: CONTRASENA_DE_PRUEBA,
      nombres: 'Nuevo',
      apellidos: null,
      idsSedes: [1, 2],
      idsEspecialidades: [1],
    })
  })

  it('el identificador duplicado se muestra en la alerta y junto al campo', async () => {
    const usuario = userEvent.setup()
    simularApi(
      reglasBase([
        {
          metodo: 'POST',
          ruta: '/api/especialistas',
          ...errorApi(409, 'identificador_acceso_duplicado', 'x'),
        },
      ])
    )

    renderizar()
    await completarFormulario(usuario)
    await usuario.click(
      screen.getByRole('button', { name: 'Registrar especialista' })
    )

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Ya existe otro usuario con ese identificador de acceso.'
    )
    expect(screen.getByLabelText('Identificador de acceso')).toHaveAttribute(
      'aria-invalid',
      'true'
    )
    expect(screen.getByTestId('ubicacion')).toHaveTextContent(
      '/especialistas/nuevo'
    )
  })

  it('a quien no es Administrador el backend le niega el alta y se lo dice (RB-17)', async () => {
    const usuario = userEvent.setup()
    simularApi(
      reglasBase([
        {
          metodo: 'POST',
          ruta: '/api/especialistas',
          ...errorApi(403, 'acceso_denegado', 'x'),
        },
      ])
    )

    renderizar(RECEPCION)
    await completarFormulario(usuario)
    await usuario.click(
      screen.getByRole('button', { name: 'Registrar especialista' })
    )

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Tu usuario no tiene permisos para esta operación.'
    )
    expect(
      screen.getByRole('button', { name: 'Registrar especialista' })
    ).toBeEnabled()
  })
})
