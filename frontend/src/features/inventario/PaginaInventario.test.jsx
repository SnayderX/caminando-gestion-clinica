import { fireEvent, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'
import {
  ADMINISTRADOR,
  RECEPCION,
  errorApi,
  renderizarConSesion,
  simularApi,
} from '../../pruebas/utilidades.jsx'
import PaginaInventario from './PaginaInventario.jsx'

const AMERICA = { id: 1, codigo: 'AM', nombre: 'América' }
const LIMA = { id: 2, codigo: 'LM', nombre: 'Lima' }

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
const CREMA = {
  id: 3,
  nombre: 'Crema',
  unidad: 'frasco',
  uso: 'VENTA',
  precioVenta: 25,
  activo: true,
}

const EXISTENCIAS = [
  { producto: GUANTES, cantidad: -2, stockMinimo: 5, bajoMinimo: true },
  { producto: GASAS, cantidad: 3, stockMinimo: 5, bajoMinimo: true },
  { producto: CREMA, cantidad: 10, stockMinimo: 2, bajoMinimo: false },
]

/** Pagina del historial tal como la devuelve el backend (`pagina`, no `numero`). */
function paginaMovimientos(contenido, { pagina = 0, totalPaginas = 1 } = {}) {
  return {
    contenido,
    pagina,
    tamano: 20,
    totalElementos: contenido.length,
    totalPaginas,
  }
}

function movimiento(extra) {
  return {
    id: 1,
    producto: GUANTES,
    sede: AMERICA,
    tipo: 'ENTRADA',
    cantidad: 10,
    cantidadResultante: 10,
    motivo: 'Compra',
    registradoPor: 'Rocío Vargas',
    registradoEn: '2026-03-10T15:00:00Z',
    idCita: null,
    sedeContraparte: null,
    ...extra,
  }
}

function reglasBase(extra = []) {
  return [
    ...extra,
    { ruta: '/api/sedes', cuerpo: [AMERICA, LIMA] },
    { ruta: '/api/inventario/existencias', cuerpo: EXISTENCIAS },
    { ruta: '/api/inventario/movimientos', cuerpo: paginaMovimientos([]) },
    { ruta: '/api/productos', cuerpo: [GUANTES, GASAS, CREMA] },
  ]
}

describe('PaginaInventario', () => {
  it('filtra el historial por producto y tipo, llega acotado desde la ficha del producto y enlaza cada existencia', async () => {
    const { llamadas } = simularApi(reglasBase())

    renderizarConSesion(<PaginaInventario />, {
      usuario: ADMINISTRADOR,
      ruta: '/inventario?idProducto=2',
    })
    await screen.findByText('3 paquetes')

    const movimientos = () =>
      llamadas.filter((l) => l.ruta.startsWith('/api/inventario/movimientos?'))
    const parametro = (llamada, nombre) =>
      new URLSearchParams(llamada.ruta.split('?')[1]).get(nombre)
    // La URL trae el producto: la primera consulta del historial ya viene acotada.
    expect(parametro(movimientos().at(-1), 'idProducto')).toBe('2')
    expect(screen.getByLabelText('Filtrar por producto')).toHaveValue('2')

    fireEvent.change(screen.getByLabelText('Filtrar por tipo'), {
      target: { value: 'ENTRADA' },
    })
    await waitFor(() =>
      expect(parametro(movimientos().at(-1), 'tipo')).toBe('ENTRADA')
    )
    expect(
      await screen.findByText('No hay movimientos con estos filtros.')
    ).toBeInTheDocument()

    // Cada existencia abre la ficha de su producto.
    expect(screen.getByRole('link', { name: 'Gasas' })).toHaveAttribute(
      'href',
      '/productos/2'
    )
  })

  it('muestra las existencias de la sede con su estado y cuenta las que estan bajo minimo', async () => {
    simularApi(reglasBase())

    renderizarConSesion(<PaginaInventario />, {
      usuario: ADMINISTRADOR,
      ruta: '/inventario',
    })

    expect(await screen.findByText('-2 pares')).toBeInTheDocument()
    expect(screen.getByText('En negativo')).toBeInTheDocument()
    expect(screen.getByText('Bajo mínimo')).toBeInTheDocument()
    expect(screen.getByText('Suficiente')).toBeInTheDocument()
    expect(screen.getByText('3 productos · 2 bajo mínimo')).toBeInTheDocument()
    expect(screen.getByText(/Sede América\./)).toBeInTheDocument()
    expect(screen.getByLabelText('Sede')).toHaveValue('1')
  })

  it('traduce el error del backend a un aviso legible', async () => {
    simularApi(
      reglasBase([
        {
          ruta: '/api/inventario/existencias',
          ...errorApi(403, 'acceso_sede_denegado', 'x'),
        },
      ])
    )

    renderizarConSesion(<PaginaInventario />, {
      usuario: ADMINISTRADOR,
      ruta: '/inventario',
    })

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'No tienes acceso a esa sede. Elige una de las tuyas.'
    )
    expect(
      screen.queryByText('Cargando las existencias…')
    ).not.toBeInTheDocument()
  })

  it('pagina el historial y enlaza el consumo con su cita', async () => {
    const usuario = userEvent.setup()
    const consumo = movimiento({
      id: 2,
      tipo: 'CONSUMO_ATENCION',
      cantidad: -3,
      cantidadResultante: 7,
      motivo: 'Atención de Ana Quispe',
      idCita: 5,
    })
    const traslado = movimiento({
      id: 3,
      tipo: 'TRASLADO_SALIDA',
      cantidad: -1,
      cantidadResultante: 6,
      motivo: 'Reparto',
      sedeContraparte: LIMA,
    })
    const { llamadas } = simularApi(
      reglasBase([
        {
          ruta: '/api/inventario/movimientos',
          responder: ({ ruta }) =>
            ruta.includes('pagina=1')
              ? {
                  cuerpo: paginaMovimientos([traslado], {
                    pagina: 1,
                    totalPaginas: 2,
                  }),
                }
              : {
                  cuerpo: paginaMovimientos([movimiento(), consumo], {
                    pagina: 0,
                    totalPaginas: 2,
                  }),
                },
        },
      ])
    )

    renderizarConSesion(<PaginaInventario />, {
      usuario: ADMINISTRADOR,
      ruta: '/inventario',
    })

    expect(await screen.findByText('Página 1 de 2')).toBeInTheDocument()
    expect(screen.getByText('+10')).toBeInTheDocument()
    expect(screen.getByText('-3')).toBeInTheDocument()
    expect(
      screen
        .getAllByText('Consumo por atención')
        .filter((el) => el.closest('td'))
    ).toHaveLength(1)
    expect(
      screen.getByRole('link', { name: 'Atención de Ana Quispe' })
    ).toHaveAttribute('href', '/citas/5')
    expect(screen.getByRole('button', { name: 'Anterior' })).toBeDisabled()

    await usuario.click(screen.getByRole('button', { name: 'Siguiente' }))

    expect(await screen.findByText('Página 2 de 2')).toBeInTheDocument()
    const filaTraslado = screen
      .getAllByText('Traslado (salida)')
      .find((el) => el.closest('td'))
    expect(filaTraslado).toBeInTheDocument()
    expect(filaTraslado.closest('tr')).toHaveTextContent('· Lima')
    expect(screen.getByRole('button', { name: 'Siguiente' })).toBeDisabled()
    expect(screen.getByRole('button', { name: 'Anterior' })).toBeEnabled()
    const ultima = llamadas
      .filter((l) => l.ruta.startsWith('/api/inventario/movimientos'))
      .at(-1)
    expect(ultima.ruta).toContain('idSede=1')
    expect(ultima.ruta).toContain('pagina=1')
    expect(ultima.ruta).toContain('tamano=20')
  })

  it('registra una salida con el cuerpo correcto y recarga las existencias', async () => {
    const usuario = userEvent.setup()
    let existencias = []
    const { llamadas } = simularApi(
      reglasBase([
        {
          ruta: '/api/inventario/existencias',
          responder: () => ({ cuerpo: existencias }),
        },
        {
          metodo: 'POST',
          ruta: '/api/inventario/movimientos',
          responder: () => {
            existencias = [
              {
                producto: GASAS,
                cantidad: 4,
                stockMinimo: 0,
                bajoMinimo: false,
              },
            ]
            return {
              estado: 201,
              cuerpo: movimiento({
                producto: GASAS,
                tipo: 'SALIDA',
                cantidad: -4,
              }),
            }
          },
        },
      ])
    )

    renderizarConSesion(<PaginaInventario />, {
      usuario: ADMINISTRADOR,
      ruta: '/inventario',
    })
    expect(
      await screen.findByText(/No hay productos activos/)
    ).toBeInTheDocument()
    expect(
      screen.getByText('Todavía no hay movimientos en esta sede.')
    ).toBeInTheDocument()

    await usuario.click(
      screen.getByRole('button', { name: 'Registrar movimiento' })
    )
    expect(
      screen.getByRole('heading', { name: 'Registrar movimiento' })
    ).toBeInTheDocument()

    // Sin completar nada, la pantalla lo rechaza antes de llamar a la API.
    await usuario.click(screen.getByRole('button', { name: 'Registrar' }))
    expect(screen.getByText('Elige el producto.')).toBeInTheDocument()
    expect(screen.getByText('Escribe una cantidad entera.')).toBeInTheDocument()
    expect(screen.getByText('Indica el motivo.')).toBeInTheDocument()
    expect(llamadas.some((l) => l.metodo === 'POST')).toBe(false)

    await usuario.selectOptions(screen.getByLabelText('Tipo'), 'SALIDA')
    await usuario.selectOptions(screen.getByLabelText('Producto'), '2')
    await usuario.type(screen.getByLabelText('Cantidad'), '4')
    await usuario.type(screen.getByLabelText('Motivo'), ' Rotura ')
    await usuario.click(screen.getByRole('button', { name: 'Registrar' }))

    expect(await screen.findByText('4 paquetes')).toBeInTheDocument()
    expect(
      screen.queryByRole('heading', { name: 'Registrar movimiento' })
    ).not.toBeInTheDocument()
    const alta = llamadas.find((l) => l.metodo === 'POST')
    expect(alta.ruta).toBe('/api/inventario/movimientos')
    expect(alta.cuerpo).toEqual({
      tipo: 'SALIDA',
      idSede: 1,
      idProducto: 2,
      cantidad: 4,
      motivo: 'Rotura',
    })
  })

  it('el Administrador elige la sede entre todas y traslada a otra distinta', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi(
      reglasBase([
        {
          metodo: 'POST',
          ruta: '/api/inventario/traslados',
          estado: 201,
          cuerpo: {},
        },
      ])
    )

    renderizarConSesion(<PaginaInventario />, {
      usuario: ADMINISTRADOR,
      ruta: '/inventario',
    })

    const selectorSede = await screen.findByLabelText('Sede')
    expect(
      within(selectorSede).getByRole('option', { name: 'AM · América' })
    ).toBeInTheDocument()
    expect(
      within(selectorSede).getByRole('option', { name: 'LM · Lima' })
    ).toBeInTheDocument()
    await screen.findByText(/Sede América\./)

    await usuario.selectOptions(selectorSede, '2')

    expect(await screen.findByText(/Sede Lima\./)).toBeInTheDocument()
    await waitFor(() =>
      expect(
        llamadas
          .filter((l) => l.ruta.startsWith('/api/inventario/existencias'))
          .at(-1).ruta
      ).toContain('idSede=2')
    )

    await usuario.click(screen.getByRole('button', { name: 'Trasladar' }))
    const formulario = screen
      .getByRole('heading', { name: 'Trasladar a otra sede' })
      .closest('form')
    const destino = within(formulario).getByLabelText('Sede de destino')
    expect(
      within(destino).getByRole('option', { name: 'AM · América' })
    ).toBeInTheDocument()
    expect(
      within(destino).queryByRole('option', { name: 'LM · Lima' })
    ).not.toBeInTheDocument()

    await usuario.selectOptions(
      within(formulario).getByLabelText('Producto'),
      '1'
    )
    await usuario.selectOptions(destino, '1')
    await usuario.type(within(formulario).getByLabelText('Cantidad'), '4')
    await usuario.type(within(formulario).getByLabelText('Motivo'), 'Reparto')
    await usuario.click(
      within(formulario).getByRole('button', { name: 'Trasladar' })
    )

    await waitFor(() =>
      expect(
        screen.queryByRole('heading', { name: 'Trasladar a otra sede' })
      ).not.toBeInTheDocument()
    )
    const traslado = llamadas.find((l) => l.metodo === 'POST')
    expect(traslado.ruta).toBe('/api/inventario/traslados')
    expect(traslado.cuerpo).toEqual({
      idProducto: 1,
      idSedeOrigen: 2,
      idSedeDestino: 1,
      cantidad: 4,
      motivo: 'Reparto',
    })
  })

  it('a quien no es Administrador (Recepcion incluida) no le pide nada y se lo dice', () => {
    const { llamadas } = simularApi([])

    renderizarConSesion(<PaginaInventario />, {
      usuario: RECEPCION,
      ruta: '/inventario',
    })

    expect(
      screen.getByText('Tu usuario no tiene acceso al inventario.')
    ).toBeInTheDocument()
    expect(llamadas).toHaveLength(0)
  })
})
