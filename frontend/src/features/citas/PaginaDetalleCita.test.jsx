import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { Route, Routes } from 'react-router-dom'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import {
  RECEPCION,
  ADMINISTRADOR,
  CAJA,
  errorApi,
  pagina,
  renderizarConSesion,
  simularApi,
} from '../../pruebas/utilidades.jsx'
import PaginaDetalleCita from './PaginaDetalleCita.jsx'

const AMERICA = { id: 1, codigo: 'AM', nombre: 'América' }

const ANA = {
  id: 3,
  codigo: 'AM-000001',
  nombres: 'Ana',
  apellidos: 'Quispe',
  dni: '74372817',
  celular: '999111222',
}

const ESPECIALISTA = {
  id: 20,
  identificadorAcceso: 'lmendoza',
  nombre: 'Luis Mendoza',
  roles: ['ESPECIALISTA'],
  sedes: [AMERICA],
}

const GUANTES = {
  id: 2,
  nombre: 'Guantes',
  unidad: 'par',
  uso: 'INSUMO',
  activo: true,
}

const QUIROPODIA = {
  id: 9,
  nombre: 'Quiropodia',
  especialidades: [{ id: 1, nombre: 'Podología' }],
  duracionSugeridaMinutos: 45,
  precioReferencia: 60,
  activo: true,
  insumos: [{ producto: GUANTES, cantidad: 1 }],
}

const VENDAJE = {
  ...QUIROPODIA,
  id: 12,
  nombre: 'Vendaje',
  especialidades: [{ id: 2, nombre: 'Terapia general' }],
  insumos: [],
}

const ESPECIALISTAS = [
  {
    id: 1,
    nombre: 'Luis Mendoza',
    activo: true,
    sedes: [AMERICA],
    especialidades: ['Podología'],
  },
]

const CITA = {
  id: 5,
  sede: AMERICA,
  especialista: { id: 1, nombre: 'Luis Mendoza' },
  paciente: ANA,
  fechaHoraInicio: new Date('2026-03-10T10:00').toISOString(),
  fechaHoraFin: new Date('2026-03-10T10:30').toISOString(),
  duracionMinutos: 30,
  estado: 'PENDIENTE',
  observacionInasistencia: null,
  motivo: 'Control',
  procedimientoPrevisto: { id: 9, nombre: 'Quiropodia' },
}

/** Lo que pide el formulario de atencion para saber que puede registrar (RB-27, RB-28). */
const CATALOGO = [
  // Sin movimientos: el historial de cambios (ADR-124) no se muestra.
  { ruta: /^\/api\/citas\/\d+\/historial$/, cuerpo: [] },
  { ruta: '/api/procedimientos', cuerpo: [QUIROPODIA, VENDAJE] },
  { ruta: '/api/especialistas', cuerpo: ESPECIALISTAS },
  { ruta: '/api/productos', cuerpo: [GUANTES] },
]

function renderizarDetalle(opciones = {}) {
  return renderizarConSesion(
    <Routes>
      <Route path="/citas/:id" element={<PaginaDetalleCita />} />
    </Routes>,
    { ruta: '/citas/5', ...opciones }
  )
}

// La cita de las pruebas es del 2026-03-10 a las 10:00: el reloj se fija
// antes, para que se vea Pendiente y no «Sin registrar» (estado unico,
// 2026-12-14). Los bloques que necesitan otra hora la fijan ellos.
beforeEach(() => {
  vi.useFakeTimers({ toFake: ['Date'] })
  vi.setSystemTime(new Date('2026-03-10T08:00:00'))
})
afterEach(() => {
  vi.useRealTimers()
})

