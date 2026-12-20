import { describe, expect, it } from 'vitest'
import {
  recorridoDe,
  sugerirProcedimientos,
  chocaConSuAgenda,
  tituloDeCita,
  archivoDe,
  citasQueSeCruzan,
  claseDeCobro,
  claseDeEstado,
  confirmacionDe,
  contactoPaciente,
  duracionLegible,
  esOcupacion,
  etiquetaDeCobro,
  etiquetaDeEstado,
  franjaHoraria,
  geometriaDe,
  horasLibres,
  horaAmPm,
  horaCorta,
  horaLegible,
  huecosDeLaHora,
  turnosDe,
  pausaDe,
  PAUSA_GENERAL,
  TURNOS_BIOMECANICA,
  inicialesDe,
  insigniaDePago,
  isoALocal,
  localAIso,
  nombrePaciente,
  ocupacionDe,
  ocupaSuFranja,
  tomaSuFranjaEnLaAgenda,
  proximasPendientes,
  quienDeLaCita,
  repartirSolapes,
  situacionDe,
  tonoDe,
  seCruzaConAlgunaCita,
  sePuedeTerminar,
  sumarDias,
  idsDeCitasCruzadas,
  numerarCitasDelDia,
  precioCambiado,
} from './citas.js'

/** Cita de un dia cualquiera, en hora local, para no depender de la zona horaria del equipo. */
function cita(inicio, fin, extra = {}) {
  return {
    id: extra.id ?? Math.random(),
    estado: 'PENDIENTE',
    especialista: { id: 1 },
    fechaHoraInicio: new Date(`2026-03-10T${inicio}:00`).toISOString(),
    fechaHoraFin: new Date(`2026-03-10T${fin}:00`).toISOString(),
    ...extra,
  }
}

describe('estados de la cita', () => {
  it('traduce el estado a su etiqueta y clase, y deja pasar uno desconocido', () => {
    expect(etiquetaDeEstado('NO_ASISTIO')).toBe('No asistió')
    // Colores pedidos por la clinica el 2026-12-16: Pendiente rojo, Atendido azul.
    expect(claseDeEstado('PENDIENTE')).toBe('etiqueta--error')
    expect(claseDeEstado('ATENDIDO')).toBe('etiqueta--primaria')
    expect(etiquetaDeEstado('OTRO')).toBe('OTRO')
    expect(claseDeEstado('OTRO')).toBe('')
  })

  it('la Pendiente confirmada va en verde y la por confirmar en rojo (2026-12-16)', () => {
    const confirmada = situacionDe({ estado: 'PENDIENTE', confirmacion: 'CONFIRMADO', fechaHoraFin: '2099-01-01T00:00:00Z' }, 0)
    expect(confirmada.valor).toBe('PENDIENTE')
    expect(tonoDe(confirmada)).toBe('confirmado')
    expect(confirmada.clase).toBe('etiqueta--exito')
    const porConfirmar = situacionDe({ estado: 'PENDIENTE', confirmacion: null, fechaHoraFin: '2099-01-01T00:00:00Z' }, 0)
    expect(tonoDe(porConfirmar)).toBe('pendiente')
    expect(porConfirmar.clase).toBe('etiqueta--error')
    expect(tonoDe(situacionDe({ estado: 'ATENDIDO', fechaHoraFin: '2000-01-01T00:00:00Z' }, 0))).toBe('atendido')
  })
})

describe('cobro de la cita (ADR-114)', () => {
  it('traduce el estado del cobro con texto y clase', () => {
    expect(etiquetaDeCobro('PAGADA')).toBe('Pagada')
    expect(claseDeCobro('PAGADA')).toBe('etiqueta--exito')
    expect(etiquetaDeCobro('PENDIENTE_DE_COBRO')).toBe('Pendiente de cobro')
    expect(etiquetaDeCobro('PAGO_ANULADO')).toBe('Pago anulado')
    expect(claseDeCobro('PAGO_ANULADO')).toBe('etiqueta--error')
    expect(etiquetaDeCobro('SIN_IMPORTE')).toBe('Sin importe todavía')
    expect(claseDeCobro('SIN_IMPORTE')).toBe('')
    expect(etiquetaDeCobro(undefined)).toBe('—')
  })

  it('marca la tarjeta solo con un pago vigente: Pagada o Anticipo', () => {
    expect(insigniaDePago({})).toBeNull()
    expect(insigniaDePago({ pago: null })).toBeNull()
    expect(insigniaDePago({ pago: { tipo: 'ATENCION', estado: 'REGISTRADO' } })).toBe('Pagada')
    expect(insigniaDePago({ pago: { tipo: 'ANTICIPO', estado: 'REGISTRADO' } })).toBe('Anticipo')
    // Un pago anulado no se anuncia en la agenda: se lee en el detalle.
    expect(insigniaDePago({ pago: { tipo: 'ATENCION', estado: 'ANULADO' } })).toBeNull()
  })
})

