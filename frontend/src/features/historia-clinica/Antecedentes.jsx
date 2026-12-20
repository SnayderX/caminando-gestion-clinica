import { useId, useState } from 'react'
import Alerta from '../../shared/Alerta.jsx'
import { formatearFechaHora } from '../citas/citas.js'
import { actualizarAntecedentes } from './api.js'
import { describirError } from './errores.js'
import {
  alternarCodigo,
  antecedentesParaApi,
  calcularImc,
  datosDesdeAntecedentes,
  formatearMedida,
  hayAntecedentes,
} from './historia.js'

/**
 * Bloque de antecedentes de la historia (Fase 2, ADR-097; RF-24): listas
 * fijas de condiciones y alergias mas texto libre por bloque, y el peso y la
 * estatura actuales con su IMC calculado (ADR-126). Se ve siempre;
 * se edita en la misma tarjeta si el rol lo permite (Especialista,
 * Recepcion, Administracion — el backend lo exige de verdad).
 *
 * @param {object} catalogo listas fijas de `obtenerCatalogoHistoria`; puede
 *     venir nulo mientras carga, y entonces no se puede editar
 */
export default function Antecedentes({
  idPaciente,
  antecedentes,
  catalogo,
  token,
  puedeEditar,
  alGuardar,
}) {
  const [editando, setEditando] = useState(false)
  const [datos, setDatos] = useState(null)
  const [error, setError] = useState(null)
  const [enviando, setEnviando] = useState(false)
  const idCampo = useId()
  const imcEnFormulario = datos ? calcularImc(datos.peso, datos.estatura) : null

  function empezarAEditar() {
    setDatos(datosDesdeAntecedentes(antecedentes))
    setError(null)
    setEditando(true)
  }

  function cambiar(clave, valor) {
    setDatos((previos) => ({ ...previos, [clave]: valor }))
  }

  async function alEnviar(evento) {
    evento.preventDefault()
    setError(null)
    setEnviando(true)
    try {
      const guardados = await actualizarAntecedentes(
        idPaciente,
        antecedentesParaApi(datos),
        token
      )
      alGuardar(guardados)
      setEditando(false)
    } catch (causa) {
      setError(describirError(causa))
    } finally {
      setEnviando(false)
    }
  }

  return (
    <section className="tarjeta">
      <div className="historia__tarjeta-cabecera">
        <h2 className="tarjeta__titulo">Antecedentes</h2>
        {puedeEditar && !editando && (
          <button
            type="button"
            className="boton boton--secundario"
            disabled={!catalogo}
            onClick={empezarAEditar}
          >
            {hayAntecedentes(antecedentes) ? 'Editar' : 'Registrar'}
          </button>
        )}
      </div>

      {editando ? (
        <form className="historia__formulario" onSubmit={alEnviar} noValidate>
          {error && <Alerta titulo="No se pudo guardar" {...error} />}

          <fieldset className="campo historia__campo--ancho">
            <legend className="campo__etiqueta">Condiciones que condicionan el tratamiento</legend>
            <div className="casillas">
              {catalogo.condiciones.map((condicion) => (
                <label key={condicion.codigo} className="casilla">
                  <input
                    type="checkbox"
                    checked={datos.codigosCondiciones.includes(condicion.codigo)}
                    disabled={enviando}
                    onChange={() =>
                      cambiar(
                        'codigosCondiciones',
                        alternarCodigo(datos.codigosCondiciones, condicion.codigo)
                      )
                    }
                  />
                  {condicion.nombre}
                </label>
              ))}
            </div>
          </fieldset>

          <fieldset className="campo historia__campo--ancho">
            <legend className="campo__etiqueta">Alergias</legend>
            <div className="casillas">
              {catalogo.alergias.map((alergia) => (
                <label key={alergia.codigo} className="casilla">
                  <input
                    type="checkbox"
                    checked={datos.codigosAlergias.includes(alergia.codigo)}
                    disabled={enviando}
                    onChange={() =>
                      cambiar('codigosAlergias', alternarCodigo(datos.codigosAlergias, alergia.codigo))
                    }
                  />
                  {alergia.nombre}
                </label>
              ))}
            </div>
          </fieldset>

          <div className="historia__campos">
            <div className="campo">
              <label className="campo__etiqueta" htmlFor={`${idCampo}-peso`}>
                Peso (kg)
              </label>
              <input
                id={`${idCampo}-peso`}
                className="campo__control"
                type="text"
                inputMode="decimal"
                placeholder="65.5"
                value={datos.peso}
                disabled={enviando}
                onChange={(evento) => cambiar('peso', evento.target.value)}
              />
            </div>

            <div className="campo">
              <label className="campo__etiqueta" htmlFor={`${idCampo}-estatura`}>
                Estatura (m)
              </label>
              <input
                id={`${idCampo}-estatura`}
                className="campo__control"
                type="text"
                inputMode="decimal"
                placeholder="1.62"
                aria-describedby={`${idCampo}-imc`}
                value={datos.estatura}
                disabled={enviando}
                onChange={(evento) => cambiar('estatura', evento.target.value)}
              />
              <span id={`${idCampo}-imc`} className="campo__ayuda">
                {imcEnFormulario === null
                  ? 'El IMC se calcula con el peso y la estatura.'
                  : `IMC ${formatearMedida(imcEnFormulario, 1)}`}
              </span>
            </div>

            <div className="campo">
              <label className="campo__etiqueta" htmlFor={`${idCampo}-alergia-otra`}>
                Otra alergia
              </label>
              <input
                id={`${idCampo}-alergia-otra`}
                className="campo__control"
                type="text"
                maxLength={200}
                value={datos.alergiaOtra}
                disabled={enviando}
                onChange={(evento) => cambiar('alergiaOtra', evento.target.value)}
              />
            </div>

            <div className="campo historia__campo--ancho">
              <label className="campo__etiqueta" htmlFor={`${idCampo}-medicacion`}>
                Medicación actual
              </label>
              <textarea
                id={`${idCampo}-medicacion`}
                className="campo__control"
                maxLength={2000}
                value={datos.medicacionActual}
                disabled={enviando}
                onChange={(evento) => cambiar('medicacionActual', evento.target.value)}
              />
            </div>

            <div className="campo historia__campo--ancho">
              <label className="campo__etiqueta" htmlFor={`${idCampo}-otros`}>
                Antecedentes quirúrgicos y otros
              </label>
              <textarea
                id={`${idCampo}-otros`}
                className="campo__control"
                maxLength={2000}
                value={datos.antecedentesOtros}
                disabled={enviando}
                onChange={(evento) => cambiar('antecedentesOtros', evento.target.value)}
              />
            </div>

            <div className="campo historia__campo--ancho">
              <label className="campo__etiqueta" htmlFor={`${idCampo}-observaciones`}>
                Observaciones
              </label>
              <textarea
                id={`${idCampo}-observaciones`}
                className="campo__control"
                maxLength={2000}
                value={datos.observaciones}
                disabled={enviando}
                onChange={(evento) => cambiar('observaciones', evento.target.value)}
              />
            </div>
          </div>

          <div className="historia__acciones">
            <button
              type="button"
              className="boton boton--secundario"
              disabled={enviando}
              onClick={() => setEditando(false)}
            >
              Cancelar
            </button>
            <button aria-busy={enviando || undefined} type="submit" className="boton" disabled={enviando}>
              {enviando ? 'Guardando…' : 'Guardar antecedentes'}
            </button>
          </div>
        </form>
      ) : (
        <VistaAntecedentes antecedentes={antecedentes} />
      )}
    </section>
  )
}

