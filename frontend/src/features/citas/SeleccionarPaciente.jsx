import { useEffect, useState } from 'react'
import { formatearCelular } from '../../lib/texto.js'
import { useConsulta } from '../../lib/useConsulta.js'
import EtiquetaNuevo from '../../shared/EtiquetaNuevo.jsx'
import Icono from '../../shared/Icono.jsx'
import { buscarPacientes } from '../pacientes/api.js'
import AltaRapidaPaciente from './AltaRapidaPaciente.jsx'
import { inicialesDe, nombrePaciente } from './citas.js'
import { tonoAvatar } from '../../lib/avatar.js'
import { documentoDe } from '../pacientes/datosPaciente.js'

/**
 * Buscador de paciente para asignarlo a una cita. Sin seleccion, la cita
 * queda Disponible; con seleccion, queda Pendiente directamente.
 *
 * Busca al escribir, con una pausa (igual que el listado de Pacientes): un
 * boton "Buscar" obligaba a un clic por consulta.
 *
 * Si el paciente aun no existe, se registra aqui mismo con el alta rapida
 * (ADR-120) en la sede de la cita, y queda elegido. Solo lo ofrece la nueva
 * cita (`permitirAlta`); sin sede elegida queda deshabilitado, porque la sede
 * forma el codigo del paciente y no se puede cambiar despues.
 */
export default function SeleccionarPaciente({
  token,
  paciente,
  alElegir,
  permitirAlta = false,
  idSede,
  refAlta,
  alCambiarAlta,
}) {
  const [texto, setTexto] = useState('')
  const [busqueda, setBusqueda] = useState('')
  const [registrando, setRegistrandoLocal] = useState(false)
  function setRegistrando(abierta) {
    setRegistrandoLocal(abierta)
    alCambiarAlta?.(abierta)
  }

  useEffect(() => {
    const espera = setTimeout(() => setBusqueda(texto.trim()), 350)
    return () => clearTimeout(espera)
  }, [texto])

  // Sin busqueda no se consulta ni se muestra nada. Un fallo tampoco se
  // muestra: el buscador es auxiliar y basta con que no haya resultados.
  const { datos: resultadosVisibles } = useConsulta(
    (senal) =>
      buscarPacientes({ busqueda, tamano: 5 }, token, senal).then(
        (pagina) => pagina.contenido
      ),
    [busqueda, token],
    { activa: Boolean(busqueda) }
  )

  if (registrando && !paciente) {
    return (
      <AltaRapidaPaciente
        token={token}
        idSede={idSede}
        textoBuscado={texto}
        refAlta={refAlta}
        alRegistrar={(creado) => {
          setRegistrando(false)
          setTexto('')
          alElegir(creado)
        }}
        alCancelar={() => setRegistrando(false)}
      />
    )
  }

  if (paciente) {
    return (
      <div className="citas__paciente-elegido">
        <span
          className={`avatar avatar--sm ${tonoAvatar(nombrePaciente(paciente))}`}
          aria-hidden="true"
        >
          {inicialesDe(nombrePaciente(paciente))}
        </span>
        <p className="citas__paciente-elegido-datos">
          <strong className="citas__paciente-elegido-nombre">
            {nombrePaciente(paciente)}
            {paciente.nuevo && <EtiquetaNuevo texto="Paciente nuevo" />}
          </strong>
          <span className="citas__paciente-elegido-codigo">
            {paciente.codigo}
            {documentoDe(paciente) ? ` · ${documentoDe(paciente)}` : ''}
          </span>
        </p>
        <Icono nombre="verificado" className="citas__paciente-elegido-check" tamano={20} />
        <button
          type="button"
          className="boton boton--secundario"
          onClick={() => alElegir(null)}
        >
          Quitar
        </button>
      </div>
    )
  }

  return (
    <div className="citas__buscador-paciente">
      <label className="solo-lectores" htmlFor="buscador-paciente">
        Buscar paciente
      </label>
      <span className="buscador">
        <Icono nombre="buscar" className="buscador__icono" tamano={18} />
        <input
          id="buscador-paciente"
          className="buscador__control"
          type="search"
          placeholder="Buscar por código, DNI, nombre o celular"
          value={texto}
          onChange={(evento) => setTexto(evento.target.value)}
        />
      </span>

      {resultadosVisibles !== null && (
        <ul className="citas__resultados-paciente">
          {resultadosVisibles.length === 0 && (
            <li className="citas__vacio">Sin resultados.</li>
          )}
          {resultadosVisibles.map((candidato) => (
            <li key={candidato.id}>
              <button type="button" onClick={() => alElegir(candidato)}>
                {[candidato.nombres, candidato.apellidos]
                  .filter(Boolean)
                  .join(' ') || candidato.codigo}{' '}
                {candidato.nuevo && <EtiquetaNuevo />}{' '}
                <span className="etiqueta">
                  {candidato.codigo}
                  {documentoDe(candidato) ? ` · ${documentoDe(candidato)}` : ''}
                  {candidato.celular ? ` · ${formatearCelular(candidato.celular)}` : ''}
                </span>
              </button>
            </li>
          ))}
        </ul>
      )}

      {permitirAlta && (
        <>
          <button
            type="button"
            className="boton boton--secundario citas__nuevo-paciente"
        disabled={!idSede}
        aria-describedby={idSede ? undefined : 'nuevo-paciente-sin-sede'}
        onClick={() => setRegistrando(true)}
          >
            <Icono nombre="mas" tamano={16} />
            Registrar paciente nuevo
          </button>
          {!idSede && (
            <p className="campo__ayuda" id="nuevo-paciente-sin-sede">
              Elige primero la sede de la cita: el paciente queda registrado en ella.
            </p>
          )}
        </>
      )}
    </div>
  )
}
