import { fireEvent, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import {
  ADMINISTRADOR,
  CAJA,
  RECEPCION,
  errorApi,
  pagina,
  renderizarConSesion,
  simularApi,
} from '../../pruebas/utilidades.jsx'
import { formatearCelular } from '../../lib/texto.js'
import PaginaAgenda from './PaginaAgenda.jsx'
import {
  fechaLarga,
  horaCorta,
  hoyLocal,
  inicioDelDia,
  sumarDias,
} from './citas.js'

const AMERICA = { id: 1, codigo: 'AM', nombre: 'América' }
const CENTRO = { id: 2, codigo: 'CE', nombre: 'Centro' }

const ESPECIALISTAS = [
  {
    id: 1,
    nombre: 'Luis Mendoza',
    activo: true,
    sedes: [AMERICA],
    especialidades: ['Podología'],
  },
  {
    id: 4,
    nombre: 'Prueba Inactiva',
    activo: false,
    sedes: [AMERICA],
    especialidades: ['Podología'],
  },
]

// La agenda arranca en el dia de hoy, asi que las citas se fabrican sobre esa fecha.
const hoy = hoyLocal()

// Cumple 30 hoy: la edad de la tarjeta no depende del dia en que corra la prueba.
const NACIMIENTO_HACE_30 = `${Number(hoy.slice(0, 4)) - 30}${hoy.slice(4)}`

const ANA = {
  id: 3,
  codigo: 'AM-000001',
  nombres: 'Ana',
  apellidos: 'Quispe',
  dni: '74372817',
  celular: '987654321',
  fechaNacimiento: NACIMIENTO_HACE_30,
  codigoArchivo: 'Q-1',
  problematico: false,
}

const ESPECIALISTA = {
  id: 20,
  identificadorAcceso: 'lmendoza',
  nombre: 'Luis Mendoza',
  roles: ['ESPECIALISTA'],
  sedes: [AMERICA],
}

const SIN_AVISOS = { avisos: [], mesesInasistencias: 6, stockBajoMinimo: [] }

/** Cita de hoy, en hora local, para no depender de la zona horaria del equipo. */
function cita(inicio, fin, extra = {}) {
  return {
    id: 5,
    sede: AMERICA,
    especialista: { id: 1, nombre: 'Luis Mendoza' },
    paciente: ANA,
    fechaHoraInicio: new Date(`${hoy}T${inicio}:00`).toISOString(),
    fechaHoraFin: new Date(`${hoy}T${fin}:00`).toISOString(),
    duracionMinutos: 30,
    estado: 'PENDIENTE',
    motivo: 'Control',
    procedimientoPrevisto: null,
    ...extra,
  }
}

function reglasBase(citas = [], extra = []) {
  return [
    ...extra,
    { ruta: '/api/especialistas', cuerpo: ESPECIALISTAS },
    { ruta: '/api/citas', cuerpo: pagina(citas) },
    { ruta: '/api/citas/avisos-del-dia', cuerpo: SIN_AVISOS },
  ]
}

/** Parametro de la consulta de una llamada, ya decodificado. */
function parametro(llamada, nombre) {
  return new URLSearchParams(llamada.ruta.split('?')[1]).get(nombre)
}

describe('PaginaAgenda', () => {
  // Filas es la vista de entrada (2026-12-12); casi todas estas pruebas son de
  // la rejilla, asi que parten de Columnas como si se hubiera elegido antes.
  beforeEach(() => {
    window.localStorage.setItem('caminando.agenda.vista-2', 'columnas')
  })

  afterEach(() => {
    vi.useRealTimers()
    // El modo de vista se recuerda en el navegador: que una prueba no herede el de otra.
    window.localStorage.clear()
  })

  it('sin nada elegido antes arranca en Filas, con Columnas como segunda opción (2026-12-12)', async () => {
    window.localStorage.clear()
    simularApi(reglasBase([cita('10:00', '10:30')]))

    renderizarConSesion(<PaginaAgenda />, { usuario: RECEPCION, ruta: '/citas' })

    expect(await screen.findByRole('heading', { name: '10:00 a. m.' })).toBeInTheDocument()
    const vistas = within(screen.getByRole('group', { name: 'Modo de vista' })).getAllByRole('button')
    expect(vistas.map((boton) => boton.textContent)).toEqual(['Filas', 'Columnas'])
    expect(vistas[0]).toHaveAttribute('aria-pressed', 'true')
    expect(screen.queryByRole('list', { name: 'Leyenda de colores' })).not.toBeInTheDocument()
  })

  it('la URL fija el especialista, "Hoy" se apaga en hoy y el selector de fecha salta al día', async () => {
    const { llamadas } = simularApi(reglasBase([cita('10:00', '10:30')]))

    renderizarConSesion(<PaginaAgenda />, {
      usuario: RECEPCION,
      ruta: '/citas?idSede=1&idEspecialista=1',
    })
    await screen.findByRole('button', { name: /Ana Quispe/ })

    // Desde Inicio se llega con la columna ya elegida.
    expect(screen.getByLabelText('Especialista')).toHaveValue('1')
    // En hoy, "Hoy" no hace nada y la fecha lo dice.
    expect(screen.getByRole('button', { name: 'Hoy' })).toBeDisabled()
    expect(
      screen.getByText('Hoy', { selector: '.citas__fecha-hoy' })
    ).toBeInTheDocument()

    // Saltar a otro dia pide la agenda de ese dia y vuelve a activar "Hoy".
    const otroDia = sumarDias(hoy, 7)
    fireEvent.change(screen.getByLabelText('Ir a la fecha'), {
      target: { value: otroDia },
    })
    await waitFor(() => {
      const ultima = llamadas
        .filter((l) => l.ruta.startsWith('/api/citas?'))
        .at(-1)
      expect(parametro(ultima, 'desde')).toBe(inicioDelDia(otroDia))
    })
    expect(screen.getByRole('button', { name: 'Hoy' })).toBeEnabled()
    expect(screen.getByText(fechaLarga(otroDia))).toBeInTheDocument()
  })

  it('pulsar un hueco libre abre Nueva cita con especialista, fecha y hora puestos', async () => {
    vi.useFakeTimers({ toFake: ['Date'] })
    vi.setSystemTime(new Date(`${hoy}T09:00:00`))
    const usuario = userEvent.setup()
    simularApi(reglasBase([cita('10:00', '10:30')]))

    renderizarConSesion(<PaginaAgenda />, {
      usuario: RECEPCION,
      ruta: '/citas',
    })
    await screen.findByRole('button', { name: /Ana Quispe/ })

    // Cada hora libre de la columna es un hueco pulsable (reunion del
    // 2026-10-08), nombrado con su hora y su especialista para quien navega
    // con teclado o lector de pantalla; ya no hay huecos de media hora.
    expect(
      screen.queryByRole('button', { name: 'Nueva cita a las 9:30 a. m. con Luis Mendoza' })
    ).not.toBeInTheDocument()
    await usuario.click(
      screen.getByRole('button', {
        name: 'Nueva cita a las 9:00 a. m. con Luis Mendoza',
      })
    )

    expect(screen.getByTestId('ubicacion')).toHaveTextContent(
      `/citas/nueva?idSede=1&idEspecialista=1&fecha=${hoy}&hora=09:00&duracion=60`
    )
  })

  it('la hora a medio ocupar ofrece el trozo libre con la duracion que cabe', async () => {
    vi.useFakeTimers({ toFake: ['Date'] })
    vi.setSystemTime(new Date(`${hoy}T08:00:00`))
    const usuario = userEvent.setup()
    simularApi(reglasBase([cita('10:00', '10:30'), cita('11:00', '12:00', { id: 2 })]))

    renderizarConSesion(<PaginaAgenda />, {
      usuario: RECEPCION,
      ruta: '/citas',
    })
    await screen.findAllByRole('button', { name: /Ana Quispe/ })

    await usuario.click(
      screen.getByRole('button', {
        name: 'Nueva cita a las 10:30 a. m. con Luis Mendoza',
      })
    )

    expect(screen.getByTestId('ubicacion')).toHaveTextContent(
      `/citas/nueva?idSede=1&idEspecialista=1&fecha=${hoy}&hora=10:30&duracion=30`
    )
  })

  it('la tarjeta de la primera vez del paciente lo marca como nuevo, en rejilla y en filas', async () => {
    vi.useFakeTimers({ toFake: ['Date'] })
    vi.setSystemTime(new Date(`${hoy}T08:00:00`))
    const usuario = userEvent.setup()
    simularApi(
      reglasBase([
        cita('10:00', '11:00', { pacienteNuevo: true }),
        cita('12:00', '13:00', { id: 7, paciente: { ...ANA, id: 4, nombres: 'Rosa' } }),
      ])
    )

    renderizarConSesion(<PaginaAgenda />, { usuario: RECEPCION, ruta: '/citas' })

    expect(await screen.findByRole('button', { name: /Ana Quispe/ })).toHaveTextContent('Nuevo')
    expect(screen.getByRole('button', { name: /Rosa Quispe/ })).not.toHaveTextContent('Nuevo')

    await usuario.click(screen.getByRole('button', { name: 'Filas' }))
    expect(await screen.findAllByText('Nuevo')).toHaveLength(1)
  })

  it('la cita del especialista que pidió el paciente lleva piecitos, en rejilla y en filas (2026-12-12)', async () => {
    vi.useFakeTimers({ toFake: ['Date'] })
    vi.setSystemTime(new Date(`${hoy}T08:00:00`))
    const usuario = userEvent.setup()
    simularApi(
      reglasBase([
        cita('10:00', '11:00', { especialistaSolicitado: true }),
        cita('12:00', '13:00', { id: 7, paciente: { ...ANA, id: 4, nombres: 'Rosa' } }),
      ])
    )

    renderizarConSesion(<PaginaAgenda />, { usuario: RECEPCION, ruta: '/citas' })

    const ana = await screen.findByRole('button', { name: /Ana Quispe/ })
    expect(within(ana).getByRole('img', { name: 'Pidió a este especialista' })).toBeInTheDocument()
    const rosa = screen.getByRole('button', { name: /Rosa Quispe/ })
    expect(within(rosa).queryByRole('img', { name: 'Pidió a este especialista' })).not.toBeInTheDocument()

    await usuario.click(screen.getByRole('button', { name: 'Filas' }))
    expect(await screen.findAllByRole('img', { name: 'Pidió a este especialista' })).toHaveLength(1)
  })

  it('la cita que no asistio deja agendar encima desde su tarjeta', async () => {
    vi.useFakeTimers({ toFake: ['Date'] })
    vi.setSystemTime(new Date(`${hoy}T08:00:00`))
    const usuario = userEvent.setup()
    simularApi(reglasBase([cita('10:00', '11:00', { estado: 'NO_ASISTIO' })]))

    renderizarConSesion(<PaginaAgenda />, {
      usuario: RECEPCION,
      ruta: '/citas',
    })
    await screen.findByRole('button', { name: /Ana Quispe/ })

    await usuario.click(
      screen.getByRole('button', { name: 'Agendar otra cita a las 10:00 a. m. en este horario' })
    )

    expect(screen.getByTestId('ubicacion')).toHaveTextContent(
      `/citas/nueva?idSede=1&idEspecialista=1&fecha=${hoy}&hora=10:00&duracion=60`
    )
  })

  it('el panel de avisos trae cuotas vencidas, por vencer y recordatorios con acceso a la ficha (ADR-125)', async () => {
    simularApi(
      reglasBase(
        [cita('10:00', '10:30')],
        [
          {
            ruta: '/api/citas/avisos-del-dia',
            cuerpo: {
              ...SIN_AVISOS,
              diasAvisoCuota: 3,
              cuotas: [
                { paciente: ANA, idPaquete: 7, paquete: 'Quiropodia x10', numero: 2, cuotas: 4, importe: 125, venceEl: '2026-10-01', estado: 'VENCIDA' },
                { paciente: ANA, idPaquete: 7, paquete: 'Quiropodia x10', numero: 3, cuotas: 4, importe: 125, venceEl: '2026-10-11', estado: 'POR_VENCER' },
              ],
              recordatorios: [{ id: 4, paciente: ANA, fecha: '2026-10-09', texto: 'Llamar por la cuota' }],
            },
          },
        ]
      )
    )

    renderizarConSesion(<PaginaAgenda />, { usuario: RECEPCION, ruta: '/citas' })

    const panel = (await screen.findByRole('heading', { name: 'Avisos' })).closest('section')
    const vencidas = within(panel).getByRole('heading', { name: /Cuotas vencidas/ }).closest('div')
    expect(vencidas).toHaveTextContent('cuota 2 de 4 de Quiropodia x10, S/ 125.00, venció el')
    expect(within(vencidas).getByRole('link', { name: 'Ana Quispe' })).toHaveAttribute('href', '/pacientes/3?tab=paquetes')
    expect(within(panel).getByRole('heading', { name: /Cuotas por vencer/ }).closest('div')).toHaveTextContent(
      'cuota 3 de 4 de Quiropodia x10, S/ 125.00, vence el'
    )
    expect(within(panel).getByRole('heading', { name: /Recordatorios/ }).closest('div')).toHaveTextContent(
      'Ana Quispe: Llamar por la cuota'
    )
  })

  it('el panel de avisos agrupa por tipo y pliega los grupos largos', async () => {
    const usuario = userEvent.setup()
    const sinDocumentos = [1, 2, 3, 4, 5, 6].map((n) => ({
      paciente: {
        ...ANA,
        id: 100 + n,
        nombres: `Paciente${n}`,
        apellidos: 'Prueba',
      },
      tipo: 'SIN_DOCUMENTOS',
      cantidad: null,
    }))
    simularApi(
      reglasBase(
        [cita('10:00', '10:30')],
        [
          {
            ruta: '/api/citas/avisos-del-dia',
            cuerpo: {
              ...SIN_AVISOS,
              avisos: [
                ...sinDocumentos,
                {
                  paciente: ANA,
                  tipo: 'INASISTENCIAS_RECURRENTES',
                  cantidad: 3,
                },
              ],
            },
          },
        ]
      )
    )

    renderizarConSesion(<PaginaAgenda />, {
      usuario: RECEPCION,
      ruta: '/citas',
    })

    const panel = (
      await screen.findByRole('heading', { name: 'Avisos' })
    ).closest('section')
    // Cada tipo es un grupo con su titulo y su recuento; el largo muestra 4 y pliega el resto.
    expect(
      within(panel).getByRole('heading', { name: /Inasistencias recurrentes/ })
    ).toHaveTextContent('1')
    expect(
      within(panel).getByRole('heading', {
        name: /Sin documentos en la historia/,
      })
    ).toHaveTextContent('6')
    expect(within(panel).getAllByRole('listitem')).toHaveLength(5)

    await usuario.click(
      within(panel).getByRole('button', { name: 'Ver 2 más' })
    )
    expect(within(panel).getAllByRole('listitem')).toHaveLength(7)
    expect(
      within(panel).getByRole('button', { name: 'Ver menos' })
    ).toBeInTheDocument()
  })

  it('en "Filas" «Solo citas» quita las horas libres y se recuerda (2026-12-16)', async () => {
    vi.useFakeTimers({ toFake: ['Date'] })
    vi.setSystemTime(new Date(`${hoy}T08:00:00`))
    const usuario = userEvent.setup()
    simularApi(reglasBase([cita('10:00', '10:30')]))
    renderizarConSesion(<PaginaAgenda />, { usuario: RECEPCION, ruta: '/citas?vista=filas' })
    await screen.findByRole('heading', { name: '10:00 a. m.' })

    // Arranca como siempre, con las horas libres.
    const libre = { name: 'Nueva cita a las 9:00 a. m. con Luis Mendoza' }
    expect(screen.getByRole('button', libre)).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Con horas libres' })).toHaveAttribute('aria-pressed', 'true')

    await usuario.click(screen.getByRole('button', { name: 'Solo citas' }))
    expect(screen.queryByRole('button', libre)).not.toBeInTheDocument()
    expect(screen.getByRole('button', { name: /Ana Quispe/ })).toBeInTheDocument()
    expect(window.localStorage.getItem('caminando.agenda.horas-libres')).toBe('no')

    // En columnas no aplica: el selector no se muestra.
    await usuario.click(screen.getByRole('button', { name: 'Columnas' }))
    expect(screen.queryByRole('button', { name: 'Solo citas' })).not.toBeInTheDocument()
  })

  it('Biomecánica agenda en turnos de 40 minutos desde las 8:20, en Filas y en Columnas (2026-12-17)', async () => {
    vi.useFakeTimers({ toFake: ['Date'] })
    vi.setSystemTime(new Date(`${hoy}T07:00:00`))
    const usuario = userEvent.setup()
    const PAOLA = { id: 5, nombre: 'Paola Torres', activo: true, sedes: [AMERICA], especialidades: ['Biomecánica'] }
    simularApi(reglasBase([], [{ ruta: '/api/especialistas', cuerpo: [PAOLA] }]))
    renderizarConSesion(<PaginaAgenda />, { usuario: RECEPCION, ruta: '/citas?vista=filas' })

    const turno = (hora) => ({ name: `Nueva cita a las ${hora} con Paola Torres` })
    expect(await screen.findByRole('button', turno('8:20 a. m.'))).toBeInTheDocument()
    expect(screen.getByRole('button', turno('9:00 a. m.'))).toBeInTheDocument()
    expect(screen.getByRole('button', turno('9:40 a. m.'))).toBeInTheDocument()
    expect(screen.queryByRole('button', turno('8:00 a. m.'))).not.toBeInTheDocument()

    await usuario.click(screen.getByRole('button', { name: 'Columnas' }))
    expect(screen.getByRole('button', turno('9:40 a. m.'))).toHaveClass('rejilla__hueco--sigue')
    await usuario.click(screen.getByRole('button', turno('10:20 a. m.')))
    expect(screen.getByTestId('ubicacion')).toHaveTextContent('hora=10:20&duracion=40')
  })

  it('en "Filas" cada hora dice qué especialistas están libres y abre Nueva cita (reunión del 2026-10-08)', async () => {
    vi.useFakeTimers({ toFake: ['Date'] })
    vi.setSystemTime(new Date(`${hoy}T08:00:00`))
    const usuario = userEvent.setup()
    simularApi(reglasBase([cita('10:00', '10:30'), cita('11:00', '12:00', { id: 6 })]))

    renderizarConSesion(<PaginaAgenda />, {
      usuario: RECEPCION,
      ruta: '/citas?vista=filas',
    })
    await screen.findByRole('heading', { name: '10:00 a. m.' })

    // A las 9 esta libre toda la hora; a las 10, desde las 10:30; a las 11, ocupado.
    expect(
      screen.getByRole('button', { name: 'Nueva cita a las 9:00 a. m. con Luis Mendoza' })
    ).toHaveTextContent(/9:00 a. m..*10:00 a. m..*Luis Mendoza.*Libre/)
    // Cada libre va en su propia fila, separada de las citas.
    expect(
      screen
        .getByRole('button', { name: 'Nueva cita a las 9:00 a. m. con Luis Mendoza' })
        .closest('li')
    ).toHaveClass('lista-dia__fila--libre')
    expect(
      screen.queryByRole('button', { name: 'Nueva cita a las 11:00 a. m. con Luis Mendoza' })
    ).not.toBeInTheDocument()
    // Un especialista inactivo no recibe citas (ADR-094): no se ofrece como libre.
    expect(screen.queryByText(/Prueba Inactiva ·/)).not.toBeInTheDocument()

    await usuario.click(
      screen.getByRole('button', { name: 'Nueva cita a las 10:30 a. m. con Luis Mendoza' })
    )
    expect(screen.getByTestId('ubicacion')).toHaveTextContent(
      `/citas/nueva?idSede=1&idEspecialista=1&fecha=${hoy}&hora=10:30&duracion=30`
    )
  })

  it('las citas cruzadas del mismo especialista salen en rojo y dicen «Se cruza», en filas y en columnas (2026-12-15)', async () => {
    vi.useFakeTimers({ toFake: ['Date'] })
    vi.setSystemTime(new Date(`${hoy}T08:00:00`))
    const usuario = userEvent.setup()
    simularApi(
      reglasBase([
        cita('10:00', '10:30'),
        cita('10:15', '10:45', { id: 6, paciente: { ...ANA, id: 9, nombres: 'Juan', apellidos: 'Lopez' } }),
        cita('10:00', '10:30', { id: 7, estado: 'CANCELADO', paciente: { ...ANA, id: 10, nombres: 'Eva', apellidos: 'Ruiz' } }),
        cita('11:00', '11:30', { id: 8, paciente: { ...ANA, id: 11, nombres: 'Rosa', apellidos: 'Díaz' } }),
      ])
    )
    renderizarConSesion(<PaginaAgenda />, { usuario: RECEPCION, ruta: '/citas?idSede=1&vista=filas' })

    const fila = (nombre) =>
      screen.getByText(nombre, { exact: false, selector: '.lista-dia__paciente' }).closest('.lista-dia__fila')
    await screen.findAllByText(/Ana Quispe/)
    expect(fila('Ana Quispe')).toHaveClass('lista-dia__fila--cruzada')
    expect(fila('Ana Quispe')).toHaveTextContent('Se cruza')
    expect(fila('Juan Lopez')).toHaveClass('lista-dia__fila--cruzada')
    expect(fila('Rosa Díaz')).not.toHaveClass('lista-dia__fila--cruzada')
    expect(fila('Rosa Díaz')).not.toHaveTextContent('Se cruza')
    // Numeradas dentro de cada hora (2026-12-16): la cancelada no cuenta y a las 11 vuelve a 1.
    expect(fila('Ana Quispe')).toHaveTextContent('Cita número 1')
    expect(fila('Juan Lopez')).toHaveTextContent('Cita número 2')
    expect(fila('Rosa Díaz')).toHaveTextContent('Cita número 1')

    await usuario.click(screen.getByRole('button', { name: 'Columnas' }))
    const bloque = (nombre) =>
      screen.getByRole('button', { name: new RegExp(nombre) }).closest('.rejilla__bloque')
    expect(bloque('Ana Quispe')).toHaveClass('rejilla__bloque--cruzada')
    expect(bloque('Juan Lopez')).toHaveClass('rejilla__bloque--cruzada')
    expect(bloque('Rosa Díaz')).not.toHaveClass('rejilla__bloque--cruzada')
    expect(bloque('Rosa Díaz')).toHaveTextContent('Cita número 1')
    expect(screen.getByRole('list', { name: 'Leyenda de colores' })).toHaveTextContent('Se cruza')
  })

  it('el modo "Filas" lista las citas por hora con su especialista, y se recuerda en el navegador', async () => {
    vi.useFakeTimers({ toFake: ['Date'] })
    vi.setSystemTime(new Date(`${hoy}T09:00:00`))
    const usuario = userEvent.setup()
    simularApi(
      reglasBase([
        cita('10:00', '10:30'),
        cita('11:00', '11:30', {
          id: 6,
          estado: 'DISPONIBLE',
          paciente: null,
          motivo: null,
        }),
        cita('11:30', '12:00', {
          id: 7,
          estado: 'CANCELADO',
          paciente: { ...ANA, id: 9, nombres: 'Juan', apellidos: 'Lopez' },
        }),
      ])
    )

    renderizarConSesion(<PaginaAgenda />, {
      usuario: RECEPCION,
      ruta: '/citas',
    })
    await screen.findByRole('button', { name: /Ana Quispe/ })

    // Por defecto, columnas: la rejilla dibuja las horas en su columna izquierda.
    const columnas = screen.getByRole('button', { name: 'Columnas' })
    const filas = screen.getByRole('button', { name: 'Filas' })
    expect(columnas).toHaveAttribute('aria-pressed', 'true')
    expect(filas).toHaveAttribute('aria-pressed', 'false')
    // La leyenda de colores acompaña a la rejilla, no a la lista.
    expect(
      screen.getByRole('list', { name: 'Leyenda de colores' })
    ).toHaveTextContent('Pasó sin registrar')

    await usuario.click(filas)

    expect(filas).toHaveAttribute('aria-pressed', 'true')
    expect(
      screen.queryByRole('list', { name: 'Leyenda de colores' })
    ).not.toBeInTheDocument()
    // Una seccion por hora; la fila lleva la hora, el especialista y el paciente.
    expect(screen.getByRole('heading', { name: '10:00 a. m.' })).toBeInTheDocument()
    expect(screen.getByRole('heading', { name: '11:00 a. m.' })).toBeInTheDocument()
    const fila = screen.getByRole('button', { name: /Ana Quispe/ })
    expect(fila).toHaveTextContent('10:00 a. m.')
    expect(fila).toHaveTextContent('Luis Mendoza')
    expect(fila).toHaveTextContent('Pendiente')
    expect(fila).toHaveTextContent('Control')
    // La franja libre se lista para asignarla; la cancelada no, igual que en la rejilla.
    expect(screen.getByRole('button', { name: /Libre/ })).toBeInTheDocument()
    expect(screen.queryByText(/Juan Lopez/)).not.toBeInTheDocument()
    expect(
      screen.getByRole('link', { name: 'Reprogramar la cita de Ana Quispe' })
    ).toBeInTheDocument()
    expect(window.localStorage.getItem('caminando.agenda.vista-2')).toBe('filas')

    await usuario.click(fila)
    // La cita se abre en el panel lateral, sin salir de la agenda.
    expect(screen.getByRole('dialog', { name: 'Detalle de la cita' })).toBeInTheDocument()
    expect(screen.getByTestId('ubicacion')).toHaveTextContent('cita=5')
  })

  // Curaciones de «cualquier podólogo» (decisión del 2026-12-10).
  it('las citas sin asignar van en su propia columna «Sin asignar»', async () => {
    vi.useFakeTimers({ toFake: ['Date'] })
    vi.setSystemTime(new Date(`${hoy}T08:00:00`))
    simularApi(reglasBase([cita('09:30', '10:00', { id: 8, especialista: null })]))
    renderizarConSesion(<PaginaAgenda />, { usuario: RECEPCION, ruta: '/citas' })

    const cabecera = (await screen.findByText('Cualquier podólogo')).closest('.rejilla__columna')
    expect(cabecera).toHaveClass('rejilla__columna--sin-asignar')
    expect(within(cabecera).getByRole('button', { name: /Ana Quispe/ })).toBeInTheDocument()
    expect(within(cabecera).getAllByRole('button', { name: /Nueva cita a las .* con Sin asignar/ }).length).toBeGreaterThan(0)
  })

  it('una cita cancelada no se dibuja en la rejilla, pero cuenta en "El día"', async () => {
    vi.useFakeTimers({ toFake: ['Date'] })
    vi.setSystemTime(new Date(`${hoy}T09:00:00`))
    simularApi(
      reglasBase([
        cita('10:00', '10:30'),
        cita('11:00', '11:30', {
          id: 6,
          estado: 'CANCELADO',
          paciente: { ...ANA, id: 9, nombres: 'Juan', apellidos: 'Lopez' },
        }),
      ])
    )

    renderizarConSesion(<PaginaAgenda />, {
      usuario: RECEPCION,
      ruta: '/citas',
    })

    // La franja de la cancelada queda libre para agendar otra cita encima.
    await screen.findByRole('button', { name: /Ana Quispe/ })
    expect(
      screen.queryByRole('button', { name: /Juan Lopez/ })
    ).not.toBeInTheDocument()
    expect(screen.queryByText('Cancelado')).not.toBeInTheDocument()

    // Pero el dia si la registra: se cancelo, no desaparecio.
    expect(
      screen.getByRole('heading', { name: 'El día' }).parentElement
    ).toHaveTextContent('2')
    expect(screen.getByText('Canceladas').closest('li')).toHaveTextContent('1')
  })

  it('muestra la carga y luego la rejilla del dia con una columna por especialista activo', async () => {
    // La situacion de una cita se deduce de la hora (ADR-106): se fija el reloj
    // a las 9:00 de hoy para que la de las 10:00 siga Pendiente a cualquier hora
    // en que corra la prueba. Solo Date, para no bloquear a Testing Library.
    vi.useFakeTimers({ toFake: ['Date'] })
    vi.setSystemTime(new Date(`${hoy}T09:00:00`))
    const usuario = userEvent.setup()
    const { llamadas } = simularApi(
      reglasBase([
        cita('10:00', '10:30'),
        cita('11:00', '11:30', {
          id: 6,
          estado: 'DISPONIBLE',
          paciente: null,
          motivo: null,
        }),
      ])
    )

    renderizarConSesion(<PaginaAgenda />, {
      usuario: RECEPCION,
      ruta: '/citas',
    })

    expect(screen.getByText('Cargando la agenda…')).toBeInTheDocument()
    expect(
      await screen.findByRole('button', { name: /Ana Quispe/ })
    ).toHaveTextContent('Pendiente')
    expect(screen.getByRole('button', { name: /Libre/ })).toBeInTheDocument()
    expect(
      screen.getByText('Sede América · 1 especialista en consulta')
    ).toBeInTheDocument()
    expect(screen.getByText(fechaLarga(hoy))).toBeInTheDocument()
    // «Nueva cita» abre en la sede que se esta mirando.
    expect(screen.getByRole('link', { name: /Nueva cita/ })).toHaveAttribute(
      'href',
      '/citas/nueva?idSede=1'
    )

    // La agenda se pide para la sede del usuario, acotada al dia mostrado.
    const agenda = llamadas.find((l) => l.ruta.startsWith('/api/citas?'))
    expect(parametro(agenda, 'idSede')).toBe('1')
    expect(parametro(agenda, 'desde')).toBe(inicioDelDia(hoy))

    // El activo tiene columna ademas de su opcion en el filtro (y, si la cita
    // de las 10:00 aun no ha pasado, tambien sale en el panel "Siguiente",
    // por eso no se cuenta un numero exacto); el inactivo sin citas solo
    // aparece en el filtro (ADR-094).
    const filtro = screen.getByLabelText('Especialista')
    expect(
      within(filtro).getByRole('option', { name: 'Luis Mendoza' })
    ).toBeInTheDocument()
    expect(
      within(filtro).getByRole('option', { name: 'Prueba Inactiva' })
    ).toBeInTheDocument()
    expect(screen.getAllByText('Luis Mendoza').length).toBeGreaterThanOrEqual(2)
    expect(screen.getAllByText('Prueba Inactiva')).toHaveLength(1)

    // El recuento de "El dia" sale de las citas cargadas.
    expect(
      screen.getByRole('heading', { name: 'El día' }).parentElement
    ).toHaveTextContent('2')
    expect(screen.getByText('citas en la sede América')).toBeInTheDocument()
    expect(screen.getByText('Pendientes').closest('li')).toHaveTextContent('1')
    expect(screen.getByText('Libres').closest('li')).toHaveTextContent('1')

    await usuario.click(screen.getByRole('button', { name: /Ana Quispe/ }))

    // La cita se abre en el panel lateral, sin salir de la agenda.
    expect(screen.getByRole('dialog', { name: 'Detalle de la cita' })).toBeInTheDocument()
    expect(screen.getByTestId('ubicacion')).toHaveTextContent('cita=5')
  })

  it('navega al dia siguiente y vuelve a hoy, consultando cada dia por separado', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi(reglasBase())
    const manana = sumarDias(hoy, 1)

    renderizarConSesion(<PaginaAgenda />, { ruta: '/citas' })
    await screen.findByText(fechaLarga(hoy))

    await usuario.click(screen.getByRole('button', { name: 'Día siguiente' }))

    expect(screen.getByText(fechaLarga(manana))).toBeInTheDocument()
    await waitFor(() => {
      const ultima = llamadas
        .filter((l) => l.ruta.startsWith('/api/citas?'))
        .at(-1)
      expect(parametro(ultima, 'desde')).toBe(inicioDelDia(manana))
    })

    await usuario.click(screen.getByRole('button', { name: 'Hoy' }))

    expect(screen.getByText(fechaLarga(hoy))).toBeInTheDocument()
  })

  it('sin especialistas en la sede lo dice en lugar de dibujar la rejilla', async () => {
    simularApi(reglasBase([], [{ ruta: '/api/especialistas', cuerpo: [] }]))

    renderizarConSesion(<PaginaAgenda />, { ruta: '/citas' })

    expect(
      await screen.findByText('Esta sede no tiene especialistas asignados')
    ).toBeInTheDocument()
    expect(
      screen.getByText('Sede América · 0 especialistas en consulta')
    ).toBeInTheDocument()
  })

  it('traduce el error de la API a un aviso legible', async () => {
    simularApi(
      reglasBase(
        [],
        [{ ruta: '/api/citas', ...errorApi(403, 'acceso_sede_denegado', 'x') }]
      )
    )

    renderizarConSesion(<PaginaAgenda />, { ruta: '/citas' })

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'No tienes acceso a esa sede. Elige una de las tuyas.'
    )
    expect(screen.queryByText('Cargando la agenda…')).not.toBeInTheDocument()
  })

  it('abre el día y la sede que traen los parámetros y resalta la cita recién creada', async () => {
    const manana = sumarDias(hoy, 1)
    const { llamadas } = simularApi(reglasBase([cita('10:00', '10:30')]))

    renderizarConSesion(<PaginaAgenda />, {
      usuario: RECEPCION,
      ruta: `/citas?idSede=1&fecha=${manana}&resaltar=5`,
    })

    expect(await screen.findByText(fechaLarga(manana))).toBeInTheDocument()
    const agenda = llamadas.find((l) => l.ruta.startsWith('/api/citas?'))
    expect(parametro(agenda, 'desde')).toBe(inicioDelDia(manana))
    // El estado y el resaltado se pintan en la tarjeta, que envuelve al boton.
    const tarjeta = (await screen.findByRole('button', { name: /Ana Quispe/ }))
      .parentElement
    expect(tarjeta).toHaveClass('rejilla__bloque--resaltado')
    // Un día que no es hoy no dibuja la línea de la hora actual.
    expect(
      screen.queryByRole('img', { name: /Hora actual/ })
    ).not.toBeInTheDocument()
  })

  it('muestra quién se pasó a consulta y deduce de la hora qué quedó sin registrar, y marca la hora actual', async () => {
    // Hora fija dentro del horario de la agenda: con la real fallaba de noche
    // (el CI de GitHub corre en UTC), cuando la linea de «ahora» no se dibuja.
    vi.useFakeTimers({ toFake: ['Date'] })
    vi.setSystemTime(new Date(`${hoy}T15:00:00`))
    const ahora = Date.now()
    const enCurso = {
      ...cita('08:00', '08:30'),
      id: 7,
      fechaHoraInicio: new Date(ahora - 10 * 60000).toISOString(),
      fechaHoraFin: new Date(ahora + 20 * 60000).toISOString(),
      paciente: { ...ANA, nombres: 'Sofía', apellidos: 'Rojas' },
      // Manual (pedido del 2026-12-14): aunque no este confirmada.
      confirmacion: 'PENDIENTE_CONFIRMACION',
      enConsultaDesde: new Date(ahora - 5 * 60000).toISOString(),
    }
    const vencida = {
      ...cita('08:00', '08:30'),
      id: 8,
      fechaHoraInicio: new Date(ahora - 3 * 3600000).toISOString(),
      fechaHoraFin: new Date(ahora - 2 * 3600000).toISOString(),
      duracionMinutos: 60,
    }
    simularApi(reglasBase([enCurso, vencida]))

    renderizarConSesion(<PaginaAgenda />, {
      usuario: RECEPCION,
      ruta: '/citas',
    })

    const enConsulta = await screen.findByRole('button', {
      name: /Sofía Rojas/,
    })
    expect(enConsulta).toHaveTextContent('En consulta')
    expect(enConsulta.parentElement).toHaveClass('rejilla__bloque--en_consulta')
    expect(
      screen.getByText(
        `En consulta desde las ${horaCorta(enCurso.enConsultaDesde)}`
      )
    ).toBeInTheDocument()

    const sinRegistrar = screen.getByRole('button', { name: /Ana Quispe/ })
    expect(sinRegistrar).toHaveTextContent('Pasó sin registrar')
    expect(sinRegistrar.parentElement).toHaveClass(
      'rejilla__bloque--sin_registrar'
    )

    expect(
      screen.getByRole('img', { name: `Hora actual: ${horaCorta(ahora)}` })
    ).toBeInTheDocument()
  })

  it('al Administrador le ofrece un selector de sede y arranca en la primera', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi(
      reglasBase([], [{ ruta: '/api/sedes', cuerpo: [AMERICA, CENTRO] }])
    )

    renderizarConSesion(<PaginaAgenda />, {
      usuario: ADMINISTRADOR,
      ruta: '/citas',
    })

    expect(await screen.findByText(/Sede América/)).toBeInTheDocument()

    await usuario.selectOptions(screen.getByLabelText('Sede'), '2')

    expect(await screen.findByText(/Sede Centro/)).toBeInTheDocument()
    await waitFor(() => {
      const ultima = llamadas
        .filter((l) => l.ruta.startsWith('/api/citas?'))
        .at(-1)
      expect(parametro(ultima, 'idSede')).toBe('2')
    })

    await usuario.selectOptions(screen.getByLabelText('Sede'), '')

    expect(
      screen.getByText('Elige una sede para ver su agenda.')
    ).toBeInTheDocument()
  })

  it('Recepción con dos sedes elige cuál mirar; con una sola, sin selector (2026-12-16)', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi(reglasBase([]))
    const dosSedes = { ...RECEPCION, sedes: [AMERICA, CENTRO] }

    const { unmount } = renderizarConSesion(<PaginaAgenda />, { usuario: dosSedes, ruta: '/citas' })
    expect(await screen.findByText(/Sede América/)).toBeInTheDocument()
    await usuario.selectOptions(screen.getByLabelText('Sede'), '2')
    expect(await screen.findByText(/Sede Centro/)).toBeInTheDocument()
    await waitFor(() => {
      const ultima = llamadas.filter((l) => l.ruta.startsWith('/api/citas?')).at(-1)
      expect(parametro(ultima, 'idSede')).toBe('2')
    })
    unmount()

    renderizarConSesion(<PaginaAgenda />, { usuario: RECEPCION, ruta: '/citas' })
    expect(await screen.findByText(/Sede América/)).toBeInTheDocument()
    expect(screen.queryByLabelText('Sede')).not.toBeInTheDocument()
  })

  it('al Especialista le muestra solo su propia agenda (ADR-091)', async () => {
    const { llamadas } = simularApi([
      { ruta: '/api/citas/mias', cuerpo: pagina([cita('10:00', '10:30')]) },
    ])

    renderizarConSesion(<PaginaAgenda />, {
      usuario: ESPECIALISTA,
      ruta: '/citas',
    })

    expect(
      await screen.findByRole('heading', { name: 'Mi agenda' })
    ).toBeInTheDocument()
    expect(
      await screen.findByRole('button', { name: /Ana Quispe/ })
    ).toBeInTheDocument()
    expect(screen.getByText('cita tuya hoy')).toBeInTheDocument()
    expect(
      screen.queryByRole('link', { name: /Nueva cita/ })
    ).not.toBeInTheDocument()
    // Reprogramar es de Recepcion y Administracion (RB-25): su tarjeta no lo ofrece.
    expect(
      screen.queryByRole('link', { name: /Reprogramar/ })
    ).not.toBeInTheDocument()
    expect(llamadas.every((l) => l.ruta.startsWith('/api/citas/mias'))).toBe(
      true
    )
  })

  it('con Recepción y Caja a la vez gestiona la agenda, no la ve en solo lectura (2026-12-14)', async () => {
    simularApi(reglasBase([cita('10:00', '10:30')]))
    renderizarConSesion(<PaginaAgenda />, {
      usuario: { ...CAJA, roles: ['RECEPCION', 'CAJA'] },
      ruta: '/citas?idSede=1',
    })

    await screen.findByRole('button', { name: /Ana Quispe/ })
    expect(screen.getByRole('link', { name: /Nueva cita/ })).toBeInTheDocument()
    // «Correr citas» se quito por el momento (2026-12-16).
    expect(screen.queryByRole('button', { name: 'Correr citas' })).not.toBeInTheDocument()
  })

  it('Caja consulta la agenda de su sede en solo lectura, sin crear ni reprogramar (RF-21, ADR-117)', async () => {
    simularApi(reglasBase([cita('10:00', '10:30')]))

    renderizarConSesion(<PaginaAgenda />, {
      usuario: CAJA,
      ruta: '/citas',
    })

    // Ve la agenda y entra al detalle, en solo lectura.
    const tarjeta = await screen.findByRole('button', { name: /Ana Quispe/ })
    expect(screen.queryByRole('link', { name: /Nueva cita/ })).not.toBeInTheDocument()
    expect(
      screen.queryByRole('button', { name: /Nueva cita a las/ })
    ).not.toBeInTheDocument()
    expect(
      screen.queryByRole('link', { name: /Reprogramar la cita de Ana Quispe/ })
    ).not.toBeInTheDocument()

    // Tampoco arrastra ni corre citas (ADR-124).
    expect(tarjeta.closest('.rejilla__bloque')).not.toHaveAttribute('draggable')
    expect(screen.queryByRole('button', { name: 'Correr citas' })).not.toBeInTheDocument()

    const usuario = userEvent.setup()
    await usuario.click(tarjeta)
    // La cita se abre en el panel lateral, sin salir de la agenda.
    expect(screen.getByRole('dialog', { name: 'Detalle de la cita' })).toBeInTheDocument()
    expect(screen.getByTestId('ubicacion')).toHaveTextContent('cita=5')
  })

  it('«Siguiente» abre la cita en el panel: «Atender» a quien atiende, «Ver cita» a Caja (2026-12-16)', async () => {
    vi.useFakeTimers({ toFake: ['Date'] })
    vi.setSystemTime(new Date(`${hoy}T09:00:00`))
    const usuario = userEvent.setup()
    simularApi(reglasBase([cita('10:00', '10:30')]))
    const { unmount } = renderizarConSesion(<PaginaAgenda />, { usuario: CAJA, ruta: '/citas' })

    const siguiente = (await screen.findByRole('heading', { name: 'Siguiente' })).closest('section')
    expect(within(siguiente).queryByRole('button', { name: 'Atender' })).not.toBeInTheDocument()
    await usuario.click(within(siguiente).getByRole('button', { name: 'Ver cita' }))
    expect(screen.getByRole('dialog', { name: 'Detalle de la cita' })).toBeInTheDocument()
    unmount()

    simularApi(reglasBase([cita('10:00', '10:30')]))
    renderizarConSesion(<PaginaAgenda />, { usuario: RECEPCION, ruta: '/citas' })
    const deRecepcion = (await screen.findByRole('heading', { name: 'Siguiente' })).closest('section')
    expect(within(deRecepcion).getByRole('button', { name: 'Atender' })).toBeInTheDocument()
  })

  it('busca un paciente del día por su código de archivo nuevo o el anterior (2026-12-14)', async () => {
    const usuario = userEvent.setup()
    simularApi(
      reglasBase([
        cita('10:00', '10:30'),
        cita('11:00', '11:30', {
          id: 6,
          paciente: { ...ANA, id: 9, nombres: 'Juan', apellidos: 'Lopez', codigoArchivo: 'L-7', codigoArchivoAnterior: 'C-1234 (América)' },
        }),
      ])
    )
    renderizarConSesion(<PaginaAgenda />, { usuario: RECEPCION, ruta: '/citas' })
    await screen.findByRole('button', { name: /Juan Lopez/ })
    const buscar = screen.getByRole('searchbox', { name: 'Buscar paciente en la agenda' })

    await usuario.type(buscar, 'q-1')
    expect(screen.getByRole('button', { name: /Ana Quispe/ })).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /Juan Lopez/ })).not.toBeInTheDocument()

    await usuario.clear(buscar)
    await usuario.type(buscar, 'c-1234')
    expect(screen.getByRole('button', { name: /Juan Lopez/ })).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /Ana Quispe/ })).not.toBeInTheDocument()

    await usuario.clear(buscar)
    await usuario.type(buscar, 'zz-999')
    expect(screen.getByText('Ninguna cita coincide con «zz-999»')).toBeInTheDocument()
  })

  it('abre columna al especialista de otra sede solo el dia que atiende aqui de apoyo (2026-12-14)', async () => {
    const ELISA = {
      id: 7,
      nombre: 'Elisa Quiñones',
      activo: true,
      sedes: [CENTRO],
      especialidades: ['Podología'],
    }
    simularApi(
      reglasBase(
        [cita('10:00', '10:30'), cita('11:00', '11:30', { id: 6, especialista: { id: 7, nombre: 'Elisa Quiñones' } })],
        [
          { ruta: /^\/api\/especialistas\?idSede=1$/, cuerpo: ESPECIALISTAS },
          { ruta: '/api/especialistas', cuerpo: [...ESPECIALISTAS, ELISA] },
        ]
      )
    )
    renderizarConSesion(<PaginaAgenda />, { usuario: RECEPCION, ruta: '/citas' })

    // Cabecera de su columna, con la sede de la que viene.
    expect(await screen.findByText(/De apoyo · CE/)).toBeInTheDocument()
    expect(screen.getByRole('button', { name: /Ana Quispe.*11:00 a. m.|11:00 a. m..*Ana Quispe/ })).toBeInTheDocument()
  })

  it('la tarjeta muestra celular y edad del paciente y lleva un acceso directo a reprogramar', async () => {
    simularApi(
      reglasBase([
        cita('10:00', '10:30'),
        cita('11:00', '12:00', {
          id: 6,
          estado: 'ATENDIDO',
          paciente: {
            ...ANA,
            id: 9,
            nombres: 'Juan',
            apellidos: 'Lopez',
            celular: null,
            fechaNacimiento: null,
          },
        }),
      ])
    )

    renderizarConSesion(<PaginaAgenda />, {
      usuario: RECEPCION,
      ruta: '/citas',
    })

    // Codigo de archivo, celular y edad, tambien en el bloque compacto de 30 minutos.
    const tarjeta = await screen.findByRole('button', { name: /Ana Quispe/ })
    // El archivo va junto al nombre, del mismo tamaño (pedido del 2026-12-14).
    expect(tarjeta.querySelector('.rejilla__paciente')).toHaveTextContent('· Q-1')
    expect(tarjeta).toHaveTextContent('987 654 321 · 30 años')

    // Solo una cita Pendiente se reprograma; la atendida no ofrece el acceso.
    const reprogramar = screen.getByRole('link', {
      name: 'Reprogramar la cita de Ana Quispe',
    })
    expect(reprogramar).toHaveAttribute('href', '/citas/5/reprogramar')
    expect(
      screen.queryByRole('link', { name: /Reprogramar la cita de Juan Lopez/ })
    ).not.toBeInTheDocument()
    // Sin celular ni edad no hay segunda linea; el archivo sigue junto al nombre.
    const sinContacto = screen.getByRole('button', { name: /Juan Lopez/ })
    expect(sinContacto.querySelector('.rejilla__contacto')).toBeNull()
    expect(sinContacto.querySelector('.rejilla__paciente')).toHaveTextContent('· Q-1')
  })

  it('la tarjeta y el panel de avisos marcan al paciente problemático y al de inasistencias recurrentes', async () => {
    const JUAN = {
      ...ANA,
      id: 9,
      nombres: 'Juan',
      apellidos: 'Lopez',
      problematico: true,
      motivoProblematico: 'No paga',
    }
    simularApi(
      reglasBase(
        [
          cita('10:00', '10:30'),
          cita('11:00', '11:30', {
            id: 6,
            paciente: JUAN,
            confirmacion: 'PENDIENTE_CONFIRMACION',
          }),
        ],
        [
          {
            ruta: '/api/citas/avisos-del-dia',
            cuerpo: {
              ...SIN_AVISOS,
              avisos: [
                {
                  paciente: ANA,
                  tipo: 'INASISTENCIAS_RECURRENTES',
                  cantidad: 3,
                },
                { paciente: JUAN, tipo: 'PROBLEMATICO', cantidad: null },
              ],
            },
          },
        ]
      )
    )

    renderizarConSesion(<PaginaAgenda />, {
      usuario: RECEPCION,
      ruta: '/citas',
    })

    // Cada aviso lleva texto en la tarjeta, no solo color (RB-09).
    const ana = await screen.findByRole('button', { name: /Ana Quispe/ })
    await waitFor(() => expect(ana).toHaveTextContent('Inasistencias'))
    expect(ana).not.toHaveTextContent('Problemático')
    const juan = screen.getByRole('button', { name: /Juan Lopez/ })
    expect(juan).toHaveTextContent('Problemático')
    expect(juan).not.toHaveTextContent('Inasistencias')
    // Una sola etiqueta de estado (2026-12-14): sin pildora de confirmacion.
    expect(juan).not.toHaveTextContent('Por confirmar')
    expect(ana).not.toHaveTextContent('confirmar')

    // Y el panel de avisos los redacta, con el motivo de la marca.
    const panel = screen
      .getByRole('heading', { name: 'Avisos' })
      .closest('section')
    expect(panel).toHaveTextContent(
      'Ana Quispe acumula 3 inasistencias en 6 meses.'
    )
    expect(panel).toHaveTextContent(
      'Juan Lopez está marcado como paciente problemático: No paga'
    )
  })

  it('la cita de Biomecánica de otra sede se ve en la columna del podólogo pero no se cuenta ni se reprograma aquí', async () => {
    const KIDS = { id: 2, codigo: 'KI', nombre: 'Kids' }
    simularApi(
      reglasBase([
        cita('10:00', '10:30'),
        cita('11:00', '12:00', {
          id: 8,
          sede: KIDS,
          paciente: { ...ANA, id: 9, nombres: 'Juan', apellidos: 'Lopez' },
          procedimientoPrevisto: { id: 30, nombre: 'Estudio biomecánico' },
        }),
      ])
    )

    renderizarConSesion(<PaginaAgenda />, {
      usuario: RECEPCION,
      ruta: '/citas',
    })

    const ajena = await screen.findByRole('button', { name: /Juan Lopez/ })
    expect(ajena).toHaveTextContent('Estudio biomecánico · KI')
    expect(screen.getByText('Estudio biomecánico · KI')).toHaveAttribute(
      'title',
      'Cita de la sede Kids: la cobra y atiende esa sede.'
    )
    // Se reprograma desde su sede (RB-07); la propia si tiene el acceso directo.
    expect(
      screen.queryByRole('link', { name: /Reprogramar la cita de Juan Lopez/ })
    ).not.toBeInTheDocument()
    expect(
      screen.getByRole('link', { name: 'Reprogramar la cita de Ana Quispe' })
    ).toBeInTheDocument()
    // El recuento del dia solo cuenta lo de America.
    expect(
      screen.getByRole('heading', { name: 'El día' }).parentElement
    ).toHaveTextContent('1')
    expect(screen.getByText('cita en la sede América')).toBeInTheDocument()
  })

  it('la cita de un paciente de otro grupo de sedes se ve como Ocupado, sin abrirse ni moverse (ADR-127)', async () => {
    const usuario = userEvent.setup()
    const LARCO = { id: 3, codigo: 'LA', nombre: 'Larco' }
    simularApi(
      reglasBase([
        cita('11:00', '12:00', {
          id: 8,
          sede: LARCO,
          paciente: null,
          pacienteVisible: false,
          motivo: null,
          procedimientoPrevisto: { id: 30, nombre: 'Estudio biomecánico' },
        }),
      ])
    )

    renderizarConSesion(<PaginaAgenda />, { usuario: RECEPCION, ruta: '/citas' })

    // En la rejilla: dice que el podologo esta ocupado y de que sede es, nada mas.
    expect(await screen.findByText('Ocupado')).toBeInTheDocument()
    expect(screen.getByText('Estudio biomecánico · LA')).toBeInTheDocument()
    expect(screen.getByText('Ocupado').closest('.rejilla__bloque')).toHaveAttribute(
      'title',
      'Cita de la sede Larco con un paciente que esta sede no ve.'
    )
    // No es un boton: no abre un detalle que no puede ver ni se arrastra.
    expect(screen.queryByRole('button', { name: /Ocupado/ })).not.toBeInTheDocument()
    expect(screen.queryByText('Sin paciente asignado')).not.toBeInTheDocument()
    expect(screen.getByText('Ocupado').closest('[draggable="true"]')).toBeNull()

    // En «Filas», igual.
    await usuario.click(screen.getByRole('button', { name: 'Filas' }))
    expect(await screen.findByText('Ocupado')).toBeInTheDocument()
    expect(screen.getByText('Ocupado').closest('li')).toHaveClass('lista-dia__fila--ocupado')
    expect(screen.queryByRole('button', { name: /Ocupado/ })).not.toBeInTheDocument()
  })

  it('arranca en Podología, deja marcar más especialidades y acota el selector de especialistas (2026-12-12)', async () => {
    const usuario = userEvent.setup()
    const ROSA = {
      id: 2,
      nombre: 'Rosa Paredes',
      activo: true,
      sedes: [AMERICA],
      especialidades: ['Terapia general'],
    }
    simularApi(
      reglasBase(
        [
          cita('10:00', '10:30'),
          cita('10:00', '10:30', {
            id: 7,
            especialista: { id: 2, nombre: 'Rosa Paredes' },
            paciente: { ...ANA, id: 9, nombres: 'Juan', apellidos: 'Lopez' },
          }),
        ],
        [{ ruta: '/api/especialistas', cuerpo: [...ESPECIALISTAS, ROSA] }]
      )
    )

    renderizarConSesion(<PaginaAgenda />, {
      usuario: RECEPCION,
      ruta: '/citas',
    })

    // De entrada solo Podología: Rosa no esta ni en la rejilla ni en el selector.
    await screen.findByRole('button', { name: /Ana Quispe/ })
    const boton = screen.getByRole('button', { name: 'Especialidad: Podología' })
    expect(screen.queryByRole('button', { name: /Juan Lopez/ })).not.toBeInTheDocument()
    const filtro = screen.getByLabelText('Especialista')
    expect(within(filtro).queryByRole('option', { name: 'Rosa Paredes' })).not.toBeInTheDocument()

    // Las especialidades salen de los especialistas de la sede, sin repetirse.
    await usuario.click(boton)
    const panel = screen.getByRole('group', { name: 'Especialidades' })
    expect(within(panel).getAllByRole('checkbox').map((casilla) => casilla.parentElement.textContent)).toEqual([
      'Todas las especialidades',
      'Podología',
      'Terapia general',
    ])
    expect(within(panel).getByLabelText('Podología')).toBeChecked()
    // La unica marcada no se puede quitar: nunca queda la agenda vacia.
    expect(within(panel).getByLabelText('Podología')).toBeDisabled()

    // Marcar Terapia general suma a Rosa; con las dos marcadas es «todas».
    await usuario.click(within(panel).getByLabelText('Terapia general'))
    expect(screen.getByRole('button', { name: /Juan Lopez/ })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: /Ana Quispe/ })).toBeInTheDocument()
    expect(boton).toHaveAccessibleName('Especialidad: Todas las especialidades')

    // Solo Terapia general: queda Rosa, y el recuento del dia la sigue.
    await usuario.click(within(panel).getByLabelText('Podología'))
    expect(boton).toHaveAccessibleName('Especialidad: Terapia general')
    expect(screen.queryByRole('button', { name: /Ana Quispe/ })).not.toBeInTheDocument()
    expect(within(filtro).queryByRole('option', { name: 'Luis Mendoza' })).not.toBeInTheDocument()
    expect(screen.getByRole('heading', { name: 'El día' }).parentElement).toHaveTextContent('1')

    // Elegir a Rosa y pasar a una especialidad que no ejerce la deshace.
    await usuario.keyboard('{Escape}')
    expect(screen.queryByRole('group', { name: 'Especialidades' })).not.toBeInTheDocument()
    expect(boton).toHaveFocus()
    await usuario.selectOptions(filtro, 'Rosa Paredes')
    await usuario.click(boton)
    await usuario.click(screen.getByLabelText('Podología'))
    await usuario.click(screen.getByLabelText('Terapia general'))
    expect(boton).toHaveAccessibleName('Especialidad: Podología')
    // «Todas las especialidades» las vuelve a marcar todas.
    await usuario.click(screen.getByLabelText('Todas las especialidades'))
    expect(screen.getByLabelText('Terapia general')).toBeChecked()
    expect(boton).toHaveAccessibleName('Especialidad: Todas las especialidades')
    await usuario.click(screen.getByLabelText('Terapia general'))
    expect(filtro).toHaveValue('')
    expect(screen.queryByRole('button', { name: /Juan Lopez/ })).not.toBeInTheDocument()
  })

  // --- Mover citas (reunion del 2026-10-08, ADR-124) ---

  const MARIA = {
    id: 2,
    nombre: 'María Torres',
    activo: true,
    sedes: [AMERICA],
    especialidades: ['Podología'],
  }

  it('arrastrar una cita a otra columna la mueve al instante, sin motivo, y se puede deshacer (2026-12-14)', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi(
      reglasBase(
        [cita('10:00', '10:30')],
        [
          { ruta: '/api/especialistas', cuerpo: [ESPECIALISTAS[0], MARIA] },
          { metodo: 'PUT', ruta: '/api/citas/5', cuerpo: cita('08:00', '08:30') },
        ]
      )
    )
    renderizarConSesion(<PaginaAgenda />, { usuario: RECEPCION, ruta: '/citas?idSede=1' })

    const bloque = (await screen.findByRole('button', { name: /Ana Quispe/ })).closest('.rejilla__bloque')
    expect(bloque).toHaveAttribute('draggable', 'true')
    const lienzo = screen
      .getByText('María Torres', { selector: '.rejilla__nombre' })
      .closest('.rejilla__columna')
      .querySelector('.rejilla__lienzo')

    // Se suelta arriba del todo: la primera hora de la rejilla.
    fireEvent.dragStart(bloque)
    fireEvent.dragOver(lienzo)
    fireEvent.drop(lienzo)

    const hecho = await screen.findByText(/Se movió la cita de Ana Quispe/)
    expect(hecho).toHaveTextContent('Se movió la cita de Ana Quispe a las 8:00 a. m. con María Torres.')
    expect(llamadas.find((l) => l.metodo === 'PUT').cuerpo).toEqual({
      idEspecialista: 2,
      fechaHoraInicio: new Date(`${hoy}T08:00`).toISOString(),
      duracionMinutos: 30,
      idProcedimientoPrevisto: null,
      permitirCruce: false,
    })
    // La agenda se vuelve a pedir para dibujar la cita en su sitio nuevo.
    await waitFor(() => expect(llamadas.filter((l) => l.ruta.startsWith('/api/citas?'))).toHaveLength(2))

    // Deshacer la devuelve a su hora y especialista.
    await usuario.click(screen.getByRole('button', { name: 'Deshacer' }))
    expect(await screen.findByText('Se deshizo el movimiento.')).toBeInTheDocument()
    const vuelta = llamadas.filter((l) => l.metodo === 'PUT')[1].cuerpo
    expect(vuelta.idEspecialista).toBe(1)
    expect(vuelta.fechaHoraInicio).toBe(cita('10:00', '10:30').fechaHoraInicio)
  })

  it('si el horario destino está ocupado pide confirmar y, confirmado, la mueve cruzada (2026-12-15)', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi(
      reglasBase(
        [cita('10:00', '10:30')],
        [
          { ruta: '/api/especialistas', cuerpo: [ESPECIALISTAS[0], MARIA] },
          {
            metodo: 'PUT',
            ruta: '/api/citas/5',
            responder: ({ cuerpo }) =>
              cuerpo.permitirCruce
                ? { cuerpo: { ...cita('08:00', '08:30'), especialista: MARIA } }
                : errorApi(409, 'cita_superpuesta', 'x'),
          },
        ]
      )
    )
    renderizarConSesion(<PaginaAgenda />, { usuario: RECEPCION, ruta: '/citas?idSede=1' })

    const bloque = (await screen.findByRole('button', { name: /Ana Quispe/ })).closest('.rejilla__bloque')
    const lienzo = screen
      .getByText('María Torres', { selector: '.rejilla__nombre' })
      .closest('.rejilla__columna')
      .querySelector('.rejilla__lienzo')
    fireEvent.dragStart(bloque)
    fireEvent.dragOver(lienzo)
    fireEvent.drop(lienzo)

    const aviso = await screen.findByRole('alertdialog', { name: 'Esta cita se cruza con otra' })
    expect(aviso).toHaveTextContent('María Torres ya tiene otra cita en ese horario. ¿Registrarla igual?')
    expect(screen.queryByText(/Se movió/)).not.toBeInTheDocument()
    await usuario.click(within(aviso).getByRole('button', { name: 'Registrar igual' }))

    expect(await screen.findByText(/Se movió la cita de Ana Quispe/)).toBeInTheDocument()
    const puts = llamadas.filter((l) => l.metodo === 'PUT')
    expect(puts.map((l) => l.cuerpo.permitirCruce)).toEqual([false, true])
  })

  // Sin el boton por el momento (MOSTRAR_CORRER_CITAS, 2026-12-16).
  it.skip('«Correr citas» mueve el bloque del especialista desde una hora con su motivo', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi(
      reglasBase(
        [cita('10:00', '10:30')],
        [{ metodo: 'PUT', ruta: '/api/citas/correr', cuerpo: [cita('10:30', '11:00')] }]
      )
    )
    renderizarConSesion(<PaginaAgenda />, { usuario: RECEPCION, ruta: '/citas?idSede=1' })

    await usuario.click(await screen.findByRole('button', { name: 'Correr citas' }))
    const panel = screen.getByRole('heading', { name: 'Correr citas' }).closest('form')
    expect(within(panel).getByLabelText('Especialista')).toHaveValue('1')
    fireEvent.change(within(panel).getByLabelText('Desde las'), { target: { value: '09:30' } })
    await usuario.type(within(panel).getByLabelText('Minutos'), '30')
    await usuario.type(within(panel).getByLabelText('Motivo del cambio (opcional)'), 'Llega tarde')
    await usuario.click(within(panel).getByRole('button', { name: 'Correr citas' }))

    expect(await screen.findByRole('status')).toHaveTextContent(
      'Se corrió 1 cita de Luis Mendoza 30 min más tarde.'
    )
    expect(llamadas.find((l) => l.ruta === '/api/citas/correr').cuerpo).toEqual({
      idSede: 1,
      idEspecialista: 1,
      desde: new Date(`${hoy}T09:30`).toISOString(),
      minutos: 30,
      motivo: 'Llega tarde',
      permitirCruce: false,
    })
  })

  it.skip('«Correr citas» hacia atrás manda minutos negativos, dice qué citas chocan y deja correrlas igual', async () => {
    const usuario = userEvent.setup()
    const { llamadas } = simularApi(
      reglasBase(
        [cita('10:00', '10:30')],
        [
          {
            metodo: 'PUT',
            ruta: '/api/citas/correr',
            responder: ({ cuerpo }) =>
              cuerpo.permitirCruce
                ? { cuerpo: [cita('09:45', '10:15')] }
                : errorApi(
                    409,
                    'citas_del_bloque_superpuestas',
                    'No se corrió ninguna cita: las de las 10:00 chocarían con otras del especialista.'
                  ),
          },
        ]
      )
    )
    renderizarConSesion(<PaginaAgenda />, { usuario: RECEPCION, ruta: '/citas?idSede=1' })

    await usuario.click(await screen.findByRole('button', { name: 'Correr citas' }))
    const panel = screen.getByRole('heading', { name: 'Correr citas' }).closest('form')
    fireEvent.change(within(panel).getByLabelText('Desde las'), { target: { value: '10:00' } })
    await usuario.type(within(panel).getByLabelText('Minutos'), '15')
    await usuario.selectOptions(within(panel).getByLabelText('Hacia'), 'temprano')
    // Sin motivo tambien se corre (opcional desde el 2026-12-14).
    await usuario.click(within(panel).getByRole('button', { name: 'Correr citas' }))

    const aviso = await screen.findByRole('alertdialog', { name: 'Algunas citas se cruzarían' })
    expect(aviso).toHaveTextContent('las de las 10:00 chocarían')
    expect(llamadas.find((l) => l.ruta === '/api/citas/correr').cuerpo.minutos).toBe(-15)
    expect(llamadas.find((l) => l.ruta === '/api/citas/correr').cuerpo.motivo).toBeNull()

    await usuario.click(within(aviso).getByRole('button', { name: 'Correr igual' }))
    expect(await screen.findByRole('status')).toHaveTextContent('Se corrió 1 cita')
    expect(llamadas.filter((l) => l.ruta === '/api/citas/correr').map((l) => l.cuerpo.permitirCruce)).toEqual([
      false,
      true,
    ])
  })

  describe('mejoras de la rejilla', () => {
    const RUTA = '/citas?idSede=1&vista=columnas'

    it('la cita se abre en un panel lateral que Escape cierra sin salir de la agenda', async () => {
      simularApi(reglasBase([cita('10:00', '10:30')]))
      renderizarConSesion(<PaginaAgenda />, { usuario: RECEPCION, ruta: RUTA })
      const usuario = userEvent.setup()

      await usuario.click(await screen.findByRole('button', { name: /Ana Quispe/ }))
      const panel = screen.getByRole('dialog', { name: 'Detalle de la cita' })
      expect(within(panel).getByRole('link', { name: /Página completa/ })).toHaveAttribute(
        'href',
        '/citas/5'
      )
      expect(screen.getByTestId('ubicacion')).toHaveTextContent('cita=5')

      await usuario.keyboard('{Escape}')
      expect(screen.queryByRole('dialog', { name: 'Detalle de la cita' })).not.toBeInTheDocument()
      expect(screen.getByTestId('ubicacion')).not.toHaveTextContent('cita=5')
      // La agenda sigue ahi detras.
      expect(screen.getByRole('button', { name: /Ana Quispe/ })).toBeInTheDocument()
    })

    it('las flechas cambian de día, H vuelve a hoy y ? muestra la ayuda', async () => {
      const { llamadas } = simularApi(reglasBase([cita('10:00', '10:30')]))
      renderizarConSesion(<PaginaAgenda />, { usuario: RECEPCION, ruta: RUTA })
      const usuario = userEvent.setup()
      await screen.findByRole('button', { name: /Ana Quispe/ })
      const ultimoDesde = () =>
        parametro(llamadas.filter((l) => l.ruta.startsWith('/api/citas?')).at(-1), 'desde')

      await usuario.keyboard('{ArrowRight}')
      await waitFor(() => expect(ultimoDesde()).toBe(inicioDelDia(sumarDias(hoy, 1))))
      expect(screen.getByText(fechaLarga(sumarDias(hoy, 1)))).toBeInTheDocument()

      await usuario.keyboard('h')
      await waitFor(() => expect(ultimoDesde()).toBe(inicioDelDia(hoy)))

      await usuario.keyboard('?')
      const ayuda = screen.getByRole('dialog', { name: 'Cómo se usa la agenda' })
      expect(within(ayuda).getByText('Nueva cita')).toBeInTheDocument()
      // Con un dialogo abierto las flechas no cambian el dia.
      await usuario.keyboard('{ArrowLeft}')
      expect(ultimoDesde()).toBe(inicioDelDia(hoy))
      await usuario.keyboard('{Escape}')
      expect(screen.queryByRole('dialog', { name: 'Cómo se usa la agenda' })).not.toBeInTheDocument()
    })

    it('N abre una cita nueva, pero no mientras se escribe en un campo', async () => {
      simularApi(reglasBase([cita('10:00', '10:30')]))
      renderizarConSesion(<PaginaAgenda />, { usuario: RECEPCION, ruta: RUTA })
      const usuario = userEvent.setup()
      await screen.findByRole('button', { name: /Ana Quispe/ })

      fireEvent.keyDown(screen.getByLabelText('Ir a la fecha'), { key: 'n' })
      expect(screen.getByTestId('ubicacion')).toHaveTextContent('/citas?')

      await usuario.keyboard('n')
      expect(screen.getByTestId('ubicacion')).toHaveTextContent('/citas/nueva')
    })

    it('la densidad compacta acorta las horas y se recuerda en el navegador', async () => {
      simularApi(reglasBase([cita('10:00', '10:30')]))
      renderizarConSesion(<PaginaAgenda />, { usuario: RECEPCION, ruta: RUTA })
      const usuario = userEvent.setup()
      const tarjeta = await screen.findByRole('button', { name: /Ana Quispe/ })
      const alto = () => parseFloat(tarjeta.closest('.rejilla__bloque').style.height)
      const comoda = alto()

      await usuario.click(screen.getByRole('button', { name: 'Pequeño' }))

      expect(screen.getByRole('button', { name: 'Pequeño' })).toHaveAttribute('aria-pressed', 'true')
      expect(alto()).toBeLessThan(comoda)
      expect(alto()).toBeGreaterThanOrEqual(44)
      expect(window.localStorage.getItem('caminando.agenda.densidad')).toBe('compacta')
    })

    it('hoy, las horas que ya pasaron se atenúan por detrás de las tarjetas', async () => {
      vi.useFakeTimers({ toFake: ['Date'] })
      vi.setSystemTime(new Date(`${hoy}T12:00:00`))
      simularApi(reglasBase([cita('10:00', '10:30')]))
      const { container } = renderizarConSesion(<PaginaAgenda />, { usuario: RECEPCION, ruta: RUTA })
      await screen.findByRole('button', { name: /Ana Quispe/ })

      // De 08:00 a 12:00 en la densidad comoda: cuatro horas de 144 px.
      expect(container.querySelector('.rejilla__pasado')).toHaveStyle({ height: '576px' })
      const pasadas = [...container.querySelectorAll('.rejilla__hora--pasada')].map((hora) => hora.textContent)
      expect(pasadas).toEqual(['8 a. m.', '9 a. m.', '10 a. m.', '11 a. m.'])
    })

    it('la cabecera de cada especialista dice cuánto tiene ocupado', async () => {
      // Antes de la cita: pasada su hora sin registrar ya no ocupa su franja (ADR-121).
      vi.useFakeTimers({ toFake: ['Date'] })
      vi.setSystemTime(new Date(`${hoy}T08:00:00`))
      simularApi(reglasBase([cita('10:00', '11:00', { duracionMinutos: 60 })]))
      renderizarConSesion(<PaginaAgenda />, { usuario: RECEPCION, ruta: RUTA })
      await screen.findByRole('button', { name: /Ana Quispe/ })

      // Una hora de las catorce que muestra la rejilla (08:00 a 22:00).
      expect(screen.getByText('7 % · 13 h libres')).toBeInTheDocument()
    })

    it('al pasar el ratón por una cita aparece su vista rápida', async () => {
      // Antes de la cita: pasada su hora seria «Sin registrar» y no «Confirmado».
      vi.useFakeTimers({ toFake: ['Date'] })
      vi.setSystemTime(new Date(`${hoy}T08:00:00`))
      simularApi(
        reglasBase([
          cita('10:00', '10:30', {
            procedimientoPrevisto: { id: 3, nombre: 'Quiropodia' },
            confirmacion: 'CONFIRMADO',
          }),
        ])
      )
      renderizarConSesion(<PaginaAgenda />, { usuario: RECEPCION, ruta: RUTA })
      const tarjeta = await screen.findByRole('button', { name: /Ana Quispe/ })

      fireEvent.pointerEnter(tarjeta.closest('.rejilla__bloque'), { pointerType: 'mouse' })

      const rapida = await screen.findByRole('tooltip')
      expect(rapida).toHaveTextContent('Quiropodia')
      expect(rapida).toHaveTextContent('Confirmado')
      expect(rapida).toHaveTextContent('Sin pago registrado')
      expect(rapida).toHaveTextContent(formatearCelular(ANA.celular))
      expect(tarjeta).toHaveAttribute('aria-describedby', rapida.id)

      // Escape la descarta (WCAG 1.4.13).
      fireEvent.keyDown(window, { key: 'Escape' })
      expect(screen.queryByRole('tooltip')).not.toBeInTheDocument()
    })

    it('arrastrar sobre un horario libre propone una cita de esa hora y esa duración', async () => {
      // Antes de la cita de las 10:00, para que sea ella quien corte el arrastre (ADR-121).
      vi.useFakeTimers({ toFake: ['Date'] })
      vi.setSystemTime(new Date(`${hoy}T08:00:00`))
      simularApi(reglasBase([cita('10:00', '10:30')]))
      renderizarConSesion(<PaginaAgenda />, { usuario: RECEPCION, ruta: RUTA })
      const hueco = await screen.findByRole('button', {
        name: 'Nueva cita a las 8:00 a. m. con Luis Mendoza',
      })
      const lienzo = hueco.closest('.rejilla__lienzo')

      // En jsdom el lienzo empieza en y = 0: cada minuto mide 2,4 px.
      fireEvent.pointerDown(hueco, { pointerType: 'mouse', button: 0, clientY: 10 })
      fireEvent.pointerMove(lienzo, { pointerType: 'mouse', clientY: 2.4 * 85 })
      expect(screen.getByText('8:00 a. m. – 9:30 a. m. · 1 h 30 min')).toBeInTheDocument()
      // No pasa de la cita de las 10:00.
      fireEvent.pointerMove(lienzo, { pointerType: 'mouse', clientY: 2.4 * 200 })
      expect(screen.getByText('8:00 a. m. – 10:00 a. m. · 2 h')).toBeInTheDocument()

      fireEvent.pointerUp(window, { clientY: 2.4 * 200 })
      expect(screen.getByTestId('ubicacion')).toHaveTextContent('hora=08:00&duracion=120')
    })

    it('de 13:00 a 15:00 no hay hueco, y arrastrar desde antes se detiene ahí (2026-12-19)', async () => {
      vi.useFakeTimers({ toFake: ['Date'] })
      vi.setSystemTime(new Date(`${hoy}T08:00:00`))
      simularApi(reglasBase([]))
      renderizarConSesion(<PaginaAgenda />, { usuario: RECEPCION, ruta: RUTA })
      const hueco = await screen.findByRole('button', {
        name: 'Nueva cita a las 12:00 p. m. con Luis Mendoza',
      })
      expect(screen.queryByRole('button', { name: /a las [12]:00 p\. m\. con Luis/ })).not.toBeInTheDocument()
      expect(
        screen.getByRole('button', { name: 'Nueva cita a las 3:00 p. m. con Luis Mendoza' })
      ).toBeInTheDocument()

      // 12:00 son 240 minutos desde las 8:00; el puntero llega hasta las 16:00.
      fireEvent.pointerDown(hueco, { pointerType: 'mouse', button: 0, clientY: 2.4 * 241 })
      fireEvent.pointerMove(hueco.closest('.rejilla__lienzo'), { pointerType: 'mouse', clientY: 2.4 * 480 })
      fireEvent.pointerUp(window, { clientY: 2.4 * 480 })
      expect(screen.getByTestId('ubicacion')).toHaveTextContent('hora=12:00&duracion=60')
    })
  })
})
