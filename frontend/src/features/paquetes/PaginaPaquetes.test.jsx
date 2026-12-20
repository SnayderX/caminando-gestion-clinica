import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'
import { ADMINISTRADOR, JEFE_AREA, errorApi, renderizarConSesion, simularApi } from '../../pruebas/utilidades.jsx'
import PaginaPaquetes from './PaginaPaquetes.jsx'

const QUIROPODIA = { id: 9, nombre: 'Quiropodia', especialidades: [], insumos: [], activo: true }
const PAQUETE = {
  id: 3,
  nombre: 'Quiropodia x10',
  procedimientos: [{ procedimiento: { id: 9, nombre: 'Quiropodia' }, sesiones: 10, sesionesUsadas: null }],
  sesiones: 10,
  precio: 500,
  numeroCuotas: 4,
  activo: true,
}

function renderizar(usuario = ADMINISTRADOR) {
  return renderizarConSesion(<PaginaPaquetes />, { usuario, ruta: '/paquetes' })
}

describe('PaginaPaquetes', () => {
  it('lista el catalogo con sesiones, precio y cuotas', async () => {
    simularApi([{ ruta: '/api/paquetes', cuerpo: [PAQUETE] }])
    renderizar()
    const fila = (await screen.findByText('Quiropodia x10')).closest('tr')
    expect(fila).toHaveTextContent('10 de Quiropodia')
    expect(fila).toHaveTextContent('4 de S/ 125.00')
    expect(fila).toHaveTextContent('Activo')
  })

  it('el Administrador crea un paquete con el cuerpo exacto', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi([
      { ruta: '/api/paquetes', cuerpo: [] },
      { ruta: '/api/procedimientos', cuerpo: [QUIROPODIA] },
      { metodo: 'POST', ruta: '/api/paquetes', cuerpo: PAQUETE },
    ])
    renderizar()
    await usuario.click(await screen.findByRole('button', { name: /Nuevo paquete/ }))
    const formulario = screen.getByRole('heading', { name: 'Nuevo paquete' }).closest('form')
    await usuario.type(within(formulario).getByLabelText('Nombre'), 'Quiropodia x10')
    await usuario.selectOptions(await within(formulario).findByLabelText('Procedimiento 1'), '9')
    await usuario.type(within(formulario).getByLabelText('Sesiones del procedimiento 1'), '10')
    await usuario.type(within(formulario).getByLabelText('Precio total (S/)'), '500')
    await usuario.clear(within(formulario).getByLabelText('Número de cuotas'))
    await usuario.type(within(formulario).getByLabelText('Número de cuotas'), '4')
    await usuario.click(within(formulario).getByRole('button', { name: 'Guardar paquete' }))

    await waitFor(() => expect(llamadas.some((l) => l.metodo === 'POST')).toBe(true))
    expect(llamadas.find((l) => l.metodo === 'POST').cuerpo).toEqual({
      nombre: 'Quiropodia x10',
      procedimientos: [{ idProcedimiento: 9, sesiones: 10 }],
      precio: 500,
      numeroCuotas: 4,
      activo: true,
    })
  })

  // Paquetes con varios procedimientos (decision del 2026-12-10).
  it('un paquete lleva varios procedimientos, cada uno con sus sesiones', async () => {
    const usuario = userEvent.setup()
    const CURACION = { ...QUIROPODIA, id: 11, nombre: 'Curación' }
    const { llamadas } = simularApi([
      { ruta: '/api/paquetes', cuerpo: [] },
      { ruta: '/api/procedimientos', cuerpo: [QUIROPODIA, CURACION] },
      { metodo: 'POST', ruta: '/api/paquetes', cuerpo: PAQUETE },
    ])
    renderizar()
    await usuario.click(await screen.findByRole('button', { name: /Nuevo paquete/ }))
    const formulario = screen.getByRole('heading', { name: 'Nuevo paquete' }).closest('form')
    await usuario.type(within(formulario).getByLabelText('Nombre'), 'Mixto')
    await usuario.selectOptions(await within(formulario).findByLabelText('Procedimiento 1'), '9')
    await usuario.type(within(formulario).getByLabelText('Sesiones del procedimiento 1'), '4')
    await usuario.click(within(formulario).getByRole('button', { name: 'Añadir procedimiento' }))
    await usuario.selectOptions(within(formulario).getByLabelText('Procedimiento 2'), '9')
    await usuario.type(within(formulario).getByLabelText('Sesiones del procedimiento 2'), '2')
    await usuario.type(within(formulario).getByLabelText('Precio total (S/)'), '300')
    expect(within(formulario).getByText(/Total: 6 sesiones/)).toBeInTheDocument()

    await usuario.click(within(formulario).getByRole('button', { name: 'Guardar paquete' }))
    expect(within(formulario).getByText(/va una sola vez/)).toBeInTheDocument()

    await usuario.selectOptions(within(formulario).getByLabelText('Procedimiento 2'), '11')
    await usuario.click(within(formulario).getByRole('button', { name: 'Guardar paquete' }))
    await waitFor(() => expect(llamadas.some((l) => l.metodo === 'POST')).toBe(true))
    expect(llamadas.find((l) => l.metodo === 'POST').cuerpo.procedimientos).toEqual([
      { idProcedimiento: 9, sesiones: 4 },
      { idProcedimiento: 11, sesiones: 2 },
    ])
  })

  it('marca el nombre duplicado en su campo', async () => {
    const usuario = userEvent.setup()
    simularApi([
      { ruta: '/api/paquetes', cuerpo: [PAQUETE] },
      { ruta: '/api/procedimientos', cuerpo: [QUIROPODIA] },
      { metodo: 'PUT', ruta: '/api/paquetes/3', ...errorApi(409, 'paquete_duplicado', 'x') },
    ])
    renderizar()
    await usuario.click(await screen.findByRole('button', { name: 'Quiropodia x10' }))
    await usuario.click(screen.getByRole('button', { name: 'Guardar paquete' }))
    expect(await screen.findByRole('alert')).toHaveTextContent('Ya existe un paquete con ese nombre.')
  })

  it('el Jefe de área lo consulta sin editar', async () => {
    simularApi([{ ruta: '/api/paquetes', cuerpo: [PAQUETE] }])
    renderizar(JEFE_AREA)
    await screen.findByText('Quiropodia x10')
    expect(screen.queryByRole('button', { name: /Nuevo paquete/ })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Quiropodia x10' })).not.toBeInTheDocument()
  })
})
