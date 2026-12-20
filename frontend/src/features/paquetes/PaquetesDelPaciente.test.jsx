import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'
import { CAJA, RECEPCION, errorApi, renderizarConSesion, simularApi } from '../../pruebas/utilidades.jsx'
import { hoyLocal } from '../citas/citas.js'
import PaquetesDelPaciente from './PaquetesDelPaciente.jsx'
import { vencimientosPropuestos } from './datosPaquete.js'

const AMERICA = { id: 1, codigo: 'AM', nombre: 'América', activa: true }

const CATALOGO = [
  {
    id: 3,
    nombre: 'Quiropodia x2',
    procedimientos: [{ procedimiento: { id: 9, nombre: 'Quiropodia' }, sesiones: 2, sesionesUsadas: null }],
    sesiones: 2,
    precio: 100,
    numeroCuotas: 3,
    activo: true,
  },
]

function cuota(numero, estado, pago = null) {
  return { numero, importe: 50, venceEl: '2026-10-20', estado, pago }
}

const PAQUETE = {
  id: 7,
  nombre: 'Quiropodia x2',
  procedimientos: [{ procedimiento: { id: 9, nombre: 'Quiropodia' }, sesiones: 2, sesionesUsadas: 1 }],
  sede: AMERICA,
  sesiones: 2,
  sesionesUsadas: 1,
  precio: 100,
  estado: 'ACTIVO',
  asignadoPor: 'Rocío',
  asignadoEn: '2026-10-01T15:00:00Z',
  cuotasPagadas: 1,
  cuotasPendientes: 1,
  saldoPendiente: 50,
  cuotas: [
    cuota(1, 'PAGADA', { monto: 50, metodo: 'YAPE', estado: 'REGISTRADO' }),
    cuota(2, 'VENCIDA'),
  ],
  sesionesDetalle: [{ numero: 1, idCita: 40, fecha: '2026-10-05T15:00:00Z', sede: 'América', procedimiento: 'Quiropodia' }],
}

function renderizar(usuario = RECEPCION) {
  return renderizarConSesion(<PaquetesDelPaciente idPaciente={5} usuario={usuario} token="t" />, {
    usuario,
    ruta: '/pacientes/5?tab=paquetes',
  })
}

