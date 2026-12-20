import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { useState } from 'react'
import { describe, expect, it } from 'vitest'
import SelectorConBusqueda from './SelectorConBusqueda.jsx'

const OPCIONES = [
  { valor: 1, etiqueta: 'Quiropodia', detalle: '45 min' },
  { valor: 2, etiqueta: 'Uña encarnada' },
  { valor: 3, etiqueta: 'Onicomicosis' },
]

function Prueba() {
  const [valor, setValor] = useState('')
  return (
    <>
      <label htmlFor="p">Procedimiento</label>
      <SelectorConBusqueda id="p" opciones={OPCIONES} valor={valor} alCambiar={setValor} />
      <output>{valor || 'nada'}</output>
    </>
  )
}

describe('SelectorConBusqueda (pedido del 2026-12-14)', () => {
  it('filtra sin tildes ni mayusculas y elige con Enter', async () => {
    const usuario = userEvent.setup()
    render(<Prueba />)
    const campo = screen.getByRole('combobox', { name: 'Procedimiento' })

    await usuario.type(campo, 'UNA')
    expect(screen.getByRole('option', { name: 'Uña encarnada' })).toBeInTheDocument()
    expect(screen.queryByRole('option', { name: /Quiropodia/ })).not.toBeInTheDocument()

    await usuario.keyboard('{Enter}')
    expect(campo).toHaveValue('Uña encarnada')
    expect(screen.getByText('2')).toBeInTheDocument()
  })

  it('Escape cierra sin cambiar lo elegido y «Sin definir» lo quita', async () => {
    const usuario = userEvent.setup()
    render(<Prueba />)
    const campo = screen.getByRole('combobox', { name: 'Procedimiento' })

    await usuario.click(campo)
    await usuario.click(screen.getByRole('option', { name: /Onicomicosis/ }))
    expect(campo).toHaveValue('Onicomicosis')

    await usuario.type(campo, 'quiro')
    await usuario.keyboard('{Escape}')
    expect(campo).toHaveValue('Onicomicosis')

    await usuario.click(campo)
    await usuario.click(screen.getByRole('option', { name: 'Sin definir' }))
    expect(campo).toHaveValue('')
    expect(screen.getByText('nada')).toBeInTheDocument()
  })

  it('dice cuando nada coincide', async () => {
    const usuario = userEvent.setup()
    render(<Prueba />)
    await usuario.type(screen.getByRole('combobox', { name: 'Procedimiento' }), 'zzz')
    expect(screen.getByText('Ningún resultado para «zzz»')).toBeInTheDocument()
  })
})
