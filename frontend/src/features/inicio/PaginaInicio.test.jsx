import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'
import {
  ADMINISTRADOR,
  CAJA,
  errorApi,
  pagina,
  renderizarConSesion,
  simularApi,
} from '../../pruebas/utilidades.jsx'
import { horaCorta } from '../citas/citas.js'
import PaginaInicio from './PaginaInicio.jsx'

const AMERICA = { id: 1, codigo: 'AM', nombre: 'América' }
const SAN_ISIDRO = { id: 2, codigo: 'SI', nombre: 'San Isidro' }
const LUIS = { id: 1, nombre: 'Luis Mendoza' }
const ANA = { id: 3, codigo: 'AM-000001', nombres: 'Ana', apellidos: 'Quispe' }
const PEDRO = { id: 4, codigo: 'AM-000002', nombres: 'Pedro', apellidos: 'Paz' }

const ESPECIALISTA = {
  id: 12,
  identificadorAcceso: 'lmendoza',
  nombre: 'Luis Mendoza',
  roles: ['ESPECIALISTA'],
  sedes: [AMERICA],
}

const HORA = 60 * 60 * 1000
/** Un instante relativo a ahora, para que "proximas" no dependa del dia de la prueba. */
const dentroDe = (horas) => new Date(Date.now() + horas * HORA).toISOString()

function cita(id, extra) {
  return {
    id,
    sede: AMERICA,
    especialista: LUIS,
    paciente: ANA,
    fechaHoraInicio: dentroDe(1),
    fechaHoraFin: dentroDe(1.5),
    duracionMinutos: 30,
    estado: 'PENDIENTE',
    motivo: null,
    procedimientoPrevisto: null,
    ...extra,
  }
}

const RESUMEN = {
  porEstado: [
    { estado: 'ATENDIDO', total: 3 },
    { estado: 'PENDIENTE', total: 2 },
    { estado: 'NO_ASISTIO', total: 1 },
  ],
}

const SIN_AVISOS = {
  avisos: [],
  umbralInasistencias: 3,
  mesesInasistencias: 6,
  stockBajoMinimo: [],
}

/** Lo que pide el turno de una sede (Recepcion y Administracion). */
function reglasTurno({
  resumen = RESUMEN,
  citas = [],
  avisos = SIN_AVISOS,
  extra = [],
} = {}) {
  return [
    {
      ruta: '/api/especialistas',
      cuerpo: [{ ...LUIS, activo: true, sedes: [AMERICA], especialidades: [] }],
    },
    { ruta: '/api/citas/resumen-del-dia', cuerpo: resumen },
    { ruta: '/api/citas', cuerpo: pagina(citas) },
    { ruta: '/api/citas/avisos-del-dia', cuerpo: avisos },
    ...extra,
  ]
}

/**
 * Cifra de un indicador, a partir de su etiqueta. La etiqueta del indicador
 * es un parrafo; "Atendidas" o "No asistió" aparecen tambien en la tabla de
 * especialistas y en el panel "El día", como celda y como texto suelto.
 */
function cifraDe(etiqueta) {
  const parrafo = screen
    .getAllByText(etiqueta)
    .find((elemento) => elemento.tagName === 'P')
  return within(parrafo.closest('div'))
}