describe('PaginaDetalleCita', () => {
  it('solo el Administrador ve el acceso a la auditoría de la cita (ADR-109)', async () => {
    simularApi([{ ruta: '/api/citas/5', cuerpo: CITA }, ...CATALOGO])
    renderizarDetalle({ usuario: ADMINISTRADOR })
    expect(
      await screen.findByRole('link', { name: 'Ver en auditoría' })
    ).toHaveAttribute('href', '/auditoria?tipoRecurso=CITA&idRecurso=5')
  })

  // Curaciones de «cualquier podólogo» (decisión del 2026-12-10).
  it('una cita sin asignar: Recepción la asigna antes de registrar la atención', async () => {
    simularApi([{ ruta: '/api/citas/5', cuerpo: { ...CITA, especialista: null } }, ...CATALOGO])
    renderizarDetalle()
    expect(await screen.findByText(/La cita está sin asignar/)).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Asignar especialista' })).toHaveAttribute(
      'href',
      '/citas/5/reprogramar'
    )
    expect(
      screen.queryByRole('button', { name: 'Registrar atención en nombre del especialista' })
    ).not.toBeInTheDocument()
  })

  it('Recepción no ve el acceso a la auditoría', async () => {
    simularApi([{ ruta: '/api/citas/5', cuerpo: CITA }, ...CATALOGO])
    renderizarDetalle()
    await screen.findByRole('link', { name: '← Citas y agenda' })
    expect(
      screen.queryByRole('link', { name: 'Ver en auditoría' })
    ).not.toBeInTheDocument()
  })

  it('muestra la carga y luego los datos de una cita pendiente con sus acciones', async () => {
    simularApi([{ ruta: '/api/citas/5', cuerpo: CITA }, ...CATALOGO])

    renderizarDetalle()

    expect(screen.getByText('Cargando la cita…')).toBeInTheDocument()
    expect(await screen.findByText('Pendiente')).toBeInTheDocument()
    // Cada dato con su nombre (2026-12-16): paciente, quien atiende, sede y motivo.
    expect(screen.getByText('Atiende').nextElementSibling).toHaveTextContent('Luis Mendoza')
    expect(screen.getByText('Sede').nextElementSibling).toHaveTextContent('AM · América')
    expect(screen.getByText('Motivo').nextElementSibling).toHaveTextContent('Control')
    expect(screen.getByRole('link', { name: 'Ana Quispe' })).toHaveAttribute(
      'href',
      '/pacientes/3'
    )
    expect(screen.getByText(/Procedimiento previsto/)).toHaveTextContent(
      'Quiropodia · el especialista lo confirma o cambia al atender.'
    )

    expect(
      screen.getByRole('link', { name: 'Modificar / reprogramar' })
    ).toHaveAttribute('href', '/citas/5/reprogramar')
    expect(screen.getByRole('button', { name: 'Cancelar cita' })).toBeEnabled()
    expect(
      screen.getByRole('button', { name: 'Registrar inasistencia' })
    ).toBeEnabled()
    // Recepcion solo registra la cita: el formulario de atencion espera detras de un boton.
    expect(
      screen.queryByRole('heading', { name: 'Registrar atención' })
    ).not.toBeInTheDocument()
    await userEvent
      .setup()
      .click(
        screen.getByRole('button', {
          name: 'Registrar atención en nombre del especialista',
        })
      )
    expect(
      screen.getByRole('heading', { name: 'Registrar atención' })
    ).toBeInTheDocument()
  })

  it('dice en qué va la cita, qué toca y si le toca a quien la mira (2026-12-16)', async () => {
    simularApi([{ ruta: '/api/citas/5', cuerpo: CITA }, ...CATALOGO])
    renderizarDetalle()

    const recorrido = (await screen.findByRole('heading', { name: 'En qué va la cita' })).closest('section')
    expect(within(recorrido).getByText('Agendada')).toHaveTextContent('Agendada (hecho)')
    expect(within(recorrido).getByText('En consulta').closest('li')).toHaveAttribute('aria-current', 'step')
    expect(within(recorrido).getByText('Te toca a ti')).toBeInTheDocument()
    // Cada tarjeta dice quien la hace.
    const pago = screen.getByRole('heading', { name: 'Pago' }).closest('section')
    expect(within(pago).getByText('Recepción')).toBeInTheDocument()
  })

  it('a Caja le dice quién da el siguiente paso, no que le toca', async () => {
    simularApi([{ ruta: '/api/citas/5', cuerpo: CITA }, ...CATALOGO])
    renderizarDetalle({ usuario: CAJA })

    const recorrido = (await screen.findByRole('heading', { name: 'En qué va la cita' })).closest('section')
    expect(within(recorrido).queryByText('Te toca a ti')).not.toBeInTheDocument()
    expect(within(recorrido).getByText(/^Lo hace:/)).toBeInTheDocument()
  })

  it('Caja consulta la cita sin acciones de gestión (RF-21, ADR-117)', async () => {
    simularApi([{ ruta: '/api/citas/5', cuerpo: CITA }, ...CATALOGO])

    renderizarDetalle({ usuario: CAJA })

    expect(await screen.findByText('Pendiente')).toBeInTheDocument()
    expect(screen.queryByRole('heading', { name: 'Cambiar o cancelar la cita' })).not.toBeInTheDocument()
    expect(
      screen.queryByRole('link', { name: 'Modificar / reprogramar' })
    ).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Cancelar cita' })).not.toBeInTheDocument()
    expect(
      screen.queryByRole('button', { name: 'Registrar atención en nombre del especialista' })
    ).not.toBeInTheDocument()
  })

  it('traduce el error al abrir la cita y deja volver a la agenda', async () => {
    simularApi([
      { ruta: '/api/citas/5', ...errorApi(404, 'cita_no_encontrada', 'x') },
    ])

    renderizarDetalle()

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Esta cita ya no existe.'
    )
    expect(
      screen.getByRole('link', { name: /Citas y agenda/ })
    ).toHaveAttribute('href', '/citas')
    expect(screen.queryByText('Cancelar cita')).not.toBeInTheDocument()
  })

  it('cancela la cita solo tras confirmar y deja de ofrecer acciones', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi([
      { ruta: '/api/citas/5', cuerpo: CITA },
      {
        metodo: 'PUT',
        ruta: '/api/citas/5/cancelar',
        cuerpo: { ...CITA, estado: 'CANCELADO' },
      },
      ...CATALOGO,
    ])

    renderizarDetalle()
    await usuario.click(
      await screen.findByRole('button', { name: 'Cancelar cita' })
    )
    // Pregunta con su propio dialogo, con el foco en lo seguro: «Volver».
    const dialogo = screen.getByRole('alertdialog', { name: '¿Cancelar esta cita?' })
    expect(within(dialogo).getByRole('button', { name: 'Volver' })).toHaveFocus()
    await usuario.click(within(dialogo).getByRole('button', { name: 'Volver' }))

    expect(screen.queryByRole('alertdialog')).not.toBeInTheDocument()
    expect(llamadas.some((l) => l.metodo === 'PUT')).toBe(false)
    expect(screen.getByText('Pendiente')).toBeInTheDocument()

    await usuario.click(screen.getByRole('button', { name: 'Cancelar cita' }))
    await usuario.click(
      within(screen.getByRole('alertdialog')).getByRole('button', { name: 'Cancelar cita' })
    )

    expect(await screen.findByText('Cancelado')).toBeInTheDocument()
    expect(
      llamadas.some(
        (l) => l.metodo === 'PUT' && l.ruta === '/api/citas/5/cancelar'
      )
    ).toBe(true)
    expect(
      screen.queryByRole('button', { name: 'Cancelar cita' })
    ).not.toBeInTheDocument()
    expect(
      screen.queryByRole('heading', { name: 'Registrar atención' })
    ).not.toBeInTheDocument()
  })

  it('una cita pendiente de confirmación se confirma o se marca No confirmado, con una sola etiqueta de estado (2026-12-14)', async () => {
    const usuario = userEvent.setup()
    const POR_CONFIRMAR = { ...CITA, confirmacion: 'PENDIENTE_CONFIRMACION' }
    const { llamadas } = simularApi([
      { ruta: '/api/citas/5', cuerpo: POR_CONFIRMAR },
      {
        metodo: 'PUT',
        ruta: '/api/citas/5/confirmacion',
        responder: ({ cuerpo }) => ({
          cuerpo: { ...CITA, confirmacion: cuerpo.confirmacion },
        }),
      },
      ...CATALOGO,
    ])

    renderizarDetalle()

    // Por confirmar se ve solo «Pendiente».
    expect(await screen.findByText('Pendiente')).toBeInTheDocument()
    expect(screen.queryByText('Pendiente de confirmación')).not.toBeInTheDocument()
    expect(
      screen.getByText(/Falta llamar al paciente para confirmar la cita\./)
    ).toBeInTheDocument()
    await usuario.click(screen.getByRole('button', { name: 'Confirmar cita' }))

    // Confirmada, «Confirmado» reemplaza a «Pendiente».
    expect(await screen.findByText('Confirmado')).toBeInTheDocument()
    expect(screen.queryByText('Pendiente')).not.toBeInTheDocument()
    expect(llamadas.find((l) => l.metodo === 'PUT').cuerpo).toEqual({
      confirmacion: 'CONFIRMADO',
    })
    // Ya confirmada, solo queda el camino contrario.
    expect(
      screen.queryByRole('button', { name: 'Confirmar cita' })
    ).not.toBeInTheDocument()
    await usuario.click(
      screen.getByRole('button', { name: 'Marcar No confirmado' })
    )

    // «No confirmado» vuelve a verse como «Pendiente».
    expect(await screen.findByText('Pendiente')).toBeInTheDocument()
    expect(screen.queryByText('Confirmado')).not.toBeInTheDocument()
    // Sin confirmar se atiende igual: las acciones de la cita siguen ahi.
    expect(
      screen.getByRole('button', { name: 'Cancelar cita' })
    ).toBeInTheDocument()
  })

  it('una Pendiente que nació sin confirmación también se confirma desde Acciones (decisión del 2026-12-14)', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi([
      { ruta: '/api/citas/5', cuerpo: CITA },
      { metodo: 'PUT', ruta: '/api/citas/5/confirmacion', cuerpo: { ...CITA, confirmacion: 'CONFIRMADO' } },
      ...CATALOGO,
    ])

    renderizarDetalle()

    const acciones = (await screen.findByRole('heading', { name: 'Confirmación por teléfono' })).closest('section')
    expect(within(acciones).getByText(/Falta llamar al paciente para confirmar la cita\./)).toBeInTheDocument()
    await usuario.click(within(acciones).getByRole('button', { name: 'Confirmar cita' }))

    expect(llamadas.some((l) => l.metodo === 'PUT' && l.ruta === '/api/citas/5/confirmacion')).toBe(true)
    await waitFor(() =>
      expect(screen.queryByRole('button', { name: 'Confirmar cita' })).not.toBeInTheDocument()
    )
  })

  it('asigna un paciente a una franja disponible, que pasa a pendiente', async () => {
    const usuario = userEvent.setup()
    const disponible = {
      ...CITA,
      estado: 'DISPONIBLE',
      paciente: null,
      procedimientoPrevisto: null,
    }
    const { llamadas } = simularApi([
      { ruta: '/api/citas/5', cuerpo: disponible },
      { ruta: '/api/pacientes', cuerpo: pagina([ANA]) },
      {
        metodo: 'PUT',
        ruta: '/api/citas/5/asignar',
        cuerpo: { ...disponible, estado: 'PENDIENTE', paciente: ANA },
      },
      ...CATALOGO,
    ])

    renderizarDetalle()

    expect(await screen.findByText('Disponible')).toBeInTheDocument()
    expect(screen.getByText(/Sin paciente asignado/)).toBeInTheDocument()
    expect(
      screen.queryByRole('button', { name: 'Registrar inasistencia' })
    ).not.toBeInTheDocument()

    // Recepcion suele tener el celular de quien llama (reunion del 2026-09-04): se busca por el
    // y el resultado lo muestra para confirmar que es la persona.
    await usuario.type(screen.getByLabelText('Buscar paciente'), '9991')
    const candidato = await screen.findByRole('button', { name: /Ana Quispe/ })
    expect(candidato).toHaveTextContent('999 111 222')
    expect(
      llamadas.find((l) => l.ruta.startsWith('/api/pacientes?')).ruta
    ).toContain('busqueda=9991')
    await usuario.click(candidato)

    expect(await screen.findByText('Pendiente')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Ana Quispe' })).toHaveAttribute(
      'href',
      '/pacientes/3'
    )
    const asignacion = llamadas.find((l) => l.ruta === '/api/citas/5/asignar')
    expect(asignacion).toMatchObject({
      metodo: 'PUT',
      cuerpo: { idPaciente: 3 },
    })
  })

  it('el especialista registra la atencion con el procedimiento previsto y sus insumos propuestos', async () => {
    const usuario = userEvent.setup()
    let estado = 'PENDIENTE'
    const atencion = {
      id: 40,
      idCita: 5,
      observacion: null,
      diagnostico: 'Uña encarnada',
      indicaciones: null,
      dolorInicio: 4,
      proximaCitaDias: null,
      procedimientos: [{ id: 9, nombre: 'Quiropodia', precio: 60 }],
      fotos: [],
      sesion: null,
      insumos: [{ producto: GUANTES, cantidad: 1 }],
      importeTotal: 60,
      registradaEn: new Date('2026-03-10T10:40').toISOString(),
      registradaPor: 'Luis Mendoza',
      modificadaEn: null,
      modificadaPor: null,
      editablePorUsuarioActual: true,
    }
    const { llamadas } = simularApi([
      {
        ruta: '/api/citas/5',
        responder: () => ({ cuerpo: { ...CITA, estado } }),
      },
      {
        metodo: 'POST',
        ruta: '/api/citas/5/atencion',
        responder: () => {
          estado = 'ATENDIDO'
          return { estado: 201, cuerpo: atencion }
        },
      },
      { ruta: '/api/citas/5/atencion', cuerpo: atencion },
      { ruta: '/api/citas/5/atencion/recetas', cuerpo: [] },
      {
        ruta: '/api/citas/5/atencion/procedimientos-sugeridos',
        cuerpo: { delPaquete: [], masUsados: [QUIROPODIA.id] },
      },
      ...CATALOGO,
    ])

    renderizarDetalle({ usuario: ESPECIALISTA })

    // Sin la seccion de gestion de agenda: eso es de Recepcion (RB-25).
    expect(
      await screen.findByRole('heading', { name: 'Registrar atención' })
    ).toBeInTheDocument()
    expect(
      screen.queryByRole('heading', { name: 'Cambiar o cancelar la cita' })
    ).not.toBeInTheDocument()

    // Solo los procedimientos de su especialidad (RB-27), con el previsto ya
    // marcado (ADR-103) y arriba, entre los sugeridos (2026-12-16).
    const sugeridos = await screen.findByRole('group', { name: 'Sugeridos' })
    expect(within(sugeridos).getByLabelText('Quiropodia Previsto')).toBeChecked()
    expect(screen.queryByLabelText('Vendaje')).not.toBeInTheDocument()
    // Y los insumos que ese procedimiento declara consumir, como propuesta (RB-28).
    expect(screen.getByLabelText('Producto')).toHaveValue('2')
    expect(screen.getByLabelText('Cantidad (par)')).toHaveValue(1)

    await usuario.type(screen.getByLabelText('Diagnóstico'), 'Uña encarnada')
    await usuario.type(screen.getByLabelText('Dolor al inicio (0 a 10)'), '4')
    await usuario.click(
      screen.getByRole('button', { name: 'Registrar atención' })
    )

    expect(await screen.findByText('Atendido')).toBeInTheDocument()
    const registro = llamadas.find((l) => l.metodo === 'POST')
    expect(registro.cuerpo).toEqual({
      observacion: null,
      diagnostico: 'Uña encarnada',
      indicaciones: null,
      dolorInicio: 4,
      proximaCitaDias: null,
      idsProcedimientos: [9],
      vincularAlPlan: false,
      evolucion: null,
      insumos: [{ idProducto: 2, cantidad: 1 }],
    })

    // La atencion registrada se muestra con su importe (ADR-104: solo los procedimientos se cobran).
    expect(await screen.findByText('Quiropodia (S/ 60.00)')).toBeInTheDocument()
    expect(screen.getByText('S/ 60.00')).toBeInTheDocument()
    expect(screen.getByText('1 par · Guantes')).toBeInTheDocument()
    expect(screen.getByText('4 / 10')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Corregir' })).toBeInTheDocument()
  })

  it('muestra el rechazo del backend cuando la accion ya no es posible', async () => {
    const usuario = userEvent.setup()
    simularApi([
      { ruta: '/api/citas/5', cuerpo: CITA },
      {
        metodo: 'PUT',
        ruta: '/api/citas/5/no-asistio',
        ...errorApi(409, 'estado_cita_invalido', 'x'),
      },
      ...CATALOGO,
    ])

    renderizarDetalle({ usuario: RECEPCION })
    await usuario.click(
      await screen.findByRole('button', { name: 'Registrar inasistencia' })
    )

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'La cita cambió de estado y ya no admite esta acción. Actualiza la página.'
    )
    // La cita sigue como estaba, con sus acciones disponibles.
    expect(screen.getByText('Pendiente')).toBeInTheDocument()
    await waitFor(() =>
      expect(
        screen.getByRole('button', { name: 'Registrar inasistencia' })
      ).toBeEnabled()
    )
  })
})