describe('confirmacionDe', () => {
  it('solo una cita Pendiente con confirmacion la muestra, con su texto corto y largo', () => {
    expect(confirmacionDe({ estado: 'PENDIENTE', confirmacion: 'PENDIENTE_CONFIRMACION' })).toMatchObject({
      etiqueta: 'Pendiente de confirmación',
      corta: 'Por confirmar',
    })
    expect(confirmacionDe({ estado: 'PENDIENTE', confirmacion: 'NO_CONFIRMADO' }).corta).toBe('No confirmada')
    expect(confirmacionDe({ estado: 'PENDIENTE', confirmacion: null })).toBeNull()
    expect(confirmacionDe({ estado: 'ATENDIDO', confirmacion: 'CONFIRMADO' })).toBeNull()
  })
})

describe('nombres', () => {
  it('nombrePaciente cae al codigo y avisa cuando no hay paciente', () => {
    expect(nombrePaciente({ nombres: 'Ana', apellidos: 'Quispe' })).toBe('Ana Quispe')
    expect(nombrePaciente({ codigo: 'AM-000001' })).toBe('AM-000001')
    expect(nombrePaciente(null)).toBe('Sin paciente asignado')
  })

  it('inicialesDe toma las dos primeras palabras', () => {
    expect(inicialesDe('Rosa Del Solar')).toBe('RD')
    expect(inicialesDe('  Luis ')).toBe('L')
    expect(inicialesDe(undefined)).toBe('?')
  })

  it('contactoPaciente junta celular y edad, y omite lo que no se conoce', () => {
    const hoy = new Date()
    const hace30 = `${hoy.getFullYear() - 30}-${String(hoy.getMonth() + 1).padStart(2, '0')}-${String(hoy.getDate()).padStart(2, '0')}`
    // El archivo ya no va aqui: va junto al nombre (pedido del 2026-12-14).
    expect(contactoPaciente({ codigoArchivo: 'Q-1', celular: '987654321', fechaNacimiento: hace30 })).toBe(
      '987654321 · 30 años'
    )
    expect(contactoPaciente({ celular: '987654321', fechaNacimiento: hace30 })).toBe('987654321 · 30 años')
    expect(contactoPaciente({ celular: '987654321' })).toBe('987654321')
    expect(contactoPaciente({ fechaNacimiento: hace30 })).toBe('30 años')
    expect(contactoPaciente({ celular: null, fechaNacimiento: null })).toBeNull()
    expect(contactoPaciente(null)).toBeNull()
  })
})

describe('fechas', () => {
  it('isoALocal y localAIso son inversas en la zona horaria del equipo', () => {
    const local = '2026-03-10T14:30'
    expect(isoALocal(localAIso(local))).toBe(local)
    expect(localAIso('')).toBeNull()
    expect(localAIso('no-es-fecha')).toBeNull()
    expect(isoALocal(null)).toBe('')
  })

  it('sumarDias cruza meses y anios sin depender de la hora', () => {
    expect(sumarDias('2026-02-28', 1)).toBe('2026-03-01')
    expect(sumarDias('2026-01-01', -1)).toBe('2025-12-31')
  })
})

describe('proximasPendientes', () => {
  it('devuelve solo las pendientes por venir, ordenadas por inicio', () => {
    const ahora = new Date('2026-03-10T10:00:00').getTime()
    const citas = [
      cita('11:00', '11:30', { id: 'tarde' }),
      cita('10:15', '10:45', { id: 'pronto' }),
      cita('09:00', '09:30', { id: 'pasada' }),
      cita('12:00', '12:30', { id: 'atendida', estado: 'ATENDIDO' }),
    ]

    expect(proximasPendientes(citas, ahora).map((c) => c.id)).toEqual(['pronto', 'tarde'])
  })
})

describe('seCruzaConAlgunaCita', () => {
  const citas = [
    cita('10:00', '10:30'),
    cita('11:00', '11:30', { estado: 'CANCELADO' }),
    cita('12:00', '12:30', { especialista: { id: 2 } }),
  ]
  const a = (hora) => new Date(`2026-03-10T${hora}:00`).toISOString()
  const temprano = new Date(a('08:00')).getTime()

  it('detecta el solape parcial con una cita del mismo especialista', () => {
    expect(seCruzaConAlgunaCita(citas, 1, a('10:15'), a('10:45'), temprano)).toBe(true)
  })

  it('no cuenta las contiguas, las canceladas ni las de otro especialista', () => {
    expect(seCruzaConAlgunaCita(citas, 1, a('10:30'), a('11:00'), temprano)).toBe(false)
    expect(seCruzaConAlgunaCita(citas, 1, a('11:00'), a('11:30'), temprano)).toBe(false)
    expect(seCruzaConAlgunaCita(citas, 1, a('12:00'), a('12:30'), temprano)).toBe(false)
  })

  it('no cuenta la que quedo sin registrar: su hora ya paso sin atencion (ADR-121)', () => {
    const tarde = new Date(a('18:00')).getTime()
    expect(seCruzaConAlgunaCita(citas, 1, a('10:15'), a('10:45'), tarde)).toBe(false)
  })

  it('con fechas invalidas responde que no se cruza', () => {
    expect(seCruzaConAlgunaCita(citas, 1, 'x', 'y')).toBe(false)
  })
})

