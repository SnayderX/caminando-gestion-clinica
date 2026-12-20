#!/usr/bin/env node
/**
 * Datos de prueba de Fase 2, cargados por la API. NUNCA en produccion.
 *
 * Complementa a datos-desarrollo.sql (que siembra usuarios, especialistas,
 * pacientes y citas del dia): añade productos con precio y minimos por sede,
 * existencias en America, procedimientos con insumos, citas de hoy con
 * procedimiento previsto y una atencion ya registrada con consumo, importe y
 * receta, para probar el flujo completo de punta a punta.
 *
 * Requisitos: el backend en http://localhost:8080 (o CAMINANDO_API) y los
 * usuarios de datos-desarrollo.sql (contraseña "desarrollo").
 *
 * Uso:
 *   docker compose exec -T postgres psql -U caminando -d caminando < scripts/datos-desarrollo.sql
 *   node scripts/datos-prueba.mjs
 *
 * Se puede ejecutar varias veces: lo que ya existe (por nombre) se reutiliza.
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

// Solo lo que se vende lleva precio: los insumos de un tratamiento no se cobran (ADR-104).
const PRODUCTOS = [
  { nombre: 'Guantes de nitrilo', unidad: 'par', uso: 'INSUMO', minimo: 10, stock: 40 },
  { nombre: 'Bisturí desechable', unidad: 'unidad', uso: 'INSUMO', minimo: 20, stock: 15 },
  { nombre: 'Alcohol 70%', unidad: 'frasco', uso: 'INSUMO', minimo: 3, stock: 6 },
  { nombre: 'Algodón', unidad: 'paquete', uso: 'INSUMO', minimo: 5, stock: 12 },
  { nombre: 'Crema de urea 10%', unidad: 'frasco', uso: 'AMBOS', precioVenta: 25, minimo: 2, stock: 8 },
  { nombre: 'Plantillas de gel', unidad: 'par', uso: 'VENTA', precioVenta: 45, minimo: 2, stock: 5 },
]

const PROCEDIMIENTOS = [
  {
    nombre: 'Quiropodia',
    especialidad: 'Podología',
    duracionSugeridaMinutos: 45,
    precioReferencia: 60,
    insumos: { 'Guantes de nitrilo': 1, 'Bisturí desechable': 1, 'Alcohol 70%': 1 },
  },
  {
    nombre: 'Tratamiento de onicocriptosis',
    especialidad: 'Podología',
    duracionSugeridaMinutos: 60,
    precioReferencia: 120,
    insumos: { 'Guantes de nitrilo': 2, 'Bisturí desechable': 1, Algodón: 1 },
  },
  {
    nombre: 'Tratamiento de hiperqueratosis',
    especialidad: 'Podología',
    duracionSugeridaMinutos: 30,
    precioReferencia: 50,
    insumos: { 'Guantes de nitrilo': 1, 'Crema de urea 10%': 1 },
  },
  {
    nombre: 'Sesión de fisioterapia',
    especialidad: 'Fisioterapia',
    duracionSugeridaMinutos: 45,
    precioReferencia: 70,
    insumos: { 'Guantes de nitrilo': 1 },
  },
  {
    nombre: 'Electroterapia',
    especialidad: 'Fisioterapia',
    duracionSugeridaMinutos: 30,
    precioReferencia: 50,
    insumos: {},
  },
]

function enMinutos(minutos) {
  const instante = new Date(Date.now() + minutos * 60000)
  instante.setSeconds(0, 0)
  return instante.toISOString()
}

async function main() {
  const admin = await entrar('admin.desarrollo')
  const recepcion = await entrar('rvargas')

  const sedes = await llamar('GET', '/api/sedes', admin)
  const america = sedes.find((sede) => sede.codigo === 'AM')
  const especialidades = await llamar('GET', '/api/especialidades', admin)

  // --- Productos, minimos y existencias en America ---------------------------
  const existentes = await llamar('GET', '/api/productos?incluirInactivos=true', admin)
  const productoPorNombre = new Map(existentes.map((producto) => [producto.nombre, producto]))
  for (const definicion of PRODUCTOS) {
    let producto = productoPorNombre.get(definicion.nombre)
    if (!producto) {
      const { minimo, stock, ...cuerpo } = definicion
      producto = await llamar('POST', '/api/productos', admin, cuerpo)
      productoPorNombre.set(producto.nombre, producto)
      await llamar('PUT', `/api/productos/${producto.id}/minimos`, admin, {
        minimos: sedes.map((sede) => ({ idSede: sede.id, stockMinimo: sede.id === america.id ? minimo : 0 })),
      })
      await llamar('POST', '/api/inventario/movimientos', recepcion, {
        tipo: 'ENTRADA',
        idSede: america.id,
        idProducto: producto.id,
        cantidad: stock,
        motivo: 'Carga inicial de datos de prueba',
      })
      console.log(
        `producto  ${producto.nombre}${definicion.precioVenta ? ` (venta S/ ${definicion.precioVenta})` : ''}, ${stock} en América`
      )
    }
  }

  // --- Procedimientos con insumos -------------------------------------------
  const catalogo = await llamar('GET', '/api/procedimientos?incluirInactivos=true', admin)
  const procedimientoPorNombre = new Map(catalogo.map((procedimiento) => [procedimiento.nombre, procedimiento]))
  for (const definicion of PROCEDIMIENTOS) {
    if (procedimientoPorNombre.has(definicion.nombre)) continue
    const especialidad = especialidades.find((una) => una.nombre === definicion.especialidad)
    const creado = await llamar('POST', '/api/procedimientos', admin, {
      nombre: definicion.nombre,
      idEspecialidad: especialidad.id,
      duracionSugeridaMinutos: definicion.duracionSugeridaMinutos,
      precioReferencia: definicion.precioReferencia,
      insumos: Object.entries(definicion.insumos).map(([nombre, cantidad]) => ({
        idProducto: productoPorNombre.get(nombre).id,
        cantidad,
      })),
    })
    procedimientoPorNombre.set(creado.nombre, creado)
    console.log(`procedimiento ${creado.nombre} (S/ ${definicion.precioReferencia})`)
  }

  // --- Citas de hoy con procedimiento previsto --------------------------------
  const especialistas = await llamar('GET', `/api/especialistas?idSede=${america.id}`, recepcion)
  const podologo = especialistas.find((uno) => uno.especialidades?.includes('Podología'))
  const fisioterapeuta = especialistas.find((uno) => uno.especialidades?.includes('Fisioterapia'))
  const pacientes = (await llamar('GET', '/api/pacientes?tamano=20', recepcion)).contenido
  if (!podologo || pacientes.length < 3) {
    throw new Error('Faltan los especialistas o pacientes de datos-desarrollo.sql; cárgalo primero.')
  }

  const desde = new Date()
  desde.setHours(0, 0, 0, 0)
  const hasta = new Date(desde.getTime() + 86400000)
  const hoy = await llamar(
    'GET',
    `/api/citas?idSede=${america.id}&desde=${desde.toISOString()}&hasta=${hasta.toISOString()}&tamano=200`,
    recepcion
  )
  const conPrevisto = hoy.contenido.filter((cita) => cita.procedimientoPrevisto)
  const quiropodia = procedimientoPorNombre.get('Quiropodia')
  const onicocriptosis = procedimientoPorNombre.get('Tratamiento de onicocriptosis')
  const hiperqueratosis = procedimientoPorNombre.get('Tratamiento de hiperqueratosis')

  /**
   * Crea la cita en la primera franja libre a partir de los minutos indicados:
   * datos-desarrollo.sql ya siembra citas del dia y no conviene pisarlas.
   */
  async function cita(especialista, paciente, minutos, procedimiento) {
    for (let intento = 0; intento < 16; intento++) {
      try {
        return await llamar('POST', '/api/citas', recepcion, {
          idSede: america.id,
          idEspecialista: especialista.id,
          idPaciente: paciente.id,
          fechaHoraInicio: enMinutos(minutos + intento * 30),
          duracionMinutos: procedimiento.duracionSugeridaMinutos ?? 30,
          motivo: procedimiento.nombre,
          idProcedimientoPrevisto: procedimiento.id,
        })
      } catch (error) {
        if (!error.message.includes('cita_superpuesta')) throw error
      }
    }
    throw new Error(`No hay franja libre hoy para ${especialista.nombre}.`)
  }

  if (conPrevisto.some((cita) => cita.estado === 'ATENDIDO')) {
    console.log('la cita atendida de prueba ya existe')
  } else {
    // Una ya atendida (hace un rato), con el previsto confirmado, consumo real e importe.
    const atendida = await cita(podologo, pacientes[0], -150, quiropodia)
  await llamar('POST', `/api/citas/${atendida.id}/atencion`, recepcion, {
    observacion: 'Uñas engrosadas en ambos pies. Se retira hiperqueratosis plantar.',
    diagnostico: 'Onicogrifosis bilateral',
    indicaciones: 'Calzado ancho. Control en 30 días.',
    dolorInicio: 4,
    proximaCitaDias: 30,
    idsProcedimientos: [quiropodia.id],
    insumos: [
      { idProducto: productoPorNombre.get('Guantes de nitrilo').id, cantidad: 1 },
      { idProducto: productoPorNombre.get('Bisturí desechable').id, cantidad: 2 },
      { idProducto: productoPorNombre.get('Alcohol 70%').id, cantidad: 1 },
    ],
  })
  await llamar('POST', `/api/citas/${atendida.id}/atencion/recetas`, recepcion, {
    lineas: [
      { medicamento: 'Crema de urea 10%', dosis: 'Capa fina', frecuencia: '2 veces al día', duracion: '30 días' },
    ],
    indicaciones: 'Aplicar sobre piel limpia y seca.',
  })
    console.log(`cita atendida ${atendida.id}: ${pacientes[0].nombres} ${pacientes[0].apellidos}, Quiropodia con consumo y receta`)
  }

  if (conPrevisto.some((cita) => cita.estado === 'PENDIENTE' && cita.especialista.id === podologo.id)) {
    console.log('las citas pendientes de prueba ya existen')
  } else {
    // Dos pendientes por delante, con lo que el paciente pidió al agendar.
    const proximaUno = await cita(podologo, pacientes[1], 90, onicocriptosis)
    const proximaDos = await cita(podologo, pacientes[2], 180, hiperqueratosis)
    console.log(`citas pendientes ${proximaUno.id} y ${proximaDos.id} con procedimiento previsto`)
  }

  const fisioSembrada = conPrevisto.some(
    (cita) => fisioterapeuta && cita.especialista.id === fisioterapeuta.id
  )
  if (fisioterapeuta && !fisioSembrada) {
    const sesion = procedimientoPorNombre.get('Sesión de fisioterapia')
    const paciente = pacientes[3] ?? pacientes[1]
    const fisio = await entrar('rdelsolar')
    const planes = await llamar('GET', `/api/pacientes/${paciente.id}/planes-tratamiento`, fisio)
    if (!planes.planes.some((plan) => plan.estado === 'ACTIVO')) {
      await llamar('PUT', `/api/pacientes/${paciente.id}/historia-clinica/evaluacion-fisioterapeutica`, fisio, {
        fecha: new Date().toISOString().slice(0, 10),
        motivo: 'Dolor lumbar mecánico',
        zonaAfectada: 'Lumbar',
        dolor: 6,
        fuerzaMuscular: '4/5',
        objetivo: 'Reducir dolor y recuperar movilidad',
        sesionesPrevistas: 8,
      })
      await llamar('POST', `/api/pacientes/${paciente.id}/planes-tratamiento`, fisio, {
        objetivo: 'Reducir dolor y recuperar movilidad',
        sesionesPrevistas: 8,
        fechaInicio: new Date().toISOString().slice(0, 10),
      })
      console.log(`plan de fisioterapia abierto para ${paciente.nombres} ${paciente.apellidos}`)
    }
    const citaFisio = await cita(fisioterapeuta, paciente, 240, sesion)
    console.log(`cita de fisioterapia ${citaFisio.id} con Sesión de fisioterapia prevista`)
  }

  console.log('listo')
}

main().catch((error) => {
  console.error(error.message)
  process.exit(1)
})
