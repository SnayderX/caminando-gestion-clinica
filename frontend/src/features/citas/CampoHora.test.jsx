import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { useState } from 'react'
import { describe, expect, it, vi } from 'vitest'
import CampoHora from './CampoHora.jsx'
import { interpretarHora } from './citas.js'

const DIA = '2031-03-10'

function cita(id, inicio, fin, extra = {}) {
  return {
    id,
    estado: 'PENDIENTE',
    confirmacion: 'CONFIRMADO',
    fechaHoraInicio: new Date(`${DIA}T${inicio}:00`).toISOString(),
    fechaHoraFin: new Date(`${DIA}T${fin}:00`).toISOString(),
    ...extra,
  }
}

function ConEstado({ inicial = '', citas = [], alCambiar = () => {} }) {
  const [hora, setHora] = useState(inicial)
  return (
    <>
      <label htmlFor="hora">Hora de inicio</label>
      <CampoHora
        id="hora"
        valor={hora}
        citas={citas}
        duracion="30"
        alCambiar={(nueva) => {
          setHora(nueva)
          alCambiar(nueva)
        }}
      />
      <button type="button" onClick={() => setHora('16:00')}>
        Desde fuera
      </button>
    </>
  )
}

describe('interpretarHora', () => {
  it.each([
    ['10:30', '10:30'],
    ['9:05', '09:05'],
    ['10.30', '10:30'],
    ['10h30', '10:30'],
    ['1030', '10:30'],
    ['930', '09:30'],
    ['9', '09:00'],
    ['9:3', '09:30'],
    ['3 pm', '15:00'],
    ['3:30 p.m.', '15:30'],
    ['12 pm', '12:00'],
    ['12 am', '00:00'],
    [' 08:15 ', '08:15'],
  ])('«%s» es %s', (texto, hora) => {
    expect(interpretarHora(texto)).toBe(hora)
  })

  it.each(['', '25:00', '10:75', '13 pm', 'diez', '12345', '10:30:00'])('«%s» no se entiende', (texto) => {
    expect(interpretarHora(texto)).toBeNull()
  })
})