describe('turnosDe (Biomecanica, 2026-12-17)', () => {
  it('los tiene quien solo ejerce Biomecanica', () => {
    expect(turnosDe({ especialidades: ['Biomecánica'] })).toBe(TURNOS_BIOMECANICA)
    expect(turnosDe({ especialidades: ['Biomecánica', 'Podología'] })).toBeNull()
    expect(turnosDe({ especialidades: [] })).toBeNull()
    expect(turnosDe(undefined)).toBeNull()
  })

  it('cada quien tiene su pausa: Biomecanica la suya, los demas de 13:00 a 15:00 (2026-12-19)', () => {
    expect(pausaDe({ especialidades: ['Biomecánica'] })).toBe(TURNOS_BIOMECANICA.pausa)
    expect(pausaDe({ especialidades: ['Podología'] })).toBe(PAUSA_GENERAL)
    expect(pausaDe({ especialidades: ['Biomecánica', 'Podología'] })).toBe(PAUSA_GENERAL)
  })
})

describe('horasLibres', () => {
  const franja = { desde: 8, hasta: 12 }
  const temprano = new Date('2026-03-10T07:00:00').getTime()
  const conDuracion = (inicio, fin, extra) => {
    const una = cita(inicio, fin, extra)
    una.duracionMinutos = (new Date(una.fechaHoraFin) - new Date(una.fechaHoraInicio)) / 60000
    return una
  }
  const texto = (minutos) => `${Math.floor(minutos / 60)}:${String(minutos % 60).padStart(2, '0')}`

  it('con turnos de Biomecanica solo propone sus inicios libres (2026-12-17)', () => {
    const citas = [conDuracion('09:00', '09:40')]
    expect(horasLibres(citas, 40, franja, 0, temprano, TURNOS_BIOMECANICA).map(texto)).toEqual([
      '8:20',
      '9:40',
      '10:20',
      '11:00',
    ])
  })

  it('Biomecanica no propone turnos en la pausa de 13:00 a 15:20 (2026-12-18)', () => {
    const tarde = { desde: 12, hasta: 17 }
    expect(horasLibres([], 40, tarde, 0, temprano, TURNOS_BIOMECANICA).map(texto)).toEqual([
      '12:20',
      '15:20',
      '16:00',
    ])
  })

  it('las demas especialidades no proponen horas que toquen la pausa de 13:00 a 15:00 (2026-12-19)', () => {
    const mediodia = { desde: 12, hasta: 16 }
    expect(horasLibres([], 30, mediodia, 0, temprano).map(texto)).toEqual([
      '12:00',
      '12:30',
      '15:00',
      '15:30',
    ])
    // Una hora desde las 12:30 entraria en la pausa.
    expect(horasLibres([], 60, mediodia, 0, temprano).map(texto)).toEqual(['12:00', '15:00'])
  })

  it('ofrece en punto, a la media y justo al terminar cada cita, sin cruzarse con ninguna', () => {
    const citas = [conDuracion('09:00', '09:45'), conDuracion('10:30', '11:00')]
    expect(horasLibres(citas, 30, franja, 0, temprano).map(texto)).toEqual([
      '8:00',
      '8:30',
      '9:45',
      '10:00',
      '11:00',
      '11:30',
    ])
  })

  it('una cita larga solo cabe donde hay sitio, y nunca termina fuera de la franja', () => {
    const citas = [conDuracion('09:00', '10:00')]
    expect(horasLibres(citas, 90, franja, 0, temprano).map(texto)).toEqual(['10:00', '10:30'])
  })

  it('no cuenta las que no ocupan su franja y salta la hora que ya paso', () => {
    const citas = [conDuracion('08:00', '12:00', { estado: 'CANCELADO' })]
    expect(horasLibres(citas, 60, franja, 10 * 60 + 10, temprano).map(texto)).toEqual(['10:30', '11:00'])
  })

  it('sin duracion valida no propone nada', () => {
    expect(horasLibres([], '', franja)).toEqual([])
  })
})

describe('ocupaSuFranja (ADR-121)', () => {
  const temprano = new Date('2026-03-10T08:00:00').getTime()

  it('la Pendiente por venir, la Disponible y la Atendida ocupan su franja', () => {
    expect(ocupaSuFranja(cita('10:00', '10:30'), temprano)).toBe(true)
    expect(ocupaSuFranja(cita('10:00', '10:30', { estado: 'DISPONIBLE' }), temprano)).toBe(true)
    expect(ocupaSuFranja(cita('10:00', '10:30', { estado: 'ATENDIDO' }), temprano)).toBe(true)
  })

  it('la no confirmada ocupa su franja: dos citas futuras no se cruzan (ampliacion de ADR-121)', () => {
    expect(ocupaSuFranja(cita('10:00', '10:30', { confirmacion: 'NO_CONFIRMADO' }), temprano)).toBe(true)
  })

  it('la cancelada, la que no asistio y la sin registrar no', () => {
    expect(ocupaSuFranja(cita('10:00', '10:30', { estado: 'CANCELADO' }), temprano)).toBe(false)
    expect(ocupaSuFranja(cita('10:00', '10:30', { estado: 'NO_ASISTIO' }), temprano)).toBe(false)
    expect(ocupaSuFranja(cita('07:00', '07:30'), temprano)).toBe(false)
  })

  it('la atendida no confirmada sigue ocupando: ya se atendio', () => {
    expect(
      ocupaSuFranja(cita('10:00', '10:30', { estado: 'ATENDIDO', confirmacion: 'NO_CONFIRMADO' }), temprano)
    ).toBe(true)
  })
})

