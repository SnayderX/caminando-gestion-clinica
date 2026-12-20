import { useEffect, useId, useMemo, useRef, useState } from 'react'
import { createPortal } from 'react-dom'
import { useNavigate } from 'react-router-dom'
import { tonoAvatar } from '../../lib/avatar.js'
import Icono from '../../shared/Icono.jsx'
import {
  moduloVisible,
  puedeGestionarCitas,
  puedeGestionarPacientes,
} from '../../features/auth/roles.js'
import { useAuth } from '../../features/auth/useAuth.js'
import { buscarPacientes } from '../../features/pacientes/api.js'
import { GRUPOS_MODULOS } from './modulos.js'
import { documentoDe } from '../../features/pacientes/datosPaciente.js'

/** Espera tras la ultima tecla antes de buscar pacientes: no se consulta letra a letra. */
const ESPERA_BUSQUEDA = 250
/** Con menos letras la busqueda de pacientes devolveria media clinica. */
const MINIMO_BUSQUEDA = 2
const MAXIMO_PACIENTES = 6

/** Sin tildes ni mayusculas: «clinica» encuentra «Clínica». */
function normalizar(texto) {
  return texto.normalize('NFD').replace(/[̀-ͯ]/g, '').toLowerCase().trim()
}

function nombreDe(paciente) {
  return (
    [paciente.nombres, paciente.apellidos].filter(Boolean).join(' ') ||
    paciente.codigo
  )
}

function iniciales(texto) {
  return texto
    .split(/\s+/)
    .slice(0, 2)
    .map((parte) => parte[0] ?? '')
    .join('')
    .toUpperCase()
}

/**
 * Buscador global (Ctrl+K o Cmd+K): pacientes por nombre, codigo, DNI o
 * celular, las pantallas que el rol puede abrir y las acciones mas usadas.
 *
 * Es un combobox dentro de un dialogo modal: las flechas recorren los
 * resultados, Enter abre el elegido y Escape cierra. Solo ofrece lo que la
 * navegacion ya ofrece a ese rol; el backend sigue siendo quien autoriza.
 */
export default function PaletaComandos({ abierta, alCerrar }) {
  if (!abierta) return null
  return <Paleta alCerrar={alCerrar} />
}

