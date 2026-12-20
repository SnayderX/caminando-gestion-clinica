import { useId } from 'react'
import { alternarId } from './datosUsuario.js'

/**
 * Nombre, roles y sedes de la cuenta, compartidos por el alta y la edicion
 * (CU-02).
 *
 * @param {{clave: string}} errores mensaje por campo invalido, indexado por clave
 */
export default function CamposUsuario({
  datos,
  alCambiar,
  roles,
  sedes,
  deshabilitado,
  errores = {},
}) {
  const idNombres = useId()
  const idApellidos = useId()

  function alternarRol(id) {
    alCambiar('idsRoles', alternarId(datos.idsRoles, id))
  }

  function alternarSede(id) {
    alCambiar('idsSedes', alternarId(datos.idsSedes, id))
  }

  return (
    <div className="usuarios__campos">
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

      <fieldset className="campo usuarios__campo--ancho">
        <legend className="campo__etiqueta">Roles</legend>
        <div className="usuarios__casillas">
          {roles.map((rol) => (
            <label key={rol.id} className="usuarios__casilla">
              <input
                type="checkbox"
                checked={datos.idsRoles.includes(rol.id)}
                disabled={deshabilitado}
                onChange={() => alternarRol(rol.id)}
              />
              {rol.nombre}
            </label>
          ))}
        </div>
        {errores.idsRoles && <p className="campo__error">{errores.idsRoles}</p>}
      </fieldset>

      <fieldset className="campo usuarios__campo--ancho">
        <legend className="campo__etiqueta">Sedes</legend>
        <div className="usuarios__casillas">
          {sedes.map((sede) => (
            <label key={sede.id} className="usuarios__casilla">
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
        <p className="campo__ayuda">
          El Administrador no necesita ninguna: accede a todas.
        </p>
      </fieldset>
    </div>
  )
}