describe('sePuedeTerminar (ADR-122)', () => {
  const en = (hora) => new Date(`2026-03-10T${hora}:00`).getTime()

  it('solo entre el inicio y el fin, Pendiente o Atendida', () => {
    expect(sePuedeTerminar(cita('10:00', '11:00'), en('10:20'))).toBe(true)
    expect(sePuedeTerminar(cita('10:00', '11:00', { estado: 'ATENDIDO' }), en('10:20'))).toBe(true)
    expect(sePuedeTerminar(cita('10:00', '11:00'), en('10:00'))).toBe(false)
    expect(sePuedeTerminar(cita('10:00', '11:00'), en('11:00'))).toBe(false)
    expect(sePuedeTerminar(cita('10:00', '11:00', { estado: 'NO_ASISTIO' }), en('10:20'))).toBe(false)
  })
})

describe('huecosDeLaHora', () => {
  const temprano = new Date('2026-03-10T08:00:00').getTime()
  const con = (inicio, fin, extra = {}) => {
    const una = cita(inicio, fin, extra)
    return { ...una, duracionMinutos: (new Date(una.fechaHoraFin) - new Date(una.fechaHoraInicio)) / 60000 }
  }

  it('Biomecanica: turnos de 40 minutos desde las 8:20, enteros libres (2026-12-17)', () => {
    const turnos = TURNOS_BIOMECANICA
    expect(huecosDeLaHora([], 8, temprano, turnos)).toEqual([{ inicio: 500, fin: 540, duracionMinutos: 40 }])
    // A las 9 empiezan dos: 9:00 y 9:40 (este termina a las 10:20).
    expect(huecosDeLaHora([], 9, temprano, turnos).map((t) => t.inicio)).toEqual([540, 580])
    expect(huecosDeLaHora([], 10, temprano, turnos).map((t) => t.inicio)).toEqual([620])
    // Una cita a las 9:10 ocupa el turno de 9:00 y no el de 9:40.
    expect(huecosDeLaHora([con('09:10', '09:30')], 9, temprano, turnos).map((t) => t.inicio)).toEqual([580])
    // Pausa de 13:00 a 15:20 (2026-12-18): la manana acaba con el de 12:20
    // y la tarde empieza a las 15:20.
    expect(huecosDeLaHora([], 12, temprano, turnos).map((t) => t.inicio)).toEqual([740])
    expect(huecosDeLaHora([], 13, temprano, turnos)).toEqual([])
    expect(huecosDeLaHora([], 14, temprano, turnos)).toEqual([])
    expect(huecosDeLaHora([], 15, temprano, turnos).map((t) => t.inicio)).toEqual([920])
    expect(huecosDeLaHora([], 16, temprano, turnos).map((t) => t.inicio)).toEqual([960, 1000])
    // El ultimo turno termina justo al cierre (22:00): 21:20-22:00.
    expect(huecosDeLaHora([], 21, temprano, turnos).map((t) => t.inicio)).toEqual([1280])
  })

  it('una hora vacia es un solo hueco de 60 minutos', () => {
    expect(huecosDeLaHora([], 9, temprano)).toEqual([{ inicio: 540, fin: 600, duracionMinutos: 60 }])
  })

  it('de 13:00 a 15:00 no hay hueco, y el de antes termina en la pausa (2026-12-19)', () => {
    expect(huecosDeLaHora([], 13, temprano)).toEqual([])
    expect(huecosDeLaHora([], 12, temprano)).toEqual([{ inicio: 720, fin: 780, duracionMinutos: 60 }])
    expect(huecosDeLaHora([con('12:00', '12:30')], 12, temprano)).toEqual([
      { inicio: 750, fin: 780, duracionMinutos: 30 },
    ])
    expect(huecosDeLaHora([], 14, temprano)).toEqual([])
    expect(huecosDeLaHora([], 15, temprano)).toEqual([{ inicio: 900, fin: 960, duracionMinutos: 60 }])
  })

  it('una cita de media hora deja libre el resto, con la duracion que cabe hasta la siguiente', () => {
    const citas = [con('10:00', '10:30'), con('11:00', '12:00')]
    expect(huecosDeLaHora(citas, 10, temprano)).toEqual([{ inicio: 630, fin: 660, duracionMinutos: 30 }])
    expect(huecosDeLaHora(citas, 11, temprano)).toEqual([])
  })

  it('no ofrece trozos de menos de 15 minutos', () => {
    expect(huecosDeLaHora([con('09:00', '09:50')], 9, temprano)).toEqual([])
  })

  it('la cita que no ocupa su franja no tapa el hueco', () => {
    expect(huecosDeLaHora([con('09:00', '10:00', { estado: 'NO_ASISTIO' })], 9, temprano)).toEqual([
      { inicio: 540, fin: 600, duracionMinutos: 60 },
    ])
  })
})