describe('PaginaInicio · Recepción', () => {
  it('muestra las cifras del turno, la siguiente cita y las próximas pendientes', async () => {
    const proxima = cita(21, { fechaHoraInicio: dentroDe(1), paciente: ANA })
    const masTarde = cita(22, { fechaHoraInicio: dentroDe(2), paciente: PEDRO })
    const pasada = cita(23, {
      fechaHoraInicio: dentroDe(-1),
      estado: 'ATENDIDO',
      paciente: PEDRO,
    })
    const libre = cita(24, {
      fechaHoraInicio: dentroDe(3),
      estado: 'DISPONIBLE',
      paciente: null,
    })
    const { llamadas } = simularApi(
      reglasTurno({ citas: [masTarde, pasada, libre, proxima] })
    )

    renderizarConSesion(<PaginaInicio />)

    expect(screen.getByRole('heading', { level: 1 })).toHaveTextContent(
      /, Rocío$/
    )
    expect(await screen.findByText(/Sede América/)).toBeInTheDocument()
    await waitFor(() =>
      expect(cifraDe('Citas de hoy').getByText('6')).toBeInTheDocument()
    )
    expect(cifraDe('Atendidas').getByText('3')).toBeInTheDocument()
    // Pedido de la clinica del 2026-12-15: «programadas», no «atendidas».
    expect(screen.getByText(/Llevas 3 de 6 citas programadas\./)).toBeInTheDocument()
    expect(cifraDe('Por atender').getByText('2')).toBeInTheDocument()
    expect(cifraDe('No asistió').getByText('1')).toBeInTheDocument()
    expect(screen.getByText('requiere seguimiento')).toBeInTheDocument()
    expect(await screen.findByText('1 especialista')).toBeInTheDocument()
    expect(
      screen.getByText(
        `la siguiente a las ${horaCorta(proxima.fechaHoraInicio)}`
      )
    ).toBeInTheDocument()

    // Proximas: solo Pendientes por venir, de mas cercana a mas lejana, con su especialista.
    const proximas = screen
      .getByRole('heading', { name: 'Próximas citas' })
      .closest('section')
    const filas = within(proximas).getAllByRole('listitem')
    expect(filas).toHaveLength(2)
    expect(filas[0]).toHaveTextContent('Ana Quispe')
    expect(filas[0]).toHaveTextContent('AM-000001 · Luis Mendoza')
    expect(filas[1]).toHaveTextContent('Pedro Paz')
    expect(
      within(proximas).queryByText('Sin paciente asignado')
    ).not.toBeInTheDocument()
    expect(
      within(proximas).getByRole('link', { name: 'Ver la agenda' })
    ).toHaveAttribute('href', '/citas')

    // Cada especialista abre su columna en la Agenda, ya filtrada.
    const especialistas = screen
      .getByRole('heading', { name: 'Especialistas en consulta' })
      .closest('section')
    expect(
      within(especialistas).getByRole('link', { name: /Luis Mendoza/ })
    ).toHaveAttribute('href', '/citas?idSede=1&idEspecialista=1')

    // Sin selector de sede, con "Nueva cita" y los accesos rapidos.
    expect(screen.queryByLabelText('Sede')).not.toBeInTheDocument()
    expect(screen.getByRole('link', { name: /Nueva cita/ })).toHaveAttribute(
      'href',
      '/citas/nueva'
    )
    expect(
      screen.getByRole('link', { name: /Registrar paciente/ })
    ).toHaveAttribute('href', '/pacientes/nuevo')
    // Todo se pide para la sede de la sesion y acotado a hoy.
    for (const ruta of [
      '/api/citas/resumen-del-dia',
      '/api/citas?',
      '/api/citas/avisos-del-dia',
    ]) {
      const llamada = llamadas.find((l) => l.ruta.startsWith(ruta))
      expect(llamada.ruta).toContain('idSede=1')
      expect(llamada.ruta).toContain('desde=')
      expect(llamada.ruta).toContain('hasta=')
    }
  })

  it('lista los especialistas activos con sus citas de hoy, las atendidas y la siguiente, y resume el día', async () => {
    const proxima = cita(21, { fechaHoraInicio: dentroDe(1), paciente: ANA })
    const atendida = cita(23, {
      fechaHoraInicio: dentroDe(-1),
      estado: 'ATENDIDO',
      paciente: PEDRO,
    })
    const libre = cita(24, {
      fechaHoraInicio: dentroDe(3),
      estado: 'DISPONIBLE',
      paciente: null,
    })
    const inactivo = {
      id: 9,
      nombre: 'Prueba Inactiva',
      activo: false,
      sedes: [AMERICA],
      especialidades: [],
    }
    const sinCitas = {
      id: 5,
      nombre: 'Carmen Rojas',
      activo: true,
      sedes: [AMERICA],
      especialidades: ['Terapia general'],
    }
    simularApi([
      {
        ruta: '/api/especialistas',
        cuerpo: [
          sinCitas,
          inactivo,
          {
            ...LUIS,
            activo: true,
            sedes: [AMERICA],
            especialidades: ['Podología'],
          },
        ],
      },
      ...reglasTurno({ citas: [proxima, atendida, libre] }),
    ])

    renderizarConSesion(<PaginaInicio />)

    const tabla = await screen.findByRole('table')
    const filas = within(tabla).getAllByRole('row').slice(1)
    // Por nombre; el inactivo no aparece (ADR-094).
    expect(filas).toHaveLength(2)
    expect(filas[0]).toHaveTextContent('Carmen Rojas')
    expect(filas[0]).toHaveTextContent('Terapia general')
    expect(filas[0]).toHaveTextContent('Sin más citas hoy')
    expect(filas[1]).toHaveTextContent('Luis Mendoza')
    // Las citas de hoy no cuentan la franja libre; la siguiente es la pendiente por venir.
    const celdas = within(filas[1]).getAllByRole('cell')
    expect(celdas[0]).toHaveTextContent('2')
    expect(celdas[1]).toHaveTextContent('1')
    expect(celdas[2]).toHaveTextContent(
      `${horaCorta(proxima.fechaHoraInicio)} · Ana Quispe`
    )
    expect(screen.queryByText('Prueba Inactiva')).not.toBeInTheDocument()

    // "El día" de la Agenda, con el recuento por estado de la sede.
    const dia = screen
      .getByRole('heading', { name: 'El día' })
      .closest('section')
    expect(dia).toHaveTextContent('citas en la sede América')
    expect(within(dia).getByText('Pendientes').closest('li')).toHaveTextContent(
      '1'
    )
    expect(within(dia).getByText('Libres').closest('li')).toHaveTextContent('1')
  })

  it('dice con quién está en consulta el especialista que pasó una cita a consulta', async () => {
    const enCurso = cita(30, {
      fechaHoraInicio: new Date(Date.now() - 10 * 60000).toISOString(),
      fechaHoraFin: new Date(Date.now() + 20 * 60000).toISOString(),
      paciente: PEDRO,
      // Manual (pedido del 2026-12-14): no depende de la hora ni de la confirmacion.
      enConsultaDesde: new Date(Date.now() - 5 * 60000).toISOString(),
    })
    simularApi(
      reglasTurno({
        citas: [
          enCurso,
          cita(31, { fechaHoraInicio: dentroDe(2), paciente: ANA }),
        ],
      })
    )

    renderizarConSesion(<PaginaInicio />)

    const tabla = await screen.findByRole('table')
    const fila = within(tabla).getAllByRole('row')[1]
    expect(fila).toHaveTextContent(
      `En consulta con Pedro Paz desde las ${horaCorta(enCurso.enConsultaDesde)}`
    )
    expect(fila).not.toHaveTextContent('Ana Quispe')
  })

  it('sin citas pendientes lo dice, y un estado ausente del resumen cuenta como cero', async () => {
    simularApi(
      reglasTurno({
        resumen: { porEstado: [{ estado: 'ATENDIDO', total: 1 }] },
        citas: [],
      })
    )

    renderizarConSesion(<PaginaInicio />)

    expect(
      await screen.findByText('No quedan citas pendientes por hoy.')
    ).toBeInTheDocument()
    await waitFor(() =>
      expect(cifraDe('Citas de hoy').getByText('1')).toBeInTheDocument()
    )
    expect(cifraDe('Por atender').getByText('0')).toBeInTheDocument()
    expect(cifraDe('No asistió').getByText('0')).toBeInTheDocument()
    expect(screen.queryByText('requiere seguimiento')).not.toBeInTheDocument()
    expect(
      screen.queryByRole('heading', { name: 'Avisos' })
    ).not.toBeInTheDocument()
  })

  it('muestra los avisos del día: inasistencias, historias sin documentos y stock bajo mínimo (RB-13)', async () => {
    simularApi(
      reglasTurno({
        avisos: {
          avisos: [
            { paciente: ANA, tipo: 'SIN_DOCUMENTOS', cantidad: null },
            { paciente: PEDRO, tipo: 'INASISTENCIAS_RECURRENTES', cantidad: 3 },
          ],
          umbralInasistencias: 3,
          mesesInasistencias: 6,
          stockBajoMinimo: [
            {
              producto: {
                id: 7,
                nombre: 'Gasas estériles',
                unidad: 'unidades',
              },
              cantidad: 2,
              stockMinimo: 10,
            },
          ],
        },
      })
    )

    renderizarConSesion(<PaginaInicio />)

    const avisos = (
      await screen.findByRole('heading', { name: 'Avisos' })
    ).closest('section')
    const filas = within(avisos).getAllByRole('listitem')
    // Agrupados por tipo, del mas urgente al mas rutinario.
    expect(filas).toHaveLength(3)
    expect(filas[0]).toHaveTextContent(
      'Pedro Paz acumula 3 inasistencias en 6 meses.'
    )
    expect(filas[1]).toHaveTextContent(
      'Gasas estériles está bajo mínimo: quedan 2 unidades de 10.'
    )
    expect(filas[2]).toHaveTextContent(
      'Ana Quispe no tiene documentos en su historia clínica.'
    )
    expect(
      within(avisos).getByRole('link', { name: 'Ana Quispe' })
    ).toHaveAttribute('href', '/pacientes/3')
  })
})