describe('PaginaDetalleCita: cambiar de especialista (2026-12-14)', () => {
  it('se cambia desde el detalle, a la misma hora y sin motivo', async () => {
    const usuario = userEvent.setup()
    const MARIA = { id: 2, nombre: 'María Torres', activo: true, sedes: [AMERICA], especialidades: ['Podología'] }
    const { llamadas } = simularApi([
      { ruta: '/api/especialistas', cuerpo: [...ESPECIALISTAS, MARIA] },
      {
        metodo: 'PUT',
        ruta: '/api/citas/5',
        cuerpo: { ...CITA, especialista: { id: 2, nombre: 'María Torres' }, procedimientoPrevisto: null },
      },
      { ruta: '/api/citas/5', cuerpo: CITA },
      ...CATALOGO,
    ])

    renderizarDetalle()

    const selector = await screen.findByRole('combobox', { name: 'Quién atiende' })
    await waitFor(() => expect(selector).toBeEnabled())
    expect(selector).toHaveValue('1')
    await usuario.selectOptions(selector, '2')

    await waitFor(() => expect(llamadas.some((l) => l.metodo === 'PUT')).toBe(true))
    expect(llamadas.find((l) => l.metodo === 'PUT').cuerpo).toEqual({
      idEspecialista: 2,
      fechaHoraInicio: CITA.fechaHoraInicio,
      duracionMinutos: 30,
      idProcedimientoPrevisto: null,
    })
    await waitFor(() => expect(screen.getByRole('combobox', { name: 'Quién atiende' })).toHaveValue('2'))
  })

  it('dice al lado de cada especialista si está libre u ocupado a esa hora (2026-12-16)', async () => {
    const MARIA = { id: 2, nombre: 'María Torres', activo: true, sedes: [AMERICA], especialidades: ['Podología'] }
    const ROSA = { id: 3, nombre: 'Rosa Vidal', activo: true, sedes: [AMERICA], especialidades: ['Podología'] }
    // María tiene otra cita que se cruza con la de las 10:00; Rosa, una a las 11:00.
    const agendas = {
      2: [{ id: 8, estado: 'PENDIENTE', fechaHoraInicio: '2026-03-10T15:15:00Z', fechaHoraFin: '2026-03-10T15:45:00Z' }],
      3: [{ id: 9, estado: 'PENDIENTE', fechaHoraInicio: '2026-03-10T16:00:00Z', fechaHoraFin: '2026-03-10T16:30:00Z' }],
    }
    simularApi([
      { ruta: '/api/especialistas', cuerpo: [...ESPECIALISTAS, MARIA, ROSA] },
      {
        ruta: /\/api\/citas\/agenda-especialista/,
        responder: ({ ruta }) => ({
          cuerpo: { citas: agendas[new URL(ruta, 'http://x').searchParams.get('idEspecialista')] },
        }),
      },
      { ruta: '/api/citas/5', cuerpo: { ...CITA, fechaHoraInicio: '2026-03-10T15:00:00Z', fechaHoraFin: '2026-03-10T15:30:00Z' } },
      ...CATALOGO,
    ])

    renderizarDetalle()

    expect(await screen.findByRole('option', { name: 'María Torres · Ocupado a esa hora' })).toBeInTheDocument()
    expect(screen.getByRole('option', { name: 'Rosa Vidal · Libre' })).toBeInTheDocument()
    expect(screen.getByRole('option', { name: 'Luis Mendoza · Atiende ahora' })).toBeInTheDocument()
  })

  it('vuelve a «Cualquier podólogo» y conserva lo previsto (2026-12-15)', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi([
      { ruta: '/api/especialistas', cuerpo: ESPECIALISTAS },
      { metodo: 'PUT', ruta: '/api/citas/5', cuerpo: { ...CITA, especialista: null } },
      { ruta: '/api/citas/5', cuerpo: CITA },
      ...CATALOGO,
    ])

    renderizarDetalle()

    const selector = await screen.findByRole('combobox', { name: 'Quién atiende' })
    await waitFor(() => expect(selector).toBeEnabled())
    await usuario.selectOptions(selector, 'Cualquier podólogo (sin asignar)')

    await waitFor(() => expect(llamadas.some((l) => l.metodo === 'PUT')).toBe(true))
    expect(llamadas.find((l) => l.metodo === 'PUT').cuerpo).toEqual({
      idEspecialista: null,
      fechaHoraInicio: CITA.fechaHoraInicio,
      duracionMinutos: 30,
      idProcedimientoPrevisto: CITA.procedimientoPrevisto?.id ?? null,
    })
    await waitFor(() => expect(screen.getByRole('combobox', { name: 'Quién atiende' })).toHaveValue(''))
  })

  it('si el nuevo ya tiene cita a esa hora pide confirmar y, confirmado, la cambia cruzada (2026-12-15)', async () => {
    const usuario = userEvent.setup()
    const MARIA = { id: 2, nombre: 'María Torres', activo: true, sedes: [AMERICA], especialidades: ['Podología'] }
    const { llamadas } = simularApi([
      { ruta: '/api/especialistas', cuerpo: [...ESPECIALISTAS, MARIA] },
      {
        metodo: 'PUT',
        ruta: '/api/citas/5',
        responder: ({ cuerpo }) =>
          cuerpo.permitirCruce
            ? { cuerpo: { ...CITA, especialista: { id: 2, nombre: 'María Torres' } } }
            : errorApi(409, 'cita_superpuesta', 'x'),
      },
      { ruta: '/api/citas/5', cuerpo: CITA },
      ...CATALOGO,
    ])

    renderizarDetalle()

    const selector = await screen.findByRole('combobox', { name: 'Quién atiende' })
    await waitFor(() => expect(selector).toBeEnabled())
    await usuario.selectOptions(selector, '2')

    const aviso = await screen.findByRole('alertdialog', { name: 'Esta cita se cruza con otra' })
    expect(aviso).toHaveTextContent('María Torres ya tiene otra cita en ese horario.')
    await usuario.click(within(aviso).getByRole('button', { name: 'Registrar igual' }))

    await waitFor(() => expect(screen.getByRole('combobox', { name: 'Quién atiende' })).toHaveValue('2'))
    expect(llamadas.filter((l) => l.metodo === 'PUT').map((l) => l.cuerpo.permitirCruce)).toEqual([undefined, true])
  })
})

