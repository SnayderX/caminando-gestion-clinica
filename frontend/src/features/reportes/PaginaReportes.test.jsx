import { fireEvent, screen, waitFor } from '@testing-library/react'
import { describe, expect, it, vi } from 'vitest'
import {
  ADMINISTRADOR,
  CAJA,
  errorApi,
  renderizarConSesion,
  simularApi,
} from '../../pruebas/utilidades.jsx'
import { hoyLocal, primerDiaDelMes } from './reportes.js'
import PaginaReportes from './PaginaReportes.jsx'

const AMERICA = { id: 1, codigo: 'AM', nombre: 'América', activa: true }
const KIDS = { id: 2, codigo: 'KI', nombre: 'Kids', activa: true }
const HOY = hoyLocal()
const DESDE_MES = primerDiaDelMes(HOY)

function columnas() {
  return [
    { clave: 'sede', etiqueta: 'Sede', tipo: 'TEXTO' },
    { clave: 'metodo', etiqueta: 'Método', tipo: 'TEXTO' },
    { clave: 'pagos', etiqueta: 'Pagos', tipo: 'NUMERO' },
    { clave: 'monto', etiqueta: 'Monto', tipo: 'MONEDA' },
  ]
}

const REPORTE_INGRESOS = {
  nombre: 'ingresos',
  titulo: 'Ingresos',
  descripcion: 'Pagos cobrados por método, concepto y sede.',
  filtros: { sedes: [AMERICA], desde: DESDE_MES, hasta: HOY, especialista: null },
  indicadores: [
    { etiqueta: 'Cobrado', valor: 590, tipo: 'MONEDA', detalle: null },
    { etiqueta: 'Pagos vigentes', valor: 4, tipo: 'NUMERO', detalle: null },
  ],
  etiquetaSerie: 'Cobrado por día',
  serie: [{ fecha: HOY, valor: 590 }],
  secciones: [
    {
      clave: 'por-metodo',
      titulo: 'Por método de pago',
      columnas: columnas(),
      filas: [{ sede: 'América', metodo: 'Efectivo', pagos: 2, monto: 90 }],
      totales: { pagos: 4, monto: 590 },
      textoVacio: 'Sin pagos vigentes en el rango.',
    },
  ],
  generadoPor: 'Marta Caja',
  generadoEn: `${HOY}T20:00:00Z`,
}

const REPORTE_ATENCIONES = {
  nombre: 'atenciones',
  titulo: 'Atenciones',
  descripcion: 'Atenciones por especialista y por procedimiento.',
  filtros: { sedes: [AMERICA], desde: DESDE_MES, hasta: HOY, especialista: null },
  indicadores: [{ etiqueta: 'Atenciones', valor: 1, tipo: 'NUMERO', detalle: null }],
  etiquetaSerie: 'Atenciones por día',
  serie: [{ fecha: HOY, valor: 1 }],
  secciones: [
    {
      clave: 'por-especialista',
      titulo: 'Por especialista',
      columnas: [
        { clave: 'especialista', etiqueta: 'Especialista', tipo: 'TEXTO' },
        { clave: 'atenciones', etiqueta: 'Atenciones', tipo: 'NUMERO' },
      ],
      filas: [{ especialista: 'Luis Ramos', atenciones: 1 }],
      totales: { atenciones: 1 },
      textoVacio: 'Sin atenciones en el rango.',
    },
  ],
  generadoPor: 'Marta Caja',
  generadoEn: `${HOY}T20:00:00Z`,
}

const REPORTE_VACIO = {
  ...REPORTE_INGRESOS,
  indicadores: [{ etiqueta: 'Cobrado', valor: 0, tipo: 'MONEDA', detalle: null }],
  serie: [],
  secciones: [{ ...REPORTE_INGRESOS.secciones[0], filas: [], totales: {} }],
}

function renderizarComoCaja() {
  return renderizarConSesion(<PaginaReportes />, { usuario: CAJA, ruta: '/reportes' })
}

