import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { Route, Routes } from 'react-router-dom'
import { describe, expect, it } from 'vitest'
import {
  ADMINISTRADOR,
  CAJA,
  errorApi,
  pagina,
  renderizarConSesion,
  simularApi,
} from '../../pruebas/utilidades.jsx'
import PaginaDetallePaciente from './PaginaDetallePaciente.jsx'

const AMERICA = { id: 1, codigo: 'AM', nombre: 'América' }
const SAN_ISIDRO = { id: 2, codigo: 'SI', nombre: 'San Isidro' }
const LUIS = { id: 1, nombre: 'Luis Mendoza' }

const ANA = {
  id: 3,
  codigo: 'AM-000001',
  sedeRegistro: AMERICA,
  nombres: 'Ana',
  apellidos: 'Quispe',
  dni: '74372817',
  domicilio: 'Av. Arequipa 123',
  telefono: null,
  celular: '987654321',
  email: 'ana@correo.pe',
  fechaNacimiento: '1990-05-15',
  // Reunion del 2026-09-04: codigo de archivo, especialista preferido y marca.
  codigoArchivo: 'Q-1',
  especialistaPreferido: LUIS,
  problematico: false,
  motivoProblematico: null,
}

const ANTECEDENTES_VACIOS = {
  condiciones: [],
  alergias: [],
  alergiaOtra: null,
  medicacionActual: null,
  antecedentesOtros: null,
  observaciones: null,
  modificadoEn: null,
  modificadoPor: null,
}

const ULTIMA_CITA = {
  id: 5,
  sede: SAN_ISIDRO,
  especialista: LUIS,
  paciente: { id: 3, codigo: 'AM-000001', nombres: 'Ana', apellidos: 'Quispe' },
  fechaHoraInicio: '2026-08-20T15:00:00Z',
  fechaHoraFin: '2026-08-20T15:30:00Z',
  duracionMinutos: 30,
  estado: 'ATENDIDO',
  motivo: 'Control',
  procedimientoPrevisto: { id: 9, nombre: 'Quiropodia' },
}

/** Historia con actividad: una cita atendida en otra sede y una atencion. */
const HISTORIA_CON_ACTIVIDAD = {
  id: 30,
  paciente: { id: 3, codigo: 'AM-000001', nombres: 'Ana', apellidos: 'Quispe' },
  abiertaEn: '2026-01-10T12:00:00Z',
  ultimaCita: ULTIMA_CITA,
  podologoUltimaCita: LUIS,
  atenciones: [
    {
      id: 12,
      fechaCita: '2026-08-20T15:00:00Z',
      especialista: LUIS,
      motivo: 'Control',
      procedimientos: ['Quiropodia'],
      diagnostico: 'Onicocriptosis',
      importeTotal: 60,
      observacion: null,
    },
  ],
  sedesDondeSeAtendio: [SAN_ISIDRO],
  inasistenciasRecientes: 2,
  mesesInasistencias: 6,
  umbralInasistencias: 3,
  inasistenciasRecurrentes: false,
  antecedentes: {
    ...ANTECEDENTES_VACIOS,
    condiciones: [{ codigo: 'DIABETES', nombre: 'Diabetes' }],
  },
  evaluacionPodologica: null,
  evaluacionFisioterapeutica: null,
}

/** Historia recien abierta: sin citas, atenciones, sedes ni antecedentes. */
const HISTORIA_VACIA = {
  ...HISTORIA_CON_ACTIVIDAD,
  ultimaCita: null,
  podologoUltimaCita: null,
  atenciones: [],
  sedesDondeSeAtendio: [],
  inasistenciasRecientes: 0,
  antecedentes: ANTECEDENTES_VACIOS,
}

const DOCUMENTO = {
  id: 8,
  tipo: 'RADIOGRAFIA',
  nombreArchivo: 'radiografia-pie.pdf',
  tamanoBytes: 2048,
  subidoEn: '2026-09-01T10:00:00Z',
}

