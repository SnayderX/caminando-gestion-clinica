import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'
import {
  ADMINISTRADOR,
  JEFE_AREA,
  errorApi,
  renderizarConSesion,
  simularApi,
} from '../../pruebas/utilidades.jsx'
import PaginaParametros from './PaginaParametros.jsx'

const INICIALES = {
  umbralInasistencias: 3,
  mesesInasistencias: 6,
  diasAvisoCuota: 3,
  actualizadoPor: null,
  actualizadoEn: null,
}

const CAMBIADOS = {
  umbralInasistencias: 2,
  mesesInasistencias: 12,
  diasAvisoCuota: 3,
  actualizadoPor: 'Ana Admin',
  actualizadoEn: '2026-09-13T15:30:00Z',
}

function renderizar(usuario = ADMINISTRADOR) {
  return renderizarConSesion(<PaginaParametros />, {
    usuario,
    ruta: '/parametros',
  })
}

describe('PaginaParametros', () => {
  it('carga los valores vigentes, redacta la regla y dice que nadie los ha tocado', async () => {
    simularApi([{ ruta: '/api/parametros', cuerpo: INICIALES }])

    renderizar()

    expect(screen.getByText('Cargando los parámetros…')).toBeInTheDocument()
    expect(await screen.findByLabelText('Inasistencias')).toHaveValue(3)
    expect(screen.getByLabelText('Meses hacia atrás')).toHaveValue(6)
    // Dias de aviso de una cuota por vencer (ADR-125).
    expect(screen.getByLabelText('Días de aviso')).toHaveValue(3)
    expect(
      screen.getByText(
        'Un paciente con 3 inasistencias o más en los últimos 6 meses aparece como recurrente.'
      )
    ).toBeInTheDocument()
    expect(
      screen.getByText('Valores iniciales; nadie los ha modificado todavía.')
    ).toBeInTheDocument()
  })

  it('el Jefe de área los consulta sin poder cambiarlos: valen para todas las sedes (ADR-123)', async () => {
    simularApi([{ ruta: '/api/parametros', cuerpo: INICIALES }])

    renderizar(JEFE_AREA)

    expect(await screen.findByLabelText('Inasistencias')).toBeDisabled()
    expect(screen.getByLabelText('Meses hacia atrás')).toBeDisabled()
    expect(screen.queryByRole('button', { name: 'Guardar cambios' })).not.toBeInTheDocument()
  })

  it('muestra quien y cuando los cambio por ultima vez', async () => {
    simularApi([{ ruta: '/api/parametros', cuerpo: CAMBIADOS }])

    renderizar()

    expect(await screen.findByLabelText('Inasistencias')).toHaveValue(2)
    expect(
      screen.getByText(/Última modificación por Ana Admin ·/)
    ).toBeInTheDocument()
  })

  it('guarda los dos valores como enteros y confirma sin recargar', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi([
      { ruta: '/api/parametros', cuerpo: INICIALES },
      { metodo: 'PUT', ruta: '/api/parametros', cuerpo: CAMBIADOS },
    ])

    renderizar()
    const umbral = await screen.findByLabelText('Inasistencias')
    await usuario.clear(umbral)
    await usuario.type(umbral, '2')
    const meses = screen.getByLabelText('Meses hacia atrás')
    await usuario.clear(meses)
    await usuario.type(meses, '12')
    expect(
      screen.getByText(
        'Un paciente con 2 inasistencias o más en los últimos 12 meses aparece como recurrente.'
      )
    ).toBeInTheDocument()

    await usuario.click(screen.getByRole('button', { name: 'Guardar cambios' }))

    expect(await screen.findByRole('status')).toHaveTextContent('Cambios guardados.')
    const envio = llamadas.find((llamada) => llamada.metodo === 'PUT')
    expect(envio.cuerpo).toEqual({ umbralInasistencias: 2, mesesInasistencias: 12, diasAvisoCuota: 3 })
    expect(
      screen.getByText(/Última modificación por Ana Admin ·/)
    ).toBeInTheDocument()
    // Una sola lectura: lo guardado vuelve en la respuesta del PUT.
    expect(llamadas.filter((llamada) => llamada.metodo === 'GET')).toHaveLength(1)
  })

  it('valida en pantalla antes de enviar y limpia el error al corregir', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi([{ ruta: '/api/parametros', cuerpo: INICIALES }])

    renderizar()
    const umbral = await screen.findByLabelText('Inasistencias')
    await usuario.clear(umbral)
    await usuario.type(umbral, '0')
    await usuario.click(screen.getByRole('button', { name: 'Guardar cambios' }))

    expect(
      screen.getByText('Indica un número entero entre 1 y 50.')
    ).toBeInTheDocument()
    expect(umbral).toHaveAttribute('aria-invalid', 'true')
    expect(llamadas.filter((llamada) => llamada.metodo === 'PUT')).toHaveLength(0)

    await usuario.clear(umbral)
    await usuario.type(umbral, '4')
    expect(
      screen.queryByText('Indica un número entero entre 1 y 50.')
    ).not.toBeInTheDocument()
  })

  it('traduce el error del backend al guardar', async () => {
    const usuario = userEvent.setup()
    simularApi([
      { ruta: '/api/parametros', cuerpo: INICIALES },
      {
        metodo: 'PUT',
        ruta: '/api/parametros',
        ...errorApi(400, 'parametro_invalido', 'Fuera de rango.'),
      },
    ])

    renderizar()
    await screen.findByLabelText('Inasistencias')
    await usuario.click(screen.getByRole('button', { name: 'Guardar cambios' }))

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Alguno de los valores está fuera del rango admitido. Revisa los campos.'
    )
    expect(screen.queryByRole('status')).not.toBeInTheDocument()
  })

  it('traduce el error de carga a un aviso legible', async () => {
    simularApi([
      {
        ruta: '/api/parametros',
        ...errorApi(403, 'acceso_denegado', 'Sin permisos.'),
      },
    ])

    renderizar()

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Tu usuario no tiene permisos para esta operación.'
    )
    await waitFor(() =>
      expect(screen.queryByText('Cargando los parámetros…')).not.toBeInTheDocument()
    )
    expect(screen.queryByRole('button', { name: 'Guardar cambios' })).not.toBeInTheDocument()
  })
})