describe('PaginaReportes', () => {
  it('carga el primer reporte con la URL exacta: la sede de Caja y el mes en curso', async () => {
    const { llamadas } = simularApi([{ ruta: '/api/reportes/ingresos', cuerpo: REPORTE_INGRESOS }])

    renderizarComoCaja()

    expect(await screen.findByText('Por método de pago')).toBeInTheDocument()
    expect(llamadas[0].ruta).toBe(`/api/reportes/ingresos?desde=${DESDE_MES}&hasta=${HOY}&idSede=1`)
    expect(screen.getAllByText('S/ 590.00').length).toBeGreaterThan(0)
    expect(screen.getByText('Efectivo')).toBeInTheDocument()
  })

  it('cambia de pestaña y de rango, cada uno con su propia consulta', async () => {
    const { llamadas } = simularApi([
      { ruta: '/api/reportes/ingresos', cuerpo: REPORTE_INGRESOS },
      { ruta: '/api/reportes/atenciones', cuerpo: REPORTE_ATENCIONES },
      { ruta: '/api/especialistas', cuerpo: [{ id: 5, nombre: 'Luis Ramos' }] },
    ])

    renderizarComoCaja()
    await screen.findByText('Por método de pago')

    fireEvent.click(screen.getByRole('tab', { name: 'Atenciones' }))
    expect(await screen.findByText('Por especialista')).toBeInTheDocument()
    expect(llamadas.some((l) => l.ruta.startsWith('/api/reportes/atenciones?'))).toBe(true)
    expect(await screen.findByRole('option', { name: 'Luis Ramos' })).toBeInTheDocument()

    fireEvent.click(screen.getByRole('button', { name: 'Hoy' }))
    await waitFor(() =>
      expect(llamadas).toContainEqual(
        expect.objectContaining({ ruta: `/api/reportes/atenciones?desde=${HOY}&hasta=${HOY}&idSede=1` })
      )
    )
  })

  it('muestra el estado vacío cuando el reporte no tiene datos', async () => {
    simularApi([{ ruta: '/api/reportes/ingresos', cuerpo: REPORTE_VACIO }])

    renderizarComoCaja()

    expect(await screen.findByText('Sin datos para ese rango y esa sede.')).toBeInTheDocument()
  })

  it('traduce el error de un rango invalido', async () => {
    simularApi([
      { ruta: '/api/reportes/ingresos', ...errorApi(400, 'reporte_rango_invalido', 'Rango inválido.') },
    ])

    renderizarComoCaja()

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'revisa que la fecha final no sea anterior a la inicial'
    )
  })

  it('descarga el CSV y abre el PDF del reporte activo', async () => {
    const { llamadas } = simularApi([
      { ruta: '/api/reportes/ingresos', cuerpo: REPORTE_INGRESOS },
      { ruta: `/api/reportes/ingresos/csv`, cuerpo: 'csv' },
      { ruta: `/api/reportes/ingresos/pdf`, cuerpo: 'pdf' },
    ])
    vi.stubGlobal('URL', { ...URL, createObjectURL: vi.fn(() => 'blob:x'), revokeObjectURL: vi.fn() })
    vi.stubGlobal('open', vi.fn())

    renderizarComoCaja()
    await screen.findByText('Por método de pago')

    fireEvent.click(screen.getByRole('button', { name: /Descargar CSV/ }))
    await waitFor(() =>
      expect(llamadas.some((l) => l.ruta.startsWith('/api/reportes/ingresos/csv?'))).toBe(true)
    )
    fireEvent.click(screen.getByRole('button', { name: /Abrir PDF/ }))
    await waitFor(() =>
      expect(llamadas.some((l) => l.ruta.startsWith('/api/reportes/ingresos/pdf?'))).toBe(true)
    )

    vi.unstubAllGlobals()
  })

  it('al Administrador le ofrece Todas las sedes por defecto', async () => {
    const { llamadas } = simularApi([
      { ruta: '/api/sedes', cuerpo: [AMERICA, KIDS] },
      { ruta: '/api/reportes/ingresos', cuerpo: { ...REPORTE_INGRESOS, filtros: { ...REPORTE_INGRESOS.filtros, sedes: [AMERICA, KIDS] } } },
    ])

    renderizarConSesion(<PaginaReportes />, { usuario: ADMINISTRADOR, ruta: '/reportes' })

    expect(await screen.findByText('Por método de pago')).toBeInTheDocument()
    expect(screen.getByLabelText('Sede')).toHaveValue('')
    expect(screen.getByRole('option', { name: 'Todas las sedes' })).toBeInTheDocument()
    expect(llamadas.find((l) => l.ruta.startsWith('/api/reportes/ingresos')).ruta).toBe(
      `/api/reportes/ingresos?desde=${DESDE_MES}&hasta=${HOY}`
    )
  })
})