function Paleta({ alCerrar }) {
  const { usuario, token } = useAuth()
  const navegar = useNavigate()
  const idLista = useId()
  const refEntrada = useRef(null)
  const [texto, setTexto] = useState('')
  const [activo, setActivo] = useState(0)
  // Resultado de pacientes junto a la busqueda que lo pidio: uno viejo no se muestra.
  const [pacientes, setPacientes] = useState({
    consulta: '',
    lista: [],
    error: false,
  })

  const consulta = normalizar(texto)
  const buscaPacientes = consulta.length >= MINIMO_BUSQUEDA

  useEffect(() => {
    const anterior = document.activeElement
    refEntrada.current?.focus()
    return () => anterior?.focus?.()
  }, [])

  useEffect(() => {
    if (!buscaPacientes) return undefined
    const control = new AbortController()
    const temporizador = setTimeout(() => {
      buscarPacientes(
        { busqueda: texto.trim(), tamano: MAXIMO_PACIENTES },
        token,
        control.signal
      )
        .then((pagina) =>
          setPacientes({
            consulta,
            lista: pagina?.contenido ?? [],
            error: false,
          })
        )
        .catch((causa) => {
          if (causa?.name !== 'AbortError')
            setPacientes({ consulta, lista: [], error: true })
        })
    }, ESPERA_BUSQUEDA)
    return () => {
      clearTimeout(temporizador)
      control.abort()
    }
  }, [buscaPacientes, consulta, texto, token])

  const pantallas = useMemo(
    () =>
      GRUPOS_MODULOS.flatMap((grupo) => grupo.modulos)
        .filter((modulo) => modulo.ruta && moduloVisible(modulo, usuario))
        .map((modulo) => ({
          id: `pantalla-${modulo.clave}`,
          grupo: 'Ir a',
          icono: modulo.icono,
          titulo: modulo.nombre,
          ruta: modulo.ruta,
        })),
    [usuario]
  )

  const acciones = useMemo(
    () =>
      [
        puedeGestionarCitas(usuario) && {
          id: 'accion-cita',
          grupo: 'Acciones',
          icono: 'mas',
          titulo: 'Nueva cita',
          detalle: 'Agendar con paciente, especialista y hora',
          ruta: '/citas/nueva',
        },
        puedeGestionarPacientes(usuario) && {
          id: 'accion-paciente',
          grupo: 'Acciones',
          icono: 'pacientes',
          titulo: 'Registrar paciente',
          detalle: 'Alta con código por sede',
          ruta: '/pacientes/nuevo',
        },
        {
          id: 'accion-contrasena',
          grupo: 'Acciones',
          icono: 'candado',
          titulo: 'Cambiar mi contraseña',
          ruta: '/cuenta/contrasena',
        },
      ].filter(Boolean),
    [usuario]
  )

  const coincide = (opcion) =>
    !consulta ||
    normalizar(`${opcion.titulo} ${opcion.detalle ?? ''}`).includes(consulta)

  const pacientesVigentes =
    buscaPacientes && pacientes.consulta === consulta ? pacientes : null
  const opciones = [
    ...(pacientesVigentes?.lista ?? []).map((paciente) => ({
      id: `paciente-${paciente.id}`,
      grupo: 'Pacientes',
      paciente,
      titulo: nombreDe(paciente),
      detalle: [
        paciente.codigo,
        documentoDe(paciente),
        paciente.celular,
      ]
        .filter(Boolean)
        .join(' · '),
      ruta: `/pacientes/${paciente.id}`,
    })),
    ...acciones.filter(coincide),
    ...pantallas.filter(coincide),
  ]
  const indiceActivo = Math.min(activo, Math.max(opciones.length - 1, 0))

  function abrir(opcion) {
    alCerrar()
    navegar(opcion.ruta)
  }

  function alTeclear(evento) {
    if (evento.key === 'Escape') {
      evento.preventDefault()
      alCerrar()
    } else if (evento.key === 'ArrowDown' || evento.key === 'ArrowUp') {
      evento.preventDefault()
      if (opciones.length === 0) return
      const paso = evento.key === 'ArrowDown' ? 1 : -1
      setActivo((indiceActivo + paso + opciones.length) % opciones.length)
    } else if (evento.key === 'Enter') {
      evento.preventDefault()
      if (opciones[indiceActivo]) abrir(opciones[indiceActivo])
    } else if (evento.key === 'Tab') {
      // El foco no sale del buscador: los resultados se recorren con flechas.
      evento.preventDefault()
    }
  }

  // El elegido con flechas siempre a la vista.
  useEffect(() => {
    document
      .getElementById(`${idLista}-${indiceActivo}`)
      ?.scrollIntoView?.({ block: 'nearest' })
  }, [idLista, indiceActivo])

  let estado = null
  if (buscaPacientes && !pacientesVigentes) estado = 'Buscando pacientes…'
  else if (pacientesVigentes?.error) estado = 'No se pudo buscar pacientes.'
  else if (opciones.length === 0)
    estado = `Nada coincide con «${texto.trim()}».`

  return createPortal(
    <div className="paleta-fondo" onMouseDown={alCerrar}>
      <div
        className="paleta"
        role="dialog"
        aria-modal="true"
        aria-label="Buscar en Caminando"
        onMouseDown={(evento) => evento.stopPropagation()}
      >
        <div className="paleta__barra">
          <Icono nombre="buscar" tamano={20} />
          <input
            ref={refEntrada}
            className="paleta__entrada"
            type="text"
            role="combobox"
            aria-expanded={opciones.length > 0}
            aria-controls={idLista}
            aria-autocomplete="list"
            aria-activedescendant={
              opciones.length > 0 ? `${idLista}-${indiceActivo}` : undefined
            }
            aria-label="Buscar paciente, pantalla o acción"
            placeholder="Busca un paciente por nombre, código, DNI o celular…"
            autoComplete="off"
            spellCheck="false"
            value={texto}
            onChange={(evento) => {
              setTexto(evento.target.value)
              setActivo(0)
            }}
            onKeyDown={alTeclear}
          />
          <kbd className="paleta__tecla">Esc</kbd>
        </div>

        <ul
          className="paleta__lista"
          id={idLista}
          role="listbox"
          aria-label="Resultados"
        >
          {opciones.map((opcion, indice) => {
            const primeraDelGrupo =
              indice === 0 || opciones[indice - 1].grupo !== opcion.grupo
            return (
              <li
                key={opcion.id}
                id={`${idLista}-${indice}`}
                role="option"
                aria-selected={indice === indiceActivo}
                className={`paleta__opcion${indice === indiceActivo ? ' paleta__opcion--activa' : ''}${
                  primeraDelGrupo ? ' paleta__opcion--primera' : ''
                }`}
                data-grupo={primeraDelGrupo ? opcion.grupo : undefined}
                onMouseMove={() => indice !== indiceActivo && setActivo(indice)}
                onClick={() => abrir(opcion)}
              >
                {opcion.paciente ? (
                  <span
                    className={`avatar avatar--sm ${tonoAvatar(opcion.titulo)}`}
                    aria-hidden="true"
                  >
                    {iniciales(opcion.titulo)}
                  </span>
                ) : (
                  <span className="paleta__icono" aria-hidden="true">
                    <Icono nombre={opcion.icono} tamano={18} />
                  </span>
                )}
                <span className="paleta__textos">
                  <span className="paleta__titulo">{opcion.titulo}</span>
                  {opcion.detalle && (
                    <span className="paleta__detalle">{opcion.detalle}</span>
                  )}
                </span>
                <span className="paleta__grupo">{opcion.grupo}</span>
              </li>
            )
          })}
        </ul>

        {estado && (
          <p className="paleta__estado" role="status">
            {estado}
          </p>
        )}

        <p className="paleta__pie" aria-hidden="true">
          <span>
            <kbd className="paleta__tecla">↑</kbd>{' '}
            <kbd className="paleta__tecla">↓</kbd> moverse
          </span>
          <span>
            <kbd className="paleta__tecla">Enter</kbd> abrir
          </span>
          <span>
            <kbd className="paleta__tecla">Esc</kbd> cerrar
          </span>
        </p>
      </div>
    </div>,
    document.body
  )
}