describe('PaginaInicio · errores del turno', () => {
  it('si las cifras del turno no cargan, lo dice en vez de dejar los indicadores vacíos', async () => {
    // La primera regla que coincide gana: el error va delante de la base.
    simularApi([
      {
        ruta: '/api/citas/resumen-del-dia',
        ...errorApi(403, 'acceso_sede_denegado', 'x'),
      },
      ...reglasTurno(),
    ])

    renderizarConSesion(<PaginaInicio />)

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'No tienes acceso a esa sede. Elige una de las tuyas.'
    )
  })

  it('el Especialista también ve el fallo de sus propias citas', async () => {
    simularApi([
      { ruta: '/api/citas/mias/resumen-del-dia', cuerpo: RESUMEN },
      { ruta: '/api/citas/mias', ...errorApi(500, 'error_interno', 'x') },
    ])

    renderizarConSesion(<PaginaInicio />, { usuario: ESPECIALISTA })

    expect(await screen.findByRole('alert')).toHaveTextContent(
      /No se pudo cargar el turno/
    )
  })
})

describe('PaginaInicio · Administrador', () => {
  it('elige la sede con un selector que arranca en la primera y consulta el turno de la elegida', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi(
      reglasTurno({
        extra: [{ ruta: '/api/sedes', cuerpo: [AMERICA, SAN_ISIDRO] }],
      })
    )

    renderizarConSesion(<PaginaInicio />, { usuario: ADMINISTRADOR })

    const selector = await screen.findByLabelText('Sede')
    expect(selector).toHaveValue('1')
    expect(await screen.findByText(/Sede América/)).toBeInTheDocument()
    await waitFor(() =>
      expect(cifraDe('Citas de hoy').getByText('6')).toBeInTheDocument()
    )

    await usuario.selectOptions(selector, '2')

    expect(await screen.findByText(/Sede San Isidro/)).toBeInTheDocument()
    await waitFor(() =>
      expect(
        llamadas
          .filter((l) => l.ruta.startsWith('/api/citas/resumen-del-dia'))
          .at(-1).ruta
      ).toContain('idSede=2')
    )

    await usuario.selectOptions(selector, '')
    expect(
      screen.getByText('Elige una sede para ver su turno.')
    ).toBeInTheDocument()
    expect(screen.queryByText('Citas de hoy')).not.toBeInTheDocument()
  })

  it('si no se pueden cargar las sedes, lo avisa y no consulta ningún turno', async () => {
    const { llamadas } = simularApi([
      { ruta: '/api/sedes', ...errorApi(403, 'acceso_denegado', 'x') },
    ])

    renderizarConSesion(<PaginaInicio />, { usuario: ADMINISTRADOR })

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Tu usuario no tiene permisos para esta operación.'
    )
    expect(
      screen.queryByText('Elige una sede para ver su turno.')
    ).not.toBeInTheDocument()
    expect(llamadas.map((l) => l.ruta.split('?')[0])).toEqual(['/api/sedes'])
  })
})

