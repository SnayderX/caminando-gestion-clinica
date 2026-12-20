import { fireEvent, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { ADMINISTRADOR, errorApi, pagina, RECEPCION, renderizarConSesion, simularApi } from '../../pruebas/utilidades.jsx'
import PaginaNuevaCita from './PaginaNuevaCita.jsx'

const PROCEDIMIENTOS = [
  { id: 9, nombre: 'Quiropodia', especialidades: [{ id: 1, nombre: 'Podología' }], duracionSugeridaMinutos: 45, precioReferencia: 60, activo: true },
]

const ESPECIALISTAS = [
  { id: 1, nombre: 'Luis Mendoza', activo: true, sedes: [{ id: 1, codigo: 'AM', nombre: 'América' }], especialidades: ['Podología'] },
  { id: 4, nombre: 'Prueba Inactiva', activo: false, sedes: [{ id: 1, codigo: 'AM', nombre: 'América' }], especialidades: [] },
]

function reglasBase(extra = []) {
  return [
    { ruta: '/api/especialistas', cuerpo: ESPECIALISTAS },
    { ruta: '/api/citas', cuerpo: pagina([]) },
    { ruta: '/api/procedimientos', cuerpo: PROCEDIMIENTOS },
    { ruta: '/api/citas/agenda-especialista', cuerpo: { citas: [] } },
    ...extra,
  ]
}

/** Llega desde la Agenda de la sede América, como Recepción (sin selector de sede). */
function renderizarDesdeAgenda() {
  return renderizarConSesion(<PaginaNuevaCita />, { ruta: '/citas/nueva?idSede=1' })
}

async function elegirEspecialistaYHora(usuario) {
  await usuario.click(await screen.findByRole('button', { name: /Luis Mendoza/ }))
  // Los campos de fecha/hora no admiten `type` de una persona en jsdom.
  fireEvent.change(screen.getByLabelText('Fecha'), { target: { value: '2026-03-10' } })
  fireEvent.change(screen.getByLabelText('Hora de inicio'), { target: { value: '10:00' } })
}

describe('PaginaNuevaCita', () => {
  afterEach(() => {
    vi.useRealTimers()
  })

  it('desde un hueco de la Agenda llega con especialista, fecha y hora ya puestos', async () => {
    simularApi(reglasBase())

    renderizarConSesion(<PaginaNuevaCita />, {
      ruta: '/citas/nueva?idSede=1&idEspecialista=1&fecha=2026-03-10&hora=09:30',
    })

    await screen.findByRole('button', { name: /Luis Mendoza/ })
    expect(screen.getByLabelText('Fecha')).toHaveValue('2026-03-10')
    expect(screen.getByLabelText('Hora de inicio')).toHaveValue('9:30')
    expect(screen.getByLabelText('a. m. o p. m.')).toHaveValue('am')
    expect(screen.getByText('Con').nextElementSibling).toHaveTextContent('Luis Mendoza')
  })

  it('propone una hora de duracion, o la que trae el hueco de la Agenda (reunión del 2026-10-08)', async () => {
    simularApi(reglasBase())

    renderizarConSesion(<PaginaNuevaCita />, {
      ruta: '/citas/nueva?idSede=1&idEspecialista=1&fecha=2026-03-10&hora=08:30&duracion=30',
    })

    await screen.findByRole('button', { name: /Luis Mendoza/ })
    expect(screen.getByLabelText(/Duración/)).toHaveValue(30)
  })

  it('Recepción con una sola sede entra por «Nueva cita» sin sede en la ruta y ve sus especialistas (falla del 2026-12-14)', async () => {
    simularApi(reglasBase())

    renderizarConSesion(<PaginaNuevaCita />, { ruta: '/citas/nueva' })

    expect(await screen.findByRole('button', { name: /Luis Mendoza/ })).toBeInTheDocument()
    expect(screen.queryByText(/Elige una sede/)).not.toBeInTheDocument()
    expect(screen.queryByRole('combobox', { name: 'Sede' })).not.toBeInTheDocument()
  })

  it('quien trabaja en varias sedes la elige en la pantalla', async () => {
    simularApi(reglasBase())
    const usuario = userEvent.setup()

    renderizarConSesion(<PaginaNuevaCita />, {
      ruta: '/citas/nueva',
      usuario: {
        ...RECEPCION,
        sedes: [
          { id: 1, codigo: 'AM', nombre: 'América' },
          { id: 2, codigo: 'KI', nombre: 'Kids' },
        ],
      },
    })

    expect(screen.getByText('Elige una sede para ver sus especialistas.')).toBeInTheDocument()
    await usuario.selectOptions(screen.getByRole('combobox', { name: 'Sede' }), '1')
    expect(await screen.findByRole('button', { name: /Luis Mendoza/ })).toBeInTheDocument()
  })

  it('ofrece solo los especialistas activos de la sede (ADR-094)', async () => {
    simularApi(reglasBase())

    renderizarDesdeAgenda()

    expect(await screen.findByRole('button', { name: /Luis Mendoza/ })).toBeInTheDocument()
    expect(screen.queryByText(/Prueba Inactiva/)).not.toBeInTheDocument()
    expect(screen.getByText(/Aparecen los especialistas asignados a la sede América/)).toBeInTheDocument()
  })

  it('con la casilla ofrece especialistas de otras sedes que vienen de apoyo (decisión del 2026-12-14)', async () => {
    const ELISA = {
      id: 7,
      nombre: 'Elisa Quiñones',
      activo: true,
      sedes: [{ id: 2, codigo: 'KI', nombre: 'Kids' }],
      especialidades: ['Podología'],
    }
    const usuario = userEvent.setup()
    const { llamadas } = simularApi([
      // La de la sede primero: la otra regla responde a todos los especialistas.
      { ruta: /^\/api\/especialistas\?idSede=1$/, cuerpo: ESPECIALISTAS },
      { ruta: '/api/especialistas', cuerpo: [...ESPECIALISTAS, ELISA] },
      ...reglasBase(),
    ])

    renderizarDesdeAgenda()
    await screen.findByRole('button', { name: /Luis Mendoza/ })
    expect(screen.queryByRole('button', { name: /Elisa Quiñones/ })).not.toBeInTheDocument()

    await usuario.click(screen.getByRole('checkbox', { name: /Ver especialistas de otras sedes/ }))
    const elisa = await screen.findByRole('button', { name: /Elisa Quiñones/ })
    expect(elisa).toHaveTextContent('De apoyo · KI')
    // Luis Mendoza ya es de la sede: no se repite entre los de apoyo.
    expect(screen.getAllByRole('button', { name: /Luis Mendoza/ })).toHaveLength(1)
    expect(llamadas.some((l) => l.ruta === '/api/especialistas')).toBe(true)
  })

  it('al elegir al paciente avisa si es problemático y si acumula inasistencias (reunión del 2026-09-04)', async () => {
    const ANA = {
      id: 3,
      codigo: 'AM-000001',
      nombres: 'Ana',
      apellidos: 'Quispe',
      problematico: true,
      motivoProblematico: 'Faltó tres veces sin avisar',
    }
    const historia = {
      id: 1,
      paciente: ANA,
      atenciones: [],
      inasistenciasRecientes: 3,
      mesesInasistencias: 6,
      umbralInasistencias: 3,
      inasistenciasRecurrentes: true,
      // La ultima cita que ya paso quedo sin asistir (reunion del 2026-09-04).
      ultimaCitaPasada: {
        id: 40,
        estado: 'NO_ASISTIO',
        confirmacion: null,
        fechaHoraInicio: new Date('2026-03-01T10:00').toISOString(),
      },
    }
    simularApi(
      reglasBase([
        { ruta: '/api/pacientes/3', cuerpo: ANA },
        { ruta: '/api/pacientes/3/historia-clinica', cuerpo: historia },
      ])
    )

    // Llega desde la ficha, con el paciente ya elegido.
    renderizarConSesion(<PaginaNuevaCita />, { ruta: '/citas/nueva?idSede=1&idPaciente=3' })

    // El paciente y su historia llegan en dos peticiones: los dos avisos, cuando esten.
    await waitFor(() => expect(screen.getAllByRole('note')).toHaveLength(3))
    const avisos = screen.getAllByRole('note')
    expect(avisos[0]).toHaveTextContent('Paciente problemático. Faltó tres veces sin avisar')
    expect(avisos[1]).toHaveTextContent(/Su última cita \(.*\) quedó como No asistió\./)
    expect(avisos[2]).toHaveTextContent('Inasistencias recurrentes: acumula 3 en 6 meses.')
    // Solo informan: la cita se puede crear igual.
    await screen.findByRole('button', { name: /Luis Mendoza/ })
    expect(screen.getByRole('button', { name: 'Crear cita' })).toBeInTheDocument()
  })

  it('no deja crear hasta completar especialista y hora, y calcula la hora de fin', async () => {
    const usuario = userEvent.setup()
    simularApi(reglasBase())

    renderizarDesdeAgenda()
    await screen.findByRole('button', { name: /Luis Mendoza/ })
    expect(screen.getByRole('button', { name: 'Crear cita' })).toBeDisabled()

    await elegirEspecialistaYHora(usuario)

    expect(screen.getByText('Termina a las 11:00 a. m..')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Crear cita' })).toBeEnabled()
  })

  // Curaciones: «cualquier podólogo», sin asignar (decisión del 2026-12-10).
  it('agenda una cita sin asignar solo con paciente y la envía sin especialista', async () => {
    const usuario = userEvent.setup()
    const ANA = { id: 3, codigo: 'AM-000001', nombres: 'Ana', apellidos: 'Quispe' }
    const { llamadas } = simularApi(
      reglasBase([
        { ruta: '/api/pacientes/3', cuerpo: ANA },
        { ruta: '/api/pacientes/3/historia-clinica', cuerpo: { id: 1, paciente: ANA, atenciones: [] } },
        { metodo: 'POST', ruta: '/api/citas', estado: 201, cuerpo: { id: 78 } },
      ])
    )
    renderizarConSesion(<PaginaNuevaCita />, { ruta: '/citas/nueva?idSede=1&idPaciente=3' })

    await usuario.click(await screen.findByRole('button', { name: /Cualquier podólogo/ }))
    fireEvent.change(screen.getByLabelText('Fecha'), { target: { value: '2026-03-10' } })
    fireEvent.change(screen.getByLabelText('Hora de inicio'), { target: { value: '09:30' } })
    expect(await screen.findByText(/No ocupa a nadie/)).toBeInTheDocument()
    await usuario.click(screen.getByRole('button', { name: 'Crear cita' }))

    await waitFor(() => expect(llamadas.some((l) => l.metodo === 'POST')).toBe(true))
    expect(llamadas.find((l) => l.metodo === 'POST').cuerpo).toMatchObject({
      idEspecialista: null,
      idPaciente: 3,
    })
    // Sin especialista no se consulta la agenda de nadie.
    expect(llamadas.some((l) => l.ruta.startsWith('/api/citas/agenda-especialista'))).toBe(false)
  })

  it('sin paciente, «Cualquier podólogo» no deja crear y lo explica', async () => {
    const usuario = userEvent.setup()
    simularApi(reglasBase())
    renderizarDesdeAgenda()
    await usuario.click(await screen.findByRole('button', { name: /Cualquier podólogo/ }))
    fireEvent.change(screen.getByLabelText('Fecha'), { target: { value: '2026-03-10' } })
    fireEvent.change(screen.getByLabelText('Hora de inicio'), { target: { value: '09:30' } })
    expect(screen.getByText(/Una cita sin asignar necesita paciente/)).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Crear cita' })).toBeDisabled()
  })

  it('crea la cita sin paciente como Disponible y navega a su detalle', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi(
      reglasBase([{ metodo: 'POST', ruta: '/api/citas', estado: 201, cuerpo: { id: 77 } }])
    )

    renderizarDesdeAgenda()
    await elegirEspecialistaYHora(usuario)
    await usuario.type(screen.getByLabelText(/Motivo de la consulta/), 'Control')
    await usuario.click(screen.getByRole('button', { name: 'Crear cita' }))

    // Se registro la cita, no la atencion: de vuelta a la agenda del dia, con la cita resaltada.
    await waitFor(() =>
      expect(screen.getByTestId('ubicacion')).toHaveTextContent('/citas?idSede=1&fecha=2026-03-10&resaltar=77')
    )
    const alta = llamadas.find((l) => l.metodo === 'POST')
    expect(alta.cuerpo).toMatchObject({
      idSede: 1,
      idEspecialista: 1,
      idPaciente: null,
      duracionMinutos: 60,
      motivo: 'Control',
      fechaHoraInicio: new Date('2026-03-10T10:00').toISOString(),
    })
  })

  it('marca que el paciente pidió al especialista y lo envía (2026-12-12); sin asignar no se ofrece', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi(
      reglasBase([{ metodo: 'POST', ruta: '/api/citas', estado: 201, cuerpo: { id: 78 } }])
    )

    renderizarDesdeAgenda()
    expect(screen.queryByLabelText(/El paciente pidió a/)).not.toBeInTheDocument()
    await elegirEspecialistaYHora(usuario)
    await usuario.click(screen.getByLabelText('El paciente pidió a Luis Mendoza'))
    await usuario.click(screen.getByRole('button', { name: 'Crear cita' }))

    await waitFor(() => expect(llamadas.some((l) => l.metodo === 'POST')).toBe(true))
    expect(llamadas.find((l) => l.metodo === 'POST').cuerpo).toMatchObject({
      idEspecialista: 1,
      especialistaSolicitado: true,
    })
  })

  it('«Cualquier podólogo» quita la marca de especialista pedido', async () => {
    const usuario = userEvent.setup()
    simularApi(reglasBase())

    renderizarDesdeAgenda()
    await usuario.click(await screen.findByRole('button', { name: /Luis Mendoza/ }))
    await usuario.click(screen.getByLabelText('El paciente pidió a Luis Mendoza'))
    await usuario.click(screen.getByRole('button', { name: /Cualquier podólogo/ }))
    expect(screen.queryByLabelText(/El paciente pidió a/)).not.toBeInTheDocument()
    await usuario.click(screen.getByRole('button', { name: /Luis Mendoza/ }))
    expect(screen.getByLabelText('El paciente pidió a Luis Mendoza')).not.toBeChecked()
  })

  it('avisa antes de enviar cuando el horario se cruza con otra cita del especialista', async () => {
    // Antes de la cita: una Pendiente pasada ya no ocupa su franja (ADR-121).
    vi.useFakeTimers({ toFake: ['Date'] })
    vi.setSystemTime(new Date('2026-03-10T08:00:00'))
    const usuario = userEvent.setup()
    const ocupada = {
      id: 5,
      estado: 'PENDIENTE',
      especialista: { id: 1, nombre: 'Luis Mendoza' },
      paciente: null,
      fechaHoraInicio: new Date('2026-03-10T10:15').toISOString(),
      fechaHoraFin: new Date('2026-03-10T10:45').toISOString(),
    }
    simularApi([
      { ruta: '/api/especialistas', cuerpo: ESPECIALISTAS },
      { ruta: '/api/citas', cuerpo: pagina([ocupada]) },
      { ruta: '/api/citas/agenda-especialista', cuerpo: { citas: [] } },
    ])

    renderizarDesdeAgenda()
    await elegirEspecialistaYHora(usuario)

    expect(await screen.findByText('Se cruza con otra cita suya')).toBeInTheDocument()
  })

  it('al crear en un horario ocupado pide confirmar, sin enviar; «Elegir otra hora» vuelve y «Registrar igual» la crea cruzada', async () => {
    vi.useFakeTimers({ toFake: ['Date'] })
    vi.setSystemTime(new Date('2026-03-10T08:00:00'))
    const usuario = userEvent.setup()
    const ocupada = {
      id: 5,
      estado: 'PENDIENTE',
      especialista: { id: 1, nombre: 'Luis Mendoza' },
      paciente: { id: 9, nombres: 'Rosa', apellidos: 'Díaz', codigo: 'P-9' },
      fechaHoraInicio: new Date('2026-03-10T10:15').toISOString(),
      fechaHoraFin: new Date('2026-03-10T10:45').toISOString(),
    }
    const { llamadas } = simularApi([
      { ruta: '/api/especialistas', cuerpo: ESPECIALISTAS },
      { ruta: '/api/citas', cuerpo: pagina([ocupada]) },
      { ruta: '/api/citas/agenda-especialista', cuerpo: { citas: [] } },
      { metodo: 'POST', ruta: '/api/citas', estado: 201, cuerpo: { id: 80 } },
    ])

    renderizarDesdeAgenda()
    await elegirEspecialistaYHora(usuario)
    await usuario.click(screen.getByRole('button', { name: 'Crear cita' }))

    const aviso = await screen.findByRole('alertdialog', { name: 'Esta cita se cruza con otra' })
    expect(aviso).toHaveTextContent('Luis Mendoza ya tiene otra cita en ese horario. ¿Registrarla igual?')
    expect(aviso).toHaveTextContent('10:15 a. m. – 10:45 a. m. · Rosa Díaz')
    expect(llamadas.some((l) => l.metodo === 'POST')).toBe(false)

    await usuario.click(within(aviso).getByRole('button', { name: 'Elegir otra hora' }))
    expect(screen.queryByRole('alertdialog')).not.toBeInTheDocument()
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
    expect(llamadas.some((l) => l.metodo === 'POST')).toBe(false)

    // Confirmado, se crea cruzada (pedido de la clinica del 2026-12-15).
    await usuario.click(screen.getByRole('button', { name: 'Crear cita' }))
    const otraVez = await screen.findByRole('alertdialog', { name: 'Esta cita se cruza con otra' })
    await usuario.click(within(otraVez).getByRole('button', { name: 'Registrar igual' }))
    await waitFor(() => expect(llamadas.some((l) => l.metodo === 'POST')).toBe(true))
    expect(llamadas.find((l) => l.metodo === 'POST').cuerpo.permitirCruce).toBe(true)
  })

  it('propone las horas libres del especialista, tambien con lo que tiene en otras sedes, y pulsar una la pone', async () => {
    vi.useFakeTimers({ toFake: ['Date'] })
    vi.setSystemTime(new Date('2026-03-10T08:00:00'))
    const usuario = userEvent.setup()
    const enOtraSede = {
      id: 30,
      estado: 'PENDIENTE',
      sede: { id: 2, codigo: 'SI', nombre: 'San Isidro' },
      pacienteVisible: false,
      fechaHoraInicio: new Date('2026-03-10T10:00').toISOString(),
      fechaHoraFin: new Date('2026-03-10T11:00').toISOString(),
      duracionMinutos: 60,
    }
    const { llamadas } = simularApi(
      reglasBase().map((regla) =>
        regla.ruta === '/api/citas/agenda-especialista' ? { ...regla, cuerpo: { citas: [enOtraSede] } } : regla
      )
    )

    renderizarConSesion(<PaginaNuevaCita />, {
      ruta: '/citas/nueva?idSede=1&idEspecialista=1&fecha=2026-03-10',
    })

    const grupo = await screen.findByRole('group', { name: /Horas libres de Luis Mendoza/ })
    await waitFor(() => expect(within(grupo).getByRole('button', { name: '9:00 a. m.' })).toBeInTheDocument())
    expect(within(grupo).queryByRole('button', { name: '10:00 a. m.' })).not.toBeInTheDocument()
    expect(within(grupo).queryByRole('button', { name: '10:30 a. m.' })).not.toBeInTheDocument()
    expect(llamadas.some((llamada) => llamada.ruta.startsWith('/api/citas/agenda-especialista?idEspecialista=1'))).toBe(true)

    await usuario.click(within(grupo).getByRole('button', { name: '11:00 a. m.' }))
    expect(screen.getByLabelText('Hora de inicio')).toHaveValue('11:00')
    expect(screen.getByLabelText('a. m. o p. m.')).toHaveValue('am')
    expect(within(grupo).getByRole('button', { name: '11:00 a. m.' })).toHaveAttribute('aria-pressed', 'true')
    expect(screen.getByText('No se cruza con otra cita suya')).toBeInTheDocument()
  })

  it('hoy después del horario dice que el día ya pasó, no que esté lleno (2026-12-12)', async () => {
    vi.useFakeTimers({ toFake: ['Date'] })
    vi.setSystemTime(new Date('2026-03-10T22:25'))
    const usuario = userEvent.setup()
    simularApi(reglasBase())

    renderizarDesdeAgenda()
    await elegirEspecialistaYHora(usuario)

    expect(await screen.findByText(/Ya pasó el horario de hoy/)).toBeInTheDocument()
    expect(screen.queryByText(/No le queda un espacio/)).not.toBeInTheDocument()
  })

  it('la hora se ajusta con la línea del día y la duración con un clic', async () => {
    const usuario = userEvent.setup()
    simularApi(reglasBase())
    renderizarDesdeAgenda()
    await elegirEspecialistaYHora(usuario)

    expect(screen.getAllByText(/^10:00 a. m. – /).length).toBeGreaterThan(0)
    await usuario.click(screen.getByRole('button', { name: 'Quince minutos después' }))
    expect(screen.getByLabelText('Hora de inicio')).toHaveValue('10:15')
    expect(screen.getByLabelText('a. m. o p. m.')).toHaveValue('am')

    await usuario.click(screen.getByRole('button', { name: '45 min' }))
    expect(screen.getByLabelText('Duración (minutos)')).toHaveValue(45)
    expect(screen.getByText('Termina a las 11:00 a. m..')).toBeInTheDocument()
    expect(screen.getAllByText('10:15 a. m. – 11:00 a. m.').length).toBeGreaterThan(0)
  })

  it('los pasos marcan lo completado y señalan el siguiente', async () => {
    const usuario = userEvent.setup()
    simularApi(reglasBase())
    renderizarDesdeAgenda()

    const pasos = screen.getByRole('list', { name: 'Pasos para agendar' })
    const paso = (nombre) => within(pasos).getByRole('button', { name: nombre }).closest('li')
    expect(paso(/Paciente/)).toHaveTextContent('Opcional')
    expect(paso(/Especialista/)).toHaveAttribute('aria-current', 'step')

    await elegirEspecialistaYHora(usuario)

    expect(within(pasos).getByRole('button', { name: 'Especialista, completado' })).toBeInTheDocument()
    expect(within(pasos).getByRole('button', { name: 'Fecha y hora, completado' })).toBeInTheDocument()
    expect(paso(/Confirmar/)).toHaveAttribute('aria-current', 'step')
    expect(paso(/Confirmar/)).toHaveTextContent('Listo para crear')
  })

  it('si el backend encuentra el cruce (otra cita entró entretanto) pide confirmar con la misma ventana', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi(
      reglasBase([
        { metodo: 'POST', ruta: '/api/citas', ...errorApi(409, 'cita_superpuesta', 'x') },
      ])
    )

    renderizarDesdeAgenda()
    await elegirEspecialistaYHora(usuario)
    await usuario.click(screen.getByRole('button', { name: 'Crear cita' }))

    const aviso = await screen.findByRole('alertdialog', { name: 'Esta cita se cruza con otra' })
    expect(aviso).toHaveTextContent('ya tiene otra cita en ese horario')
    expect(llamadas.find((l) => l.metodo === 'POST').cuerpo.permitirCruce).toBe(false)
    expect(screen.getByTestId('ubicacion')).toHaveTextContent('/citas/nueva')
    await usuario.keyboard('{Escape}')
    expect(screen.queryByRole('alertdialog')).not.toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Crear cita' })).toBeEnabled()
  })

  it('los demás rechazos del backend siguen en la alerta del formulario', async () => {
    const usuario = userEvent.setup()
    simularApi(
      reglasBase([
        { metodo: 'POST', ruta: '/api/citas', ...errorApi(400, 'especialista_no_pertenece_sede', 'x') },
      ])
    )

    renderizarDesdeAgenda()
    await elegirEspecialistaYHora(usuario)
    await usuario.click(screen.getByRole('button', { name: 'Crear cita' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Ese especialista no trabaja en la sede elegida.')
    expect(screen.queryByRole('alertdialog')).not.toBeInTheDocument()
  })
})

describe('PaginaNuevaCita · día anterior a hoy (RB-35)', () => {
  it('a Recepción no le deja elegir un día pasado y se lo explica; al Administrador sí', async () => {
    simularApi(reglasBase())
    const { unmount } = renderizarDesdeAgenda()
    await screen.findByRole('button', { name: /Luis Mendoza/ })

    const hoy = new Date(Date.now() - new Date().getTimezoneOffset() * 60000).toISOString().slice(0, 10)
    expect(screen.getByLabelText('Fecha')).toHaveAttribute('min', hoy)
    expect(screen.getByText(/Una cita de un día anterior solo la registra Administración/)).toBeInTheDocument()
    unmount()

    simularApi(reglasBase([{ ruta: '/api/sedes', cuerpo: [{ id: 1, codigo: 'AM', nombre: 'América' }] }]))
    renderizarConSesion(<PaginaNuevaCita />, { usuario: ADMINISTRADOR, ruta: '/citas/nueva?idSede=1' })
    await screen.findByRole('button', { name: /Luis Mendoza/ })
    expect(screen.getByLabelText('Fecha')).not.toHaveAttribute('min')
  })

  it('traduce el rechazo del backend por día pasado', async () => {
    const usuario = userEvent.setup()
    simularApi(reglasBase([{ metodo: 'POST', ruta: '/api/citas', ...errorApi(400, 'cita_en_el_pasado', 'x') }]))
    renderizarDesdeAgenda()
    await elegirEspecialistaYHora(usuario)
    await usuario.click(screen.getByRole('button', { name: 'Crear cita' }))
    expect(await screen.findByRole('alert')).toHaveTextContent('No se puede agendar en un día anterior a hoy.')
  })
})

describe('PaginaNuevaCita · procedimiento previsto (RB-24)', () => {
  it('al elegirlo propone la duracion y el motivo, que siguen siendo editables', async () => {
    const usuario = userEvent.setup()
    simularApi(reglasBase())

    renderizarDesdeAgenda()
    await usuario.click(await screen.findByRole('button', { name: /Luis Mendoza/ }))

    // Se filtra escribiendo (pedido de la clinica del 2026-12-14).
    const procedimiento = screen.getByRole('combobox', { name: /Procedimiento previsto/ })
    await usuario.type(procedimiento, 'quiro')
    await usuario.click(screen.getByRole('option', { name: /Quiropodia/ }))

    expect(procedimiento).toHaveValue('Quiropodia')
    expect(screen.getByLabelText('Duración (minutos)')).toHaveValue(45)
    expect(screen.getByLabelText(/Motivo de la consulta/)).toHaveValue('Quiropodia')
  })
})

describe('PaginaNuevaCita · alta rápida de paciente (ADR-120)', () => {
  const CREADO = { id: 55, codigo: 'AM-00501', nombres: 'Rosa', apellidos: 'Quispe', dni: '45678912', problematico: false }

  it('registra en la sede de la cita, precarga el DNI buscado, lo deja elegido y la cita lo lleva', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi(
      reglasBase([
        { ruta: '/api/pacientes', cuerpo: pagina([]) },
        { metodo: 'POST', ruta: '/api/pacientes', estado: 201, cuerpo: CREADO },
        { ruta: /\/api\/pacientes\/55\/historia/, cuerpo: { atenciones: [] } },
        { metodo: 'POST', ruta: '/api/citas', estado: 201, cuerpo: { id: 77 } },
      ])
    )
    renderizarDesdeAgenda()

    await usuario.type(screen.getByLabelText('Buscar paciente'), '45678912')
    expect(await screen.findByText('Sin resultados.')).toBeInTheDocument()
    await usuario.click(screen.getByRole('button', { name: 'Registrar paciente nuevo' }))

    expect(screen.getByLabelText('Documento')).toHaveValue('45678912')
    await usuario.type(screen.getByLabelText('Nombres'), 'Rosa')
    await usuario.type(screen.getByLabelText('Apellidos'), 'Quispe')
    await usuario.click(screen.getByRole('button', { name: 'Registrar y elegir' }))

    expect(await screen.findByText('AM-00501 · DNI 45678912')).toBeInTheDocument()
    const alta = llamadas.find((l) => l.metodo === 'POST' && l.ruta === '/api/pacientes')
    expect(alta.cuerpo).toMatchObject({
      idSedeRegistro: 1,
      nombres: 'Rosa',
      apellidos: 'Quispe',
      dni: '45678912',
      celular: null,
    })

    await elegirEspecialistaYHora(usuario)
    await usuario.click(screen.getByRole('button', { name: /Crear cita/ }))
    await waitFor(() =>
      expect(llamadas.find((l) => l.metodo === 'POST' && l.ruta === '/api/citas').cuerpo.idPaciente).toBe(55)
    )
  })

  it('«Crear cita» con el paciente nuevo a medio registrar lo registra primero y la cita lo lleva (2026-12-16)', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi(
      reglasBase([
        { metodo: 'POST', ruta: '/api/pacientes', estado: 201, cuerpo: CREADO },
        { ruta: /\/api\/pacientes\/55\/historia/, cuerpo: { atenciones: [] } },
        { metodo: 'POST', ruta: '/api/citas', estado: 201, cuerpo: { id: 77 } },
      ])
    )
    renderizarDesdeAgenda()

    await usuario.click(screen.getByRole('button', { name: 'Registrar paciente nuevo' }))
    await usuario.type(screen.getByLabelText('Nombres'), 'Rosa')
    await usuario.type(screen.getByLabelText('Apellidos'), 'Quispe')
    await elegirEspecialistaYHora(usuario)
    // Sin pulsar «Registrar y elegir»: antes la cita salia Libre.
    await usuario.click(screen.getByRole('button', { name: /Crear cita/ }))

    await waitFor(() => expect(llamadas.some((l) => l.metodo === 'POST' && l.ruta === '/api/citas')).toBe(true))
    const posts = llamadas.filter((l) => l.metodo === 'POST').map((l) => l.ruta)
    expect(posts).toEqual(['/api/pacientes', '/api/citas'])
    expect(llamadas.find((l) => l.metodo === 'POST' && l.ruta === '/api/citas').cuerpo.idPaciente).toBe(55)
  })

  it('«Crear cita» con el alta abierta y vacía no crea una cita Libre', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi(reglasBase())
    renderizarDesdeAgenda()

    await usuario.click(screen.getByRole('button', { name: 'Registrar paciente nuevo' }))
    await elegirEspecialistaYHora(usuario)
    await usuario.click(screen.getByRole('button', { name: /Crear cita/ }))

    expect(await screen.findByText('Escribe al menos el nombre del paciente nuevo.')).toBeInTheDocument()
    expect(llamadas.some((l) => l.metodo === 'POST')).toBe(false)
  })

  it('Enter en un campo registra al paciente sin enviar la cita, y un DNI repetido se marca en su campo', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi(
      reglasBase([
        { metodo: 'POST', ruta: '/api/pacientes', ...errorApi(409, 'dni_duplicado', 'x') },
      ])
    )
    renderizarDesdeAgenda()

    await usuario.click(screen.getByRole('button', { name: 'Registrar paciente nuevo' }))
    await usuario.type(screen.getByLabelText('Documento'), '45678912{Enter}')

    expect(await screen.findAllByText('Ya existe otro paciente con ese DNI.')).not.toHaveLength(0)
    expect(screen.getByLabelText('Documento')).toHaveAttribute('aria-invalid', 'true')
    expect(llamadas.some((l) => l.metodo === 'POST' && l.ruta === '/api/citas')).toBe(false)
  })

  it('no llama al backend si el formato no encaja, y Cancelar vuelve al buscador', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi(reglasBase())
    renderizarDesdeAgenda()

    await usuario.click(screen.getByRole('button', { name: 'Registrar paciente nuevo' }))
    await usuario.type(screen.getByLabelText('Celular'), '812345678')
    await usuario.click(screen.getByRole('button', { name: 'Registrar y elegir' }))

    expect(screen.getByText('El celular debe tener 9 dígitos y empezar por 9; si es extranjero, empieza por + y el código de país.')).toBeInTheDocument()
    expect(llamadas.some((l) => l.ruta === '/api/pacientes' && l.metodo === 'POST')).toBe(false)

    await usuario.click(screen.getByRole('button', { name: 'Cancelar' }))
    expect(screen.getByLabelText('Buscar paciente')).toBeInTheDocument()
  })

  it('sin sede elegida no deja registrar: la sede forma el código del paciente', async () => {
    simularApi(reglasBase([{ ruta: '/api/sedes', cuerpo: [{ id: 1, codigo: 'AM', nombre: 'América', activa: true }] }]))
    renderizarConSesion(<PaginaNuevaCita />, { usuario: ADMINISTRADOR, ruta: '/citas/nueva' })

    expect(screen.getByRole('button', { name: 'Registrar paciente nuevo' })).toBeDisabled()
    expect(screen.getByText(/Elige primero la sede de la cita/)).toBeInTheDocument()
  })
})
