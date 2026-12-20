import { useId } from 'react'
import CampoDocumento from './CampoDocumento.jsx'
import { CAMPOS } from './datosPaciente.js'

/**
 * Datos personales del paciente, compartidos por el alta y la edicion.
 *
 * Ninguno se marca como obligatorio porque todos son opcionales (ADR-068). Lo
 * que si se senala es el formato esperado y el error de cada campo cuando lo
 * escrito no encaja (ADR-072).
 *
 * `especialistas` alimenta el selector de especialista preferido (reunion del
 * 2026-09-04): opcional y solo informativo. Se ofrecen los activos; si el
 * paciente ya tenia uno inactivo, se conserva en la lista para no perderlo al
 * guardar otra cosa.
 *
 * @param {{clave: string}} errores mensaje por campo invalido, indexado por clave
 */
export default function CamposPaciente({
  datos,
  alCambiar,
  deshabilitado,
  errores = {},
  especialistas = [],
}) {
  const prefijo = useId()
  const idPreferido = `${prefijo}-idEspecialistaPreferido`
  const elegibles = especialistas.filter(
    (uno) => uno.activo || String(uno.id) === datos.idEspecialistaPreferido
  )

  return (
    <div className="pacientes__campos">
      <div className="campo">
        <label className="campo__etiqueta" htmlFor={idPreferido}>
          Especialista preferido
        </label>
        <select
          id={idPreferido}
          className="campo__control"
          value={datos.idEspecialistaPreferido}
          disabled={deshabilitado}
          aria-describedby={`${idPreferido}-ayuda`}
          onChange={(evento) => alCambiar('idEspecialistaPreferido', evento.target.value)}
        >
          <option value="">Sin preferencia</option>
          {elegibles.map((uno) => (
            <option key={uno.id} value={uno.id}>
              {uno.nombre}
            </option>
          ))}
        </select>
        <p className="campo__ayuda" id={`${idPreferido}-ayuda`}>
          Solo informa: la nueva cita no lo preselecciona.
        </p>
      </div>
      {CAMPOS.map((campo) => {
        const id = `${prefijo}-${campo.clave}`
        const error = errores[campo.clave]
        const idAviso = error
          ? `${id}-error`
          : campo.ayuda
            ? `${id}-ayuda`
            : undefined

        if (campo.documento) {
          return (
            <CampoDocumento
              key={campo.clave}
              id={id}
              tipo={datos.tipoDocumento}
              numero={datos.dni}
              deshabilitado={deshabilitado}
              error={error}
              alCambiar={alCambiar}
            />
          )
        }

        return (
          <div
            key={campo.clave}
            className={`campo ${campo.ancho ? 'pacientes__campo--ancho' : ''}`}
          >
            <label className="campo__etiqueta" htmlFor={id}>
              {campo.etiqueta}
            </label>
            <input
              id={id}
              className="campo__control"
              type={campo.tipo}
              autoComplete={campo.auto}
              inputMode={campo.modo}
              maxLength={campo.maxima}
              value={datos[campo.clave]}
              disabled={deshabilitado}
              aria-invalid={error ? true : undefined}
              aria-describedby={idAviso}
              onChange={(evento) => alCambiar(campo.clave, evento.target.value)}
            />
            {error ? (
              <p className="campo__error" id={`${id}-error`}>
                {error}
              </p>
            ) : (
              campo.ayuda && (
                <p className="campo__ayuda" id={`${id}-ayuda`}>
                  {campo.ayuda}
                </p>
              )
            )}
          </div>
        )
      })}
    </div>
  )
}