describe('PaginaDetalleCita: procedimientos de la atención (2026-12-15)', () => {
  const KIDS = { id: 2, codigo: 'KI', nombre: 'Kids' }
  const DE_APOYO = { id: 7, nombre: 'Elisa Huerta', activo: true, sedes: [KIDS], especialidades: ['Podología'] }
  const ONICO = { ...QUIROPODIA, id: 13, nombre: 'Onicocriptosis', insumos: [] }

  it('con un podólogo de apoyo de otra sede ofrece sus procedimientos y deja filtrarlos por nombre', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi([
      { ruta: '/api/citas/5', cuerpo: { ...CITA, especialista: { id: 7, nombre: 'Elisa Huerta' }, procedimientoPrevisto: null } },
      { ruta: /^\/api\/citas\/\d+\/historial$/, cuerpo: [] },
      { ruta: '/api/procedimientos', cuerpo: [QUIROPODIA, ONICO, VENDAJE] },
      { ruta: '/api/especialistas', cuerpo: [...ESPECIALISTAS, DE_APOYO] },
      { ruta: '/api/productos', cuerpo: [GUANTES] },
    ])

    renderizarDetalle()
    await usuario.click(
      await screen.findByRole('button', { name: 'Registrar atención en nombre del especialista' })
    )

    // Antes solo se miraban los especialistas de la sede de la cita y la lista salia vacia.
    expect(await screen.findByLabelText('Quiropodia')).toBeInTheDocument()
    expect(screen.getByLabelText('Onicocriptosis')).toBeInTheDocument()
    expect(screen.queryByLabelText('Vendaje')).not.toBeInTheDocument()
    expect(llamadas.some((l) => l.ruta === '/api/especialistas')).toBe(true)

    // Filtrar por nombre, sin tildes ni mayusculas; lo marcado sigue a la vista.
    await usuario.click(screen.getByLabelText('Quiropodia'))
    await usuario.type(screen.getByRole('searchbox', { name: 'Filtrar procedimientos' }), 'ONICO')
    expect(screen.getByLabelText('Onicocriptosis')).toBeInTheDocument()
    expect(screen.getByLabelText('Quiropodia')).toBeChecked()
    await usuario.clear(screen.getByRole('searchbox', { name: 'Filtrar procedimientos' }))
    await usuario.click(screen.getByLabelText('Quiropodia'))
    await usuario.type(screen.getByRole('searchbox', { name: 'Filtrar procedimientos' }), 'onico')
    expect(screen.queryByLabelText('Quiropodia')).not.toBeInTheDocument()
    await usuario.type(screen.getByRole('searchbox', { name: 'Filtrar procedimientos' }), 'zzz')
    expect(screen.getByText('Ningún procedimiento coincide con «onicozzz».')).toBeInTheDocument()
  })
})

describe('PaginaDetalleCita: historial de cambios (ADR-124)', () => {
  it('muestra cada movimiento con su motivo, quien y cuando', async () => {
    simularApi([
      {
        ruta: '/api/citas/5/historial',
        cuerpo: [
          {
            id: 2,
            especialistaAnterior: { id: 1, nombre: 'Luis Mendoza' },
            especialistaNuevo: { id: 2, nombre: 'María Torres' },
            inicioAnterior: new Date('2026-03-10T09:00').toISOString(),
            inicioNuevo: new Date('2026-03-10T10:00').toISOString(),
            duracionAnterior: 30,
            duracionNueva: 30,
            motivo: 'Luis tuvo una emergencia',
            realizadoPor: 'Rosa Recepción',
            realizadoEn: new Date('2026-03-09T18:00').toISOString(),
          },
        ],
      },
      { ruta: '/api/citas/5', cuerpo: CITA },
      ...CATALOGO,
    ])

    renderizarDetalle()

    const titulo = await screen.findByRole('heading', { name: 'Historial de cambios' })
    const historial = titulo.closest('section')
    expect(historial).toHaveTextContent('con Luis Mendoza')
    expect(historial).toHaveTextContent('con María Torres')
    expect(historial).toHaveTextContent('Luis tuvo una emergencia')
    expect(historial).toHaveTextContent('Rosa Recepción')
  })

  it('una cita que estaba «Sin asignar» muestra su cambio sin romper la pantalla (2026-12-14)', async () => {
    simularApi([
      {
        ruta: '/api/citas/5/historial',
        cuerpo: [
          {
            id: 3,
            especialistaAnterior: null,
            especialistaNuevo: { id: 2, nombre: 'María Torres' },
            inicioAnterior: new Date('2026-03-10T10:00').toISOString(),
            inicioNuevo: new Date('2026-03-10T10:00').toISOString(),
            duracionAnterior: 60,
            duracionNueva: 60,
            motivo: 'Asignar',
            realizadoPor: 'Rosa Recepción',
            realizadoEn: new Date('2026-03-09T18:00').toISOString(),
          },
        ],
      },
      { ruta: '/api/citas/5', cuerpo: CITA },
      ...CATALOGO,
    ])

    renderizarDetalle()

    const titulo = await screen.findByRole('heading', { name: 'Historial de cambios' })
    const historial = titulo.closest('section')
    expect(historial).toHaveTextContent('con Sin asignar')
    expect(historial).toHaveTextContent('con María Torres')
  })

  it('sin movimientos no muestra la tarjeta', async () => {
    simularApi([{ ruta: '/api/citas/5', cuerpo: CITA }, ...CATALOGO])
    renderizarDetalle()
    await screen.findByText('Pendiente')
    expect(screen.queryByRole('heading', { name: 'Historial de cambios' })).not.toBeInTheDocument()
  })
})

