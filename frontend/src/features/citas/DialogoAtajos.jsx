import { useEffect, useId, useRef } from 'react'
import { createPortal } from 'react-dom'
import Icono from '../../shared/Icono.jsx'
import { esAdministracion, esCaja, esRecepcion } from '../auth/roles.js'
import { useAuth } from '../auth/useAuth.js'

/**
 * Que hace cada rol en la agenda (pedido del 2026-12-16: personal nuevo en
 * el uso de sistemas). Describe lo que cada uno ya puede hacer en pantalla,
 * no anade permisos.
 */
const ROLES = [
  {
    clave: 'recepcion',
    nombre: 'Recepción',
    texto: 'Agenda las citas, llama para confirmarlas, pasa al paciente a consulta cuando entra y cobra al terminar.',
  },
  {
    clave: 'especialista',
    nombre: 'Especialista',
    texto: 'Ve solo sus citas. Al atender, abre la cita y registra la atención con los procedimientos que hizo.',
  },
  {
    clave: 'caja',
    nombre: 'Caja',
    texto: 'Consulta la agenda y los cobros de cada cita. No cambia citas.',
  },
  {
    clave: 'administracion',
    nombre: 'Administración',
    texto: 'Puede hacer todo lo de Recepción y revisar el trabajo de todos.',
  },
]

const PASOS_DE_UNA_CITA = [
  { nombre: 'Agendar', texto: '«Nueva cita», o «Agendar aquí» en una hora libre.' },
  { nombre: 'Confirmar', texto: 'Llamar al paciente y pulsar «Confirmar cita».' },
  { nombre: 'Pasar a consulta', texto: 'Cuando el paciente entra con el especialista.' },
  { nombre: 'Registrar la atención', texto: 'El especialista marca los procedimientos que hizo.' },
  { nombre: 'Cobrar', texto: 'En la misma cita, sección «Pago».' },
]

function rolDe(usuario) {
  if (usuario.roles.includes('ESPECIALISTA')) return 'especialista'
  if (esRecepcion(usuario)) return 'recepcion'
  if (esAdministracion(usuario)) return 'administracion'
  if (esCaja(usuario)) return 'caja'
  return null
}

/**
 * Ayuda de la agenda (2026-12-16): quien hace que, los pasos de una cita y,
 * al final, los atajos de {@link useAtajosAgenda}.
 */
export default function DialogoAtajos({ conNueva = false, alCerrar }) {
  const idTitulo = useId()
  const refCerrar = useRef(null)
  const { usuario } = useAuth()
  const miRol = rolDe(usuario)

  useEffect(() => {
    const anterior = document.activeElement
    // Sin desplazar: la ayuda es larga y se lee desde arriba (2026-12-16).
    refCerrar.current?.focus({ preventScroll: true })
    return () => anterior?.focus?.()
  }, [])

  const atajos = [
    { teclas: ['←'], texto: 'Día anterior' },
    { teclas: ['→'], texto: 'Día siguiente' },
    { teclas: ['H'], texto: 'Volver a hoy' },
    ...(conNueva ? [{ teclas: ['N'], texto: 'Nueva cita' }] : []),
    { teclas: ['?'], texto: 'Mostrar esta ayuda' },
    { teclas: ['Esc'], texto: 'Cerrar un panel o esta ayuda' },
  ]

  return createPortal(
    <div className="dialogo-fondo" onMouseDown={alCerrar}>
      <div
        className="dialogo dialogo--ayuda"
        role="dialog"
        aria-modal="true"
        aria-labelledby={idTitulo}
        onMouseDown={(evento) => evento.stopPropagation()}
        onKeyDown={(evento) => {
          // Un solo control: Tab no tiene adonde ir fuera del dialogo.
          if (evento.key === 'Escape' || evento.key === 'Tab') {
            evento.preventDefault()
            if (evento.key === 'Escape') alCerrar()
          }
        }}
      >
        <span className="dialogo__icono" aria-hidden="true">
          <Icono nombre="citas" tamano={22} />
        </span>
        <h2 className="dialogo__titulo" id={idTitulo}>
          Cómo se usa la agenda
        </h2>
        <div className="ayuda-agenda">
          <h3 className="ayuda-agenda__titulo">Qué hace cada uno</h3>
          <dl className="ayuda-agenda__roles">
            {ROLES.map((rol) => (
              <div
                key={rol.clave}
                className={`ayuda-agenda__rol${rol.clave === miRol ? ' ayuda-agenda__rol--tuyo' : ''}`}
              >
                <dt>
                  {rol.nombre}
                  {rol.clave === miRol && <span className="quien">Tú</span>}
                </dt>
                <dd>{rol.texto}</dd>
              </div>
            ))}
          </dl>
          <h3 className="ayuda-agenda__titulo">Los pasos de una cita</h3>
          <ol className="ayuda-agenda__pasos">
            {PASOS_DE_UNA_CITA.map((paso) => (
              <li key={paso.nombre}>
                <strong>{paso.nombre}:</strong> {paso.texto}
              </li>
            ))}
          </ol>
          <h3 className="ayuda-agenda__titulo">Atajos de teclado</h3>
        </div>
        <dl className="atajos">
          {atajos.map((atajo) => (
            <div key={atajo.texto} className="atajos__fila">
              <dt>
                {atajo.teclas.map((tecla) => (
                  <kbd key={tecla} className="atajos__tecla">
                    {tecla}
                  </kbd>
                ))}
              </dt>
              <dd>{atajo.texto}</dd>
            </div>
          ))}
        </dl>
        <div className="dialogo__acciones">
          <button ref={refCerrar} type="button" className="boton" onClick={alCerrar}>
            Entendido
          </button>
        </div>
      </div>
    </div>,
    document.body
  )
}
