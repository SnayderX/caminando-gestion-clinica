import { fireEvent, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'
import { ErrorApi } from '../../lib/clienteHttp.js'
import { renderizarConSesion } from '../../pruebas/utilidades.jsx'
import { saludoPara } from './acceso.js'
import PaginaLogin from './PaginaLogin.jsx'

function renderizarLogin(extra = {}) {
  return renderizarConSesion(<PaginaLogin />, { usuario: null, token: null, ruta: '/ingresar', ...extra })
}

describe('PaginaLogin', () => {
  it('no envia nada si faltan el usuario o la contrasena, y lo dice campo por campo', async () => {
    const usuario = userEvent.setup()
    const { sesion } = renderizarLogin()

    await usuario.click(screen.getByRole('button', { name: 'Entrar' }))

    expect(screen.getByText('Escribe tu usuario.')).toBeInTheDocument()
    expect(screen.getByText('Escribe tu contraseña.')).toBeInTheDocument()
    expect(screen.getByLabelText('Usuario')).toHaveAttribute('aria-invalid', 'true')
    expect(sesion.entrar).not.toHaveBeenCalled()
  })

  it('entra con el identificador recortado y la contrasena tal cual', async () => {
    const usuario = userEvent.setup()
    const { sesion } = renderizarLogin()
    sesion.entrar.mockResolvedValue(undefined)

    await usuario.type(screen.getByLabelText('Usuario'), '  rvargas ')
    await usuario.type(screen.getByLabelText('Contraseña'), 'secreta1')
    await usuario.click(screen.getByRole('button', { name: 'Entrar' }))

    expect(sesion.entrar).toHaveBeenCalledWith({
      identificadorAcceso: 'rvargas',
      contrasena: 'secreta1',
    })
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
  })

  it('con credenciales invalidas avisa y vacia la contrasena', async () => {
    const usuario = userEvent.setup()
    const { sesion } = renderizarLogin()
    sesion.entrar.mockRejectedValue(
      new ErrorApi({ estado: 401, codigo: 'credenciales_invalidas', mensaje: '' })
    )

    await usuario.type(screen.getByLabelText('Usuario'), 'rvargas')
    await usuario.type(screen.getByLabelText('Contraseña'), 'mala')
    await usuario.click(screen.getByRole('button', { name: 'Entrar' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Usuario o contraseña incorrectos.')
    expect(screen.getByLabelText('Contraseña')).toHaveValue('')
    expect(screen.getByLabelText('Usuario')).toHaveValue('rvargas')
  })

  it('avisa los intentos que quedan con el mensaje del servidor', async () => {
    const usuario = userEvent.setup()
    const { sesion } = renderizarLogin()
    sesion.entrar.mockRejectedValue(
      new ErrorApi({
        estado: 401,
        codigo: 'credenciales_invalidas',
        mensaje: 'Usuario o contraseña incorrectos. Te quedan 3 intentos.',
      })
    )

    await usuario.type(screen.getByLabelText('Usuario'), 'rvargas')
    await usuario.type(screen.getByLabelText('Contraseña'), 'mala')
    await usuario.click(screen.getByRole('button', { name: 'Entrar' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Te quedan 3 intentos.')
  })

  it('con el acceso bloqueado dice cuánto esperar y a quién pedir ayuda', async () => {
    const usuario = userEvent.setup()
    const { sesion } = renderizarLogin()
    sesion.entrar.mockRejectedValue(
      new ErrorApi({
        estado: 429,
        codigo: 'acceso_bloqueado',
        mensaje: 'Demasiados intentos fallidos. Por seguridad, el acceso está bloqueado: vuelve a intentarlo en 15 minutos.',
      })
    )

    await usuario.type(screen.getByLabelText('Usuario'), 'rvargas')
    await usuario.type(screen.getByLabelText('Contraseña'), 'mala')
    await usuario.click(screen.getByRole('button', { name: 'Entrar' }))

    const alerta = await screen.findByRole('alert')
    expect(alerta).toHaveTextContent('Acceso bloqueado')
    expect(alerta).toHaveTextContent('vuelve a intentarlo en 15 minutos.')
    expect(alerta).toHaveTextContent('pide a Administración que la restablezca y te desbloquee')
    expect(screen.getByLabelText('Contraseña')).toHaveValue('')
  })

  it('explica una cuenta desactivada con su propio mensaje', async () => {
    const usuario = userEvent.setup()
    const { sesion } = renderizarLogin()
    sesion.entrar.mockRejectedValue(new ErrorApi({ estado: 401, codigo: 'usuario_inactivo', mensaje: 'x' }))

    await usuario.type(screen.getByLabelText('Usuario'), 'lmendoza')
    await usuario.type(screen.getByLabelText('Contraseña'), 'clave')
    await usuario.click(screen.getByRole('button', { name: 'Entrar' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Esta cuenta está desactivada')
  })

  it('con sesion ya iniciada redirige a donde se queria ir', () => {
    renderizarConSesion(<PaginaLogin />, { ruta: '/ingresar' })

    expect(screen.getByTestId('ubicacion')).toHaveTextContent('/')
    expect(screen.queryByRole('button', { name: 'Entrar' })).not.toBeInTheDocument()
  })

  it('el ojo muestra y oculta la contraseña, y dice en qué estado está', async () => {
    const usuario = userEvent.setup()
    renderizarLogin()

    const contrasena = screen.getByLabelText('Contraseña')
    expect(contrasena).toHaveAttribute('type', 'password')
    await usuario.click(screen.getByRole('button', { name: 'Mostrar contraseña' }))
    expect(contrasena).toHaveAttribute('type', 'text')
    expect(screen.getByRole('button', { name: 'Ocultar contraseña' })).toHaveAttribute('aria-pressed', 'true')
  })

  it('avisa si Bloq Mayús está activado al escribir la contraseña', () => {
    renderizarLogin()
    const contrasena = screen.getByLabelText('Contraseña')

    fireEvent.keyUp(contrasena, { key: 'A', modifierCapsLock: true })
    expect(screen.getByText('Bloq Mayús está activado.')).toBeInTheDocument()

    fireEvent.blur(contrasena)
    expect(screen.queryByText('Bloq Mayús está activado.')).not.toBeInTheDocument()
  })

  it('saluda según la hora', () => {
    expect(saludoPara(8)).toBe('Buenos días')
    expect(saludoPara(15)).toBe('Buenas tardes')
    expect(saludoPara(21)).toBe('Buenas noches')
    expect(saludoPara(1)).toBe('Buenas noches')
  })
})