describe('PaginaDetalleCita: terminar ahora (ADR-122)', () => {
  afterEach(() => {
    vi.useRealTimers()
    vi.restoreAllMocks()
  })

  function aLas(hora) {
    vi.useFakeTimers({ toFake: ['Date'] })
    vi.setSystemTime(new Date(`2026-03-10T${hora}:00`))
  }

  it('Recepción termina la cita en curso tras confirmar y la tarjeta desaparece', async () => {
    aLas('10:15')
    const usuario = userEvent.setup()
    const terminada = {
      ...CITA,
      fechaHoraFin: new Date('2026-03-10T10:15').toISOString(),
      duracionMinutos: 15,
    }
    const { llamadas } = simularApi([
      { ruta: '/api/citas/5', cuerpo: CITA },
      { metodo: 'PUT', ruta: '/api/citas/5/terminar', cuerpo: terminada },
      ...CATALOGO,
    ])

    renderizarDetalle({ usuario: RECEPCION })
    expect(await screen.findByRole('heading', { name: 'En curso' })).toBeInTheDocument()
    await usuario.click(screen.getByRole('button', { name: 'Terminar ahora' }))
    await usuario.click(
      within(screen.getByRole('alertdialog', { name: '¿Terminar la cita ahora?' })).getByRole('button', {
        name: 'Terminar ahora',
      })
    )

    expect(llamadas.some((l) => l.metodo === 'PUT' && l.ruta === '/api/citas/5/terminar')).toBe(true)
    await waitFor(() =>
      expect(screen.queryByRole('button', { name: 'Terminar ahora' })).not.toBeInTheDocument()
    )
  })

  it('el Especialista también la ve; Caja no', async () => {
    aLas('10:15')
    simularApi([{ ruta: '/api/citas/5', cuerpo: CITA }, ...CATALOGO])
    const { unmount } = renderizarDetalle({ usuario: ESPECIALISTA })
    expect(await screen.findByRole('button', { name: 'Terminar ahora' })).toBeInTheDocument()
    unmount()

    renderizarDetalle({ usuario: CAJA })
    await screen.findByText(/Control/)
    expect(screen.queryByRole('button', { name: 'Terminar ahora' })).not.toBeInTheDocument()
  })

  it('no se ofrece antes de empezar ni después de la hora de fin', async () => {
    aLas('09:50')
    simularApi([{ ruta: '/api/citas/5', cuerpo: CITA }, ...CATALOGO])
    const { unmount } = renderizarDetalle({ usuario: RECEPCION })
    await screen.findByRole('heading', { name: 'Cambiar o cancelar la cita' })
    expect(screen.queryByRole('button', { name: 'Terminar ahora' })).not.toBeInTheDocument()
    unmount()

    aLas('10:40')
    renderizarDetalle({ usuario: RECEPCION })
    await screen.findByRole('heading', { name: 'Cambiar o cancelar la cita' })
    expect(screen.queryByRole('button', { name: 'Terminar ahora' })).not.toBeInTheDocument()
  })
})

