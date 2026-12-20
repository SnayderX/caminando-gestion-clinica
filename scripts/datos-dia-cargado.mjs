#!/usr/bin/env node
/**
 * Un dia de mucha actividad en las tres sedes, cargado por la API.
 * NUNCA en produccion.
 *
 * Complementa a datos-desarrollo.sql y datos-prueba.mjs:
 *
 *  - Da de alta especialistas en Kids y Larco (hoy solo America tenia agenda
 *    propia) para que las tres sedes tengan columnas en la Agenda.
 *  - Completa los datos personales de los pacientes ya sembrados que estaban
 *    a medias (sin DNI, domicilio, telefono, correo o fecha de nacimiento) y
 *    registra pacientes nuevos en cada sede, todos con la ficha completa.
 *  - Llena la agenda de HOY de todos los especialistas activos con citas de
 *    08:00 a 19:00, y las lleva al estado que la hora del dia hace creible:
 *    las de la manana ya pasaron (Atendido, No asistio, Cancelado) y las de
 *    la tarde siguen Pendientes, con alguna Cancelada y alguna franja
 *    Disponible. Se puede correr a cualquier hora: el estado se decide al
 *    ejecutar, comparando cada franja con el reloj.
 *
 * Todo pasa por la API con el Administrador de desarrollo, asi que respeta
 * las mismas reglas que la pantalla: solapamientos, especialista en sede,
 * procedimiento de la especialidad, transiciones de estado (RB-09, RB-35).
 *
 * Requisitos: el backend en http://localhost:8080 (o CAMINANDO_API) y los
 * usuarios de datos-desarrollo.sql (contraseña "desarrollo").
 *
 * Uso:
 *   node scripts/datos-dia-cargado.mjs
 *
 * Se puede ejecutar varias veces: los especialistas y pacientes que ya
 * existen se reutilizan, y un especialista que ya tiene agenda hoy se salta.
 */

const API = process.env.CAMINANDO_API ?? 'http://localhost:8080'
const CONTRASENA = 'desarrollo'

async function llamar(metodo, ruta, token, cuerpo) {
  const respuesta = await fetch(`${API}${ruta}`, {
    method: metodo,
    headers: {
      'Content-Type': 'application/json',
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
    },
    body: cuerpo === undefined ? undefined : JSON.stringify(cuerpo),
  })
  if (respuesta.status === 204) return null
  const texto = await respuesta.text()
  const datos = texto ? JSON.parse(texto) : null
  if (!respuesta.ok) {
    throw new Error(`${metodo} ${ruta} → ${respuesta.status} ${datos?.codigo ?? ''} ${datos?.mensaje ?? texto}`)
  }
  return datos
}

async function entrar(identificadorAcceso) {
  const { token } = await llamar('POST', '/api/auth/login', null, { identificadorAcceso, contrasena: CONTRASENA })
  return token
}

// --- Especialistas nuevos: dan agenda propia a Kids y Larco -----------------
const ESPECIALISTAS = [
  { identificadorAcceso: 'jparedes', nombres: 'Javier', apellidos: 'Paredes', sedes: ['LA'], especialidad: 'Podología' },
  { identificadorAcceso: 'mflores', nombres: 'María', apellidos: 'Flores', sedes: ['LA'], especialidad: 'Fisioterapia' },
  { identificadorAcceso: 'dcastro', nombres: 'Daniel', apellidos: 'Castro', sedes: ['KI'], especialidad: 'Fisioterapia' },
  { identificadorAcceso: 'fcortez', nombres: 'Fernando', apellidos: 'Cortez', sedes: ['AM'], especialidad: 'Biomecánica' },
]

