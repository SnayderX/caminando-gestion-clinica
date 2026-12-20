import { screen } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { ADMINISTRADOR, RECEPCION, renderizarConSesion } from '../../pruebas/utilidades.jsx'
import BarraLateral from './BarraLateral.jsx'

describe('BarraLateral', () => {
  it('al Administrador le muestra Productos e Inventario', () => {
    renderizarConSesion(<BarraLateral abierta={false} alNavegar={() => {}} />, { usuario: ADMINISTRADOR })

    expect(screen.getByRole('link', { name: 'Productos' })).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Inventario' })).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Citas y agenda' })).toBeInTheDocument()
  })

  it('a Recepcion le oculta lo administrativo (RF-21, ADR-117) y le deja el resto', () => {
    renderizarConSesion(<BarraLateral abierta={false} alNavegar={() => {}} />, { usuario: RECEPCION })

    expect(screen.queryByText('Productos')).not.toBeInTheDocument()
    expect(screen.queryByText('Inventario')).not.toBeInTheDocument()
    expect(screen.queryByText('Especialistas')).not.toBeInTheDocument()
    expect(screen.queryByText('Procedimientos')).not.toBeInTheDocument()
    expect(screen.queryByText('Usuarios y roles')).not.toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Citas y agenda' })).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Pacientes' })).toBeInTheDocument()
    expect(screen.getByText('Rocío Vargas')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Cambiar contraseña' })).toHaveAttribute(
      'href',
      '/cuenta/contrasena'
    )
  })
})