describe('citasQueSeCruzan', () => {
  const agenda = [
    cita('09:00', '09:30', { id: 1 }),
    cita('10:00', '10:30', { id: 2, estado: 'CANCELADO' }),
    cita('11:00', '12:00', { id: 3 }),
  ]
  const en = (hora) => new Date(`2026-03-10T${hora}:00`).toISOString()
  const temprano = new Date(en('08:00')).getTime()

  it('devuelve las citas activas que se solapan y deja fuera la que se reprograma', () => {
    expect(citasQueSeCruzan(agenda, en('09:15'), en('09:45'), null, temprano).map((c) => c.id)).toEqual([1])
    expect(citasQueSeCruzan(agenda, en('09:15'), en('09:45'), 1, temprano)).toEqual([])
    expect(citasQueSeCruzan(agenda, en('11:30'), en('12:30'), '1', temprano).map((c) => c.id)).toEqual([3])
  })

  it('no cuenta las canceladas, las contiguas ni un rango invalido', () => {
    expect(citasQueSeCruzan(agenda, en('10:00'), en('10:30'))).toEqual([])
    expect(citasQueSeCruzan(agenda, en('09:30'), en('11:00'))).toEqual([])
    expect(citasQueSeCruzan(agenda, en('09:00'), en('09:00'))).toEqual([])
    expect(citasQueSeCruzan(agenda, 'no', en('09:00'))).toEqual([])
  })
})

const HOY_PRUEBA = '2026-03-10'

describe('sin registrar en la agenda (pedido de la clinica del 2026-12-14)', () => {
  it('no deja su hora como hueco libre ni la cuenta como libre, pero tampoco ocupa para agendar encima', () => {
    const ahora = new Date(`${HOY_PRUEBA}T15:00:00`).getTime()
    const sinRegistrar = {
      estado: 'PENDIENTE',
      fechaHoraInicio: new Date(`${HOY_PRUEBA}T11:00:00`).toISOString(),
      fechaHoraFin: new Date(`${HOY_PRUEBA}T12:00:00`).toISOString(),
      duracionMinutos: 60,
    }
    expect(huecosDeLaHora([sinRegistrar], 11, ahora)).toEqual([])
    expect(tomaSuFranjaEnLaAgenda(sinRegistrar, ahora)).toBe(true)
    // La regla de agendar encima (ADR-121) no cambia: es la del backend.
    expect(ocupaSuFranja(sinRegistrar, ahora)).toBe(false)
    // La que no asistio si deja su hora libre.
    expect(huecosDeLaHora([{ ...sinRegistrar, estado: 'NO_ASISTIO' }], 11, ahora)).toHaveLength(1)
  })
})

describe('horas en a. m. / p. m. (pedido de la clinica del 2026-12-14)', () => {
  it('muestra 12 horas con su sufijo', () => {
    expect(horaAmPm(0, 5)).toBe('12:05 a. m.')
    expect(horaAmPm(9, 40)).toBe('9:40 a. m.')
    expect(horaAmPm(12)).toBe('12:00 p. m.')
    expect(horaAmPm(22)).toBe('10:00 p. m.')
    expect(horaLegible(13 * 60 + 30)).toBe('1:30 p. m.')
    expect(horaCorta(new Date(`${HOY_PRUEBA}T16:45:00`).toISOString())).toBe('4:45 p. m.')
  })
})

describe('en consulta (pedido de la clinica del 2026-12-14)', () => {
  it('es manual: no depende de la hora ni de la confirmación, y dura hasta registrar la atención', () => {
    const ahora = Date.now()
    const enHora = {
      estado: 'PENDIENTE',
      confirmacion: 'CONFIRMADO',
      fechaHoraInicio: new Date(ahora - 10 * 60000).toISOString(),
      fechaHoraFin: new Date(ahora + 20 * 60000).toISOString(),
    }
    // En su horario y confirmada, sin marcar, sigue Pendiente.
    expect(situacionDe(enHora, ahora).valor).toBe('PENDIENTE')

    const marcada = { ...enHora, confirmacion: null, enConsultaDesde: new Date(ahora).toISOString() }
    expect(situacionDe(marcada, ahora).valor).toBe('EN_CONSULTA')
    // Pasada su hora de fin sigue en consulta, no «Sin registrar».
    expect(situacionDe(marcada, ahora + 3600000).valor).toBe('EN_CONSULTA')
    // Antes de su hora, si el paciente paso antes.
    expect(situacionDe(marcada, ahora - 3600000).valor).toBe('EN_CONSULTA')
    expect(situacionDe({ ...marcada, estado: 'ATENDIDO' }, ahora).valor).toBe('ATENDIDO')
  })
})

