import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import {
  ADMINISTRADOR,
  CAJA,
  RECEPCION,
  renderizarConSesion,
} from '../../pruebas/utilidades.jsx'
import BarraSuperior from './BarraSuperior.jsx'

describe('BarraSuperior', () => {
  it('lleva solo los módulos navegables y agrupa los relacionados en desplegables', async () => {
    const usuario = userEvent.setup()
    renderizarConSesion(
      <BarraSuperior cajonAbierto={false} alAlternarCajon={() => {}} />,
      {
        usuario: ADMINISTRADOR,
      }
    )

    const nav = screen.getByRole('navigation', { name: 'Módulos' })
    expect(within(nav).getByRole('link', { name: 'Inicio' })).toHaveAttribute(
      'href',
      '/'
    )
    expect(
      within(nav).getByRole('link', { name: 'Citas y agenda' })
    ).toBeInTheDocument()
    // Lo que se alcanza desde otra pantalla no ocupa sitio en la barra.
    expect(within(nav).queryByText('Atenciones')).not.toBeInTheDocument()
    expect(within(nav).queryByText('Historia clínica')).not.toBeInTheDocument()

    // Los módulos de un menú no están en la fila hasta abrirlo.
    expect(within(nav).queryByText('Productos')).not.toBeInTheDocument()
    const catalogo = within(nav).getByRole('button', { name: 'Catálogo' })
    expect(catalogo).toHaveAttribute('aria-expanded', 'false')
    await usuario.click(catalogo)
    expect(catalogo).toHaveAttribute('aria-expanded', 'true')
    const panel = within(nav).getByRole('list', { name: 'Catálogo' })
    expect(
      within(panel).getByRole('link', { name: 'Productos' })
    ).toHaveAttribute('href', '/productos')
    expect(
      within(panel).getByRole('link', { name: 'Inventario' })
    ).toBeInTheDocument()

    // Solo uno abierto a la vez.
    await usuario.click(
      within(nav).getByRole('button', { name: 'Administración' })
    )
    expect(catalogo).toHaveAttribute('aria-expanded', 'false')
    expect(
      within(nav).getByRole('link', { name: 'Usuarios y roles' })
    ).toBeInTheDocument()

    // Escape lo cierra y devuelve el foco al botón.
    await usuario.keyboard('{Escape}')
    expect(within(nav).queryByText('Usuarios y roles')).not.toBeInTheDocument()
    expect(
      within(nav).getByRole('button', { name: 'Administración' })
    ).toHaveFocus()
  })

  it('cierra el desplegable al elegir un módulo y marca su botón como activo', async () => {
    const usuario = userEvent.setup()
    renderizarConSesion(
      <BarraSuperior cajonAbierto={false} alAlternarCajon={() => {}} />,
      {
        usuario: CAJA,
      }
    )

    const nav = screen.getByRole('navigation', { name: 'Módulos' })
    const menu = within(nav).getByRole('button', { name: 'Caja y ventas' })
    expect(menu).not.toHaveClass('active')
    await usuario.click(menu)
    await usuario.click(within(nav).getByRole('link', { name: 'Reportes' }))

    expect(screen.getByTestId('ubicacion')).toHaveTextContent('/reportes')
    expect(menu).toHaveAttribute('aria-expanded', 'false')
    expect(menu).toHaveClass('active')
  })

  it('a Recepción le oculta Catálogo, le deja Ventas directo, muestra su nombre y abre el cajón', async () => {
    const alAlternarCajon = vi.fn()
    const usuario = userEvent.setup()
    renderizarConSesion(
      <BarraSuperior cajonAbierto={false} alAlternarCajon={alAlternarCajon} />,
      {
        usuario: RECEPCION,
      }
    )

    expect(screen.queryByText('Productos')).not.toBeInTheDocument()
    expect(screen.queryByText('Inventario')).not.toBeInTheDocument()
    expect(
      screen.queryByRole('button', { name: 'Catálogo' })
    ).not.toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Pacientes' })).toBeInTheDocument()
    // De Caja y ventas solo le queda Ventas: va directo, sin menú de uno.
    expect(
      screen.queryByRole('button', { name: 'Caja y ventas' })
    ).not.toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Ventas' })).toHaveAttribute(
      'href',
      '/ventas'
    )
    expect(screen.getByText('Rocío Vargas')).toBeInTheDocument()
    // La propia cuenta se alcanza desde la persona, junto a Salir (ADR-113).
    expect(
      screen.getByRole('link', { name: 'Cambiar contraseña' })
    ).toHaveAttribute('href', '/cuenta/contrasena')

    const menu = screen.getByRole('button', { name: 'Abrir la navegación' })
    expect(menu).toHaveAttribute('aria-controls', 'navegacion-principal')
    await usuario.click(menu)
    expect(alAlternarCajon).toHaveBeenCalledOnce()
  })
})
