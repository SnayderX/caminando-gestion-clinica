import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'
import {
  ADMINISTRADOR,
  errorApi,
  renderizarConSesion,
  simularApi,
} from '../../pruebas/utilidades.jsx'
import PaginaRegistrarSede from './PaginaRegistrarSede.jsx'

const SEDES = [
  { id: 1, codigo: 'AM', nombre: 'América', activa: true },
  { id: 3, codigo: 'LA', nombre: 'Larco', activa: true },
]

/** El formulario carga las sedes existentes para elegir con cual comparte pacientes. */
const LISTA_SEDES = { ruta: '/api/sedes', cuerpo: SEDES }

function renderizar() {
  return renderizarConSesion(<PaginaRegistrarSede />, {
    usuario: ADMINISTRADOR,
    ruta: '/sedes/nueva',
  })
}

describe('PaginaRegistrarSede', () => {
  it('registra la sede con el codigo en mayusculas, nulos en lo vacio y abre su ficha', async () => {
    const { llamadas } = simularApi([
      LISTA_SEDES,
      {
        metodo: 'POST',
        ruta: '/api/sedes',
        estado: 201,
        cuerpo: { id: 7, codigo: 'TR', nombre: 'Trujillo', activa: true },
      },
    ])
    const usuario = userEvent.setup()

    renderizar()
    expect(
      screen.getByText('De 2 a 5 letras o números, como AM o KI.')
    ).toBeInTheDocument()

    await usuario.type(screen.getByLabelText('Código'), 'tr')
    await usuario.type(screen.getByLabelText('Nombre'), ' Trujillo ')
    await usuario.type(screen.getByLabelText('Teléfono'), '044 200 300')
    await usuario.click(screen.getByRole('button', { name: 'Registrar sede' }))

    await waitFor(() =>
      expect(screen.getByTestId('ubicacion')).toHaveTextContent('/sedes/7')
    )
    const envio = llamadas.find((llamada) => llamada.metodo === 'POST')
    expect(envio.cuerpo).toEqual({
      codigo: 'TR',
      nombre: 'Trujillo',
      direccion: null,
      telefono: '044 200 300',
      idSedeQueComparte: null,
    })
  })

  it('elige con que sede compartira pacientes (ADR-127)', async () => {
    const { llamadas } = simularApi([
      LISTA_SEDES,
      {
        metodo: 'POST',
        ruta: '/api/sedes',
        estado: 201,
        cuerpo: { id: 8, codigo: 'SN', nombre: 'San Andrés', activa: true },
      },
    ])
    const usuario = userEvent.setup()

    renderizar()
    const selector = screen.getByLabelText('Comparte pacientes con')
    expect(selector).toHaveValue('')
    expect(
      screen.getByRole('option', { name: 'Ninguna: sus pacientes solo los ve esta sede' })
    ).toBeInTheDocument()
    expect(await screen.findByRole('option', { name: 'Larco' })).toBeInTheDocument()

    await usuario.type(screen.getByLabelText('Código'), 'SN')
    await usuario.type(screen.getByLabelText('Nombre'), 'San Andrés')
    await usuario.selectOptions(selector, 'Larco')
    await usuario.click(screen.getByRole('button', { name: 'Registrar sede' }))

    await waitFor(() =>
      expect(screen.getByTestId('ubicacion')).toHaveTextContent('/sedes/8')
    )
    const envio = llamadas.find((llamada) => llamada.metodo === 'POST')
    expect(envio.cuerpo.idSedeQueComparte).toBe(3)
  })

  it('valida el codigo y el nombre antes de enviar nada', async () => {
    const { llamadas } = simularApi([LISTA_SEDES])
    const usuario = userEvent.setup()

    renderizar()
    await usuario.type(screen.getByLabelText('Código'), 'a m')
    await usuario.click(screen.getByRole('button', { name: 'Registrar sede' }))

    expect(
      screen.getByText('Solo admite letras y números, sin espacios.')
    ).toBeInTheDocument()
    expect(screen.getByText('Escribe el nombre de la sede.')).toBeInTheDocument()
    expect(llamadas.filter((llamada) => llamada.metodo === 'POST')).toHaveLength(0)

    // Corregir el campo quita su aviso al instante.
    await usuario.type(screen.getByLabelText('Nombre'), 'K')
    expect(
      screen.queryByText('Escribe el nombre de la sede.')
    ).not.toBeInTheDocument()
  })

  it('pone el codigo duplicado junto al campo y en la alerta', async () => {
    simularApi([
      LISTA_SEDES,
      {
        metodo: 'POST',
        ruta: '/api/sedes',
        ...errorApi(409, 'sede_codigo_duplicado', 'Ya existe.'),
      },
    ])
    const usuario = userEvent.setup()

    renderizar()
    await usuario.type(screen.getByLabelText('Código'), 'AM')
    await usuario.type(screen.getByLabelText('Nombre'), 'América otra vez')
    await usuario.click(screen.getByRole('button', { name: 'Registrar sede' }))

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Ya existe otra sede con ese código.'
    )
    expect(screen.getAllByText('Ya existe otra sede con ese código.')).toHaveLength(2)
    expect(screen.getByTestId('ubicacion')).toHaveTextContent('/sedes/nueva')
  })

  it('enlaza a la vuelta al listado', () => {
    simularApi([LISTA_SEDES])

    renderizar()

    expect(screen.getByRole('link', { name: /Sedes/ })).toHaveAttribute(
      'href',
      '/sedes'
    )
    expect(screen.getByRole('link', { name: 'Cancelar' })).toHaveAttribute(
      'href',
      '/sedes'
    )
  })
})