describe('rejilla del dia', () => {
  it('franjaHoraria parte de 8 a 22 y se ensancha con las citas fuera de ese rango', () => {
    expect(franjaHoraria([])).toEqual({ desde: 8, hasta: 22 })
    expect(franjaHoraria([cita('07:30', '08:00'), cita('21:30', '22:15')])).toEqual({
      desde: 7,
      hasta: 23,
    })
  })

  it('repartirSolapes coloca en columnas distintas las citas que se cruzan', () => {
    const colocadas = repartirSolapes([
      cita('10:00', '11:00', { id: 'a' }),
      cita('10:30', '11:30', { id: 'b' }),
      cita('11:00', '11:30', { id: 'c' }),
      cita('14:00', '14:30', { id: 'sola' }),
    ])
    const porId = Object.fromEntries(colocadas.map((c) => [c.cita.id, c]))

    expect(porId.a.columna).toBe(0)
    expect(porId.b.columna).toBe(1)
    // "c" empieza cuando "a" termina: reutiliza su columna.
    expect(porId.c.columna).toBe(0)
    expect(porId.a.deTotal).toBe(2)
    expect(porId.sola).toMatchObject({ columna: 0, deTotal: 1 })
  })
})

describe('ocupacion y densidad de la rejilla', () => {
  const franja = { desde: 8, hasta: 19 }

  it('ocupacionDe cuenta lo que ocupa su franja, no las Libres ni las que la sueltan', () => {
    const citas = [
      cita('09:00', '10:00', { duracionMinutos: 60, estado: 'PENDIENTE' }),
      cita('10:00', '10:30', { duracionMinutos: 30, estado: 'ATENDIDO' }),
      cita('11:00', '12:00', { duracionMinutos: 60, estado: 'DISPONIBLE' }),
      cita('12:00', '13:00', { duracionMinutos: 60, estado: 'NO_ASISTIO' }),
      cita('13:00', '14:00', { duracionMinutos: 60, estado: 'CANCELADO' }),
    ]
    // 90 de 660 minutos: 14 %, y quedan 9 h 30 min.
    expect(ocupacionDe(citas, franja, Number.NEGATIVE_INFINITY)).toEqual({
      porcentaje: 14,
      minutosLibres: 570,
    })
    expect(ocupacionDe([], franja)).toEqual({ porcentaje: 0, minutosLibres: 660 })
  })

  it('duracionLegible escribe horas y minutos', () => {
    expect(duracionLegible(45)).toBe('45 min')
    expect(duracionLegible(120)).toBe('2 h')
    expect(duracionLegible(570)).toBe('9 h 30 min')
  })

  it('la densidad compacta acorta la hora sin bajar la cita de media hora de 44 px', () => {
    expect(geometriaDe('comoda').altoHora).toBe(144)
    expect(geometriaDe('desconocida')).toEqual(geometriaDe('comoda'))
    const compacta = geometriaDe('compacta')
    expect(compacta.altoHora).toBeLessThan(144)
    // El bloque se dibuja 5 px mas corto que su franja.
    expect(30 * compacta.pxPorMinuto - 5).toBeGreaterThanOrEqual(44)
  })
})

describe('esOcupacion y quienDeLaCita (ADR-127)', () => {
  it('la cita de un paciente de otro grupo es una ocupacion y dice «Ocupado»', () => {
    const ajena = { pacienteVisible: false, paciente: null }
    expect(esOcupacion(ajena)).toBe(true)
    expect(quienDeLaCita(ajena)).toBe('Ocupado')
  })

  it('la cita propia, o la que no trae la marca, muestra al paciente', () => {
    const propia = { pacienteVisible: true, paciente: { nombres: 'Ana', apellidos: 'Quispe' } }
    expect(esOcupacion(propia)).toBe(false)
    expect(quienDeLaCita(propia)).toBe('Ana Quispe')
    expect(esOcupacion({ paciente: null })).toBe(false)
    expect(quienDeLaCita({ paciente: null })).toBe('Sin paciente asignado')
  })
})

describe('una sola etiqueta de estado (pedido de la clinica del 2026-12-14)', () => {
  const ahora = new Date('2026-03-10T09:00:00').getTime()
  const base = {
    estado: 'PENDIENTE',
    fechaHoraInicio: new Date('2026-03-10T10:00:00').toISOString(),
    fechaHoraFin: new Date('2026-03-10T10:30:00').toISOString(),
  }

  it('Pendiente si falta confirmar o no confirmo; Confirmado si confirmo', () => {
    expect(situacionDe({ ...base, confirmacion: 'PENDIENTE_CONFIRMACION' }, ahora).etiqueta).toBe('Pendiente')
    expect(situacionDe({ ...base, confirmacion: 'NO_CONFIRMADO' }, ahora).etiqueta).toBe('Pendiente')
    expect(situacionDe({ ...base, confirmacion: null }, ahora).etiqueta).toBe('Pendiente')
    const confirmada = situacionDe({ ...base, confirmacion: 'CONFIRMADO' }, ahora)
    expect(confirmada.etiqueta).toBe('Confirmado')
    // Sigue siendo Pendiente para el color de la fila.
    expect(confirmada.valor).toBe('PENDIENTE')
  })

  it('En consulta y Sin registrar mandan sobre la confirmacion', () => {
    const confirmada = { ...base, confirmacion: 'CONFIRMADO' }
    expect(situacionDe({ ...confirmada, enConsultaDesde: base.fechaHoraInicio }, ahora).etiqueta).toBe('En consulta')
    expect(situacionDe(confirmada, new Date('2026-03-10T11:00:00').getTime()).etiqueta).toBe('Pasó sin registrar')
  })
})

