import { screen } from '@testing-library/react'
import { Route, Routes } from 'react-router-dom'
import { describe, expect, it } from 'vitest'
import { ADMINISTRADOR, RECEPCION, renderizarConSesion } from '../pruebas/utilidades.jsx'
import SoloAdministrador from './SoloAdministrador.jsx'

function rutas() {
  return (
    <Routes>
      <Route element={<SoloAdministrador />}>
        <Route path="/inventario" element={<p>Pantalla de inventario</p>} />
      </Route>
    </Routes>
  )
}

describe('SoloAdministrador', () => {
  it('deja pasar al Administrador', () => {
    renderizarConSesion(rutas(), { usuario: ADMINISTRADOR, ruta: '/inventario' })

    expect(screen.getByText('Pantalla de inventario')).toBeInTheDocument()
  })

  it('para Recepcion la ruta no existe', () => {
    renderizarConSesion(rutas(), { usuario: RECEPCION, ruta: '/inventario' })

    expect(screen.getByRole('heading', { name: 'Esta página no existe' })).toBeInTheDocument()
    expect(screen.queryByText('Pantalla de inventario')).not.toBeInTheDocument()
  })
})
