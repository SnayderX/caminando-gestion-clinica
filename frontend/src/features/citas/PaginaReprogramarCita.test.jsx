import { fireEvent, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { Route, Routes } from 'react-router-dom'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { errorApi, renderizarConSesion, simularApi } from '../../pruebas/utilidades.jsx'
import PaginaReprogramarCita from './PaginaReprogramarCita.jsx'

const AMERICA = { id: 1, codigo: 'AM', nombre: 'América' }

const ESPECIALISTAS = [
  { id: 1, nombre: 'Luis Mendoza', activo: true, sedes: [AMERICA], especialidades: ['Podología'] },
  { id: 2, nombre: 'María Torres', activo: true, sedes: [AMERICA], especialidades: ['Terapia general'] },
]

const CITA = {
  id: 5,
  sede: AMERICA,
  especialista: { id: 1, nombre: 'Luis Mendoza' },
  paciente: { id: 3, codigo: 'AM-000001', nombres: 'Ana', apellidos: 'Quispe' },
  fechaHoraInicio: new Date('2026-03-10T10:00').toISOString(),
  fechaHoraFin: new Date('2026-03-10T10:30').toISOString(),
  duracionMinutos: 30,
  estado: 'PENDIENTE',
  observacionInasistencia: null,
  motivo: 'Control',
  procedimientoPrevisto: { id: 9, nombre: 'Quiropodia' },
}

const KIDS = { id: 2, codigo: 'KI', nombre: 'Kids' }

/** Una cita del especialista tal como la devuelve `agenda-especialista`. */
function ocupacion(id, sede, inicio, fin, extra = {}) {
  return {
    id,
    sede,
    fechaHoraInicio: new Date(`2026-03-10T${inicio}`).toISOString(),
    fechaHoraFin: new Date(`2026-03-10T${fin}`).toISOString(),
    duracionMinutos: 30,
    estado: 'PENDIENTE',
    pacienteVisible: true,
    paciente: { id: 3, codigo: 'AM-000001', nombres: 'Ana', apellidos: 'Quispe' },
    motivo: null,
    ...extra,
  }
}

// La agenda de Luis el 10 de marzo: la propia cita en America y, en Kids, una
// cita de 11:00 cuyo paciente no se puede ver desde America (RB-04).
const AGENDA_LUIS = {
  especialista: { id: 1, nombre: 'Luis Mendoza' },
  sedes: [AMERICA, KIDS],
  citas: [
    ocupacion(5, AMERICA, '10:00', '10:30'),
    ocupacion(8, KIDS, '11:00', '11:30', { pacienteVisible: false, paciente: null }),
  ],
}

function reglasBase(extra = []) {
  return [
    ...extra,
    { ruta: '/api/citas/5', cuerpo: CITA },
    { ruta: '/api/especialistas', cuerpo: ESPECIALISTAS },
    { ruta: '/api/citas/agenda-especialista', cuerpo: AGENDA_LUIS },
  ]
}

function renderizarReprogramar() {
  return renderizarConSesion(
    <Routes>
      <Route path="/citas/:id/reprogramar" element={<PaginaReprogramarCita />} />
    </Routes>,
    { ruta: '/citas/5/reprogramar' }
  )
}

describe('PaginaReprogramarCita', () => {
  afterEach(() => {
    vi.useRealTimers()
  })

  it('ofrece especialistas de otras sedes que vienen de apoyo y muestra al actual si es uno de ellos (2026-12-14)', async () => {
    const ELISA = { id: 7, nombre: 'Elisa Quiñones', activo: true, sedes: [KIDS], especialidades: ['Podología'] }
    const usuario = userEvent.setup()
    simularApi(
      reglasBase([
        { ruta: /^\/api\/especialistas\?idSede=1$/, cuerpo: ESPECIALISTAS },
        { ruta: '/api/especialistas', cuerpo: [...ESPECIALISTAS, ELISA] },
      ])
    )
    renderizarReprogramar()

    const selector = await screen.findByLabelText('Especialista')
    expect(screen.queryByRole('option', { name: /Elisa Quiñones/ })).not.toBeInTheDocument()
    await usuario.click(screen.getByRole('checkbox', { name: /Ver especialistas de otras sedes/ }))
    expect(screen.getByRole('option', { name: 'Elisa Quiñones · De apoyo · KI' })).toBeInTheDocument()

    await usuario.selectOptions(selector, '7')
    expect(selector).toHaveValue('7')
    // Elegido uno de fuera, la casilla queda fija: si no, desapareceria del selector.
    expect(screen.getByRole('checkbox', { name: /Ver especialistas de otras sedes/ })).toBeDisabled()
  })

  it('muestra la carga y luego el formulario relleno con los valores de la cita', async () => {
    const { llamadas } = simularApi(reglasBase())

    renderizarReprogramar()

    expect(screen.getByText('Cargando la cita…')).toBeInTheDocument()
    expect(await screen.findByLabelText('Especialista')).toHaveValue('1')
    expect(screen.getByLabelText('Fecha')).toHaveValue('2026-03-10')
    expect(screen.getByLabelText('Hora de inicio')).toHaveValue('10:00')
    expect(screen.getByLabelText('a. m. o p. m.')).toHaveValue('am')
    expect(screen.getByLabelText('Duración (minutos)')).toHaveValue(30)
    expect(screen.getByText('AM · América. La sede no se modifica.')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Cancelar' })).toHaveAttribute('href', '/citas/5')

    // Los especialistas se piden para la sede de la cita (RB-05).
    expect(llamadas.find((l) => l.ruta.startsWith('/api/especialistas')).ruta).toContain('idSede=1')
  })

  it('no envia nada si falta la fecha y lo dice', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi(reglasBase())

    renderizarReprogramar()
    await screen.findByLabelText('Especialista')
    fireEvent.change(screen.getByLabelText('Hora de inicio'), { target: { value: '' } })
    fireEvent.blur(screen.getByLabelText('Hora de inicio'))
    await usuario.click(screen.getByRole('button', { name: 'Guardar cambios' }))

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Completa el especialista, la fecha y la duración.'
    )
    expect(llamadas.some((l) => l.metodo === 'PUT')).toBe(false)
    expect(screen.getByTestId('ubicacion')).toHaveTextContent('/citas/5/reprogramar')
  })

  it('guarda la nueva fecha y duracion conservando el procedimiento previsto y vuelve al detalle', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi(
      reglasBase([{ metodo: 'PUT', ruta: '/api/citas/5', cuerpo: { ...CITA, duracionMinutos: 45 } }])
    )

    renderizarReprogramar()
    await screen.findByLabelText('Especialista')
    fireEvent.change(screen.getByLabelText('Fecha'), { target: { value: '2026-03-11' } })
    fireEvent.change(screen.getByLabelText('Hora de inicio'), { target: { value: '11:00' } })
    fireEvent.change(screen.getByLabelText('Duración (minutos)'), { target: { value: '45' } })
    await usuario.type(screen.getByLabelText('Motivo del cambio (opcional)'), ' El paciente viaja ')
    await usuario.click(screen.getByRole('button', { name: 'Guardar cambios' }))

    // De vuelta a la agenda, en el dia al que se movio la cita, con la cita resaltada.
    await waitFor(() =>
      expect(screen.getByTestId('ubicacion')).toHaveTextContent('/citas?idSede=1&fecha=2026-03-11&resaltar=5')
    )
    const cambio = llamadas.find((l) => l.metodo === 'PUT')
    expect(cambio.ruta).toBe('/api/citas/5')
    expect(cambio.cuerpo).toEqual({
      idEspecialista: 1,
      fechaHoraInicio: new Date('2026-03-11T11:00').toISOString(),
      duracionMinutos: 45,
      idProcedimientoPrevisto: 9,
      motivoCambio: 'El paciente viaja',
      especialistaSolicitado: false,
      permitirCruce: false,
    })
  })

  it('sin motivo del cambio tambien guarda (opcional desde el 2026-12-14)', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi(
      reglasBase([{ metodo: 'PUT', ruta: '/api/citas/5', cuerpo: CITA }])
    )

    renderizarReprogramar()
    await screen.findByLabelText('Especialista')
    await usuario.type(screen.getByLabelText('Motivo del cambio (opcional)'), '   ')
    await usuario.click(screen.getByRole('button', { name: 'Guardar cambios' }))

    await waitFor(() => expect(llamadas.some((l) => l.metodo === 'PUT')).toBe(true))
    expect(llamadas.find((l) => l.metodo === 'PUT').cuerpo.motivoCambio).toBeNull()
  })

  it('al cambiar de especialista descarta el procedimiento previsto (ADR-103)', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi(
      reglasBase([{ metodo: 'PUT', ruta: '/api/citas/5', cuerpo: CITA }])
    )

    renderizarReprogramar()
    await usuario.selectOptions(await screen.findByLabelText('Especialista'), '2')
    await usuario.type(screen.getByLabelText('Motivo del cambio (opcional)'), 'Luis no viene')
    await usuario.click(screen.getByRole('button', { name: 'Guardar cambios' }))

    await waitFor(() => expect(llamadas.some((l) => l.metodo === 'PUT')).toBe(true))
    expect(llamadas.find((l) => l.metodo === 'PUT').cuerpo).toMatchObject({
      idEspecialista: 2,
      idProcedimientoPrevisto: null,
    })
  })

  it('la marca de especialista pedido se quita al cambiar de especialista y vuelve con el de la cita (2026-12-12)', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi(
      reglasBase([
        { ruta: '/api/citas/5', cuerpo: { ...CITA, especialistaSolicitado: true } },
        { metodo: 'PUT', ruta: '/api/citas/5', cuerpo: CITA },
      ])
    )

    renderizarReprogramar()
    const casilla = await screen.findByLabelText('El paciente pidió a este especialista')
    expect(casilla).toBeChecked()
    await usuario.selectOptions(screen.getByLabelText('Especialista'), '2')
    expect(screen.getByLabelText('El paciente pidió a este especialista')).not.toBeChecked()
    await usuario.selectOptions(screen.getByLabelText('Especialista'), '1')
    expect(screen.getByLabelText('El paciente pidió a este especialista')).toBeChecked()

    await usuario.selectOptions(screen.getByLabelText('Especialista'), '2')
    await usuario.type(screen.getByLabelText('Motivo del cambio (opcional)'), 'Luis no viene')
    await usuario.click(screen.getByRole('button', { name: 'Guardar cambios' }))
    await waitFor(() => expect(llamadas.some((l) => l.metodo === 'PUT')).toBe(true))
    expect(llamadas.find((l) => l.metodo === 'PUT').cuerpo).toMatchObject({
      idEspecialista: 2,
      especialistaSolicitado: false,
    })
  })

  it('si el backend encuentra el cruce pide confirmar en el centro y, confirmado, guarda cruzada (2026-12-15)', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi(
      reglasBase([
        {
          metodo: 'PUT',
          ruta: '/api/citas/5',
          responder: ({ cuerpo }) =>
            cuerpo.permitirCruce ? { cuerpo: { id: 5 } } : errorApi(409, 'cita_superpuesta', 'x'),
        },
      ])
    )

    renderizarReprogramar()
    await screen.findByLabelText('Especialista')
    await usuario.type(screen.getByLabelText('Motivo del cambio (opcional)'), 'El paciente viaja')
    await usuario.click(screen.getByRole('button', { name: 'Guardar cambios' }))

    const aviso = await screen.findByRole('alertdialog', { name: 'Esta cita se cruza con otra' })
    expect(aviso).toHaveTextContent('Luis Mendoza ya tiene otra cita en ese horario.')
    await usuario.click(within(aviso).getByRole('button', { name: 'Elegir otra hora' }))
    expect(screen.getByTestId('ubicacion')).toHaveTextContent('/citas/5/reprogramar')
    expect(screen.getByRole('button', { name: 'Guardar cambios' })).toBeEnabled()

    await usuario.click(screen.getByRole('button', { name: 'Guardar cambios' }))
    const otraVez = await screen.findByRole('alertdialog', { name: 'Esta cita se cruza con otra' })
    await usuario.click(within(otraVez).getByRole('button', { name: 'Registrar igual' }))
    await waitFor(() => expect(screen.getByTestId('ubicacion')).toHaveTextContent('resaltar=5'))
    expect(llamadas.filter((l) => l.metodo === 'PUT').map((l) => l.cuerpo.permitirCruce)).toEqual([
      false,
      false,
      true,
    ])
  })

  it('a Recepción no le deja mover la cita a un día pasado (RB-35)', async () => {
    simularApi(reglasBase())
    renderizarReprogramar()
    const hoy = new Date(Date.now() - new Date().getTimezoneOffset() * 60000).toISOString().slice(0, 10)
    expect(await screen.findByLabelText('Fecha')).toHaveAttribute('min', hoy)
    expect(screen.getByText(/Una cita de un día anterior solo la registra Administración/)).toBeInTheDocument()
  })

  it('traduce el error al cargar la cita y deja volver a la agenda', async () => {
    simularApi([{ ruta: '/api/citas/5', ...errorApi(404, 'cita_no_encontrada', 'x') }])

    renderizarReprogramar()

    expect(await screen.findByRole('alert')).toHaveTextContent('Esta cita ya no existe.')
    expect(screen.getByRole('link', { name: /Citas y agenda/ })).toHaveAttribute('href', '/citas')
    expect(screen.queryByLabelText('Especialista')).not.toBeInTheDocument()
  })

  it('la línea del día mueve la hora sin cambiar el día, y la duración se pone con un clic', async () => {
    const usuario = userEvent.setup()
    simularApi(reglasBase())
    renderizarReprogramar()

    await usuario.click(await screen.findByRole('button', { name: 'Quince minutos antes' }))
    expect(screen.getByLabelText('Hora de inicio')).toHaveValue('9:45')
    expect(screen.getByLabelText('a. m. o p. m.')).toHaveValue('am')
    expect(screen.getByLabelText('Fecha')).toHaveValue('2026-03-10')

    await usuario.click(screen.getByRole('button', { name: '60 min' }))
    expect(screen.getByLabelText('Duración (minutos)')).toHaveValue(60)
  })

  it('muestra la agenda del especialista destino en todas sus sedes y si esta disponible a la hora elegida', async () => {
    // Antes de la cita: una Pendiente pasada ya no ocupa su franja (ADR-121).
    vi.useFakeTimers({ toFake: ['Date'] })
    vi.setSystemTime(new Date('2026-03-10T08:00:00'))
    const { llamadas } = simularApi(reglasBase())

    renderizarReprogramar()

    // Se pide para el especialista y el dia de la cita.
    const agenda = await screen.findByRole('region', { name: /Agenda de Luis Mendoza/ })
    const llamada = llamadas.find((l) => l.ruta.startsWith('/api/citas/agenda-especialista'))
    const parametros = new URLSearchParams(llamada.ruta.split('?')[1])
    expect(parametros.get('idEspecialista')).toBe('1')
    expect(parametros.get('desde')).toBe(new Date('2026-03-10T00:00:00').toISOString())

    // Una columna por sede; la propia cita se distingue y la de la sede ajena no dice quien.
    expect(within(agenda).getByText('AM · América')).toBeInTheDocument()
    expect(within(agenda).getByText('KI · Kids')).toBeInTheDocument()
    expect(within(agenda).getByText('Ana Quispe').closest('li')).toHaveTextContent('Esta cita')
    expect(within(agenda).getByText('Paciente de otra sede').closest('li')).toHaveTextContent('Pendiente')

    // A su hora actual esta libre: la propia cita no cuenta como cruce.
    expect(screen.getByRole('status')).toHaveTextContent('Disponible de 10:00 a. m. a 10:30 a. m.')

    // Movida a las 11:00 choca con la cita de Kids.
    fireEvent.change(screen.getByLabelText('Hora de inicio'), { target: { value: '11:00' } })
    expect(screen.getByRole('status')).toHaveTextContent('Ocupado: ya tiene una cita en Kids de 11:00 a. m. a 11:30 a. m..')

    // Guardar a esa hora no envia nada: la ventana dice con que se cruza.
    await userEvent.setup().type(screen.getByLabelText('Motivo del cambio (opcional)'), 'El paciente viaja')
    fireEvent.click(screen.getByRole('button', { name: 'Guardar cambios' }))
    const aviso = await screen.findByRole('alertdialog', { name: 'Esta cita se cruza con otra' })
    expect(aviso).toHaveTextContent('11:00 a. m. – 11:30 a. m. · Ocupado')
    expect(llamadas.some((l) => l.metodo === 'PUT')).toBe(false)
    fireEvent.keyDown(aviso, { key: 'Escape' })
    await waitFor(() => expect(screen.queryByRole('alertdialog')).not.toBeInTheDocument())

    // Cambiar solo la hora no vuelve a pedir la agenda; cambiar el dia si.
    expect(llamadas.filter((l) => l.ruta.startsWith('/api/citas/agenda-especialista'))).toHaveLength(1)
    fireEvent.change(screen.getByLabelText('Fecha'), { target: { value: '2026-03-11' } })
    fireEvent.change(screen.getByLabelText('Hora de inicio'), { target: { value: '11:00' } })
    await waitFor(() =>
      expect(llamadas.filter((l) => l.ruta.startsWith('/api/citas/agenda-especialista'))).toHaveLength(2)
    )
    expect(screen.getByRole('heading', { name: /Agenda de Luis Mendoza/ })).toHaveTextContent('11 de marzo')
  })

  it('si la agenda del destino no carga lo dice sin bloquear el formulario', async () => {
    simularApi(
      reglasBase([
        { ruta: '/api/citas/agenda-especialista', ...errorApi(403, 'acceso_sede_denegado', 'x') },
      ])
    )

    renderizarReprogramar()

    expect(await screen.findByRole('alert')).toHaveTextContent('No se pudo cargar su agenda')
    expect(screen.queryByRole('status')).not.toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Guardar cambios' })).toBeEnabled()
  })
})
