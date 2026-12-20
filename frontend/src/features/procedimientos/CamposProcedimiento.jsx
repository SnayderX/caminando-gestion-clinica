import { useId } from 'react'
import SelectorInsumos from '../inventario/SelectorInsumos.jsx'

/**
 * Nombre, especialidad, duracion sugerida, precio de referencia e insumos
 * que consume (RB-28), compartidos por el alta y la edicion (CU-17).
 *
 * @param {Array} productos insumos activos del catalogo, para las filas de insumos
 * @param {{clave: string}} errores mensaje por campo invalido, indexado por clave
 */
export default function CamposProcedimiento({
  datos,
  alCambiar,
  especialidades,
  productos = [],
  deshabilitado,
  errores = {},
}) {
  const idCampo = useId()

  return (
    <div className="procedimientos__campos">
      <div className="campo procedimientos__campo--ancho">
        <label className="campo__etiqueta" htmlFor={`${idCampo}-nombre`}>
          Nombre
        </label>
        <input
          id={`${idCampo}-nombre`}
          className="campo__control"
          type="text"
          maxLength={120}
          value={datos.nombre}
          disabled={deshabilitado}
          aria-invalid={errores.nombre ? true : undefined}
          onChange={(evento) => alCambiar('nombre', evento.target.value)}
        />
        {errores.nombre && <p className="campo__error">{errores.nombre}</p>}
      </div>

      {/* Varias especialidades (reunion del 2026-09-04, cambia RB-27): laser, ozono o
          curaciones los hacen podologos y tecnicas en enfermeria, con un solo precio. */}
      <fieldset className="campo procedimientos__campo--ancho">
        <legend className="campo__etiqueta">Especialidades</legend>
        <div className="casillas" aria-invalid={errores.idsEspecialidades ? true : undefined}>
          {especialidades.map((especialidad) => (
            <label key={especialidad.id} className="casilla">
              <input
                type="checkbox"
                checked={datos.idsEspecialidades.includes(especialidad.id)}
                disabled={deshabilitado}
                onChange={() =>
                  alCambiar(
                    'idsEspecialidades',
                    datos.idsEspecialidades.includes(especialidad.id)
                      ? datos.idsEspecialidades.filter((id) => id !== especialidad.id)
                      : [...datos.idsEspecialidades, especialidad.id]
                  )
                }
              />
              {especialidad.nombre}
            </label>
          ))}
        </div>
        {errores.idsEspecialidades ? (
          <p className="campo__error">{errores.idsEspecialidades}</p>
        ) : (
          <p className="campo__ayuda">
            Al menos una. La atención ofrece el procedimiento a los especialistas de cualquiera de ellas.
          </p>
        )}
      </fieldset>

      <div className="campo">
        <label className="campo__etiqueta" htmlFor={`${idCampo}-duracion`}>
          Duración sugerida (minutos)
        </label>
        <input
          id={`${idCampo}-duracion`}
          className="campo__control"
          type="number"
          min={1}
          step={5}
          value={datos.duracionSugeridaMinutos}
          disabled={deshabilitado}
          aria-invalid={errores.duracionSugeridaMinutos ? true : undefined}
          onChange={(evento) => alCambiar('duracionSugeridaMinutos', evento.target.value)}
        />
        {errores.duracionSugeridaMinutos ? (
          <p className="campo__error">{errores.duracionSugeridaMinutos}</p>
        ) : (
          <p className="campo__ayuda">Opcional. Se propone al agendar la cita; siempre se puede cambiar.</p>
        )}
      </div>

      <div className="campo">
        <label className="campo__etiqueta" htmlFor={`${idCampo}-precio`}>
          Precio de referencia (S/)
        </label>
        <input
          id={`${idCampo}-precio`}
          className="campo__control"
          type="number"
          min={0}
          step="0.01"
          value={datos.precioReferencia}
          disabled={deshabilitado}
          aria-invalid={errores.precioReferencia ? true : undefined}
          onChange={(evento) => alCambiar('precioReferencia', evento.target.value)}
        />
        {errores.precioReferencia ? (
          <p className="campo__error">{errores.precioReferencia}</p>
        ) : (
          <p className="campo__ayuda">Opcional. Único para todas las sedes.</p>
        )}
      </div>

      <fieldset className="campo procedimientos__campo--ancho">
        <legend className="campo__etiqueta">Insumos que consume</legend>
        <SelectorInsumos
          insumos={datos.insumos ?? []}
          productos={productos}
          deshabilitado={deshabilitado}
          ayuda="Sin insumos. La atención los propone al elegir este procedimiento; añade los que consume."
          alCambiar={(insumos) => alCambiar('insumos', insumos)}
        />
        {errores.insumos && <p className="campo__error">{errores.insumos}</p>}
      </fieldset>
    </div>
  )
}
