import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'
import {
  ADMINISTRADOR,
  JEFE_AREA,
  RECEPCION,
  errorApi,
  renderizarConSesion,
  simularApi,
} from '../../pruebas/utilidades.jsx'
import PaginaRegistrarUsuario from './PaginaRegistrarUsuario.jsx'

const ROLES = [
  { id: 1, nombre: 'ADMINISTRADOR' },
  { id: 2, nombre: 'RECEPCION' },
]
const SEDES = [
  { id: 1, codigo: 'AM', nombre: 'América' },
  { id: 2, codigo: 'CH', nombre: 'Chorrillos' },
]

const CONTRASENA_DE_PRUEBA = 'clave-de-prueba-123'

function reglasBase(extra = []) {
  return [
    { ruta: '/api/roles', cuerpo: ROLES },
    { ruta: '/api/sedes', cuerpo: SEDES },
    ...extra,
  ]
}

function renderizar(usuario = ADMINISTRADOR) {
  return renderizarConSesion(<PaginaRegistrarUsuario />, {
    usuario,
    ruta: '/usuarios/nuevo',
  })
}

async function completarFormulario(usuario) {
  await usuario.type(
    screen.getByLabelText('Identificador de acceso'),
    'nueva.cuenta'
  )
  await usuario.type(screen.getByLabelText('Contraseña'), CONTRASENA_DE_PRUEBA)
  await usuario.type(screen.getByLabelText('Nombres'), 'Nueva')
  await usuario.click(await screen.findByLabelText('RECEPCION'))
  await usuario.click(screen.getByLabelText('AM · América'))
}

describe('PaginaRegistrarUsuario', () => {
  it('ofrece los roles y las sedes que devuelve la API', async () => {
    simularApi(reglasBase())

    renderizar()

    expect(await screen.findByLabelText('ADMINISTRADOR')).not.toBeChecked()
    expect(screen.getByLabelText('RECEPCION')).not.toBeChecked()
    expect(screen.getByLabelText('AM · América')).not.toBeChecked()
    expect(screen.getByLabelText('CH · Chorrillos')).not.toBeChecked()
    expect(screen.getByText('Al menos 8 caracteres.')).toBeInTheDocument()
  })

  it('al Jefe de área solo le ofrece su sede y roles que no son de administración (ADR-123)', async () => {
    simularApi(reglasBase())

    renderizar(JEFE_AREA)

    expect(await screen.findByLabelText('RECEPCION')).toBeInTheDocument()
    expect(screen.queryByLabelText('ADMINISTRADOR')).not.toBeInTheDocument()
    expect(screen.getByLabelText('AM · América')).toBeInTheDocument()
    expect(screen.queryByLabelText('CH · Chorrillos')).not.toBeInTheDocument()
  })

  it('avisa campo por campo sin enviar nada cuando faltan credenciales o rol', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi(reglasBase())

    renderizar()
    await screen.findByLabelText('RECEPCION')
    await usuario.type(screen.getByLabelText('Contraseña'), 'corta')
    await usuario.click(
      screen.getByRole('button', { name: 'Registrar usuario' })
    )

    expect(
      screen.getByText('Elige un identificador de acceso.')
    ).toBeInTheDocument()
    expect(
      screen.getByText('Debe tener al menos 8 caracteres.')
    ).toBeInTheDocument()
    expect(screen.getByText('Elige al menos un rol.')).toBeInTheDocument()
    expect(screen.getByLabelText('Identificador de acceso')).toHaveAttribute(
      'aria-invalid',
      'true'
    )
    expect(llamadas.filter((l) => l.metodo === 'POST')).toHaveLength(0)

    // El aviso desaparece en cuanto se corrige el campo.
    await usuario.type(screen.getByLabelText('Identificador de acceso'), 'x')
    expect(
      screen.queryByText('Elige un identificador de acceso.')
    ).not.toBeInTheDocument()
  })

  it('envia las credenciales, roles y sedes elegidos y navega al detalle creado', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi(
      reglasBase([
        {
          metodo: 'POST',
          ruta: '/api/usuarios',
          estado: 201,
          cuerpo: { id: 40 },
        },
      ])
    )

    renderizar()
    await completarFormulario(usuario)
    await usuario.click(
      screen.getByRole('button', { name: 'Registrar usuario' })
    )

    await waitFor(() =>
      expect(screen.getByTestId('ubicacion')).toHaveTextContent('/usuarios/40')
    )
    const alta = llamadas.find((l) => l.metodo === 'POST')
    expect(alta.ruta).toBe('/api/usuarios')
    expect(alta.cuerpo).toEqual({
      identificadorAcceso: 'nueva.cuenta',
      contrasena: CONTRASENA_DE_PRUEBA,
      nombres: 'Nueva',
      apellidos: null,
      idsRoles: [2],
      idsSedes: [1],
    })
  })

  it('el identificador duplicado se muestra en la alerta y junto al campo', async () => {
    const usuario = userEvent.setup()
    simularApi(
      reglasBase([
        {
          metodo: 'POST',
          ruta: '/api/usuarios',
          ...errorApi(409, 'identificador_acceso_duplicado', 'x'),
        },
      ])
    )

    renderizar()
    await completarFormulario(usuario)
    await usuario.click(
      screen.getByRole('button', { name: 'Registrar usuario' })
    )

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Ya existe otro usuario con ese identificador de acceso.'
    )
    expect(screen.getByLabelText('Identificador de acceso')).toHaveAttribute(
      'aria-invalid',
      'true'
    )
    expect(screen.getByTestId('ubicacion')).toHaveTextContent('/usuarios/nuevo')
  })

  it('a quien no es Administrador el backend le niega el alta y se lo dice (RB-17)', async () => {
    const usuario = userEvent.setup()
    simularApi(
      reglasBase([
        {
          metodo: 'POST',
          ruta: '/api/usuarios',
          ...errorApi(403, 'acceso_denegado', 'x'),
        },
      ])
    )

    renderizar(RECEPCION)
    await completarFormulario(usuario)
    await usuario.click(
      screen.getByRole('button', { name: 'Registrar usuario' })
    )

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Tu usuario no tiene permisos para esta operación.'
    )
    expect(
      screen.getByRole('button', { name: 'Registrar usuario' })
    ).toBeEnabled()
  })
})
