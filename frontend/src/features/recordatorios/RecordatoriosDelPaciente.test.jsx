import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'
import { CAJA, RECEPCION, renderizarConSesion, simularApi } from '../../pruebas/utilidades.jsx'
import { hoyLocal } from '../citas/citas.js'
import RecordatoriosDelPaciente from './RecordatoriosDelPaciente.jsx'

const NOTA = {
  id: 4,
  fecha: '2026-10-09',
  texto: 'Llamar por la cuota',
  creadoPor: 'Rocío',
  creadoEn: '2026-10-08T15:00:00Z',
  hechoPor: null,
  hechoEn: null,
}

function renderizar(usuario = RECEPCION) {
  return renderizarConSesion(<RecordatoriosDelPaciente idPaciente={5} usuario={usuario} token="t" />, {
    usuario,
    ruta: '/pacientes/5',
  })
}

describe('RecordatoriosDelPaciente', () => {
  it('añade un recordatorio con fecha y texto', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi([
      { ruta: '/api/pacientes/5/recordatorios', cuerpo: [] },
      { metodo: 'POST', ruta: '/api/pacientes/5/recordatorios', cuerpo: NOTA },
    ])
    renderizar()
    expect(await screen.findByText('Sin recordatorios.')).toBeInTheDocument()
    expect(screen.getByLabelText('Fecha')).toHaveValue(hoyLocal())
    await usuario.type(screen.getByLabelText('Recordatorio'), '  Llamar por la cuota ')
    await usuario.click(screen.getByRole('button', { name: 'Añadir recordatorio' }))

    expect(await screen.findByText(/Llamar por la cuota/)).toBeInTheDocument()
    expect(llamadas.find((l) => l.metodo === 'POST').cuerpo).toEqual({
      fecha: hoyLocal(),
      texto: 'Llamar por la cuota',
    })
  })

  it('marca un recordatorio como hecho', async () => {
    const usuario = userEvent.setup()
    simularApi([
      { ruta: '/api/pacientes/5/recordatorios', cuerpo: [NOTA] },
      {
        metodo: 'PUT',
        ruta: '/api/recordatorios/4/hecho',
        cuerpo: { ...NOTA, hechoPor: 'Rocío', hechoEn: '2026-10-09T16:00:00Z' },
      },
    ])
    renderizar()
    await usuario.click(await screen.findByRole('button', { name: 'Marcar como hecho' }))
    await waitFor(() => expect(screen.queryByRole('button', { name: 'Marcar como hecho' })).not.toBeInTheDocument())
    expect(screen.getByText(/hecho por Rocío/)).toBeInTheDocument()
  })

  it('Caja los ve sin añadir ni marcar', async () => {
    simularApi([{ ruta: '/api/pacientes/5/recordatorios', cuerpo: [NOTA] }])
    renderizar(CAJA)
    await screen.findByText(/Llamar por la cuota/)
    expect(screen.queryByRole('button', { name: 'Añadir recordatorio' })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Marcar como hecho' })).not.toBeInTheDocument()
  })
})
