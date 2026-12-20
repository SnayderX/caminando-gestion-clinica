import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { Route, Routes } from 'react-router-dom'
import { describe, expect, it } from 'vitest'
import {
  ADMINISTRADOR,
  errorApi,
  renderizarConSesion,
  simularApi,
} from '../../pruebas/utilidades.jsx'
import PaginaEditarProcedimiento from './PaginaEditarProcedimiento.jsx'

const ESPECIALIDADES = [
  { id: 1, nombre: 'Podología' },
  { id: 2, nombre: 'Terapia general' },
]
const GUANTES = {
  id: 1,
  nombre: 'Guantes',
  unidad: 'par',
  uso: 'INSUMO',
  precioVenta: null,
  activo: true,
}
const GASAS = {
  id: 2,
  nombre: 'Gasas',
  unidad: 'paquete',
  uso: 'INSUMO',
  precioVenta: null,
  activo: true,
}

const QUIROPODIA = {
  id: 1,
  nombre: 'Quiropodia',
  especialidades: [{ id: 1, nombre: 'Podología' }],
  duracionSugeridaMinutos: 45,
  precioReferencia: 60,
  activo: true,
  insumos: [{ producto: GUANTES, cantidad: 2 }],
}

function reglasBase(extra = []) {
  return [
    ...extra,
    { ruta: '/api/procedimientos/1', cuerpo: QUIROPODIA },
    { ruta: '/api/especialidades', cuerpo: ESPECIALIDADES },
    { ruta: '/api/productos', cuerpo: [GUANTES, GASAS] },
  ]
}

function renderizar() {
  return renderizarConSesion(
    <Routes>
      <Route
        path="/procedimientos/:id"
        element={<PaginaEditarProcedimiento />}
      />
    </Routes>,
    { usuario: ADMINISTRADOR, ruta: '/procedimientos/1' }
  )
}

describe('PaginaEditarProcedimiento', () => {
  it('carga la ficha con el formulario y los insumos rellenos', async () => {
    simularApi(reglasBase())

    renderizar()

    expect(screen.getByText('Cargando el procedimiento…')).toBeInTheDocument()
    expect(
      await screen.findByRole('heading', { name: 'Quiropodia' })
    ).toBeInTheDocument()
    expect(screen.getByText('Activo')).toBeInTheDocument()
    expect(screen.getByLabelText('Nombre')).toHaveValue('Quiropodia')
    expect(screen.getByLabelText('Podología')).toBeChecked()
    expect(screen.getByLabelText('Duración sugerida (minutos)')).toHaveValue(45)
    expect(screen.getByLabelText('Precio de referencia (S/)')).toHaveValue(60)
    expect(screen.getByLabelText('Producto')).toHaveValue('1')
    expect(screen.getByLabelText('Cantidad (par)')).toHaveValue(2)
  })

  it('si el procedimiento ya no existe lo dice y ofrece volver al catalogo', async () => {
    simularApi(
      reglasBase([
        {
          ruta: '/api/procedimientos/1',
          ...errorApi(404, 'procedimiento_no_encontrado', 'x'),
        },
      ])
    )

    renderizar()

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Este procedimiento ya no existe.'
    )
    expect(
      screen.getByRole('link', { name: '← Procedimientos' })
    ).toHaveAttribute('href', '/procedimientos')
    expect(screen.queryByLabelText('Nombre')).not.toBeInTheDocument()
  })

  it('guarda los cambios con los insumos actualizados y vuelve al catalogo', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi(
      reglasBase([
        { metodo: 'PUT', ruta: '/api/procedimientos/1', cuerpo: QUIROPODIA },
      ])
    )

    renderizar()
    const duracion = await screen.findByLabelText('Duración sugerida (minutos)')
    await usuario.clear(duracion)
    await usuario.type(duracion, '60')
    await usuario.click(screen.getByLabelText('Podología'))
    await usuario.click(screen.getByLabelText('Terapia general'))

    await usuario.click(screen.getByRole('button', { name: 'Quitar insumo' }))
    expect(screen.queryByLabelText('Producto')).not.toBeInTheDocument()
    await usuario.click(screen.getByRole('button', { name: 'Añadir insumo' }))
    await usuario.selectOptions(screen.getByLabelText('Producto'), '2')
    await usuario.type(screen.getByLabelText('Cantidad (paquete)'), '3')
    await usuario.click(screen.getByRole('button', { name: 'Guardar cambios' }))

    await waitFor(() =>
      expect(screen.getByTestId('ubicacion')).toHaveTextContent(
        '/procedimientos'
      )
    )
    const edicion = llamadas.find((l) => l.metodo === 'PUT')
    expect(edicion.ruta).toBe('/api/procedimientos/1')
    expect(edicion.cuerpo).toEqual({
      nombre: 'Quiropodia',
      idsEspecialidades: [2],
      duracionSugeridaMinutos: 60,
      precioReferencia: 60,
      insumos: [{ idProducto: 2, cantidad: 3 }],
    })
  })

  it('no guarda sin nombre ni con un insumo sin cantidad', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi(reglasBase())

    renderizar()
    await usuario.clear(await screen.findByLabelText('Nombre'))
    await usuario.clear(screen.getByLabelText('Cantidad (par)'))
    await usuario.click(screen.getByRole('button', { name: 'Guardar cambios' }))

    expect(
      screen.getByText('Escribe el nombre del procedimiento.')
    ).toBeInTheDocument()
    expect(
      screen.getByText(
        'Cada insumo necesita una cantidad entera mayor que cero.'
      )
    ).toBeInTheDocument()
    expect(llamadas.some((l) => l.metodo === 'PUT')).toBe(false)
    expect(screen.getByTestId('ubicacion')).toHaveTextContent(
      '/procedimientos/1'
    )
  })

  it('desactiva el procedimiento sin salir de la ficha y conserva el formulario', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi(
      reglasBase([
        {
          metodo: 'PUT',
          ruta: '/api/procedimientos/1/desactivar',
          cuerpo: { ...QUIROPODIA, activo: false },
        },
      ])
    )

    renderizar()
    await usuario.click(
      await screen.findByRole('button', { name: 'Desactivar' })
    )

    expect(
      await screen.findByRole('button', { name: 'Activar' })
    ).toBeInTheDocument()
    expect(screen.getByText('Inactivo')).toBeInTheDocument()
    expect(
      screen.getByText(/Inactivo: la atención ya no lo ofrece/)
    ).toBeInTheDocument()
    expect(screen.getByLabelText('Podología')).toBeChecked()
    expect(screen.getByLabelText('Producto')).toHaveValue('1')
    expect(llamadas.find((l) => l.metodo === 'PUT').ruta).toBe(
      '/api/procedimientos/1/desactivar'
    )
  })

  it('muestra el rechazo del backend al guardar sin perder lo escrito', async () => {
    const usuario = userEvent.setup()
    simularApi(
      reglasBase([
        {
          metodo: 'PUT',
          ruta: '/api/procedimientos/1',
          ...errorApi(409, 'procedimiento_duplicado', 'x'),
        },
      ])
    )

    renderizar()
    const nombre = await screen.findByLabelText('Nombre')
    await usuario.clear(nombre)
    await usuario.type(nombre, 'Quiropodia completa')
    await usuario.click(screen.getByRole('button', { name: 'Guardar cambios' }))

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Ya existe un procedimiento con ese nombre.'
    )
    expect(screen.getByLabelText('Nombre')).toHaveValue('Quiropodia completa')
    expect(screen.getByTestId('ubicacion')).toHaveTextContent(
      '/procedimientos/1'
    )
  })
})
