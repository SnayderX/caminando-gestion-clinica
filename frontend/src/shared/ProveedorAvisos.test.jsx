import { act, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { useAvisos } from './avisos.js'
import ProveedorAvisos from './ProveedorAvisos.jsx'

function Guardar() {
  const { avisar } = useAvisos()
  return (
    <button type="button" onClick={() => avisar('Paciente registrado')}>
      Guardar
    </button>
  )
}

describe('ProveedorAvisos', () => {
  afterEach(() => vi.useRealTimers())

  it('anuncia lo que salió bien y se va solo', () => {
    vi.useFakeTimers()
    render(
      <ProveedorAvisos>
        <Guardar />
      </ProveedorAvisos>
    )

    act(() => screen.getByRole('button', { name: 'Guardar' }).click())
    expect(screen.getByRole('status')).toHaveTextContent('Paciente registrado')

    act(() => vi.advanceTimersByTime(5000))
    expect(screen.getByRole('status')).toBeEmptyDOMElement()
  })

  it('se puede cerrar antes de tiempo', async () => {
    const usuario = userEvent.setup()
    render(
      <ProveedorAvisos>
        <Guardar />
      </ProveedorAvisos>
    )

    await usuario.click(screen.getByRole('button', { name: 'Guardar' }))
    await usuario.click(screen.getByRole('button', { name: 'Cerrar aviso' }))
    expect(screen.queryByText('Paciente registrado')).not.toBeInTheDocument()
  })

  it('sin proveedor, avisar no hace nada', async () => {
    render(<Guardar />)
    await userEvent.setup().click(screen.getByRole('button', { name: 'Guardar' }))
    expect(screen.queryByRole('status')).not.toBeInTheDocument()
  })
})