describe('archivo con su sede (2026-12-14)', () => {
  const paciente = { codigoArchivo: 'Q-2', sedeRegistro: { id: 1, codigo: 'AM' } }
  it('en su sede, solo el codigo; en otra del grupo, con la sede', () => {
    expect(archivoDe(paciente, 1)).toBe('Q-2')
    expect(archivoDe(paciente, 2)).toBe('Q-2 (AM)')
    expect(archivoDe({ codigoArchivo: null }, 2)).toBeNull()
  })
})

describe('idsDeCitasCruzadas (pedido de la clinica del 2026-12-15)', () => {
  const ahora = new Date('2026-03-10T08:00:00Z').getTime()
  const de = (id, inicio, fin, extra = {}) => ({
    id,
    estado: 'PENDIENTE',
    especialista: { id: 1 },
    fechaHoraInicio: `2026-03-10T${inicio}:00Z`,
    fechaHoraFin: `2026-03-10T${fin}:00Z`,
    ...extra,
  })

  it('marca las citas vigentes del mismo especialista que se superponen', () => {
    const citas = [de(1, '10:00', '10:30'), de(2, '10:15', '10:45'), de(3, '10:45', '11:00')]
    expect([...idsDeCitasCruzadas(citas, ahora)]).toEqual([1, 2])
  })

  it('no cuenta otro especialista, una cita sin asignar ni una franja libre', () => {
    const citas = [
      de(1, '10:00', '10:30'),
      de(2, '10:00', '10:30', { especialista: { id: 2 } }),
      de(3, '10:00', '10:30', { especialista: null }),
      de(4, '10:00', '10:30', { estado: 'DISPONIBLE', paciente: null }),
    ]
    expect(idsDeCitasCruzadas(citas, ahora).size).toBe(0)
  })

  it('no cuenta la cancelada, la que no asistio ni la que quedo sin registrar; si la atendida', () => {
    const tarde = new Date('2026-03-10T12:00:00Z').getTime()
    const citas = [
      de(1, '10:00', '10:30', { estado: 'ATENDIDO' }),
      de(2, '10:00', '10:30', { estado: 'CANCELADO' }),
      de(3, '10:00', '10:30', { estado: 'NO_ASISTIO' }),
      de(4, '10:00', '10:30'),
    ]
    // A las 12:00 la Pendiente de las 10:00 quedo sin registrar.
    expect(idsDeCitasCruzadas(citas, tarde).size).toBe(0)
    expect([...idsDeCitasCruzadas(citas, ahora)]).toEqual([1, 4])
  })
})

describe('numerarCitasDelDia (pedidos de la clinica del 2026-12-15 y 2026-12-16)', () => {
  const de = (id, inicio, especialista, estado = 'PENDIENTE') => ({
    id,
    estado,
    especialista: { id: especialista, nombre: especialista === 1 ? 'Luis Mendoza' : 'Ana Torres' },
    fechaHoraInicio: `2026-03-10T${inicio}:00Z`,
  })

  it('vuelve a empezar en 1 cada hora (2026-12-16); a la misma hora, por especialista', () => {
    const numeros = numerarCitasDelDia([
      de(1, '09:40', 1),
      de(2, '08:00', 1),
      de(3, '08:00', 2),
      de(4, '08:30', 1),
      de(5, '09:00', 2),
      de(6, '11:15', 1),
    ])
    expect(Object.fromEntries(numeros)).toEqual({ 3: 1, 2: 2, 4: 3, 5: 1, 1: 2, 6: 1 })
  })

  it('no cuenta la franja libre ni la cancelada; si la que no asistio y la atendida', () => {
    const numeros = numerarCitasDelDia([
      de(1, '11:00', 1, 'DISPONIBLE'),
      de(2, '11:10', 1, 'CANCELADO'),
      de(3, '11:20', 1, 'NO_ASISTIO'),
      de(4, '11:30', 1, 'ATENDIDO'),
    ])
    expect([...numeros]).toEqual([
      [3, 1],
      [4, 2],
    ])
  })
})

describe('precioCambiado (2026-12-15)', () => {
  it('dice de cuanto a cuanto si se cambio el precio sin motivo', () => {
    expect(precioCambiado({ importeOriginal: 60, descuento: -15, motivoDescuento: null, monto: 75 })).toBe(
      'De S/ 60.00 a S/ 75.00'
    )
  })

  it('nada si no cambio o si fue un descuento con motivo', () => {
    expect(precioCambiado({ importeOriginal: 60, descuento: 0, motivoDescuento: null, monto: 60 })).toBeNull()
    expect(precioCambiado({ importeOriginal: 60, descuento: 10, motivoDescuento: 'Frecuente', monto: 50 })).toBeNull()
  })
})