describe('PaginaDetalleCita: pago de la cita (ADR-114)', () => {
  const ATENDIDA = {
    ...CITA,
    estado: 'ATENDIDO',
    estadoCobro: 'PENDIENTE_DE_COBRO',
    importeACobrar: 60,
    pago: null,
  }
  const PAGO = {
    id: 70,
    tipo: 'ATENCION',
    importeOriginal: 60,
    descuento: 0,
    motivoDescuento: null,
    monto: 60,
    metodo: 'YAPE',
    concepto: 'Atención · Cita 5 · AM-000001 Ana Quispe',
    estado: 'REGISTRADO',
    registradoPor: 'Rocío Vargas',
    registradoEn: new Date('2026-03-10T11:00').toISOString(),
    anuladoPor: null,
    anuladoEn: null,
    motivoAnulacion: null,
  }
  const ATENCION = {
    id: 40,
    idCita: 5,
    observacion: null,
    diagnostico: null,
    indicaciones: null,
    dolorInicio: null,
    proximaCitaDias: null,
    procedimientos: [{ id: 9, nombre: 'Quiropodia', precio: 60 }],
    fotos: [],
    sesion: null,
    insumos: [],
    importeTotal: 60,
    registradaEn: new Date('2026-03-10T10:40').toISOString(),
    registradaPor: 'Luis Mendoza',
    modificadaEn: null,
    modificadaPor: null,
    editablePorUsuarioActual: false,
  }
  const RUTAS_ATENCION = [
    { ruta: '/api/citas/5/atencion', cuerpo: ATENCION },
    { ruta: '/api/citas/5/atencion/recetas', cuerpo: [] },
  ]

  // Se registro con el especialista equivocado (pedido del 2026-12-16).
  it('Recepción corrige quién atendió una cita ya atendida, el mismo día', async () => {
    const usuario = userEvent.setup()
    const MARIA = { id: 2, nombre: 'María Torres', activo: true, sedes: [AMERICA], especialidades: ['Podología'] }
    const { llamadas } = simularApi([
      { ruta: '/api/especialistas', cuerpo: [...ESPECIALISTAS, MARIA] },
      { ruta: /\/api\/citas\/agenda-especialista/, cuerpo: { citas: [] } },
      {
        metodo: 'PUT',
        ruta: '/api/citas/5/atencion/especialista',
        cuerpo: { ...ATENDIDA, especialista: { id: 2, nombre: 'María Torres' } },
      },
      { ruta: '/api/citas/5', cuerpo: ATENDIDA },
      ...RUTAS_ATENCION,
      ...CATALOGO,
    ])

    renderizarDetalle()

    await screen.findByRole('heading', { name: '¿La atendió otro especialista?' })
    const selector = screen.getByRole('combobox', { name: 'Quién la atendió' })
    // Sin «Cualquier podólogo»: una cita atendida la atendió alguien.
    expect(within(selector).queryByRole('option', { name: /sin asignar/ })).not.toBeInTheDocument()
    await waitFor(() => expect(selector).toBeEnabled())
    await usuario.selectOptions(selector, '2')

    await waitFor(() => expect(llamadas.some((l) => l.metodo === 'PUT')).toBe(true))
    expect(llamadas.find((l) => l.metodo === 'PUT')).toMatchObject({
      ruta: '/api/citas/5/atencion/especialista',
      cuerpo: { idEspecialista: 2 },
    })
  })

  it('un día después, Recepción ya no corrige quién atendió; Administración sí', async () => {
    vi.setSystemTime(new Date('2026-03-11T09:00:00'))
    simularApi([{ ruta: '/api/citas/5', cuerpo: ATENDIDA }, ...RUTAS_ATENCION, ...CATALOGO])

    const { unmount } = renderizarDetalle()
    await screen.findByRole('heading', { name: 'Pago' })
    expect(screen.queryByRole('heading', { name: '¿La atendió otro especialista?' })).not.toBeInTheDocument()
    unmount()

    renderizarDetalle({ usuario: ADMINISTRADOR })
    expect(await screen.findByRole('heading', { name: '¿La atendió otro especialista?' })).toBeInTheDocument()
  })

  // Receta con productos de venta (decision del 2026-12-10).
  it('Recepción ve la receta del especialista y vende sus productos con un clic', async () => {
    const usuario = userEvent.setup()
    simularApi([
      { ruta: '/api/citas/5', cuerpo: ATENDIDA },
      { ruta: '/api/citas/5/atencion', cuerpo: ATENCION },
      {
        ruta: '/api/citas/5/atencion/recetas',
        cuerpo: [
          {
            id: 1,
            idCita: 5,
            idPaciente: 3,
            idDocumento: 8,
            nombreArchivo: 'receta.pdf',
            especialista: { id: 20, nombre: 'Luis Mendoza' },
            emitidaPor: 'Luis Mendoza',
            emitidaEn: '2026-12-10T15:00:00Z',
            lineas: [
              { medicamento: 'Crema podológica', idProducto: 7, cantidad: 2 },
              { medicamento: 'Ibuprofeno 400 mg', idProducto: null, cantidad: null },
            ],
          },
        ],
      },
      ...CATALOGO,
    ])

    renderizarConSesion(
      <Routes>
        <Route path="/citas/:id" element={<PaginaDetalleCita />} />
        <Route path="/ventas" element={<p>Pantalla de ventas</p>} />
      </Routes>,
      { ruta: '/citas/5' }
    )

    expect(await screen.findByText('Crema podológica · cantidad: 2')).toBeInTheDocument()
    await usuario.click(screen.getByRole('button', { name: 'Vender productos' }))
    expect(await screen.findByText('Pantalla de ventas')).toBeInTheDocument()
  })

  // Vender productos al cobrar (pedido del 2026-12-16): una venta aparte, sin salir de la cita.
  it('con la cita ya cobrada, Recepción vende aparte lo que el paciente pida después', async () => {
    const usuario = userEvent.setup()
    const CREMA = { id: 7, nombre: 'Crema podológica', uso: 'VENTA', activo: true, precioVenta: 25 }
    const { llamadas } = simularApi([
      { ruta: '/api/citas/5/pago/productos', cuerpo: [] },
      { ruta: '/api/citas/5', cuerpo: { ...ATENDIDA, estadoCobro: 'PAGADA', pago: PAGO } },
      ...RUTAS_ATENCION,
      { ruta: '/api/productos', cuerpo: [GUANTES, CREMA] },
      { metodo: 'POST', ruta: '/api/ventas', estado: 201, cuerpo: { id: 41, total: 50 } },
      ...CATALOGO,
    ])
    renderizarDetalle()

    const tarjeta = (await screen.findByRole('heading', { name: 'Vender algo más' })).closest('section')
    expect(within(tarjeta).getByText('Recepción')).toBeInTheDocument()
    await usuario.click(within(tarjeta).getByRole('button', { name: 'Registrar una venta' }))

    const producto = await within(tarjeta).findByLabelText('Producto')
    expect(producto).not.toHaveTextContent('Guantes')
    expect(within(tarjeta).getByText(/Se descuentan del inventario de América/)).toBeInTheDocument()
    await usuario.selectOptions(producto, '7')
    await usuario.clear(within(tarjeta).getByLabelText('Cantidad'))
    await usuario.type(within(tarjeta).getByLabelText('Cantidad'), '2')
    await usuario.click(within(tarjeta).getByRole('radio', { name: 'Efectivo' }))
    await usuario.click(within(tarjeta).getByRole('button', { name: 'Registrar venta' }))

    expect(await within(tarjeta).findByRole('status')).toHaveTextContent('Venta registrada por S/ 50.00')
    expect(within(tarjeta).getByRole('link', { name: 'Ver la venta' })).toHaveAttribute('href', '/ventas/41')
    const alta = llamadas.find((llamada) => llamada.metodo === 'POST' && llamada.ruta === '/api/ventas')
    expect(alta.cuerpo).toEqual({
      idSede: 1,
      idPaciente: 3,
      lineas: [{ idProducto: 7, cantidad: 2 }],
      metodoPago: 'EFECTIVO',
    })
    // El pago de la cita no cambia: la venta va aparte.
    expect(llamadas.some((llamada) => llamada.metodo !== 'GET' && llamada.ruta.startsWith('/api/citas/5/pago'))).toBe(
      false
    )
  })

  it('sin cobrar todavía, los productos se suman al cobro de la atención (2026-12-16)', async () => {
    const usuario = userEvent.setup()
    const CREMA = { id: 7, nombre: 'Crema podológica', uso: 'VENTA', activo: true, precioVenta: 14 }
    const { llamadas } = simularApi([
      { metodo: 'POST', ruta: '/api/citas/5/pago', estado: 201, cuerpo: { ...ATENDIDA, estadoCobro: 'PAGADA', pago: PAGO } },
      { ruta: '/api/citas/5/pago/productos', cuerpo: [] },
      { ruta: '/api/citas/5', cuerpo: ATENDIDA },
      ...RUTAS_ATENCION,
      { ruta: '/api/productos', cuerpo: [GUANTES, CREMA] },
      ...CATALOGO,
    ])
    renderizarDetalle()

    const tarjeta = (await screen.findByRole('heading', { name: 'Pago' })).closest('section')
    // Antes de cobrar no hay venta aparte: va en el cobro.
    expect(screen.queryByRole('heading', { name: 'Vender algo más' })).not.toBeInTheDocument()
    await usuario.click(within(tarjeta).getByRole('checkbox', { name: 'El paciente lleva productos' }))
    await usuario.selectOptions(await within(tarjeta).findByLabelText('Producto'), '7')
    await usuario.clear(within(tarjeta).getByLabelText('Cantidad'))
    await usuario.type(within(tarjeta).getByLabelText('Cantidad'), '2')
    expect(within(tarjeta).getByText(/Total a cobrar/)).toHaveTextContent(
      'Total a cobrar: S/ 88.00 (atención S/ 60.00 + productos S/ 28.00)'
    )
    await usuario.click(within(tarjeta).getByRole('button', { name: 'Registrar cobro' }))

    await waitFor(() => expect(llamadas.some((l) => l.metodo === 'POST')).toBe(true))
    expect(llamadas.find((l) => l.metodo === 'POST').cuerpo).toMatchObject({
      metodoPago: 'EFECTIVO',
      productos: [{ idProducto: 7, cantidad: 2 }],
    })
  })

  it('el pago dice qué productos se cobraron con la atención y el total', async () => {
    simularApi([
      {
        ruta: '/api/citas/5/pago/productos',
        cuerpo: [
          {
            id: 41,
            total: 28,
            pago: { metodo: 'EFECTIVO', monto: 28, partes: [{ metodo: 'EFECTIVO', monto: 28 }] },
            lineas: [{ producto: { id: 7, nombre: 'Crema podológica' }, cantidad: 2, precioUnitario: 14, importe: 28 }],
          },
        ],
      },
      { ruta: '/api/citas/5', cuerpo: { ...ATENDIDA, estadoCobro: 'PAGADA', pago: PAGO } },
      ...RUTAS_ATENCION,
      ...CATALOGO,
    ])
    renderizarDetalle({ usuario: CAJA })

    expect(await screen.findByText('Crema podológica × 2 · S/ 28.00')).toBeInTheDocument()
    expect(screen.getByText('Cobrado por la atención').nextSibling).toHaveTextContent('S/ 60.00')
    expect(screen.getByText('Total cobrado').nextSibling).toHaveTextContent('S/ 88.00')
    // El metodo dice lo que el paciente pago con cada uno, atencion y productos juntos.
    expect(screen.getByText('Método').nextSibling).toHaveTextContent('Yape · S/ 60.00')
    expect(screen.getByText('Método').nextSibling).toHaveTextContent('Efectivo · S/ 28.00')
  })

  it('Caja no vende desde la cita', async () => {
    simularApi([{ ruta: '/api/citas/5', cuerpo: ATENDIDA }, ...RUTAS_ATENCION, ...CATALOGO])
    renderizarDetalle({ usuario: CAJA })
    await screen.findByRole('heading', { name: 'Pago' })
    expect(screen.queryByRole('heading', { name: 'Vender algo más' })).not.toBeInTheDocument()
  })

  it('la atención dice qué sesión del paquete usó el procedimiento (ADR-125)', async () => {
    simularApi([
      { ruta: '/api/citas/5', cuerpo: { ...ATENDIDA, estadoCobro: 'SIN_IMPORTE', importeACobrar: null } },
      {
        ruta: '/api/citas/5/atencion',
        cuerpo: {
          ...ATENCION,
          importeTotal: 0,
          procedimientos: [
            {
              id: 9,
              nombre: 'Quiropodia',
              precio: 60,
              paquete: { idPaquete: 7, nombre: 'Quiropodia x10', numero: 3, sesiones: 10 },
            },
          ],
        },
      },
      { ruta: '/api/citas/5/atencion/recetas', cuerpo: [] },
      ...CATALOGO,
    ])

    renderizarDetalle()

    expect(await screen.findByText('Quiropodia (Quiropodia x10, sesión 3 de 10)')).toBeInTheDocument()
  })

  it('una cita pendiente sin atención no tiene importe y lo dice', async () => {
    simularApi([
      { ruta: '/api/citas/5', cuerpo: { ...CITA, estadoCobro: 'SIN_IMPORTE', importeACobrar: null, pago: null } },
      ...CATALOGO,
    ])

    renderizarDetalle()

    expect(await screen.findByRole('heading', { name: 'Pago' })).toBeInTheDocument()
    expect(screen.getByText('Sin importe todavía')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Registrar cobro' })).not.toBeInTheDocument()
  })

  it('Recepción divide el cobro entre efectivo y transferencia, y las partes deben sumar el total', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi([
      { ruta: '/api/citas/5', cuerpo: ATENDIDA },
      {
        metodo: 'POST',
        ruta: '/api/citas/5/pago',
        responder: () => ({
          estado: 201,
          cuerpo: {
            ...ATENDIDA,
            estadoCobro: 'PAGADA',
            pago: {
              ...PAGO,
              metodo: null,
              partes: [
                { metodo: 'EFECTIVO', monto: 20 },
                { metodo: 'TRANSFERENCIA', monto: 40 },
              ],
            },
          },
        }),
      },
      ...RUTAS_ATENCION,
      ...CATALOGO,
    ])

    renderizarDetalle()

    await usuario.click(await screen.findByRole('checkbox', { name: 'Dividir el pago' }))
    expect(screen.queryByRole('radio', { name: 'Yape' })).not.toBeInTheDocument()
    await usuario.type(screen.getByLabelText('Monto en soles del método 1'), '20')
    await usuario.type(screen.getByLabelText('Monto en soles del método 2'), '30')
    expect(screen.getByText('Falta asignar S/ 10.00.')).toBeInTheDocument()
    await usuario.click(screen.getByRole('button', { name: 'Registrar cobro' }))
    expect(screen.getByText('Las partes suman S/ 50.00 y el total es S/ 60.00.')).toBeInTheDocument()
    expect(llamadas.filter((l) => l.metodo === 'POST')).toHaveLength(0)

    // Cada parte, S/ 1.00 o mas y en decimos (decision del 2026-12-12), aunque sumen.
    await usuario.clear(screen.getByLabelText('Monto en soles del método 1'))
    await usuario.type(screen.getByLabelText('Monto en soles del método 1'), '29.85')
    await usuario.clear(screen.getByLabelText('Monto en soles del método 2'))
    await usuario.type(screen.getByLabelText('Monto en soles del método 2'), '30.15')
    await usuario.click(screen.getByRole('button', { name: 'Registrar cobro' }))
    expect(screen.getByText('Cada parte es de S/ 1.00 o más, en décimos (1.10, 1.20, 1.30…).')).toBeInTheDocument()
    expect(llamadas.filter((l) => l.metodo === 'POST')).toHaveLength(0)

    await usuario.clear(screen.getByLabelText('Monto en soles del método 1'))
    await usuario.type(screen.getByLabelText('Monto en soles del método 1'), '20')
    await usuario.clear(screen.getByLabelText('Monto en soles del método 2'))
    await usuario.type(screen.getByLabelText('Monto en soles del método 2'), '40')
    expect(screen.getByText('Las partes suman el total.')).toBeInTheDocument()
    await usuario.click(screen.getByRole('button', { name: 'Registrar cobro' }))

    expect(await screen.findByText('Pagada')).toBeInTheDocument()
    expect(llamadas.find((l) => l.metodo === 'POST').cuerpo).toEqual({
      partes: [
        { metodo: 'EFECTIVO', monto: 20 },
        { metodo: 'TRANSFERENCIA', monto: 40 },
      ],
      descuento: null,
      motivoDescuento: null,
    })
    expect(screen.getByText('Efectivo · S/ 20.00')).toBeInTheDocument()
    expect(screen.getByText('Transferencia · S/ 40.00')).toBeInTheDocument()
  })

  it('Recepción cobra la atención con el método elegido y sin descuento', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi([
      { ruta: '/api/citas/5', cuerpo: ATENDIDA },
      {
        metodo: 'POST',
        ruta: '/api/citas/5/pago',
        responder: () => ({
          estado: 201,
          cuerpo: { ...ATENDIDA, estadoCobro: 'PAGADA', pago: PAGO },
        }),
      },
      ...RUTAS_ATENCION,
      ...CATALOGO,
    ])

    renderizarDetalle()

    expect(await screen.findByText('Pendiente de cobro')).toBeInTheDocument()
    expect(screen.getByText('Total a cobrar:')).toHaveTextContent('S/ 60.00')
    await usuario.click(screen.getByRole('radio', { name: 'Yape' }))
    await usuario.click(screen.getByRole('button', { name: 'Registrar cobro' }))

    expect(await screen.findByText('Pagada')).toBeInTheDocument()
    expect(llamadas.find((l) => l.metodo === 'POST').cuerpo).toEqual({
      metodoPago: 'YAPE',
      descuento: null,
      motivoDescuento: null,
    })
    expect(screen.getByText('Yape')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Anular pago' })).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Registrar cobro' })).not.toBeInTheDocument()
  })

  it('Recepción cambia el precio a cobrar, más alto o más bajo y sin motivo (2026-12-15)', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi([
      { ruta: '/api/citas/5', cuerpo: ATENDIDA },
      {
        metodo: 'POST',
        ruta: '/api/citas/5/pago',
        responder: ({ cuerpo }) => ({
          estado: 201,
          cuerpo: {
            ...ATENDIDA,
            estadoCobro: 'PAGADA',
            pago: {
              ...PAGO,
              metodo: cuerpo.metodoPago,
              descuento: 60 - cuerpo.precio,
              motivoDescuento: null,
              monto: cuerpo.precio,
            },
          },
        }),
      },
      ...RUTAS_ATENCION,
      ...CATALOGO,
    ])

    renderizarDetalle()
    await screen.findByText('Pendiente de cobro')
    // El descuento con motivo da paso al precio editable, que propone el de la lista.
    expect(screen.queryByLabelText('Aplicar descuento')).not.toBeInTheDocument()
    const precio = screen.getByLabelText('Precio a cobrar (S/)')
    expect(precio).toHaveValue(60)

    await usuario.clear(precio)
    await usuario.click(screen.getByRole('button', { name: 'Registrar cobro' }))
    expect(screen.getByText('Indica el precio en soles: cero o más.')).toBeInTheDocument()
    expect(llamadas.some((l) => l.metodo === 'POST')).toBe(false)

    await usuario.type(precio, '75')
    expect(screen.getByText('Total a cobrar:')).toHaveTextContent('S/ 75.00')
    expect(screen.getByText('Precio de lista: S/ 60.00.')).toBeInTheDocument()
    await usuario.click(screen.getByRole('button', { name: 'Registrar cobro' }))

    expect(await screen.findByText('Pagada')).toBeInTheDocument()
    expect(llamadas.find((l) => l.metodo === 'POST').cuerpo).toEqual({
      metodoPago: 'EFECTIVO',
      descuento: null,
      motivoDescuento: null,
      precio: 75,
    })
    expect(screen.getByText('De S/ 60.00 a S/ 75.00')).toBeInTheDocument()
  })

  it('sin cambiar el precio el cobro no lo envía', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi([
      { ruta: '/api/citas/5', cuerpo: ATENDIDA },
      {
        metodo: 'POST',
        ruta: '/api/citas/5/pago',
        estado: 201,
        cuerpo: { ...ATENDIDA, estadoCobro: 'PAGADA', pago: PAGO },
      },
      ...RUTAS_ATENCION,
      ...CATALOGO,
    ])

    renderizarDetalle()
    await screen.findByText('Pendiente de cobro')
    await usuario.click(screen.getByRole('button', { name: 'Registrar cobro' }))
    expect(await screen.findByText('Pagada')).toBeInTheDocument()
    expect(llamadas.find((l) => l.metodo === 'POST').cuerpo).not.toHaveProperty('precio')
  })

  it('anula el pago con motivo y la cita queda cobrable de nuevo', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi([
      { ruta: '/api/citas/5', cuerpo: { ...ATENDIDA, estadoCobro: 'PAGADA', pago: PAGO } },
      {
        metodo: 'PUT',
        ruta: '/api/citas/5/pago/anular',
        cuerpo: {
          ...ATENDIDA,
          estadoCobro: 'PAGO_ANULADO',
          pago: {
            ...PAGO,
            estado: 'ANULADO',
            anuladoPor: 'Rocío Vargas',
            anuladoEn: new Date('2026-03-10T12:00').toISOString(),
            motivoAnulacion: 'Método equivocado',
          },
        },
      },
      ...RUTAS_ATENCION,
      ...CATALOGO,
    ])

    renderizarDetalle()
    await screen.findByText('Pagada')
    await usuario.click(screen.getByRole('button', { name: 'Anular pago' }))
    expect(screen.getByText('Indica por qué se anula el pago.')).toBeInTheDocument()
    expect(llamadas.some((l) => l.metodo === 'PUT')).toBe(false)

    await usuario.type(screen.getByLabelText('Motivo de la anulación'), 'Método equivocado')
    await usuario.click(screen.getByRole('button', { name: 'Anular pago' }))

    expect(await screen.findByText('Pago anulado')).toBeInTheDocument()
    expect(llamadas.find((l) => l.metodo === 'PUT').cuerpo).toEqual({ motivo: 'Método equivocado' })
    expect(screen.getByText(/por Rocío Vargas · Método equivocado/)).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Registrar cobro' })).toBeInTheDocument()
  })

  it('una cita de Biomecánica sin atender se cobra como anticipo', async () => {
    simularApi([
      {
        ruta: '/api/citas/5',
        cuerpo: {
          ...CITA,
          procedimientoPrevisto: { id: 30, nombre: 'Estudio biomecánico' },
          estadoCobro: 'PENDIENTE_DE_COBRO',
          importeACobrar: 250,
          pago: null,
        },
      },
      ...CATALOGO,
    ])

    renderizarDetalle()

    expect(await screen.findByRole('heading', { name: 'Anticipo de Biomecánica' })).toBeInTheDocument()
    expect(screen.getByText(/se cobra completa al agendarla/)).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Registrar anticipo' })).toBeInTheDocument()
    expect(screen.getByText('Total a cobrar:')).toHaveTextContent('S/ 250.00')
  })

  it('Caja ve el cobro pero no cobra ni anula, ni lo clinico; el Especialista no ve la tarjeta de pago', async () => {
    // No se simulan /atencion ni /atencion/recetas: si Caja los pidiera, la
    // prueba fallaria con "Peticion sin simular" (RF-21, ADR-117).
    simularApi([{ ruta: '/api/citas/5', cuerpo: { ...ATENDIDA, estadoCobro: 'PAGADA', pago: PAGO } }, ...CATALOGO])

    const { unmount } = renderizarDetalle({ usuario: CAJA })
    expect(await screen.findByRole('heading', { name: 'Pago' })).toBeInTheDocument()
    expect(screen.getByText('Pagada')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Anular pago' })).not.toBeInTheDocument()
    expect(screen.queryByRole('heading', { name: 'Atención' })).not.toBeInTheDocument()
    unmount()

    simularApi([
      { ruta: '/api/citas/5', cuerpo: { ...ATENDIDA, estadoCobro: 'PAGADA', pago: PAGO } },
      ...RUTAS_ATENCION,
      ...CATALOGO,
    ])
    renderizarDetalle({ usuario: ESPECIALISTA })
    await screen.findByText('Atendido')
    expect(screen.queryByRole('heading', { name: 'Pago' })).not.toBeInTheDocument()
  })

  it('traduce el rechazo del backend al cobrar', async () => {
    const usuario = userEvent.setup()
    simularApi([
      { ruta: '/api/citas/5', cuerpo: ATENDIDA },
      { metodo: 'POST', ruta: '/api/citas/5/pago', ...errorApi(409, 'cita_ya_pagada', 'x') },
      ...RUTAS_ATENCION,
      ...CATALOGO,
    ])

    renderizarDetalle()
    await usuario.click(await screen.findByRole('button', { name: 'Registrar cobro' }))

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'La cita ya tiene un pago vigente. Para corregirlo, anúlalo primero.'
    )
    expect(screen.getByText('Pendiente de cobro')).toBeInTheDocument()
  })
})

