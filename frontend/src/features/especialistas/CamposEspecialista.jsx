import { useId } from 'react'
import { alternarId } from './datosEspecialista.js'

/**
 * Nombre, sedes y especialidades del especialista, compartidos por el alta y
 * la edicion (CU-04).
 *
 * Las sedes son a la vez donde atiende (RB-05) y a las que accede su cuenta
 * (RB-04): el backend escribe las dos relaciones con esta unica lista
 * (ADR-094).
 *
 * @param {{clave: string}} errores mensaje por campo invalido, indexado por clave
 */
export default function CamposEspecialista({
  datos,
  alCambiar,
  sedes,
  especialidades,
  deshabilitado,
  errores = {},
}) {
  const idNombres = useId()
  const idApellidos = useId()

  function alternarSede(id) {
    alCambiar('idsSedes', alternarId(datos.idsSedes, id))
  }

  function alternarEspecialidad(id) {
    alCambiar('idsEspecialidades', alternarId(datos.idsEspecialidades, id))
  }

  return (
    <div className="especialistas__campos">
      <div className="campo">
        <label className="campo__etiqueta" htmlFor={idNombres}>
          Nombres
        </label>
        <input
          id={idNombres}
          className="campo__control"
          type="text"
          autoComplete="given-name"
          maxLength={100}
          value={datos.nombres}
          disabled={deshabilitado}
          aria-invalid={errores.nombres ? true : undefined}
          onChange={(evento) => alCambiar('nombres', evento.target.value)}
        />
        {errores.nombres && <p className="campo__error">{errores.nombres}</p>}
      </div>

      <div className="campo">
        <label className="campo__etiqueta" htmlFor={idApellidos}>
          Apellidos
        </label>
        <input
          id={idApellidos}
          className="campo__control"
          type="text"
          autoComplete="family-name"
          maxLength={100}
          value={datos.apellidos}
          disabled={deshabilitado}
          aria-invalid={errores.apellidos ? true : undefined}
          onChange={(evento) => alCambiar('apellidos', evento.target.value)}
        />
        {errores.apellidos && (
          <p className="campo__error">{errores.apellidos}</p>
        )}
      </div>

      <fieldset className="campo especialistas__campo--ancho">
        <legend className="campo__etiqueta">Sedes donde atiende</legend>
        <div className="especialistas__casillas">
          {sedes.map((sede) => (
            <label key={sede.id} className="especialistas__casilla">
              <input
                type="checkbox"
                checked={datos.idsSedes.includes(sede.id)}
                disabled={deshabilitado}
                onChange={() => alternarSede(sede.id)}
              />
              {sede.codigo} · {sede.nombre}
            </label>
          ))}
        </div>
        {errores.idsSedes ? (
          <p className="campo__error">{errores.idsSedes}</p>
        ) : (
          <p className="campo__ayuda">
            Solo se le pueden agendar citas en estas sedes. Su cuenta accede a
            las mismas.
          </p>
        )}
      </fieldset>

      <fieldset className="campo especialistas__campo--ancho">
        <legend className="campo__etiqueta">Especialidades</legend>
        <div className="especialistas__casillas">
          {especialidades.map((especialidad) => (
            <label key={especialidad.id} className="especialistas__casilla">
              <input
                type="checkbox"
                checked={datos.idsEspecialidades.includes(especialidad.id)}
                disabled={deshabilitado}
                onChange={() => alternarEspecialidad(especialidad.id)}
              />
              {especialidad.nombre}
            </label>
          ))}
        </div>
        <p className="campo__ayuda">Opcional. Se puede completar después.</p>
      </fieldset>
    </div>
  )
}