describe('PaginaInicio · Especialista', () => {
  it('ve solo sus propias citas, sin sede, sin "Nueva cita" ni accesos rápidos (RB-25)', async () => {
    const propia = cita(31, { paciente: ANA })
    const { llamadas } = simularApi([
      {
        ruta: '/api/citas/mias/resumen-del-dia',
        cuerpo: { porEstado: [{ estado: 'PENDIENTE', total: 1 }] },
      },
      { ruta: '/api/citas/mias', cuerpo: pagina([propia]) },
    ])

    renderizarConSesion(<PaginaInicio />, { usuario: ESPECIALISTA })

    expect(screen.getByRole('heading', { level: 1 })).toHaveTextContent(
      /, Luis$/
    )
    await waitFor(() =>
      expect(cifraDe('Citas de hoy').getByText('1')).toBeInTheDocument()
    )
    const proximas = screen
      .getByRole('heading', { name: 'Próximas citas' })
      .closest('section')
    const fila = await within(proximas).findByRole('listitem')
    expect(fila).toHaveTextContent('Ana Quispe')
    expect(fila).toHaveTextContent('AM-000001')
    expect(fila).not.toHaveTextContent('Luis Mendoza')
    // "El día" resume sus propias citas.
    expect(
      screen.getByRole('heading', { name: 'El día' }).closest('section')
    ).toHaveTextContent('cita tuya hoy')

    expect(screen.queryByText(/Sede América/)).not.toBeInTheDocument()
    expect(screen.queryByLabelText('Sede')).not.toBeInTheDocument()
    expect(
      screen.queryByRole('link', { name: /Nueva cita/ })
    ).not.toBeInTheDocument()
    expect(
      screen.queryByRole('heading', { name: 'Accesos rápidos' })
    ).not.toBeInTheDocument()
    expect(
      screen.queryByRole('heading', { name: 'Avisos' })
    ).not.toBeInTheDocument()
    expect(llamadas.every((l) => l.ruta.startsWith('/api/citas/mias'))).toBe(
      true
    )
  })
})

