import { TIPOS_DOCUMENTO, tipoDocumento } from './datosPaciente.js'

/**
 * Documento de identidad del paciente (decision del 2026-12-10): el tipo (DNI o
 * carnet de extranjeria) y el numero, juntos en un mismo campo. Lo comparten
 * el alta, la edicion y el alta rapida de Nueva cita.
 */
export default function CampoDocumento({
  id,
  tipo,
  numero,
  deshabilitado,
  error,
  alCambiar,
  alTeclear,
}) {
  const elegido = tipoDocumento(tipo)
  const idAviso = error ? `${id}-error` : `${id}-ayuda`
  return (
    <div className="campo">
      <label className="campo__etiqueta" htmlFor={id}>
        Documento
      </label>
      <div className="campo-documento">
        <select
          className="campo__control campo-documento__tipo"
          aria-label="Tipo de documento"
          value={elegido.valor}
          disabled={deshabilitado}
          onChange={(evento) => alCambiar('tipoDocumento', evento.target.value)}
        >
          {TIPOS_DOCUMENTO.map((uno) => (
            <option key={uno.valor} value={uno.valor} title={uno.etiqueta}>
              {uno.opcion ?? uno.etiqueta}
            </option>
          ))}
        </select>
        <input
          id={id}
          className="campo__control campo-documento__numero"
          type="text"
          autoComplete="off"
          inputMode={elegido.modo}
          maxLength={elegido.maxima}
          value={numero}
          disabled={deshabilitado}
          aria-invalid={error ? true : undefined}
          aria-describedby={idAviso}
          onChange={(evento) => alCambiar('dni', evento.target.value)}
          onKeyDown={alTeclear}
        />
      </div>
      {error ? (
        <p className="campo__error" id={`${id}-error`}>
          {error}
        </p>
      ) : (
        <p className="campo__ayuda" id={`${id}-ayuda`}>
          {elegido.ayuda}
        </p>
      )}
    </div>
  )
}
