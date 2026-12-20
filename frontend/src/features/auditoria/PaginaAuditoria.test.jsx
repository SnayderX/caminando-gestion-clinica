import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'
import {
  ADMINISTRADOR,
  RECEPCION,
  errorApi,
  pagina,
  renderizarConSesion,
  simularApi,
} from '../../pruebas/utilidades.jsx'
import PaginaAuditoria from './PaginaAuditoria.jsx'

const CATALOGO = {
  acciones: ['CITA_ATENCION_REGISTRADA', 'VENTA_ANULADA', 'VENTA_REGISTRADA'],
  tiposRecurso: ['CITA', 'VENTA'],
}

const ANULACION = {
  id: 2,
  ocurridoEn: '2026-09-05T15:30:00Z',
  identificadorAcceso: 'rvargas',
  accion: 'VENTA_ANULADA',
  tipoRecurso: 'VENTA',
  idRecurso: 41,
  detalle: 'Motivo: cobro duplicado',
}

const ANTECEDENTES = {
  id: 1,
  ocurridoEn: '2026-09-04T09:00:00Z',
  identificadorAcceso: 'lmendoza',
  accion: 'ANTECEDENTES_ACTUALIZADOS',
  tipoRecurso: 'HISTORIA_CLINICA',
  idRecurso: 3,
  detalle: null,
}

function reglas(contenido, extra = {}) {
  return [
    { ruta: '/api/auditoria/catalogo', cuerpo: CATALOGO },
    { ruta: '/api/auditoria', cuerpo: pagina(contenido, extra) },
  ]
}

/** Parametro de la consulta de una llamada, ya decodificado. */
function parametro(llamada, nombre) {
  return new URLSearchParams(llamada.ruta.split('?')[1]).get(nombre)
}

function renderizarComoAdministrador() {
  return renderizarConSesion(<PaginaAuditoria />, {
    usuario: ADMINISTRADOR,
    ruta: '/auditoria',
  })
}

describe('PaginaAuditoria', () => {
  it('pide los ultimos siete dias y muestra cada accion legible, con su recurso enlazado si tiene pantalla', async () => {
    const { llamadas } = simularApi(
      reglas([ANULACION, ANTECEDENTES], { totalElementos: 2 })
    )

    renderizarComoAdministrador()

    expect(await screen.findByText('2 acciones')).toBeInTheDocument()
    const consulta = llamadas.find((l) => l.ruta.startsWith('/api/auditoria?'))
    expect(parametro(consulta, 'desde')).toMatch(/T/)
    expect(parametro(consulta, 'hasta')).toMatch(/T/)
    expect(parametro(consulta, 'tamano')).toBe('50')
    expect(parametro(consulta, 'accion')).toBeNull()

    const filas = within(screen.getByRole('table')).getAllByRole('row').slice(1)
    expect(filas).toHaveLength(2)
    expect(filas[0]).toHaveTextContent('rvargas')
    expect(filas[0]).toHaveTextContent('Venta anulada')
    expect(filas[0]).toHaveTextContent('Motivo: cobro duplicado')
    expect(
      within(filas[0]).getByRole('link', { name: 'Venta #41' })
    ).toHaveAttribute('href', '/ventas/41')

    // La historia clinica no tiene pantalla propia: se nombra, no se enlaza.
    expect(filas[1]).toHaveTextContent('Historia clínica #3')
    expect(within(filas[1]).queryByRole('link')).not.toBeInTheDocument()
    expect(filas[1]).toHaveTextContent('—')
  })

  it('los filtros se aplican al buscar, con las opciones del catalogo, y vuelven a la primera pagina', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi(reglas([ANULACION]))

    renderizarComoAdministrador()
    await screen.findByText('1 acción')

    // Las opciones salen del catalogo, legibles.
    await usuario.selectOptions(
      screen.getByLabelText('Acción'),
      'VENTA_ANULADA'
    )
    await usuario.selectOptions(screen.getByLabelText('Recurso'), 'VENTA')
    await usuario.type(screen.getByLabelText('Usuario'), 'rvar')
    await usuario.type(screen.getByLabelText('Nº de recurso'), '41')
    // Hasta aqui no se ha vuelto a consultar: los filtros van con "Buscar".
    expect(
      llamadas.filter((l) => l.ruta.startsWith('/api/auditoria?'))
    ).toHaveLength(1)

    await usuario.click(screen.getByRole('button', { name: 'Buscar' }))

    await screen.findByText('1 acción')
    const consulta = llamadas
      .filter((l) => l.ruta.startsWith('/api/auditoria?'))
      .at(-1)
    expect(parametro(consulta, 'accion')).toBe('VENTA_ANULADA')
    expect(parametro(consulta, 'tipoRecurso')).toBe('VENTA')
    expect(parametro(consulta, 'identificadorAcceso')).toBe('rvar')
    expect(parametro(consulta, 'idRecurso')).toBe('41')
    expect(parametro(consulta, 'pagina')).toBeNull()
  })

  it('desde el detalle de un recurso llega filtrada por él y sin acotar la fecha', async () => {
    const { llamadas } = simularApi(reglas([ANULACION]))

    renderizarConSesion(<PaginaAuditoria />, {
      usuario: ADMINISTRADOR,
      ruta: '/auditoria?tipoRecurso=VENTA&idRecurso=41',
    })

    await screen.findByText('1 acción')
    const consulta = llamadas.find((l) => l.ruta.startsWith('/api/auditoria?'))
    expect(parametro(consulta, 'tipoRecurso')).toBe('VENTA')
    expect(parametro(consulta, 'idRecurso')).toBe('41')
    expect(parametro(consulta, 'desde')).toBeNull()
    expect(parametro(consulta, 'hasta')).toBeNull()
    expect(screen.getByLabelText('Nº de recurso')).toHaveValue(41)
  })

  it('sin acciones lo dice, y un error de la API se traduce', async () => {
    simularApi(reglas([]))
    renderizarComoAdministrador()
    expect(
      await screen.findByText('No hay acciones registradas con estos filtros.')
    ).toBeInTheDocument()
  })

  it('un error de la API se muestra traducido en vez de una tabla vacia', async () => {
    simularApi([
      { ruta: '/api/auditoria/catalogo', cuerpo: CATALOGO },
      {
        ruta: '/api/auditoria',
        ...errorApi(
          400,
          'solicitud_invalida',
          "El parámetro 'desde' no tiene un valor válido."
        ),
      },
    ])
    renderizarComoAdministrador()
    expect(
      await screen.findByText('No se pudo cargar el registro')
    ).toBeInTheDocument()
  })

  it('a quien no es Administrador le dice que no tiene acceso sin llamar a la API', () => {
    const { llamadas } = simularApi([])
    renderizarConSesion(<PaginaAuditoria />, {
      usuario: RECEPCION,
      ruta: '/auditoria',
    })

    expect(
      screen.getByText('Tu usuario no tiene acceso al registro de auditoría.')
    ).toBeInTheDocument()
    expect(llamadas).toHaveLength(0)
  })
})