describe('PaginaInicio · Caja', () => {
  it('ve el turno de su sede en solo lectura: cifras y próximas citas, sin "Nueva cita", accesos rápidos ni avisos (ADR-117)', async () => {
    const proxima = cita(41, { paciente: ANA })
    simularApi(reglasTurno({ citas: [proxima] }))

    renderizarConSesion(<PaginaInicio />, { usuario: CAJA })

    expect(screen.getByRole('heading', { level: 1 })).toHaveTextContent(
      /, Marta$/
    )
    expect(await screen.findByText(/Sede América/)).toBeInTheDocument()
    await waitFor(() =>
      expect(cifraDe('Citas de hoy').getByText('6')).toBeInTheDocument()
    )
    const proximas = screen
      .getByRole('heading', { name: 'Próximas citas' })
      .closest('section')
    expect(await within(proximas).findByText('Ana Quispe')).toBeInTheDocument()

    // Sin selector de sede (Caja no es Administrador, ADR-055) ni acciones de gestión.
    expect(screen.queryByLabelText('Sede')).not.toBeInTheDocument()
    expect(
      screen.queryByRole('link', { name: /Nueva cita/ })
    ).not.toBeInTheDocument()
    expect(
      screen.queryByRole('heading', { name: 'Accesos rápidos' })
    ).not.toBeInTheDocument()
    expect(
      screen.queryByRole('heading', { name: 'Avisos' })
    ).not.toBeInTheDocument()
  })
})
