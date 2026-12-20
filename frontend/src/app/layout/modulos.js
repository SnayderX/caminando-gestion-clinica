/**
 * Modulos previstos del sistema, agrupados como se navegan.
 *
 * La navegacion se adelanta a la implementacion: cada modulo declara el
 * requisito funcional que lo respalda y su estado real, de modo que nadie
 * espere de la interfaz algo que todavia no existe.
 *
 * Un modulo con `ruta` esta implementado y se navega; el resto se muestra
 * deshabilitado. Un modulo con `soloAdministrador` no aparece a los demas
 * roles: el cliente pidio que Recepcion no vea el inventario (reunion del
 * 2026-09-04). Uno con `administracion` lo ve tambien el Jefe de área, en su
 * sede y, si es de todas las sedes, solo para consultar (ADR-123). Es una comodidad de navegacion; el backend es quien lo exige.
 */
export const GRUPOS_MODULOS = [
  {
    titulo: 'Atención clínica',
    modulos: [
      {
        clave: 'pacientes',
        nombre: 'Pacientes',
        icono: 'pacientes',
        requisito: 'RF-05',
        ruta: '/pacientes',
      },
      {
        clave: 'citas',
        nombre: 'Citas y agenda',
        icono: 'citas',
        requisito: 'RF-07',
        ruta: '/citas',
      },
      {
        clave: 'atenciones',
        nombre: 'Atenciones',
        icono: 'atenciones',
        requisito: 'RF-10',
        // Es 1:1 con la cita (ADR-037): se registra desde la cita pendiente,
        // no como listado propio. No esta pendiente: esta hecha y se llega
        // desde otro sitio, que no es lo mismo.
        insignia: 'en la cita',
        nota: 'Se registra desde la cita atendida',
      },
      {
        clave: 'historia',
        nombre: 'Historia clínica',
        icono: 'historia',
        requisito: 'RF-11',
        // Es 1:1 con el paciente (ADR-038): se abre desde su ficha, no como
        // listado propio.
        insignia: 'en la ficha',
        nota: 'Se abre desde la ficha del paciente',
      },
      {
        clave: 'documentos',
        nombre: 'Documentos',
        icono: 'documentos',
        requisito: 'RF-14',
        // Se asocian a la historia clinica (RB-19), no se navegan sueltos.
        insignia: 'en la historia',
        nota: 'Se gestionan dentro de la historia clínica',
      },
      {
        clave: 'fisioterapia',
        nombre: 'Fisioterapia',
        icono: 'fisioterapia',
        requisito: 'RF-25',
        // El plan de tratamiento vive en la historia del paciente y las
        // sesiones se registran desde la cita (Fase 2, ADR-097).
        insignia: 'en la ficha',
        nota: 'Plan de tratamiento en la ficha del paciente',
      },
      {
        clave: 'recetas',
        nombre: 'Recetas',
        icono: 'recetas',
        requisito: 'RF-16',
        // Se emite desde la atencion de la cita y su PDF queda en la
        // historia (Fase 2, ADR-101).
        insignia: 'en la cita',
        nota: 'Se emite desde la atención de la cita',
      },
    ],
  },
  {
    titulo: 'Administración',
    modulos: [
      {
        clave: 'especialistas',
        nombre: 'Especialistas',
        icono: 'especialistas',
        requisito: 'RF-04',
        ruta: '/especialistas',
        // Gestion de cuentas de especialista (RB-17); Recepcion no la ve
        // (matriz fija, RF-21, ADR-117).
        administracion: true,
      },
      {
        clave: 'procedimientos',
        nombre: 'Procedimientos',
        icono: 'procedimientos',
        requisito: 'RF-23',
        ruta: '/procedimientos',
        // Catalogo del Administrador (RB-17); Recepcion no lo gestiona
        // (matriz fija, RF-21, ADR-117).
        administracion: true,
      },
      {
        clave: 'paquetes',
        nombre: 'Paquetes',
        icono: 'procedimientos',
        ruta: '/paquetes',
        // Catalogo de paquetes en cuotas (ADR-125): lo edita el Administrador
        // y lo consulta el Jefe de área; se asignan desde la ficha del paciente.
        administracion: true,
      },
      {
        clave: 'productos',
        nombre: 'Productos',
        icono: 'productos',
        requisito: 'RF-26',
        ruta: '/productos',
        administracion: true,
      },
      {
        clave: 'inventario',
        nombre: 'Inventario',
        icono: 'inventario',
        requisito: 'RF-26',
        ruta: '/inventario',
        administracion: true,
      },
      {
        clave: 'usuarios',
        nombre: 'Usuarios y roles',
        icono: 'usuarios',
        requisito: 'RF-01',
        ruta: '/usuarios',
        // Gestion de cuentas (RB-17); Recepcion no la ve (matriz fija,
        // RF-21, ADR-117).
        administracion: true,
      },
      {
        clave: 'auditoria',
        nombre: 'Auditoría',
        icono: 'reloj',
        requisito: 'RF-22',
        ruta: '/auditoria',
        // El registro es evidencia de lo que hizo cada cuenta: lo revisa
        // quien gestiona las cuentas (RB-17, ADR-109).
        soloAdministrador: true,
      },
      {
        clave: 'parametros',
        nombre: 'Parámetros',
        icono: 'ajustes',
        requisito: 'RF-13',
        ruta: '/parametros',
        // Reglas del sistema (hoy, el umbral de inasistencias) que ajusta
        // quien administra (ADR-112).
        administracion: true,
      },
      {
        clave: 'ventas',
        nombre: 'Ventas',
        icono: 'pagos',
        requisito: 'RF-27',
        ruta: '/ventas',
      },
      {
        clave: 'pagos',
        nombre: 'Pagos',
        icono: 'pagos',
        requisito: 'RF-17',
        // Se cobran en el detalle de la cita (atencion o anticipo, ADR-114)
        // y con la venta (ADR-105); Caja solo consulta.
        insignia: 'en la cita',
        nota: 'Se cobran en la cita y en la venta; Caja consulta',
      },
      {
        clave: 'caja',
        nombre: 'Caja',
        icono: 'caja',
        requisito: 'RF-18',
        ruta: '/caja',
        // Caja y Administracion (decision 14 del equipo, 2026-09-13).
        roles: ['CAJA', 'ADMINISTRADOR', 'JEFE_AREA'],
      },
      {
        clave: 'reportes',
        nombre: 'Reportes',
        icono: 'reportes',
        requisito: 'RF-19',
        ruta: '/reportes',
        // Caja y Administracion (decision 12 del equipo, 2026-09-13).
        roles: ['CAJA', 'ADMINISTRADOR', 'JEFE_AREA'],
      },
      {
        clave: 'sedes',
        nombre: 'Sedes',
        icono: 'sedes',
        requisito: 'RF-02',
        ruta: '/sedes',
        // Las gestiona el Administrador desde el 2026-09-13 (ADR-111): el
        // codigo de la sede forma el codigo de paciente (RB-14).
        administracion: true,
      },
    ],
  },
]

/**
 * Como se agrupan en la barra superior los modulos navegables, para que la
 * fila quepa. Cada menu se abre en un desplegable; si a un
 * rol solo le queda un modulo visible dentro, ese modulo va directo en la
 * barra, sin menu de un solo elemento. Un modulo con ruta que no figure aqui
 * tambien va directo (hoy, Pacientes y Citas y agenda).
 *
 * Solo ordena la barra: el cajon lateral sigue con GRUPOS_MODULOS.
 */
export const MENUS_BARRA = [
  {
    titulo: 'Caja y ventas',
    icono: 'caja',
    claves: ['ventas', 'caja', 'reportes'],
  },
  {
    titulo: 'Catálogo',
    icono: 'productos',
    claves: ['procedimientos', 'paquetes', 'productos', 'inventario'],
  },
  {
    titulo: 'Administración',
    icono: 'ajustes',
    claves: ['especialistas', 'usuarios', 'sedes', 'parametros', 'auditoria'],
  },
]