describe('PaginaDetalleCita: «En consulta» manual (pedido del 2026-12-14)', () => {
  afterEach(() => {
    vi.useRealTimers()
  })

  function elDia(fecha, hora = '07:00') {
    vi.useFakeTimers({ toFake: ['Date'] })
    vi.setSystemTime(new Date(`${fecha}T${hora}:00`))
  }

  it('Recepción la pasa a consulta el día de la cita, antes de su hora y sin confirmar', async () => {
    elDia('2026-03-10')
    const usuario = userEvent.setup()
    const { llamadas } = simularApi([
      { ruta: '/api/citas/5', cuerpo: { ...CITA, confirmacion: 'PENDIENTE_CONFIRMACION' } },
      {
        metodo: 'PUT',
        ruta: '/api/citas/5/en-consulta',
        cuerpo: { ...CITA, enConsultaDesde: new Date('2026-03-10T07:00:00').toISOString() },
      },
      ...CATALOGO,
    ])

    renderizarDetalle({ usuario: RECEPCION })
    await usuario.click(await screen.findByRole('button', { name: 'Pasar a consulta' }))

    expect(llamadas.some((l) => l.metodo === 'PUT' && l.ruta === '/api/citas/5/en-consulta')).toBe(true)
    expect(await screen.findByRole('button', { name: 'Quitar de consulta' })).toBeInTheDocument()
    expect(screen.getByText(/En consulta desde las/)).toBeInTheDocument()
  })

  it('el especialista la quita si se marcó por error', async () => {
    elDia('2026-03-10')
    const usuario = userEvent.setup()
    const { llamadas } = simularApi([
      { ruta: '/api/citas/5', cuerpo: { ...CITA, enConsultaDesde: new Date('2026-03-10T07:00:00').toISOString() } },
      { metodo: 'PUT', ruta: '/api/citas/5/en-consulta/quitar', cuerpo: CITA },
      ...CATALOGO,
    ])

    renderizarDetalle({ usuario: ESPECIALISTA })
    await usuario.click(await screen.findByRole('button', { name: 'Quitar de consulta' }))

    expect(llamadas.some((l) => l.ruta === '/api/citas/5/en-consulta/quitar')).toBe(true)
    expect(await screen.findByRole('button', { name: 'Pasar a consulta' })).toBeInTheDocument()
  })

  it('otro día no se ofrece', async () => {
    elDia('2026-03-09')
    simularApi([{ ruta: '/api/citas/5', cuerpo: CITA }, ...CATALOGO])

    renderizarDetalle({ usuario: RECEPCION })
    expect(await screen.findByRole('heading', { name: 'Cambiar o cancelar la cita' })).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Pasar a consulta' })).not.toBeInTheDocument()
  })
})

