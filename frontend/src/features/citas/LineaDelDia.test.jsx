import { fireEvent, render, screen } from '@testing-library/react'
import { useState as useStateDePrueba } from 'react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import LineaDelDia, { DuracionRapida } from './LineaDelDia.jsx'

const DIA = '2031-03-10'

function cita(id, inicio, fin, extra = {}) {
  return {
    id,
    estado: 'PENDIENTE',
    confirmacion: 'CONFIRMADO',
    paciente: { id, nombres: 'Rosa', apellidos: 'Díaz' },
    fechaHoraInicio: new Date(`${DIA}T${inicio}:00`).toISOString(),
    fechaHoraFin: new Date(`${DIA}T${fin}:00`).toISOString(),
    ...extra,
  }
}

/** La pista mide 1400 px de 08:00 a 22:00: 100 px por hora. */
function pistaMedida() {
  const pista = screen.getByTestId('linea-dia-pista')
  pista.getBoundingClientRect = () => ({ left: 0, width: 1400, top: 0, height: 56, right: 1400, bottom: 56 })
  return pista
}

/** La pagina real guarda la hora elegida: el componente la recibe de vuelta. */
function ConEstado({ inicial = '', citas = [], alElegir = () => {} }) {
  const [hora, setHora] = useStateDePrueba(inicial)
  return (
    <LineaDelDia
      citas={citas}
      hora={hora}
      duracion="30"
      alElegir={(nueva) => {
        setHora(nueva)
        alElegir(nueva)
      }}
    />
  )
}