describe('en qué va la cita (2026-12-16)', () => {
  const MANANA = new Date('2026-03-11T10:00').toISOString()
  const base = {
    estado: 'PENDIENTE',
    confirmacion: 'PENDIENTE_CONFIRMACION',
    enConsultaDesde: null,
    estadoCobro: 'SIN_IMPORTE',
    fechaHoraInicio: MANANA,
    fechaHoraFin: new Date('2026-03-11T10:30').toISOString(),
  }
  const hoy = new Date('2026-03-10T09:00').getTime()
  const hechos = (recorrido) => recorrido.pasos.filter((paso) => paso.hecho).map((paso) => paso.clave)

  it('una cita de otro día sin confirmar: toca llamar, lo hace Recepción', () => {
    const recorrido = recorridoDe(base, hoy)
    expect(hechos(recorrido)).toEqual(['agendada'])
    expect(recorrido.actual).toBe('consulta')
    expect(recorrido.pasos[0].detalle).toBe('Falta confirmar por teléfono')
    expect(recorrido.siguiente).toEqual({ texto: 'Llamar al paciente para confirmar la cita.', quien: ['recepcion'] })
  })

  it('el día de la cita toca pasarla a consulta, y en consulta registrar la atención', () => {
    const delDia = { ...base, confirmacion: 'CONFIRMADO' }
    const enElDia = new Date('2026-03-11T09:00').getTime()
    expect(recorridoDe(delDia, enElDia).siguiente.quien).toEqual(['recepcion', 'especialista'])
    const enConsulta = recorridoDe({ ...delDia, enConsultaDesde: MANANA }, enElDia)
    expect(hechos(enConsulta)).toEqual(['agendada', 'consulta'])
    expect(enConsulta.siguiente.quien).toEqual(['especialista'])
  })

  it('atendida falta cobrar; cobrada o sin importe está completa', () => {
    const atendida = { ...base, estado: 'ATENDIDO', estadoCobro: 'PENDIENTE_DE_COBRO' }
    expect(recorridoDe(atendida, hoy).actual).toBe('cobrada')
    expect(recorridoDe(atendida, hoy).siguiente.texto).toBe('Cobrar la cita en «Pago».')
    expect(recorridoDe({ ...atendida, estadoCobro: 'PAGADA' }, hoy).actual).toBeNull()
    const sinCobro = recorridoDe({ ...atendida, estadoCobro: 'SIN_IMPORTE' }, hoy)
    expect(sinCobro.pasos[3].texto).toBe('Sin cobro')
    expect(sinCobro.siguiente.quien).toEqual([])
  })

  it('si la hora ya pasó toca registrar la atención o la inasistencia', () => {
    const despues = new Date('2026-03-11T12:00').getTime()
    expect(recorridoDe(base, despues).siguiente.quien).toEqual(['especialista', 'recepcion'])
  })

  it('una franja libre, cancelada o con inasistencia no tiene recorrido', () => {
    for (const estado of ['DISPONIBLE', 'CANCELADO', 'NO_ASISTIO']) {
      expect(recorridoDe({ ...base, estado }, hoy)).toBeNull()
    }
  })

  it('el título dice el día una sola vez', () => {
    expect(tituloDeCita(base)).toMatch(/^Miércoles, 11 de marzo · 10:00 a\. m\. – 10:30 a\. m\.$/)
  })
})

describe('sugerirProcedimientos', () => {
  const lista = [
    { id: 1, nombre: 'Corte de uñas' },
    { id: 2, nombre: 'Quiropodia' },
    { id: 3, nombre: 'Masaje' },
    { id: 4, nombre: 'Plantillas' },
  ]

  it('pone primero el previsto, luego los del paquete y luego los frecuentes, sin repetir', () => {
    const { sugeridos, resto } = sugerirProcedimientos(lista, {
      idPrevisto: 2,
      delPaquete: [3, 2],
      masUsados: [1, 3, 99],
    })
    expect(sugeridos.map(({ procedimiento, motivo }) => [procedimiento.id, motivo])).toEqual([
      [2, 'Previsto'],
      [3, 'Del paquete'],
      [1, 'Frecuente'],
    ])
    expect(resto.map(({ id }) => id)).toEqual([4])
  })

  it('sin sugerencias deja el catalogo como esta', () => {
    expect(sugerirProcedimientos(lista)).toEqual({ sugeridos: [], resto: lista })
  })
})

describe('chocaConSuAgenda', () => {
  const cita = { id: 1, fechaHoraInicio: '2026-03-10T15:00:00Z', fechaHoraFin: '2026-03-10T15:30:00Z' }
  const ahora = new Date('2026-03-10T08:00:00Z').getTime()
  const otra = (inicio, fin, estado = 'PENDIENTE', id = 2) => ({
    id,
    estado,
    fechaHoraInicio: `2026-03-10T${inicio}:00Z`,
    fechaHoraFin: `2026-03-10T${fin}:00Z`,
  })

  it('choca con otra cita que se solapa y ocupa su franja', () => {
    expect(chocaConSuAgenda([otra('15:15', '15:45')], cita, ahora)).toBe(true)
  })

  it('no choca si solo se tocan, si la otra está cancelada o no asistió, ni consigo misma', () => {
    expect(chocaConSuAgenda([otra('15:30', '16:00')], cita, ahora)).toBe(false)
    expect(chocaConSuAgenda([otra('15:00', '15:30', 'CANCELADO')], cita, ahora)).toBe(false)
    expect(chocaConSuAgenda([otra('15:00', '15:30', 'NO_ASISTIO')], cita, ahora)).toBe(false)
    expect(chocaConSuAgenda([otra('15:00', '15:30', 'PENDIENTE', 1)], cita, ahora)).toBe(false)
  })
})