// --- Pacientes nuevos, diez por sede, con la ficha completa -----------------
const NOMBRES = [
  ['Alejandro', 'Vega Ríos', 'M'], ['Beatriz', 'Núñez Palacios', 'F'], ['César', 'Ortiz Mendoza', 'M'],
  ['Daniela', 'Campos Ruiz', 'F'], ['Esteban', 'Guerrero Silva', 'M'], ['Fabiola', 'Reyes Cano', 'F'],
  ['Gonzalo', 'Pinto Loayza', 'M'], ['Helena', 'Salas Miranda', 'F'], ['Ignacio', 'Bravo Ponce', 'M'],
  ['Josefina', 'Arce Medina', 'F'], ['Kevin', 'Delgado Vera', 'M'], ['Lorena', 'Morales Ugarte', 'F'],
  ['Manuel', 'Herrera Díaz', 'M'], ['Natalia', 'Cabrera Luna', 'F'], ['Óscar', 'Valdivia Cruz', 'M'],
  ['Pilar', 'Escobar Soto', 'F'], ['Rafael', 'Ibáñez Mori', 'M'], ['Silvia', 'Coronado Peña', 'F'],
  ['Tomás', 'Aguilar Rosas', 'M'], ['Úrsula', 'Bustamante León', 'F'], ['Víctor', 'Lozano Prado', 'M'],
  ['Ximena', 'Roldán Cueva', 'F'], ['Yolanda', 'Farfán Ochoa', 'F'], ['Zacarías', 'Melgar Yupanqui', 'M'],
  ['Adriana', 'Quintana Ferreyra', 'F'], ['Bruno', 'Sandoval Gil', 'M'], ['Claudia', 'Tello Ramos', 'F'],
  ['Diego', 'Zapata Olivares', 'M'], ['Emilia', 'Carrasco Baca', 'F'], ['Felipe', 'Montes Arias', 'M'],
]

const CALLES = [
  'Av. Arequipa', 'Jr. Huancavelica', 'Calle Los Pinos', 'Av. La Marina', 'Jr. Ancash', 'Av. Brasil',
  'Calle Schell', 'Av. Benavides', 'Jr. Cusco', 'Av. Javier Prado', 'Calle Las Begonias', 'Av. Angamos',
]
const DISTRITOS = {
  AM: ['Lima', 'Breña', 'Jesús María', 'Pueblo Libre'],
  KI: ['San Miguel', 'Magdalena', 'San Isidro', 'Lince'],
  LA: ['Miraflores', 'Barranco', 'Surquillo', 'San Borja'],
}

/** DNI de 8 digitos, unico por semilla, en un rango que no choca con los sembrados (61xx, 62xx). */
function dni(semilla) {
  return String(70000000 + ((semilla * 7919) % 9000000)).padStart(8, '0')
}
function celular(semilla) {
  return `9${String(10000000 + ((semilla * 104729) % 89999999)).padStart(8, '0')}`
}
function telefono(semilla) {
  return `01${String(2000000 + ((semilla * 6007) % 7999999)).padStart(7, '0')}`
}
function email(nombres, apellidos, semilla) {
  const limpio = (texto) =>
    texto
      .normalize('NFD')
      .replace(/[̀-ͯ]/g, '')
      .toLowerCase()
      .replace(/[^a-z]/g, '')
  return `${limpio(nombres)}.${limpio(apellidos.split(' ')[0])}${semilla % 100}@ejemplo.pe`
}
function fechaNacimiento(semilla, sede) {
  // Kids atiende ninos: edades de 3 a 14; el resto de 18 a 80.
  const edad = sede === 'KI' ? 3 + (semilla % 12) : 18 + (semilla % 63)
  const hoy = new Date()
  const fecha = new Date(hoy.getFullYear() - edad, semilla % 12, 1 + (semilla % 28))
  return fecha.toISOString().slice(0, 10)
}
function domicilio(semilla, sede) {
  const calle = CALLES[semilla % CALLES.length]
  const distrito = DISTRITOS[sede][semilla % DISTRITOS[sede].length]
  return `${calle} ${100 + ((semilla * 37) % 1800)}, ${distrito}`
}

/** Ficha completa para un paciente; conserva nombres y apellidos si ya los tiene. */
function fichaCompleta(base, semilla, sede, especialistasDeSede) {
  const nombres = base.nombres ?? NOMBRES[semilla % NOMBRES.length][0]
  const apellidos = base.apellidos ?? NOMBRES[semilla % NOMBRES.length][1]
  const preferido = especialistasDeSede[semilla % especialistasDeSede.length]
  return {
    nombres,
    apellidos,
    dni: base.dni ?? dni(semilla),
    domicilio: base.domicilio ?? domicilio(semilla, sede),
    telefono: base.telefono ?? telefono(semilla),
    celular: base.celular ?? celular(semilla),
    email: base.email ?? email(nombres, apellidos, semilla),
    fechaNacimiento: base.fechaNacimiento ?? fechaNacimiento(semilla, sede),
    idEspecialistaPreferido: base.especialistaPreferido?.id ?? preferido?.id ?? null,
  }
}