describe('PaginaDetalleCita: deshacer «No asistió» (decisión del 2026-12-14)', () => {
  afterEach(() => {
    vi.useRealTimers()
  })

  const NO_ASISTIO = { ...CITA, estado: 'NO_ASISTIO', observacionInasistencia: 'Se marcó por error.' }

  function elDia(fecha) {
    vi.useFakeTimers({ toFake: ['Date'] })
    vi.setSystemTime(new Date(`${fecha}T15:00:00`))
  }

  it('Recepción lo deshace el mismo día, tras confirmar, y la cita vuelve a Pendiente', async () => {
    elDia('2026-03-10')
    const usuario = userEvent.setup()
    const { llamadas } = simularApi([
      { ruta: '/api/citas/5', cuerpo: NO_ASISTIO },
      { metodo: 'PUT', ruta: '/api/citas/5/no-asistio/deshacer', cuerpo: CITA },
      ...CATALOGO,
    ])

    renderizarDetalle({ usuario: RECEPCION })
    await usuario.click(await screen.findByRole('button', { name: 'Deshacer «No asistió»' }))
    await usuario.click(
      within(screen.getByRole('alertdialog', { name: '¿Deshacer el «No asistió»?' })).getByRole('button', {
        name: 'Deshacer',
      })
    )

    expect(llamadas.some((l) => l.metodo === 'PUT' && l.ruta === '/api/citas/5/no-asistio/deshacer')).toBe(true)
    await waitFor(() =>
      expect(screen.queryByRole('button', { name: 'Deshacer «No asistió»' })).not.toBeInTheDocument()
    )
  })

  it('en una cita próxima marcada por error también se ofrece (2026-12-14)', async () => {
    elDia('2026-03-08')
    simularApi([{ ruta: '/api/citas/5', cuerpo: NO_ASISTIO }, ...CATALOGO])

    renderizarDetalle({ usuario: RECEPCION })
    expect(await screen.findByRole('button', { name: 'Deshacer «No asistió»' })).toBeInTheDocument()
  })

  it('un día después ya no se ofrece', async () => {
    elDia('2026-03-11')
    simularApi([{ ruta: '/api/citas/5', cuerpo: NO_ASISTIO }, ...CATALOGO])

    renderizarDetalle({ usuario: RECEPCION })
    expect(await screen.findByText('Se marcó por error.')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Deshacer «No asistió»' })).not.toBeInTheDocument()
  })

  it('el Especialista no lo ve', async () => {
    elDia('2026-03-10')
    simularApi([{ ruta: '/api/citas/5', cuerpo: NO_ASISTIO }, ...CATALOGO])

    renderizarDetalle({ usuario: ESPECIALISTA })
    expect(await screen.findByText('Se marcó por error.')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Deshacer «No asistió»' })).not.toBeInTheDocument()
  })
})
