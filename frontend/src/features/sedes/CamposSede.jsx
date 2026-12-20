import { useId } from 'react'
import { MAX_DIRECCION, MAX_NOMBRE, MAX_TELEFONO } from './datosSede.js'

/**
 * Nombre, direccion y telefono de la sede, compartidos por el alta y la
 * edicion (CU-03). Direccion y telefono salen en los membretes de recetas,
 * cierres y reportes cuando existen.
 *
 * @param {{clave: string}} errores mensaje por campo invalido, indexado por clave
 */
export default function CamposSede({
  datos,
  alCambiar,
  deshabilitado,
  errores = {},
}) {
  const idNombre = useId()
  const idDireccion = useId()
  const idTelefono = useId()

  return (
    <div className="sedes__campos">
      <div className="campo sedes__campo--ancho">
        <label className="campo__etiqueta" htmlFor={idNombre}>
          Nombre
        </label>
        <input
          id={idNombre}
          className="campo__control"
          type="text"
          autoComplete="organization"
          maxLength={MAX_NOMBRE}
          value={datos.nombre}
          disabled={deshabilitado}
          aria-invalid={errores.nombre ? true : undefined}
          onChange={(evento) => alCambiar('nombre', evento.target.value)}
        />
        {errores.nombre && <p className="campo__error">{errores.nombre}</p>}
      </div>

      <div className="campo sedes__campo--ancho">
        <label className="campo__etiqueta" htmlFor={idDireccion}>
          Dirección
        </label>
        <input
          id={idDireccion}
          className="campo__control"
          type="text"
          autoComplete="street-address"
          maxLength={MAX_DIRECCION}
          value={datos.direccion}
          disabled={deshabilitado}
          aria-invalid={errores.direccion ? true : undefined}
          onChange={(evento) => alCambiar('direccion', evento.target.value)}
        />
        {errores.direccion ? (
          <p className="campo__error">{errores.direccion}</p>
        ) : (
          <p className="campo__ayuda">
            Opcional. Sale en el membrete de recetas y reportes.
          </p>
        )}
      </div>

      <div className="campo">
        <label className="campo__etiqueta" htmlFor={idTelefono}>
          Teléfono
        </label>
        <input
          id={idTelefono}
          className="campo__control"
          type="tel"
          autoComplete="tel"
          maxLength={MAX_TELEFONO}
          value={datos.telefono}
          disabled={deshabilitado}
          aria-invalid={errores.telefono ? true : undefined}
          onChange={(evento) => alCambiar('telefono', evento.target.value)}
        />
        {errores.telefono ? (
          <p className="campo__error">{errores.telefono}</p>
        ) : (
          <p className="campo__ayuda">Opcional.</p>
        )}
      </div>
    </div>
  )
}