// --- Agenda del dia ---------------------------------------------------------
// Cada franja: [hora, minuto, duracion, plan]. El plan dice que pasa con la
// cita segun la hora a la que se corra el script:
//   A  asiste: Atendido si ya paso, Pendiente si no.
//   N  no vino: No asistio si ya paso, Pendiente si no.
//   C  Cancelada siempre.
//   D  franja Disponible (sin paciente), solo si es futura; si ya paso no se crea.
const JORNADA_COMPLETA = [
  [8, 0, 45, 'A'], [8, 45, 30, 'A'], [9, 15, 45, 'N'], [10, 0, 60, 'A'], [11, 0, 30, 'A'],
  [11, 30, 30, 'C'], [12, 0, 45, 'A'], [12, 45, 30, 'A'],
  [14, 0, 45, 'A'], [14, 45, 30, 'N'], [15, 15, 45, 'A'], [16, 0, 30, 'C'], [16, 30, 60, 'A'],
  [17, 30, 30, 'D'], [18, 0, 45, 'A'], [18, 45, 15, 'A'],
]
const MANANA = [
  [8, 0, 45, 'A'], [8, 45, 45, 'A'], [9, 30, 30, 'C'], [10, 0, 60, 'A'], [11, 0, 30, 'N'],
  [11, 30, 45, 'A'], [12, 15, 45, 'A'],
]
const TARDE = [
  [14, 0, 45, 'A'], [14, 45, 30, 'A'], [15, 15, 30, 'C'], [15, 45, 45, 'A'], [16, 30, 30, 'N'],
  [17, 0, 30, 'D'], [17, 30, 60, 'A'], [18, 30, 30, 'A'],
]

const MOTIVOS = {
  Podología: ['Quiropodia', 'Onicocriptosis', 'Control post-quirúrgico', 'Verrugas plantares', 'Pie diabético', 'Hiperqueratosis', 'Ortesis plantar', 'Onicomicosis'],
  Fisioterapia: ['Fascitis plantar', 'Post-esguince de tobillo', 'Rehabilitación de rodilla', 'Dolor lumbar', 'Tendinitis aquílea', 'Sesión de fisioterapia'],
  Biomecánica: ['Estudio de la marcha', 'Baropodometría', 'Control de plantillas', 'Valoración biomecánica'],
  'Técnica en enfermería': ['Curación', 'Control de heridas', 'Toma de signos'],
  otro: ['Consulta', 'Control'],
}

const ATENCIONES = [
  { observacion: 'Paciente refiere dolor al caminar. Se realiza el procedimiento sin complicaciones.', diagnostico: 'Hiperqueratosis plantar', indicaciones: 'Hidratación diaria y calzado amplio. Control en 30 días.', dolorInicio: 4, proximaCitaDias: 30 },
  { observacion: 'Uña encarnada en primer dedo del pie derecho, con signos de inflamación.', diagnostico: 'Onicocriptosis grado II', indicaciones: 'Baños de agua tibia con sal. Evitar calzado ajustado.', dolorInicio: 6, proximaCitaDias: 15 },
  { observacion: 'Evolución favorable respecto a la sesión anterior. Buena tolerancia al ejercicio.', diagnostico: 'Fascitis plantar en recuperación', indicaciones: 'Estiramientos de la fascia dos veces al día.', dolorInicio: 3, proximaCitaDias: 7 },
  { observacion: 'Control de rutina. Sin lesiones nuevas.', diagnostico: 'Pie sano', indicaciones: 'Continuar con los cuidados habituales.', dolorInicio: 0, proximaCitaDias: 90 },
  { observacion: 'Lesión verrugosa en talón izquierdo, dolorosa a la presión lateral.', diagnostico: 'Verruga plantar', indicaciones: 'No manipular la lesión. Volver para la segunda aplicación.', dolorInicio: 5, proximaCitaDias: 14 },
  { observacion: 'Rango articular limitado en dorsiflexión. Se trabaja movilidad y fuerza.', diagnostico: 'Esguince de tobillo grado I en recuperación', indicaciones: 'Ejercicios con banda elástica en casa.', dolorInicio: 2, proximaCitaDias: 7 },
]