/** Todo lo que pide la ficha al abrirse, en la pestaña de historia clínica. */
function reglasFicha({
  paciente = ANA,
  historia = HISTORIA_CON_ACTIVIDAD,
  documentos = [],
  extra = [],
} = {}) {
  return [
    { ruta: '/api/pacientes/3', cuerpo: paciente },
    { ruta: '/api/pacientes/3/historia-clinica', cuerpo: historia },
    { ruta: '/api/pacientes/3/historia-clinica/documentos', cuerpo: documentos },
    { ruta: '/api/historias-clinicas/catalogo', cuerpo: { condiciones: [], alergias: [], riesgosPieDiabetico: [] } },
    { ruta: '/api/pacientes/3/planes-tratamiento', cuerpo: { planes: [], puedeGestionar: false } },
    ...extra,
  ]
}

function renderizarFicha(ruta = '/pacientes/3', opciones = {}) {
  return renderizarConSesion(
    <Routes>
      <Route path="/pacientes/:id" element={<PaginaDetallePaciente />} />
    </Routes>,
    { ruta, ...opciones }
  )
}

describe('PaginaDetallePaciente', () => {
  it('carga la ficha y muestra la identidad, los antecedentes y la última cita', async () => {
    simularApi(reglasFicha({ documentos: [DOCUMENTO] }))

    renderizarFicha()

    expect(screen.getByText('Cargando el paciente…')).toBeInTheDocument()
    expect(await screen.findByRole('heading', { level: 1, name: 'Ana Quispe' })).toBeInTheDocument()
    expect(screen.getByText('AM-000001')).toBeInTheDocument()
    expect(screen.getByText('DNI 74372817')).toBeInTheDocument()
    expect(screen.getByText(/^\d+ años$/)).toBeInTheDocument()
    expect(screen.getByText('987 654 321')).toBeInTheDocument()
    expect(screen.getByText(/Registrada en/)).toHaveTextContent('Registrada en América')
    // La condicion se ve como etiqueta en la cabecera y en la tarjeta de antecedentes.
    expect(screen.getAllByText('Diabetes')).toHaveLength(2)

    expect(screen.getByRole('link', { name: 'Editar' })).toHaveAttribute('href', '/pacientes/3/editar')
    expect(screen.getByRole('link', { name: /Nueva cita/ })).toHaveAttribute(
      'href',
      '/citas/nueva?idPaciente=3'
    )

    // Panel lateral: ultima cita, sedes donde se atendio y asistencia.
    const ultimaCita = screen.getByRole('heading', { name: 'Última cita' }).closest('section')
    expect(within(ultimaCita).getByText('Luis Mendoza')).toBeInTheDocument()
    expect(within(ultimaCita).getByText('Atendido')).toBeInTheDocument()
    expect(within(ultimaCita).getByText('San Isidro')).toBeInTheDocument()
    const sedes = screen.getByRole('heading', { name: 'Sedes donde se atendió' }).closest('section')
    expect(within(sedes).getByText('San Isidro')).toBeInTheDocument()
    expect(screen.getByText('inasistencias en 6 meses')).toBeInTheDocument()

    // Atenciones y documentos de la historia.
    expect(screen.getByText('1 registrada')).toBeInTheDocument()
    expect(screen.getByText('Onicocriptosis')).toBeInTheDocument()
    expect(screen.getByText('radiografia-pie.pdf')).toBeInTheDocument()
    expect(
      await screen.findByText(/Todavía no hay un plan de tratamiento/)
    ).toBeInTheDocument()

    // Reunion del 2026-09-04: codigo de archivo y especialista preferido en la cabecera.
    expect(screen.getByText('Archivo Q-1')).toBeInTheDocument()
    expect(screen.getByText('Prefiere a Luis Mendoza')).toBeInTheDocument()
    // Sin marca de problematico, Recepcion no ve nada al respecto.
    expect(screen.queryByText(/problemático/)).not.toBeInTheDocument()
  })

  it('destaca el código de archivo del sistema anterior en la cabecera y en los datos (2026-12-12)', async () => {
    simularApi(reglasFicha({ paciente: { ...ANA, codigoArchivoAnterior: 'Q-592 (América) / Q-12 (Kids)' } }))

    renderizarFicha()

    const destacado = (await screen.findByText('Archivo en el sistema anterior', { selector: 'span' })).closest('p')
    expect(destacado).toHaveTextContent('Q-592 · América')
    expect(destacado).toHaveTextContent('Q-12 · Kids')
    expect(screen.getByText('Archivo Q-1')).toBeInTheDocument()
  })

  it('un paciente de Caminando no muestra archivo anterior', async () => {
    simularApi(reglasFicha())

    renderizarFicha()

    expect(await screen.findByText('Archivo Q-1')).toBeInTheDocument()
    expect(screen.queryByText('Archivo en el sistema anterior')).not.toBeInTheDocument()
  })

  it('la marca de problemático la ven todos y solo Administración la pone y la quita', async () => {
    const usuario = userEvent.setup()
    const MARCADA = { ...ANA, problematico: true, motivoProblematico: 'Faltó tres veces sin avisar' }
    const { llamadas } = simularApi([
      ...reglasFicha(),
      { metodo: 'PUT', ruta: '/api/pacientes/3/problematico', cuerpo: MARCADA },
    ])

    renderizarFicha('/pacientes/3', { usuario: ADMINISTRADOR })
    await screen.findByRole('heading', { level: 1, name: 'Ana Quispe' })

    // Sin motivo no se envia nada.
    await usuario.click(screen.getByRole('button', { name: 'Marcar como problemático' }))
    await usuario.click(screen.getByRole('button', { name: 'Marcar como problemático' }))
    expect(screen.getByText('Indica el motivo.')).toBeInTheDocument()
    expect(llamadas.some((l) => l.metodo === 'PUT')).toBe(false)

    await usuario.type(screen.getByLabelText('Motivo'), 'Faltó tres veces sin avisar')
    await usuario.click(screen.getByRole('button', { name: 'Marcar como problemático' }))

    const marca = await screen.findByRole('note')
    expect(marca).toHaveTextContent('Paciente problemático')
    expect(marca).toHaveTextContent('Faltó tres veces sin avisar')
    expect(screen.getByText('Paciente problemático', { selector: '.etiqueta' })).toBeInTheDocument()
    expect(llamadas.find((l) => l.metodo === 'PUT').cuerpo).toEqual({
      problematico: true,
      motivo: 'Faltó tres veces sin avisar',
    })

    // Quitarla vuelve al estado limpio.
    llamadas.length = 0
    simularApi([
      ...reglasFicha(),
      { metodo: 'PUT', ruta: '/api/pacientes/3/problematico', cuerpo: ANA },
    ])
    await usuario.click(screen.getByRole('button', { name: 'Quitar marca' }))
    await waitFor(() => expect(screen.queryByRole('note')).not.toBeInTheDocument())
    expect(screen.getByRole('button', { name: 'Marcar como problemático' })).toBeInTheDocument()
  })

  it('Recepción ve la marca de problemático con su motivo pero no puede quitarla', async () => {
    simularApi(
      reglasFicha().map((regla) =>
        regla.ruta === '/api/pacientes/3'
          ? { ...regla, cuerpo: { ...ANA, problematico: true, motivoProblematico: 'No paga' } }
          : regla
      )
    )

    renderizarFicha()

    const marca = await screen.findByRole('note')
    expect(marca).toHaveTextContent('No paga')
    expect(screen.queryByRole('button', { name: 'Quitar marca' })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Marcar como problemático' })).not.toBeInTheDocument()
  })

  it('la cabecera avisa de las inasistencias recurrentes con la cifra en el título de la insignia', async () => {
    simularApi(
      reglasFicha({
        historia: { ...HISTORIA_CON_ACTIVIDAD, inasistenciasRecientes: 3, inasistenciasRecurrentes: true },
      })
    )

    renderizarFicha()

    const insignia = await screen.findByText('Inasistencias recurrentes')
    expect(insignia).toHaveAttribute('title', '3 inasistencias en 6 meses')
  })

  it('con una historia recién abierta lo dice en cada tarjeta en vez de dejarlas en blanco', async () => {
    simularApi(reglasFicha({ historia: HISTORIA_VACIA }))

    renderizarFicha()

    expect(await screen.findByRole('heading', { level: 1, name: 'Ana Quispe' })).toBeInTheDocument()
    expect(screen.getByText('Todavía no tiene ninguna cita.')).toBeInTheDocument()
    expect(screen.getByText('Todavía no fue atendido en ninguna.')).toBeInTheDocument()
    expect(screen.getByText('Todavía no hay atenciones registradas.')).toBeInTheDocument()
    expect(screen.getByText('Todavía no hay documentos en esta historia clínica.')).toBeInTheDocument()
    expect(screen.getByText('Sin antecedentes registrados.')).toBeInTheDocument()
    expect(screen.getByText(/Todavía no se registró la evaluación inicial/)).toBeInTheDocument()
    expect(screen.getByText('0 registradas')).toBeInTheDocument()
    // Recepcion no abre la evaluacion inicial: eso lo hace el Especialista.
    expect(screen.queryByRole('button', { name: 'Registrar evaluación' })).not.toBeInTheDocument()
  })

  it('el paciente nuevo se anuncia en el encabezado de la ficha (decisión del 2026-12-08)', async () => {
    simularApi(reglasFicha({ paciente: { ...ANA, nuevo: true } }))

    renderizarFicha()

    await screen.findByRole('heading', { level: 1, name: 'Ana Quispe' })
    expect(screen.getByText('Paciente nuevo')).toBeInTheDocument()
    expect(screen.getByRole('note')).toHaveTextContent('Primera vez en la clínica.')
  })

  it('Caja consulta la ficha en solo lectura, sin pestaña de historia clínica (RF-21, ADR-117)', async () => {
    // Solo simula lo que Caja puede pedir: ni historia ni documentos entran
    // en la tabla de rutas, asi que una llamada de mas hace fallar la prueba.
    simularApi([{ ruta: '/api/pacientes/3', cuerpo: ANA }])

    renderizarFicha('/pacientes/3', { usuario: CAJA })

    expect(await screen.findByRole('heading', { level: 1, name: 'Ana Quispe' })).toBeInTheDocument()
    expect(screen.getByRole('tab', { name: 'Datos personales' })).toHaveAttribute('aria-selected', 'true')
    expect(screen.queryByRole('tab', { name: 'Historia clínica' })).not.toBeInTheDocument()
    expect(screen.queryByRole('tab', { name: 'Historial del sistema anterior' })).not.toBeInTheDocument()
    expect(screen.getByText('Av. Arequipa 123')).toBeInTheDocument()
    expect(screen.queryByRole('link', { name: 'Editar' })).not.toBeInTheDocument()
    expect(screen.queryByRole('link', { name: /Nueva cita/ })).not.toBeInTheDocument()
  })

  it('la pestaña de paquetes y recordatorios se abre desde la URL (ADR-125)', async () => {
    simularApi(
      reglasFicha({
        extra: [
          { ruta: '/api/pacientes/3/paquetes', cuerpo: [] },
          { ruta: '/api/pacientes/3/recordatorios', cuerpo: [] },
        ],
      })
    )
    renderizarFicha('/pacientes/3?tab=paquetes')
    expect(await screen.findByRole('tab', { name: 'Paquetes y recordatorios' })).toHaveAttribute(
      'aria-selected',
      'true'
    )
    expect(await screen.findByRole('heading', { name: 'Paquetes' })).toBeInTheDocument()
    expect(screen.getByRole('heading', { name: 'Recordatorios' })).toBeInTheDocument()
  })

  it('la pestaña del sistema anterior lista sus visitas por año, con lo cobrado (ADR-129)', async () => {
    simularApi(
      reglasFicha({
        extra: [
          {
            ruta: '/api/pacientes/3/historial-anterior',
            cuerpo: [
              {
                id: 2,
                fecha: '2025-01-05',
                hora: '09:00:00',
                sede: AMERICA,
                especialista: 'RUTH CALLE',
                estado: 'NO_ASISTIO',
                estadoOriginal: 'PENDIENTE',
                procedimiento: 'CONTROL',
                observaciones: null,
                total: null,
                servicios: [],
              },
              {
                id: 1,
                fecha: '2024-03-10',
                hora: null,
                sede: AMERICA,
                especialista: 'ISAC QUIÑONES',
                estado: 'ATENDIDA',
                estadoOriginal: null,
                procedimiento: null,
                observaciones: 'Plantilla entregada',
                total: 500,
                servicios: [
                  { descripcion: 'ESTUDIO DE BIOMECÁNICA', cantidad: 1, precio: 150, importe: 150 },
                  { descripcion: 'PLANTILLA ORTOPÉDICA', cantidad: 1, precio: 350, importe: 350 },
                ],
              },
            ],
          },
        ],
      })
    )

    renderizarFicha('/pacientes/3?tab=anterior')

    expect(await screen.findByText('2 visitas')).toBeInTheDocument()
    expect(screen.getByRole('heading', { level: 3, name: '2025' })).toBeInTheDocument()
    expect(screen.getByRole('heading', { level: 3, name: '2024' })).toBeInTheDocument()
    expect(screen.getByText('No asistió')).toHaveAttribute('title', 'En el sistema anterior: PENDIENTE')
    expect(screen.getByText('Atendida')).toBeInTheDocument()
    expect(screen.getByText('América · ISAC QUIÑONES')).toBeInTheDocument()
    expect(screen.getByText('PLANTILLA ORTOPÉDICA')).toBeInTheDocument()
    expect(screen.getByText('Plantilla entregada')).toBeInTheDocument()
    expect(screen.getByRole('row', { name: /Total/ })).toHaveTextContent(/500\.00/)
  })

  it('sin visitas en el sistema anterior lo dice', async () => {
    simularApi(reglasFicha({ extra: [{ ruta: '/api/pacientes/3/historial-anterior', cuerpo: [] }] }))

    renderizarFicha('/pacientes/3?tab=anterior')

    expect(
      await screen.findByText('Este paciente no tiene visitas en el sistema anterior.')
    ).toBeInTheDocument()
  })

  it('el Especialista no ve la pestaña de paquetes', async () => {
    simularApi(reglasFicha())
    renderizarFicha('/pacientes/3?tab=paquetes', {
      usuario: { id: 20, identificadorAcceso: 'lm', nombre: 'Luis', roles: ['ESPECIALISTA'], sedes: [] },
    })
    expect(await screen.findByRole('heading', { level: 1, name: 'Ana Quispe' })).toBeInTheDocument()
    expect(screen.queryByRole('tab', { name: 'Paquetes y recordatorios' })).not.toBeInTheDocument()
  })

  it('traduce el error al abrir y ofrece volver al listado', async () => {
    simularApi([
      { ruta: /^\/api\/pacientes\/3/, ...errorApi(404, 'paciente_no_encontrado', 'x') },
    ])

    renderizarFicha()

    expect(await screen.findByRole('alert')).toHaveTextContent('Este paciente ya no existe.')
    expect(screen.getByRole('link', { name: '← Pacientes' })).toHaveAttribute('href', '/pacientes')
    expect(screen.queryByText('Cargando el paciente…')).not.toBeInTheDocument()
  })

  it('la pestaña de datos personales muestra todos los campos y viaja en la URL', async () => {
    const usuario = userEvent.setup()
    simularApi(reglasFicha())

    renderizarFicha()
    await screen.findByRole('heading', { level: 1, name: 'Ana Quispe' })
    expect(screen.getByRole('tab', { name: 'Historia clínica' })).toHaveAttribute('aria-selected', 'true')

    await usuario.click(screen.getByRole('tab', { name: 'Datos personales' }))

    expect(screen.getByTestId('ubicacion')).toHaveTextContent('/pacientes/3?tab=datos')
    expect(screen.getByRole('tab', { name: 'Datos personales' })).toHaveAttribute('aria-selected', 'true')
    expect(screen.getByText('Av. Arequipa 123')).toBeInTheDocument()
    expect(screen.getByText('ana@correo.pe')).toBeInTheDocument()
    // Lo que no esta registrado se ve como guion, no en blanco.
    expect(screen.getByText('Teléfono').nextElementSibling).toHaveTextContent('—')
    // Agrupados, con el avance de la ficha y la edad junto a la fecha.
    expect(screen.getByRole('heading', { level: 3, name: 'Identidad' })).toBeInTheDocument()
    expect(screen.getByRole('heading', { level: 3, name: 'Contacto' })).toBeInTheDocument()
    expect(screen.getByRole('img', { name: '7 de 8 datos registrados' })).toBeInTheDocument()
    expect(screen.getByText('Falta 1 dato por registrar.')).toBeInTheDocument()
    expect(screen.getByText('Fecha de nacimiento').nextElementSibling).toHaveTextContent(/15 de mayo de 1990/)
    expect(screen.getByRole('link', { name: 'ana@correo.pe' })).toHaveAttribute('href', 'mailto:ana@correo.pe')
    expect(screen.getByRole('button', { name: 'Copiar el DNI' })).toBeInTheDocument()

    await usuario.click(screen.getByRole('tab', { name: 'Historia clínica' }))
    expect(screen.getByTestId('ubicacion')).toHaveTextContent('/pacientes/3')
    expect(screen.getByTestId('ubicacion')).not.toHaveTextContent('tab=')
  })

  it('la pestaña de citas se abre desde la URL y lista las citas de cualquier sede', async () => {
    const { llamadas } = simularApi(
      reglasFicha({
        extra: [{ ruta: '/api/pacientes/3/citas', cuerpo: pagina([ULTIMA_CITA]) }],
      })
    )

    renderizarFicha('/pacientes/3?tab=citas')

    expect(await screen.findByRole('tab', { name: 'Citas' })).toHaveAttribute('aria-selected', 'true')
    const fila = (await screen.findByText('San Isidro', { selector: '.linea-tiempo span' })).closest('li')
    expect(within(fila).getByRole('link')).toHaveAttribute('href', '/citas/5')
    expect(within(fila).getByText('Luis Mendoza')).toBeInTheDocument()
    expect(within(fila).getByText('Atendido')).toBeInTheDocument()
    expect(within(fila).getByText('Quiropodia')).toBeInTheDocument()
    expect(within(fila).getByText('Control')).toBeInTheDocument()
    expect(llamadas.find((l) => l.ruta.startsWith('/api/pacientes/3/citas')).ruta).toContain('tamano=20')
  })

  it('la pestaña de citas avisa cuando el listado falla', async () => {
    simularApi(
      reglasFicha({
        extra: [{ ruta: '/api/pacientes/3/citas', ...errorApi(403, 'acceso_denegado', 'x') }],
      })
    )

    renderizarFicha('/pacientes/3?tab=citas')

    await waitFor(() =>
      expect(screen.getByRole('alert')).toHaveTextContent(
        'Tu usuario no tiene permisos para esta operación.'
      )
    )
    expect(screen.queryByText('Cargando…')).not.toBeInTheDocument()
  })
})
