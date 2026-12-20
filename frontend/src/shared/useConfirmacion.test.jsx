import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { useState } from 'react'
import { describe, expect, it } from 'vitest'
import { useConfirmacion } from './useConfirmacion.jsx'

function Prueba() {
  const [dialogo, confirmar] = useConfirmacion()
  const [respuesta, setRespuesta] = useState('sin responder')
  return (
    <>
      <button
        type="button"
        onClick={async () =>
          setRespuesta(
            String(await confirmar({ titulo: '¿Borrar?', mensaje: 'No se puede deshacer.', accion: 'Borrar', peligro: true }))
          )
        }
      >
        Preguntar
      </button>
      <p>{respuesta}</p>
      {dialogo}
    </>
  )
}

describe('useConfirmacion', () => {
  it('responde sí con la acción nombrada y devuelve el foco a quien preguntó', async () => {
    const usuario = userEvent.setup()
    render(<Prueba />)
    const preguntar = screen.getByRole('button', { name: 'Preguntar' })

    await usuario.click(preguntar)
    const dialogo = screen.getByRole('alertdialog', { name: '¿Borrar?' })
    expect(dialogo).toHaveAccessibleDescription('No se puede deshacer.')
    await usuario.click(screen.getByRole('button', { name: 'Borrar' }))

    expect(screen.getByText('true')).toBeInTheDocument()
    expect(screen.queryByRole('alertdialog')).not.toBeInTheDocument()
    expect(preguntar).toHaveFocus()
  })

  it('Escape responde que no y el foco no sale del diálogo con Tab', async () => {
    const usuario = userEvent.setup()
    render(<Prueba />)
    await usuario.click(screen.getByRole('button', { name: 'Preguntar' }))

    expect(screen.getByRole('button', { name: 'Volver' })).toHaveFocus()
    await usuario.tab()
    expect(screen.getByRole('button', { name: 'Borrar' })).toHaveFocus()
    await usuario.tab()
    expect(screen.getByRole('button', { name: 'Volver' })).toHaveFocus()

    await usuario.keyboard('{Escape}')
    expect(screen.getByText('false')).toBeInTheDocument()
  })
})