const INASISTENCIAS = ['No contestó el celular.', 'Avisó que llegaba tarde y no vino.', null, 'Se le reprogramará por teléfono.']

function aInstante(hora, minuto) {
  const fecha = new Date()
  fecha.setHours(hora, minuto, 0, 0)
  return fecha
}

async function main() {
  const admin = await entrar('admin.desarrollo')
  const sedes = await llamar('GET', '/api/sedes', admin)
  const sedePorCodigo = new Map(sedes.map((sede) => [sede.codigo, sede]))
  const especialidades = await llamar('GET', '/api/especialidades', admin)
  const procedimientos = (await llamar('GET', '/api/procedimientos', admin)).filter((uno) => uno.activo)

  // --- Especialistas --------------------------------------------------------
  let especialistas = await llamar('GET', '/api/especialistas', admin)
  for (const definicion of ESPECIALISTAS) {
    const nombre = `${definicion.nombres} ${definicion.apellidos}`
    if (especialistas.some((uno) => uno.nombre === nombre)) continue
    const especialidad = especialidades.find((una) => una.nombre === definicion.especialidad)
    await llamar('POST', '/api/especialistas', admin, {
      identificadorAcceso: definicion.identificadorAcceso,
      contrasena: CONTRASENA,
      nombres: definicion.nombres,
      apellidos: definicion.apellidos,
      idsSedes: definicion.sedes.map((codigo) => sedePorCodigo.get(codigo).id),
      idsEspecialidades: especialidad ? [especialidad.id] : [],
    })
    console.log(`especialista ${nombre} (${definicion.especialidad}) en ${definicion.sedes.join(', ')}`)
  }
  especialistas = (await llamar('GET', '/api/especialistas', admin)).filter((uno) => uno.activo)
  const especialistasDeSede = (sede) => especialistas.filter((uno) => uno.sedes.some((una) => una.id === sede.id))

  // --- Pacientes: completar los que estan a medias --------------------------
  let semilla = 1
  const todos = (await llamar('GET', '/api/pacientes?tamano=100', admin)).contenido
  let completados = 0
  for (const resumen of todos) {
    const detalle = await llamar('GET', `/api/pacientes/${resumen.id}`, admin)
    const incompleto = ['dni', 'domicilio', 'telefono', 'celular', 'email', 'fechaNacimiento'].some((campo) => !detalle[campo])
    if (!incompleto && detalle.especialistaPreferido) continue
    const sede = detalle.sedeRegistro.codigo
    await llamar('PUT', `/api/pacientes/${detalle.id}`, admin, fichaCompleta(detalle, semilla++, sede, especialistasDeSede(detalle.sedeRegistro)))
    completados++
  }
  if (completados) console.log(`${completados} pacientes existentes con la ficha completada`)

  // --- Pacientes nuevos, diez por sede --------------------------------------
  let indiceNombre = 0
  for (const sede of sedes) {
    let creados = 0
    for (let i = 0; i < 10; i++) {
      const [nombres, apellidos] = NOMBRES[indiceNombre++ % NOMBRES.length]
      const yaExiste = (await llamar('GET', `/api/pacientes?busqueda=${encodeURIComponent(apellidos)}&tamano=5`, admin)).contenido
        .some((uno) => uno.nombres === nombres && uno.apellidos === apellidos)
      if (yaExiste) continue
      const ficha = fichaCompleta({ nombres, apellidos }, 1000 + indiceNombre, sede.codigo, especialistasDeSede(sede))
      await llamar('POST', '/api/pacientes', admin, { idSedeRegistro: sede.id, ...ficha })
      creados++
    }
    if (creados) console.log(`${creados} pacientes nuevos en ${sede.nombre}`)
  }

  // --- Agenda de hoy --------------------------------------------------------
  const desde = new Date()
  desde.setHours(0, 0, 0, 0)
  const hasta = new Date(desde.getTime() + 86400000)
  const ahora = Date.now()
  let contador = 0

  for (const sede of sedes) {
    const pacientes = (await llamar('GET', `/api/pacientes?idSedeRegistro=${sede.id}&tamano=100`, admin)).contenido
    const hoy = (
      await llamar('GET', `/api/citas?idSede=${sede.id}&desde=${desde.toISOString()}&hasta=${hasta.toISOString()}&tamano=100`, admin)
    ).contenido
    let indiceEspecialista = 0

    for (const especialista of especialistasDeSede(sede)) {
      indiceEspecialista++
      if (hoy.filter((cita) => cita.especialista.id === especialista.id).length >= 5) {
        console.log(`${especialista.nombre} ya tiene agenda hoy en ${sede.nombre}`)
        continue
      }
      // Quien atiende en dos sedes reparte el dia: la manana en la primera, la tarde en la segunda.
      const enVariasSedes = especialista.sedes.length > 1
      const indiceSede = especialista.sedes.findIndex((una) => una.id === sede.id)
      const jornada = !enVariasSedes ? JORNADA_COMPLETA : indiceSede === 0 ? MANANA : TARDE

      const especialidad = especialista.especialidades[0] ?? 'otro'
      const motivos = MOTIVOS[especialidad] ?? MOTIVOS.otro
      const delRamo = procedimientos.filter((uno) => uno.especialidades.some((una) => una.nombre === especialidad))
      const resumen = { ATENDIDO: 0, PENDIENTE: 0, NO_ASISTIO: 0, CANCELADO: 0, DISPONIBLE: 0 }

      for (const [indiceFranja, [hora, minuto, duracion, plan]] of jornada.entries()) {
        const inicio = aInstante(hora, minuto)
        const fin = new Date(inicio.getTime() + duracion * 60000)
        const yaPaso = fin.getTime() <= ahora
        if (plan === 'D' && yaPaso) continue

        // Reparte los pacientes de la sede para que dos especialistas no
        // atiendan a la misma persona a la misma hora.
        const paciente = plan === 'D' ? null : pacientes[(indiceFranja * 5 + indiceEspecialista * 3) % pacientes.length]
        const procedimiento = delRamo.length ? delRamo[contador % delRamo.length] : null
        const cita = await llamar('POST', '/api/citas', admin, {
          idSede: sede.id,
          idEspecialista: especialista.id,
          idPaciente: paciente?.id ?? null,
          fechaHoraInicio: inicio.toISOString(),
          duracionMinutos: duracion,
          motivo: plan === 'D' ? null : procedimiento?.nombre ?? motivos[contador % motivos.length],
          idProcedimientoPrevisto: plan === 'D' ? null : procedimiento?.id ?? null,
        })
        contador++

        let estado = 'PENDIENTE'
        if (plan === 'D') {
          estado = 'DISPONIBLE'
        } else if (plan === 'C') {
          await llamar('PUT', `/api/citas/${cita.id}/cancelar`, admin)
          estado = 'CANCELADO'
        } else if (yaPaso && plan === 'N') {
          await llamar('PUT', `/api/citas/${cita.id}/no-asistio`, admin, { observacion: INASISTENCIAS[contador % INASISTENCIAS.length] })
          estado = 'NO_ASISTIO'
        } else if (yaPaso) {
          await llamar('POST', `/api/citas/${cita.id}/atencion`, admin, {
            ...ATENCIONES[contador % ATENCIONES.length],
            idsProcedimientos: procedimiento ? [procedimiento.id] : [],
          })
          estado = 'ATENDIDO'
        }
        resumen[estado]++
      }
      console.log(
        `${sede.nombre.padEnd(8)} ${especialista.nombre.padEnd(18)} ` +
          Object.entries(resumen)
            .filter(([, cuantas]) => cuantas)
            .map(([estado, cuantas]) => `${cuantas} ${estado.toLowerCase()}`)
            .join(', ')
      )
    }
  }

  console.log('listo')
}

main().catch((error) => {
  console.error(error.message)
  process.exit(1)
})
