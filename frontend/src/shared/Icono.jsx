/**
 * Iconos SVG en linea, trazo uniforme de 1.6 y rejilla de 24.
 *
 * Son decorativos salvo que se pase `titulo`: en ese caso el icono se anuncia
 * a los lectores de pantalla.
 */

const TRAZOS = {
  inicio: 'M4 11 12 4l8 7M6 9.6V20h12V9.6M10 20v-5h4v5',
  pacientes:
    'M12 11a3.5 3.5 0 1 0 0-7 3.5 3.5 0 0 0 0 7ZM5 20c0-3.4 3.1-5.5 7-5.5s7 2.1 7 5.5',
  citas: 'M5 6h14v14H5zM5 10h14M9 4v4M15 4v4M9 14h2',
  atenciones: 'M12 5.5v13M5.5 12h13',
  historia: 'M7 4h7l4 4v12H7zM14 4v4h4M10 13h5M10 16h5',
  documentos:
    'M8 3h6l4 4v10a2 2 0 0 1-2 2h-8a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2ZM14 3v4h4',
  recetas: 'M6 4h6a3 3 0 0 1 0 6H6zM6 10v10M12 13l6 7M18 13l-6 7',
  fisioterapia: 'M3 12h3.5l2.5-6 3 12 2.5-8 1.5 2H21',
  productos: 'M4 8l8-4 8 4v9l-8 4-8-4zM4 8l8 4 8-4M12 12v9',
  inventario: 'M5 4h14v16H5zM9 4v3h6V4M8 11h8M8 15h5',
  procedimientos: 'M5 5h14v4H5zM7 9v11h10V9M10 13h4M10 16h4',
  especialistas:
    'M9 4v4a3 3 0 0 0 6 0V4M12 11v4a4 4 0 0 0 8 0v-1M18 12a1.6 1.6 0 1 0 0 3.2 1.6 1.6 0 0 0 0-3.2Z',
  usuarios:
    'M9 11a3 3 0 1 0 0-6 3 3 0 0 0 0 6ZM3 20c0-3.1 2.7-5 6-5s6 1.9 6 5M16 5.3a3 3 0 0 1 0 5.4M18 15.2c1.9.6 3 1.9 3 4.8',
  pagos: 'M3 8h18v10H3zM3 12h18M6.5 15.5h3',
  caja: 'M4 7h16v13H4zM4 7l2-3h12l2 3M10 11h4',
  reportes: 'M5 20V9M12 20V4M19 20v-7M3 20h18',
  sedes: 'M4 20V9.5L12 4l8 5.5V20M9.5 20v-6h5v6',
  salir:
    'M14 6V5a1 1 0 0 0-1-1H6a1 1 0 0 0-1 1v14a1 1 0 0 0 1 1h7a1 1 0 0 0 1-1v-1M10 12h10M17 9l3 3-3 3',
  menu: 'M4 7h16M4 12h16M4 17h16',
  buscar: 'M11 18a7 7 0 1 0 0-14 7 7 0 0 0 0 14ZM16.2 16.2 21 21',
  mas: 'M12 5v14M5 12h14',
  antes: 'M15 5l-7 7 7 7',
  despues: 'M9 5l7 7-7 7',
  desplegar: 'M6 9l6 6 6-6',
  flecha: 'M9 5l7 7-7 7',
  cerrar: 'M6 6l12 12M18 6 6 18',
  alerta: 'M12 4.5 21 19.5H3zM12 10v4M12 17h.01',
  verificado: 'M5 13l4 4L19 7',
  nuevo: 'M12 3.5l2 6.5 6.5 2-6.5 2-2 6.5-2-6.5-6.5-2 6.5-2z',
  usuario: 'M12 12a4 4 0 1 0 0-8 4 4 0 0 0 0 8ZM4.5 20a7.5 7.5 0 0 1 15 0',
  ojo: 'M2.5 12s3.5-6.5 9.5-6.5 9.5 6.5 9.5 6.5-3.5 6.5-9.5 6.5S2.5 12 2.5 12ZM12 14.8a2.8 2.8 0 1 0 0-5.6 2.8 2.8 0 0 0 0 5.6Z',
  'ojo-oculto':
    'M3 3l18 18M10.6 5.6c.5-.1.9-.1 1.4-.1 6 0 9.5 6.5 9.5 6.5a17 17 0 0 1-3.2 4M6.6 6.6A16.6 16.6 0 0 0 2.5 12s3.5 6.5 9.5 6.5c2 0 3.8-.6 5.4-1.6M9.9 9.9a2.8 2.8 0 0 0 4.2 4.2',
  reloj: 'M4 12a8 8 0 1 0 16 0a8 8 0 1 0-16 0M12 8v4l3 2',
  descargar: 'M12 4v10M8 10l4 4 4-4M5 18h14',
  candado: 'M7 10V8a5 5 0 0 1 10 0v2M5.5 10h13v9.5h-13zM12 14v2',
  sede: 'M12 21s7-5.5 7-11a7 7 0 1 0-14 0c0 5.5 7 11 7 11ZM12 12.5a2.5 2.5 0 1 0 0-5 2.5 2.5 0 0 0 0 5Z',
  // Tres deslizadores: reglas que se ajustan sin tocar el codigo.
  ajustes: 'M4 7h9M17 7h3M4 12h3M11 12h9M4 17h11M19 17h1M13 5v4M7 10v4M15 15v4',
  // Calendario con una flecha hacia adelante: mover la cita a otro momento.
  reprogramar: 'M5 6h14v14H5zM5 10h14M9 4v4M15 4v4M9 16h5M12.5 14l2 2-2 2',
  telefono:
    'M6.5 4h3l1.5 4-2 1.3a10 10 0 0 0 5.7 5.7L16 13l4 1.5v3a2 2 0 0 1-2 2A15 15 0 0 1 4.5 6a2 2 0 0 1 2-2Z',
  // Globo de conversacion: escribir al paciente por mensaje.
  mensaje: 'M4 5h16v11H9l-5 4zM8 9.5h8M8 12.5h5',
  copiar: 'M9 9h10v11H9zM5 15V4h10',
  // Tarjeta de identidad: el DNI.
  identidad:
    'M3 6h18v12H3zM7 10.5a1.8 1.8 0 1 0 3.6 0 1.8 1.8 0 0 0-3.6 0M6 15.5c.6-1.4 1.8-2 2.8-2s2.2.6 2.8 2M14 10h4M14 13h3',
  // Torta con una vela: la edad.
  edad: 'M5 20v-7h14v7M4 20h16M8 13v-2M12 13v-2M16 13v-2M12 8.5c-1 0-1.5-.8-1.5-1.5S12 4 12 4s1.5 2.3 1.5 3-.5 1.5-1.5 1.5Z',
  efectivo:
    'M3 7h18v10H3zM12 9.5a2.5 2.5 0 1 0 0 5 2.5 2.5 0 0 0 0-5ZM6.5 10v4M17.5 10v4',
  movil: 'M8 3h8a1 1 0 0 1 1 1v16a1 1 0 0 1-1 1H8a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1ZM11 18h2',
  transferencia: 'M4 8.5h15l-3.5-3.5M20 15.5H5l3.5 3.5',
  tarjeta: 'M3 6h18v12H3zM3 10h18M6.5 14.5h4',
  sol: 'M12 8a4 4 0 1 0 0 8 4 4 0 0 0 0-8ZM12 2.5v2M12 19.5v2M4.6 4.6 6 6M18 18l1.4 1.4M2.5 12h2M19.5 12h2M4.6 19.4 6 18M18 6l1.4-1.4',
  luna: 'M20 14.5A8 8 0 0 1 9.5 4a8 8 0 1 0 10.5 10.5Z',
  teclado: 'M3 6.5h18v11H3zM7 10h.01M10.5 10h.01M14 10h.01M17.5 10h.01M8 14h8',
  // Signo de pregunta en un circulo: la ayuda de una pantalla.
  ayuda: 'M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18ZM9.6 9.4a2.5 2.5 0 1 1 3.6 2.3c-.7.4-1.2 1-1.2 1.8v.5M12 17h.01',
  // Dos flechas hacia las esquinas: abrir en la pagina completa.
  expandir: 'M14 4h6v6M20 4l-7 7M10 20H4v-6M4 20l7-7',
  // Dos pisadas, como el logo: el paciente pidio a este especialista.
  pies:
    'M7.7 21.8C5.6 21.8 4.6 20.5 4.7 19.0C4.8 17.7 5.6 16.9 5.3 15.5C5.1 14.2 4.0 13.4 4.1 11.8C4.2 10.2 5.7 9.2 7.4 9.3C9.2 9.4 10.1 10.7 9.9 12.4C9.6 14.2 8.6 15.2 8.8 16.8C9.0 18.1 9.8 18.8 9.6 20.0C9.5 21.1 8.7 21.8 7.7 21.8ZM8.6 6.6h.01M6.3 6.3h.01M4.3 7.3h.01M16.3 19.8C18.4 19.8 19.4 18.5 19.3 17.0C19.2 15.7 18.4 14.9 18.7 13.5C18.9 12.2 20.0 11.4 19.9 9.8C19.8 8.2 18.3 7.2 16.6 7.3C14.8 7.4 13.9 8.7 14.1 10.4C14.4 12.2 15.4 13.2 15.2 14.8C15.0 16.1 14.2 16.8 14.4 18.0C14.5 19.1 15.3 19.8 16.3 19.8ZM15.4 4.6h.01M17.7 4.3h.01M19.7 5.3h.01',
}

export default function Icono({ nombre, titulo, tamano = 20, className }) {
  const trazo = TRAZOS[nombre]
  if (!trazo) return null

  return (
    <svg
      className={className}
      width={tamano}
      height={tamano}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.6"
      strokeLinecap="round"
      strokeLinejoin="round"
      role={titulo ? 'img' : 'presentation'}
      aria-hidden={titulo ? undefined : true}
      aria-label={titulo}
    >
      <path d={trazo} />
    </svg>
  )
}