function VistaAntecedentes({ antecedentes }) {
  if (!hayAntecedentes(antecedentes)) {
    return (
      <>
        <p className="historia__vacio">Sin antecedentes registrados.</p>
        <p className="historia__meta">Sin registrar todavía.</p>
      </>
    )
  }

  const alergias = [
    ...antecedentes.alergias.map((a) => a.nombre),
    ...(antecedentes.alergiaOtra ? [antecedentes.alergiaOtra] : []),
  ]
  const imc = calcularImc(antecedentes.peso, antecedentes.estatura)
  const textos = [
    ['Peso', antecedentes.peso != null && `${formatearMedida(antecedentes.peso, 1)} kg`],
    ['Estatura', antecedentes.estatura != null && `${formatearMedida(antecedentes.estatura, 2)} m`],
    ['IMC', imc !== null && formatearMedida(imc, 1)],
    ['Medicación actual', antecedentes.medicacionActual],
    ['Antecedentes quirúrgicos y otros', antecedentes.antecedentesOtros],
    ['Observaciones', antecedentes.observaciones],
  ].filter(([, valor]) => valor)

  return (
    <>
      {antecedentes.condiciones.length > 0 && (
        <div className="historia__chips">
          {antecedentes.condiciones.map((condicion) => (
            <span key={condicion.codigo} className="etiqueta etiqueta--aviso">
              {condicion.nombre}
            </span>
          ))}
        </div>
      )}
      {alergias.length > 0 && (
        <div className="historia__chips">
          {alergias.map((alergia) => (
            <span key={alergia} className="etiqueta etiqueta--error">
              Alergia: {alergia}
            </span>
          ))}
        </div>
      )}
      {textos.length > 0 && (
        <dl className="historia__datos">
          {textos.map(([etiqueta, valor]) => (
            <div key={etiqueta}>
              <dt>{etiqueta}</dt>
              <dd>{valor}</dd>
            </div>
          ))}
        </dl>
      )}
      <p className="historia__meta">
        Actualizado por {antecedentes.modificadoPor ?? '—'} ·{' '}
        {formatearFechaHora(antecedentes.modificadoEn)}
      </p>
    </>
  )
}