describe('CampoHora', () => {
  it('lo escrito se ordena al salir del campo', async () => {
    const usuario = userEvent.setup()
    const alCambiar = vi.fn()
    render(<ConEstado alCambiar={alCambiar} />)

    await usuario.type(screen.getByLabelText('Hora de inicio'), '930')
    await usuario.tab()

    expect(alCambiar).toHaveBeenLastCalledWith('09:30')
    expect(screen.getByLabelText('Hora de inicio')).toHaveValue('9:30')
    expect(screen.getByLabelText('a. m. o p. m.')).toHaveValue('am')
  })

  it('Intro aplica la hora sin enviar el formulario', async () => {
    const usuario = userEvent.setup()
    const alEnviar = vi.fn((evento) => evento.preventDefault())
    render(
      <form onSubmit={alEnviar}>
        <ConEstado />
      </form>
    )

    await usuario.type(screen.getByLabelText('Hora de inicio'), '3 pm{Enter}')

    expect(screen.getByLabelText('Hora de inicio')).toHaveValue('3:00')
    expect(screen.getByLabelText('a. m. o p. m.')).toHaveValue('pm')
    expect(alEnviar).not.toHaveBeenCalled()
  })

  it('lo que no se entiende se queda escrito con su aviso, sin cambiar la hora', async () => {
    const usuario = userEvent.setup()
    const alCambiar = vi.fn()
    render(<ConEstado inicial="10:00" alCambiar={alCambiar} />)

    const campo = screen.getByLabelText('Hora de inicio')
    await usuario.clear(campo)
    await usuario.type(campo, '25')
    await usuario.tab()

    expect(campo).toHaveValue('25')
    expect(campo).toHaveAttribute('aria-invalid', 'true')
    expect(screen.getByText(/No se entiende esa hora/)).toBeInTheDocument()
    expect(alCambiar).not.toHaveBeenCalledWith(expect.stringMatching(/^25/))
  })

  it('si la hora cambia desde fuera, el campo la muestra', async () => {
    const usuario = userEvent.setup()
    render(<ConEstado inicial="10:00" />)

    await usuario.type(screen.getByLabelText('Hora de inicio'), 'x')
    await usuario.click(screen.getByRole('button', { name: 'Desde fuera' }))

    expect(screen.getByLabelText('Hora de inicio')).toHaveValue('4:00')
    expect(screen.getByLabelText('a. m. o p. m.')).toHaveValue('pm')
  })

  it('la lista empieza en la hora puesta, cada cuarto de hora, y marca lo ocupado y lo anotado', async () => {
    const usuario = userEvent.setup()
    const alCambiar = vi.fn()
    render(
      <ConEstado
        inicial="09:30"
        alCambiar={alCambiar}
        citas={[
          cita(1, '10:00', '11:00'),
          cita(2, '12:00', '12:30', { estado: 'NO_ASISTIO' }),
          cita(3, '14:00', '15:00', { estado: 'CANCELADO' }),
        ]}
      />
    )

    await usuario.click(screen.getByRole('button', { name: 'Horas' }))
    const opciones = within(screen.getByRole('listbox')).getAllByRole('option')
    expect(opciones[0]).toHaveTextContent('9:30 a. m.')
    expect(opciones[0]).toHaveAttribute('aria-selected', 'true')
    expect(screen.queryByRole('option', { name: /^9:15 a\. m\./ })).not.toBeInTheDocument()
    // Con 30 min, a las 09:45 ya cae sobre la de las 10:00.
    expect(screen.getByRole('option', { name: '9:45 a. m. ocupado' })).toBeInTheDocument()
    expect(screen.getByRole('option', { name: '10:45 a. m. ocupado' })).toBeInTheDocument()
    expect(screen.getByRole('option', { name: '11:00 a. m.' })).toBeInTheDocument()
    expect(screen.getByRole('option', { name: '12:00 p. m. sin atender' })).toBeInTheDocument()
    expect(screen.getByRole('option', { name: '2:00 p. m.' })).toBeInTheDocument()

    await usuario.click(screen.getByRole('option', { name: '11:00 a. m.' }))
    expect(alCambiar).toHaveBeenCalledWith('11:00')
    expect(screen.queryByRole('listbox')).not.toBeInTheDocument()
    expect(screen.getByLabelText('Hora de inicio')).toHaveValue('11:00')
    expect(screen.getByLabelText('a. m. o p. m.')).toHaveValue('am')

    // Ahora la lista empieza en las 11:00.
    await usuario.click(screen.getByRole('button', { name: 'Horas' }))
    expect(within(screen.getByRole('listbox')).getAllByRole('option')[0]).toHaveTextContent('11:00 a. m.')
  })

  it('una hora fuera del cuarto va primera y sigue en el cuarto siguiente', async () => {
    const usuario = userEvent.setup()
    render(<ConEstado inicial="10:07" />)

    await usuario.click(screen.getByRole('button', { name: 'Horas' }))
    const opciones = within(screen.getByRole('listbox')).getAllByRole('option').map((o) => o.textContent.trim())
    expect(opciones.slice(0, 3)).toEqual(['10:07 a. m.', '10:15 a. m.', '10:30 a. m.'])
  })

  it('con teclado: flechas para moverse, Intro elige y Escape cierra', async () => {
    const usuario = userEvent.setup()
    const alCambiar = vi.fn()
    render(<ConEstado inicial="10:00" alCambiar={alCambiar} />)

    await usuario.click(screen.getByRole('button', { name: 'Horas' }))
    expect(screen.getByRole('listbox')).toHaveFocus()
    await usuario.keyboard('{ArrowDown}{ArrowDown}{Enter}')
    expect(alCambiar).toHaveBeenLastCalledWith('10:30')
    expect(screen.getByRole('button', { name: 'Horas' })).toHaveFocus()

    await usuario.keyboard('{Enter}')
    expect(screen.getByRole('listbox')).toBeInTheDocument()
    await usuario.keyboard('{Escape}')
    expect(screen.queryByRole('listbox')).not.toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Horas' })).toHaveFocus()
  })

  it('pulsar fuera cierra la lista sin cambiar la hora', async () => {
    const usuario = userEvent.setup()
    const alCambiar = vi.fn()
    render(<ConEstado inicial="10:00" alCambiar={alCambiar} />)

    await usuario.click(screen.getByRole('button', { name: 'Horas' }))
    await usuario.click(document.body)

    expect(screen.queryByRole('listbox')).not.toBeInTheDocument()
    expect(alCambiar).not.toHaveBeenCalled()
  })
})