describe('LineaDelDia', () => {
  it('pulsar en la franja pone esa hora, de 5 en 5 minutos', () => {
    const alElegir = vi.fn()
    render(<LineaDelDia citas={[]} hora="" duracion="30" alElegir={alElegir} />)

    // 255 px: 2 h 33 min desde las 08:00, que se redondea a las 10:35.
    fireEvent.pointerDown(pistaMedida(), { clientX: 255, pointerType: 'mouse', button: 0 })

    expect(alElegir).toHaveBeenCalledWith('10:35')
  })

  it('arrastrar lleva la hora con el puntero, sin repetir la misma hora', () => {
    const alElegir = vi.fn()
    render(<ConEstado alElegir={alElegir} />)
    const pista = pistaMedida()

    fireEvent.pointerDown(pista, { clientX: 200, pointerType: 'touch' })
    fireEvent.pointerMove(pista, { clientX: 201, pointerType: 'touch' })
    fireEvent.pointerMove(pista, { clientX: 225, pointerType: 'touch' })
    fireEvent.pointerMove(pista, { clientX: 250, pointerType: 'touch' })
    fireEvent.pointerUp(pista, { clientX: 250, pointerType: 'touch' })
    // Soltado, mover ya no cambia la hora.
    fireEvent.pointerMove(pista, { clientX: 600, pointerType: 'touch' })

    expect(alElegir.mock.calls.map(([hora]) => hora)).toEqual(['10:00', '10:15', '10:30'])
  })

  it('arrastrar la propia cita la mueve desde donde se agarró, sin saltar', () => {
    const alElegir = vi.fn()
    render(<ConEstado inicial="10:00" alElegir={alElegir} />)
    const pista = pistaMedida()

    // Se agarra a la mitad (10:15) y se suelta 30 min mas tarde: empieza a las 10:30.
    fireEvent.pointerDown(pista, { clientX: 225, pointerType: 'mouse', button: 0 })
    fireEvent.pointerMove(pista, { clientX: 275, pointerType: 'mouse' })
    fireEvent.pointerUp(pista, { clientX: 275, pointerType: 'mouse' })

    expect(alElegir).toHaveBeenLastCalledWith('10:30')
    expect(alElegir).not.toHaveBeenCalledWith('10:15')
  })

  it('una no confirmada bloquea: elegir encima se cruza', () => {
    const { container } = render(
      <LineaDelDia
        citas={[cita(1, '10:00', '11:00', { confirmacion: 'NO_CONFIRMADO' })]}
        hora="10:15"
        duracion="30"
        alElegir={() => {}}
      />
    )

    expect(screen.getByTestId('linea-dia-cita')).not.toHaveClass('linea-dia__cita--no-bloquea')
    expect(screen.getByText(/se cruza con otra cita/)).toBeInTheDocument()
    expect(container.querySelector('.linea-dia__tramo--cruza')).not.toBeNull()
  })

  it('dibuja todas las citas del día y marca la elegida, en rojo si se cruza', () => {
    const { container, rerender } = render(
      <LineaDelDia citas={[cita(1, '10:00', '11:00')]} hora="09:00" duracion="30" alElegir={() => {}} />
    )

    expect(screen.getAllByTestId('linea-dia-cita')).toHaveLength(1)
    expect(screen.getByTestId('linea-dia-cita')).toHaveTextContent('10:00 a. m.–11:00 a. m. Rosa Díaz')
    expect(screen.getByText(/· libre/)).toBeInTheDocument()
    expect(container.querySelector('.linea-dia__tramo--cruza')).toBeNull()

    rerender(<LineaDelDia citas={[cita(1, '10:00', '11:00')]} hora="10:15" duracion="30" alElegir={() => {}} />)
    expect(screen.getByText(/se cruza con otra cita/)).toBeInTheDocument()
    expect(container.querySelector('.linea-dia__tramo--cruza')).not.toBeNull()
  })

  it('una cita que no se atendió se ve en contorno y no cuenta como cruce; una cancelada no se ve', () => {
    render(
      <LineaDelDia
        citas={[
          cita(1, '10:00', '11:00', { estado: 'NO_ASISTIO' }),
          cita(2, '12:00', '13:00', { estado: 'CANCELADO' }),
        ]}
        hora="10:15"
        duracion="30"
        alElegir={() => {}}
      />
    )

    const anotadas = screen.getAllByTestId('linea-dia-cita')
    expect(anotadas).toHaveLength(1)
    expect(anotadas[0]).toHaveClass('linea-dia__cita--no-bloquea')
    expect(anotadas[0]).toHaveAttribute('title', expect.stringContaining('su horario quedó libre'))
    // No es un cruce, pero se avisa para tenerla en cuenta.
    expect(screen.queryByText(/se cruza/)).not.toBeInTheDocument()
    expect(screen.getByText(/coincide con una cita que no se atendió/)).toBeInTheDocument()
  })

  it('al pasar el ratón muestra cómo quedaría la cita', () => {
    const { container } = render(<LineaDelDia citas={[]} hora="" duracion="45" alElegir={() => {}} />)

    fireEvent.pointerMove(pistaMedida(), { clientX: 100, pointerType: 'mouse' })

    expect(container.querySelector('.linea-dia__tramo--fantasma')).toHaveTextContent('9:00 a. m.')
    fireEvent.pointerLeave(screen.getByTestId('linea-dia-pista'))
    expect(container.querySelector('.linea-dia__tramo--fantasma')).toBeNull()
  })

  it('−15 y +15 minutos ajustan la hora elegida', async () => {
    const usuario = userEvent.setup()
    const alElegir = vi.fn()
    render(<LineaDelDia citas={[]} hora="10:30" duracion="30" alElegir={alElegir} />)

    await usuario.click(screen.getByRole('button', { name: 'Quince minutos antes' }))
    expect(alElegir).toHaveBeenLastCalledWith('10:15')
    await usuario.click(screen.getByRole('button', { name: 'Quince minutos después' }))
    expect(alElegir).toHaveBeenLastCalledWith('10:45')
  })

  it('sin hora, «−15» no hace nada y «+15» propone el inicio del día', async () => {
    const usuario = userEvent.setup()
    const alElegir = vi.fn()
    render(<LineaDelDia citas={[]} hora="" duracion="30" alElegir={alElegir} />)

    expect(screen.getByRole('button', { name: 'Quince minutos antes' })).toBeDisabled()
    await usuario.click(screen.getByRole('button', { name: 'Quince minutos después' }))
    expect(alElegir).toHaveBeenCalledWith('08:00')
  })

  it('deshabilitada no responde al puntero', () => {
    const alElegir = vi.fn()
    render(<LineaDelDia citas={[]} hora="" duracion="30" deshabilitado alElegir={alElegir} />)

    fireEvent.pointerDown(pistaMedida(), { clientX: 255, pointerType: 'mouse', button: 0 })

    expect(alElegir).not.toHaveBeenCalled()
  })
})

describe('DuracionRapida', () => {
  it('pone la duración con un clic y marca la que está puesta', async () => {
    const usuario = userEvent.setup()
    const alElegir = vi.fn()
    render(<DuracionRapida valor="30" alElegir={alElegir} />)

    expect(screen.getByRole('button', { name: '30 min' })).toHaveAttribute('aria-pressed', 'true')
    expect(screen.getByRole('button', { name: '45 min' })).toHaveAttribute('aria-pressed', 'false')
    await usuario.click(screen.getByRole('button', { name: '45 min' }))
    expect(alElegir).toHaveBeenCalledWith('45')
  })
})