describe('PaquetesDelPaciente', () => {
  it('muestra sesiones usadas, cuotas pagadas y pendientes con su estado', async () => {
    simularApi([{ ruta: '/api/pacientes/5/paquetes', cuerpo: [PAQUETE] }])
    renderizar()
    const paquete = await screen.findByRole('article', { name: 'Paquete Quiropodia x2' })
    expect(paquete).toHaveTextContent('1 de 2 sesiones de Quiropodia')
    expect(paquete).toHaveTextContent('1 de 2 cuotas pagadas · debe S/ 50.00')
    expect(within(paquete).getByText('Vencida')).toBeInTheDocument()
    expect(within(paquete).getByText('Pagada')).toBeInTheDocument()
    expect(within(paquete).getByRole('link', { name: /Sesión 1/ })).toHaveAttribute('href', '/citas/40')
  })

  it('cobra una cuota con el cuerpo exacto y reemplaza el paquete', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi([
      { ruta: '/api/pacientes/5/paquetes', cuerpo: [PAQUETE] },
      {
        metodo: 'POST',
        ruta: '/api/paquetes-paciente/7/cuotas/2/pago',
        cuerpo: {
          ...PAQUETE,
          cuotasPagadas: 2,
          cuotasPendientes: 0,
          saldoPendiente: 0,
          cuotas: [PAQUETE.cuotas[0], cuota(2, 'PAGADA', { monto: 50, metodo: 'EFECTIVO', estado: 'REGISTRADO' })],
        },
      },
    ])
    renderizar()
    await usuario.click(await screen.findByRole('button', { name: 'Cobrar cuota 2' }))
    await usuario.click(screen.getByRole('button', { name: 'Registrar cobro' }))

    await waitFor(() =>
      expect(screen.getByRole('article', { name: 'Paquete Quiropodia x2' })).toHaveTextContent('2 de 2 cuotas pagadas')
    )
    expect(llamadas.find((l) => l.metodo === 'POST').cuerpo).toEqual({
      metodoPago: 'EFECTIVO',
      descuento: null,
      motivoDescuento: null,
    })
  })

  it('traduce el rechazo del backend al cobrar', async () => {
    const usuario = userEvent.setup()
    simularApi([
      { ruta: '/api/pacientes/5/paquetes', cuerpo: [PAQUETE] },
      { metodo: 'POST', ruta: '/api/paquetes-paciente/7/cuotas/2/pago', ...errorApi(409, 'cuota_ya_pagada', 'x') },
    ])
    renderizar()
    await usuario.click(await screen.findByRole('button', { name: 'Cobrar cuota 2' }))
    await usuario.click(screen.getByRole('button', { name: 'Registrar cobro' }))
    expect(await screen.findByRole('alert')).toHaveTextContent('La cuota ya tiene un pago vigente.')
  })

  it('asigna un paquete con vencimientos propuestos mensuales y editables', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi([
      { ruta: '/api/pacientes/5/paquetes', cuerpo: [] },
      { ruta: '/api/paquetes', cuerpo: CATALOGO },
      { metodo: 'POST', ruta: '/api/pacientes/5/paquetes', cuerpo: PAQUETE },
    ])
    renderizar()
    await usuario.click(await screen.findByRole('button', { name: /Asignar paquete/ }))
    await usuario.selectOptions(await screen.findByLabelText('Paquete'), '3')
    // Una sola sede: ya viene elegida.
    expect(screen.getByLabelText('Sede que lo vende')).toHaveValue('1')
    const propuestas = vencimientosPropuestos(hoyLocal(), 3)
    expect(screen.getByLabelText('Cuota 1 · S/ 33.33')).toHaveValue(propuestas[0])
    expect(screen.getByLabelText('Cuota 3 · S/ 33.34')).toHaveValue(propuestas[2])
    await usuario.clear(screen.getByLabelText('Cuota 2 · S/ 33.33'))
    await usuario.type(screen.getByLabelText('Cuota 2 · S/ 33.33'), '2030-01-15')
    await usuario.click(screen.getAllByRole('button', { name: 'Asignar paquete' }).at(-1))

    await waitFor(() => expect(llamadas.some((l) => l.metodo === 'POST')).toBe(true))
    expect(llamadas.find((l) => l.metodo === 'POST').cuerpo).toEqual({
      idPaquete: 3,
      idSede: 1,
      vencimientos: [propuestas[0], '2030-01-15', propuestas[2]],
    })
    expect(await screen.findByRole('article', { name: 'Paquete Quiropodia x2' })).toBeInTheDocument()
  })

  it('abandonar pide motivo', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi([
      { ruta: '/api/pacientes/5/paquetes', cuerpo: [PAQUETE] },
      {
        metodo: 'PUT',
        ruta: '/api/paquetes-paciente/7/abandonar',
        cuerpo: { ...PAQUETE, estado: 'ABANDONADO', motivoAbandono: 'Se mudó', abandonadoPor: 'Rocío', abandonadoEn: '2026-10-09T15:00:00Z' },
      },
    ])
    renderizar()
    await usuario.click(await screen.findByRole('button', { name: 'Marcar como abandonado' }))
    const enviar = screen.getAllByRole('button', { name: 'Marcar como abandonado' }).at(-1)
    await usuario.click(enviar)
    expect(screen.getByText('Indica por qué el paciente deja el paquete.')).toBeInTheDocument()
    await usuario.type(screen.getByLabelText('Motivo del abandono'), 'Se mudó')
    await usuario.click(enviar)

    expect(await screen.findByText('Abandonado')).toBeInTheDocument()
    expect(llamadas.find((l) => l.metodo === 'PUT').cuerpo).toEqual({ motivo: 'Se mudó' })
  })

  it('Caja lo consulta sin cobrar ni asignar', async () => {
    simularApi([{ ruta: '/api/pacientes/5/paquetes', cuerpo: [PAQUETE] }])
    renderizar(CAJA)
    await screen.findByRole('article', { name: 'Paquete Quiropodia x2' })
    expect(screen.queryByRole('button', { name: /Cobrar cuota/ })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /Asignar paquete/ })).not.toBeInTheDocument()
  })

  it('no cobra los paquetes de una sede ajena', async () => {
    simularApi([
      { ruta: '/api/pacientes/5/paquetes', cuerpo: [{ ...PAQUETE, sede: { id: 2, codigo: 'KI', nombre: 'Kids' } }] },
    ])
    renderizar()
    await screen.findByRole('article', { name: 'Paquete Quiropodia x2' })
    expect(screen.queryByRole('button', { name: /Cobrar cuota/ })).not.toBeInTheDocument()
  })
})
