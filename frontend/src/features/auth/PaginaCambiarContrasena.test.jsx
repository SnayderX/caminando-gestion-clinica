import { screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'
import {
  RECEPCION,
  errorApi,
  renderizarConSesion,
  simularApi,
} from '../../pruebas/utilidades.jsx'
import PaginaCambiarContrasena from './PaginaCambiarContrasena.jsx'
import { validarCambio } from './cuenta.js'

function renderizar() {
  return renderizarConSesion(<PaginaCambiarContrasena />, {
    usuario: RECEPCION,
    ruta: '/cuenta/contrasena',
  })
}

async function rellenar(usuario, { actual, nueva, repetida }) {
  await usuario.type(screen.getByLabelText('Contraseña actual'), actual)
  await usuario.type(screen.getByLabelText('Contraseña nueva'), nueva)
  await usuario.type(screen.getByLabelText('Repite la contraseña nueva'), repetida)
}

describe('validarCambio', () => {
  it('exige la actual, ocho caracteres, que cambie y que la repetida coincida', () => {
    expect(
      validarCambio({ actual: '', nueva: 'corta', repetida: 'otra' })
    ).toEqual({
      actual: 'Escribe tu contraseña actual.',
      nueva: 'Debe tener al menos 8 caracteres.',
      repetida: 'No coincide con la nueva.',
    })
    expect(
      validarCambio({ actual: 'la-misma-1', nueva: 'la-misma-1', repetida: 'la-misma-1' })
    ).toEqual({ nueva: 'Tiene que ser distinta de la actual.' })
    expect(
      validarCambio({ actual: 'vieja-123', nueva: 'nueva-1234', repetida: 'nueva-1234' })
    ).toEqual({})
  })
})

describe('PaginaCambiarContrasena', () => {
  it('muestra la cuenta, los tres campos y el enlace de vuelta', () => {
    simularApi([])

    renderizar()

    expect(
      screen.getByRole('heading', { name: 'Cambiar contraseña' })
    ).toBeInTheDocument()
    expect(screen.getByText(/Cuenta rvargas/)).toBeInTheDocument()
    expect(screen.getByLabelText('Contraseña actual')).toHaveAttribute(
      'type',
      'password'
    )
    expect(screen.getByLabelText('Contraseña nueva')).toBeInTheDocument()
    expect(screen.getByLabelText('Repite la contraseña nueva')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: /Inicio/ })).toHaveAttribute('href', '/')
  })

  it('no envía nada mientras la validación en pantalla falle', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi([])

    renderizar()
    await rellenar(usuario, { actual: 'vieja-123', nueva: 'corta', repetida: 'otra' })
    await usuario.click(screen.getByRole('button', { name: 'Cambiar contraseña' }))

    expect(screen.getByText('Debe tener al menos 8 caracteres.')).toBeInTheDocument()
    expect(screen.getByText('No coincide con la nueva.')).toBeInTheDocument()
    expect(screen.getByLabelText('Contraseña nueva')).toHaveAttribute(
      'aria-invalid',
      'true'
    )
    expect(llamadas).toHaveLength(0)
  })

  it('envía la actual y la nueva, confirma y vacía el formulario', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi([
      { metodo: 'PUT', ruta: '/api/cuenta/contrasena', estado: 204 },
    ])

    renderizar()
    await rellenar(usuario, {
      actual: 'vieja-123',
      nueva: 'nueva-1234',
      repetida: 'nueva-1234',
    })
    await usuario.click(screen.getByRole('button', { name: 'Cambiar contraseña' }))

    expect(await screen.findByRole('status')).toHaveTextContent(
      'Contraseña cambiada. Úsala la próxima vez que entres.'
    )
    expect(llamadas).toHaveLength(1)
    expect(llamadas[0]).toMatchObject({
      metodo: 'PUT',
      ruta: '/api/cuenta/contrasena',
      cuerpo: { contrasenaActual: 'vieja-123', contrasenaNueva: 'nueva-1234' },
    })
    expect(screen.getByLabelText('Contraseña actual')).toHaveValue('')
    expect(screen.getByLabelText('Contraseña nueva')).toHaveValue('')
  })

  it('traduce la contraseña actual incorrecta y conserva lo escrito', async () => {
    const usuario = userEvent.setup()
    simularApi([
      {
        metodo: 'PUT',
        ruta: '/api/cuenta/contrasena',
        ...errorApi(400, 'contrasena_actual_incorrecta', 'x'),
      },
    ])

    renderizar()
    await rellenar(usuario, {
      actual: 'equivocada-1',
      nueva: 'nueva-1234',
      repetida: 'nueva-1234',
    })
    await usuario.click(screen.getByRole('button', { name: 'Cambiar contraseña' }))

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'La contraseña actual no es correcta. Vuelve a escribirla.'
    )
    expect(screen.getByLabelText('Contraseña nueva')).toHaveValue('nueva-1234')
    expect(screen.queryByRole('status')).not.toBeInTheDocument()
  })

  it('traduce el resto de errores del backend, como la nueva igual a la actual', async () => {
    const usuario = userEvent.setup()
    simularApi([
      {
        metodo: 'PUT',
        ruta: '/api/cuenta/contrasena',
        ...errorApi(400, 'contrasena_sin_cambio', 'x'),
      },
    ])

    renderizar()
    // En pantalla se compara con la actual escrita; el backend compara con la
    // guardada, que puede no ser la que la persona cree tener.
    await rellenar(usuario, {
      actual: 'vieja-123',
      nueva: 'nueva-1234',
      repetida: 'nueva-1234',
    })
    await usuario.click(screen.getByRole('button', { name: 'Cambiar contraseña' }))

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'La contraseña nueva tiene que ser distinta de la actual.'
    )
  })
})
