import { fireEvent, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'
import {
  ADMINISTRADOR,
  errorApi,
  renderizarConSesion,
  simularApi,
} from '../../pruebas/utilidades.jsx'
import PaginaRegistrarProcedimiento from './PaginaRegistrarProcedimiento.jsx'

const ESPECIALIDADES = [
  { id: 1, nombre: 'Podología' },
  { id: 2, nombre: 'Terapia general' },
]
const INSUMOS = [
  {
    id: 1,
    nombre: 'Guantes',
    unidad: 'par',
    uso: 'INSUMO',
    precioVenta: null,
    activo: true,
  },
  {
    id: 2,
    nombre: 'Gasas',
    unidad: 'paquete',
    uso: 'INSUMO',
    precioVenta: null,
    activo: true,
  },
]

function reglasBase(extra = []) {
  return [
    ...extra,
    { ruta: '/api/especialidades', cuerpo: ESPECIALIDADES },
    { ruta: '/api/productos', cuerpo: INSUMOS },
  ]
}

function renderizar() {
  return renderizarConSesion(<PaginaRegistrarProcedimiento />, {
    usuario: ADMINISTRADOR,
    ruta: '/procedimientos/nuevo',
  })
}

describe('PaginaRegistrarProcedimiento', () => {
  it('exige nombre y especialidad, y rechaza duracion y precio fuera de rango', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi(reglasBase())

    renderizar()
    await screen.findByLabelText('Podología')
    fireEvent.change(screen.getByLabelText('Duración sugerida (minutos)'), {
      target: { value: '0' },
    })
    fireEvent.change(screen.getByLabelText('Precio de referencia (S/)'), {
      target: { value: '-5' },
    })
    await usuario.click(
      screen.getByRole('button', { name: 'Registrar procedimiento' })
    )

    expect(
      screen.getByText('Escribe el nombre del procedimiento.')
    ).toBeInTheDocument()
    expect(
      screen.getByText('Elige al menos una especialidad.')
    ).toBeInTheDocument()
    expect(
      screen.getByText('Debe ser un número de minutos mayor que cero.')
    ).toBeInTheDocument()
    expect(
      screen.getByText('Debe ser un importe en soles, cero o mayor.')
    ).toBeInTheDocument()
    expect(llamadas.some((l) => l.metodo === 'POST')).toBe(false)
  })

  it('registra el procedimiento con especialidad, duracion, precio e insumos, y abre su ficha', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi(
      reglasBase([
        {
          metodo: 'POST',
          ruta: '/api/procedimientos',
          estado: 201,
          cuerpo: { id: 9 },
        },
      ])
    )

    renderizar()
    await usuario.type(screen.getByLabelText('Nombre'), ' Quiropodia ')
    await usuario.click(await screen.findByLabelText('Podología'))
    await usuario.type(
      screen.getByLabelText('Duración sugerida (minutos)'),
      '45'
    )
    await usuario.type(screen.getByLabelText('Precio de referencia (S/)'), '60')

    expect(
      screen.getByText(/Sin insumos\. La atención los propone/)
    ).toBeInTheDocument()
    await usuario.click(screen.getByRole('button', { name: 'Añadir insumo' }))
    await usuario.selectOptions(screen.getByLabelText('Producto'), '1')
    // La etiqueta de cantidad muestra la unidad del producto elegido.
    await usuario.type(screen.getByLabelText('Cantidad (par)'), '2')
    await usuario.click(
      screen.getByRole('button', { name: 'Registrar procedimiento' })
    )

    await waitFor(() =>
      expect(screen.getByTestId('ubicacion')).toHaveTextContent(
        '/procedimientos/9'
      )
    )
    // Al selector solo llegan los productos de uso insumo (RB-28).
    expect(
      llamadas.find((l) => l.ruta.startsWith('/api/productos')).ruta
    ).toContain('uso=INSUMO')
    const alta = llamadas.find((l) => l.metodo === 'POST')
    expect(alta.cuerpo).toEqual({
      nombre: 'Quiropodia',
      idsEspecialidades: [1],
      duracionSugeridaMinutos: 45,
      precioReferencia: 60,
      insumos: [{ idProducto: 1, cantidad: 2 }],
    })
  })

  it('sin duracion ni precio viajan nulos y una fila de insumo sin producto se descarta', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi(
      reglasBase([
        {
          metodo: 'POST',
          ruta: '/api/procedimientos',
          estado: 201,
          cuerpo: { id: 10 },
        },
      ])
    )

    renderizar()
    await usuario.type(screen.getByLabelText('Nombre'), 'Masaje')
    await usuario.click(await screen.findByLabelText('Terapia general'))
    await usuario.click(screen.getByRole('button', { name: 'Añadir insumo' }))
    await usuario.click(
      screen.getByRole('button', { name: 'Registrar procedimiento' })
    )

    await waitFor(() =>
      expect(screen.getByTestId('ubicacion')).toHaveTextContent(
        '/procedimientos/10'
      )
    )
    expect(llamadas.find((l) => l.metodo === 'POST').cuerpo).toEqual({
      nombre: 'Masaje',
      idsEspecialidades: [2],
      duracionSugeridaMinutos: null,
      precioReferencia: null,
      insumos: [],
    })
  })

  it('no admite el mismo insumo dos veces y permite quitar la fila sobrante', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi(
      reglasBase([
        {
          metodo: 'POST',
          ruta: '/api/procedimientos',
          estado: 201,
          cuerpo: { id: 11 },
        },
      ])
    )

    renderizar()
    await usuario.type(screen.getByLabelText('Nombre'), 'Quiropodia')
    await usuario.click(await screen.findByLabelText('Podología'))
    await usuario.click(screen.getByRole('button', { name: 'Añadir insumo' }))
    await usuario.click(screen.getByRole('button', { name: 'Añadir insumo' }))
    const [primero, segundo] = screen.getAllByLabelText('Producto')
    await usuario.selectOptions(primero, '1')
    await usuario.selectOptions(segundo, '1')
    const [cantidadPrimera, cantidadSegunda] =
      screen.getAllByLabelText('Cantidad (par)')
    await usuario.type(cantidadPrimera, '2')
    await usuario.type(cantidadSegunda, '3')
    await usuario.click(
      screen.getByRole('button', { name: 'Registrar procedimiento' })
    )

    expect(
      screen.getByText('Hay un producto repetido en los insumos.')
    ).toBeInTheDocument()
    expect(llamadas.some((l) => l.metodo === 'POST')).toBe(false)

    await usuario.click(
      screen.getAllByRole('button', { name: 'Quitar insumo' })[1]
    )
    expect(screen.getAllByLabelText('Producto')).toHaveLength(1)
    await usuario.click(
      screen.getByRole('button', { name: 'Registrar procedimiento' })
    )

    await waitFor(() =>
      expect(screen.getByTestId('ubicacion')).toHaveTextContent(
        '/procedimientos/11'
      )
    )
    expect(llamadas.find((l) => l.metodo === 'POST').cuerpo.insumos).toEqual([
      { idProducto: 1, cantidad: 2 },
    ])
  })

  it('el nombre duplicado se muestra como aviso y sobre el campo', async () => {
    const usuario = userEvent.setup()
    simularApi(
      reglasBase([
        {
          metodo: 'POST',
          ruta: '/api/procedimientos',
          ...errorApi(409, 'procedimiento_duplicado', 'x'),
        },
      ])
    )

    renderizar()
    await usuario.type(screen.getByLabelText('Nombre'), 'Quiropodia')
    await usuario.click(await screen.findByLabelText('Podología'))
    await usuario.click(
      screen.getByRole('button', { name: 'Registrar procedimiento' })
    )

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Ya existe un procedimiento con ese nombre.'
    )
    expect(screen.getByLabelText('Nombre')).toHaveAttribute(
      'aria-invalid',
      'true'
    )
    expect(screen.getByTestId('ubicacion')).toHaveTextContent(
      '/procedimientos/nuevo'
    )
  })

  it('si las especialidades no cargan, lo avisa con el mensaje traducido', async () => {
    simularApi(
      reglasBase([
        {
          ruta: '/api/especialidades',
          ...errorApi(403, 'acceso_denegado', 'x'),
        },
      ])
    )

    renderizar()

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Tu usuario no tiene permisos para esta operación.'
    )
    expect(screen.queryByLabelText('Podología')).not.toBeInTheDocument()
  })

  it('si el catalogo de insumos no carga, lo avisa en vez de deshabilitar "Añadir insumo" en silencio', async () => {
    simularApi(
      reglasBase([
        { ruta: '/api/productos', ...errorApi(403, 'acceso_denegado', 'x') },
      ])
    )

    renderizar()

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'No se pudo cargar el catálogo'
    )
    expect(screen.getByLabelText('Podología')).toBeInTheDocument()
  })
})
