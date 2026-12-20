import { fireEvent, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import {
  CAJA,
  RECEPCION,
  pagina,
  renderizarConSesion,
  simularApi,
} from '../../pruebas/utilidades.jsx'
import Disposicion from './Disposicion.jsx'
import PaletaComandos from './PaletaComandos.jsx'

const ANA = {
  id: 3,
  codigo: 'AM-000001',
  nombres: 'Ana',
  apellidos: 'Quispe',
  dni: '74372817',
  celular: '987654321',
}

describe('PaletaComandos', () => {
  it('busca pacientes y abre la ficha del elegido con Enter', async () => {
    const { llamadas } = simularApi([
      { ruta: '/api/pacientes', cuerpo: pagina([ANA]) },
    ])
    const alCerrar = vi.fn()
    renderizarConSesion(<PaletaComandos abierta alCerrar={alCerrar} />, {
      usuario: RECEPCION,
    })
    const usuario = userEvent.setup()

    const entrada = screen.getByRole('combobox', {
      name: 'Buscar paciente, pantalla o acción',
    })
    expect(entrada).toHaveFocus()
    await usuario.type(entrada, 'ana')

    const opcion = await screen.findByRole('option', { name: /Ana Quispe/ })
    expect(opcion).toHaveTextContent('AM-000001 · DNI 74372817 · 987654321')
    expect(opcion).toHaveAttribute('aria-selected', 'true')
    expect(llamadas.at(-1).ruta).toContain('busqueda=ana')

    await usuario.keyboard('{Enter}')
    expect(alCerrar).toHaveBeenCalled()
    expect(screen.getByTestId('ubicacion')).toHaveTextContent('/pacientes/3')
  })

  it('filtra pantallas y acciones sin tildes y las recorre con flechas', async () => {
    simularApi([{ ruta: '/api/pacientes', cuerpo: pagina([]) }])
    renderizarConSesion(<PaletaComandos abierta alCerrar={() => {}} />, {
      usuario: RECEPCION,
    })
    const usuario = userEvent.setup()

    // Sin texto ofrece las acciones de su rol y las pantallas que ve.
    expect(
      screen.getByRole('option', { name: /Nueva cita/ })
    ).toBeInTheDocument()
    expect(
      screen.getByRole('option', { name: /Pacientes/ })
    ).toBeInTheDocument()

    await usuario.type(screen.getByRole('combobox'), 'agenda')
    expect(
      screen.queryByRole('option', { name: /Pacientes/ })
    ).not.toBeInTheDocument()
    const opciones = screen.getAllByRole('option')
    expect(opciones[0]).toHaveAttribute('aria-selected', 'true')
    await usuario.keyboard('{ArrowDown}')
    expect(opciones[0]).toHaveAttribute('aria-selected', 'false')
    expect(opciones[1]).toHaveAttribute('aria-selected', 'true')
    expect(
      screen.getByRole('option', { name: /Citas y agenda/ })
    ).toBeInTheDocument()

    await usuario.clear(screen.getByRole('combobox'))
    await usuario.type(screen.getByRole('combobox'), 'contrasena')
    expect(
      await screen.findByRole('option', { name: /Cambiar mi contraseña/ })
    ).toBeInTheDocument()
  })

  it('a Caja no le ofrece agendar ni registrar pacientes', () => {
    simularApi([])
    renderizarConSesion(<PaletaComandos abierta alCerrar={() => {}} />, {
      usuario: CAJA,
    })

    expect(
      screen.queryByRole('option', { name: /Nueva cita/ })
    ).not.toBeInTheDocument()
    expect(
      screen.queryByRole('option', { name: /Registrar paciente/ })
    ).not.toBeInTheDocument()
  })

  it('Ctrl+K la abre desde cualquier pantalla y Escape la cierra', async () => {
    simularApi([])
    renderizarConSesion(<Disposicion />, { usuario: RECEPCION })

    fireEvent.keyDown(window, { key: 'k', ctrlKey: true })
    const dialogo = screen.getByRole('dialog', { name: 'Buscar en Caminando' })
    expect(dialogo).toBeInTheDocument()

    fireEvent.keyDown(screen.getByRole('combobox'), { key: 'Escape' })
    await waitFor(() =>
      expect(
        screen.queryByRole('dialog', { name: 'Buscar en Caminando' })
      ).not.toBeInTheDocument()
    )

    // El boton de la barra hace lo mismo.
    await userEvent
      .setup()
      .click(screen.getByRole('button', { name: /Buscar/ }))
    expect(
      screen.getByRole('dialog', { name: 'Buscar en Caminando' })
    ).toBeInTheDocument()
  })
})
