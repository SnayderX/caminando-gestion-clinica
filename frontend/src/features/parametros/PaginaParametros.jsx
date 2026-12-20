import { useId, useState } from 'react'
import { useConsulta } from '../../lib/useConsulta.js'
import Alerta from '../../shared/Alerta.jsx'
import Icono from '../../shared/Icono.jsx'
import { esAdministrador } from '../auth/roles.js'
import { useAuth } from '../auth/useAuth.js'
import { formatearFechaHora } from '../citas/citas.js'
import { actualizarParametros, obtenerParametros } from './api.js'
import {
  DATOS_VACIOS,
  DIAS_CUOTA_MAXIMO,
  DIAS_CUOTA_MINIMO,
  MESES_MAXIMO,
  MESES_MINIMO,
  UMBRAL_MAXIMO,
  UMBRAL_MINIMO,
  datosDesdeParametros,
  datosParaApi,
  sinElCampo,
  validarDatosParametros,
} from './datosParametros.js'
import { describirError } from './errores.js'
import './parametros.css'

/**
 * Parámetros del sistema (RF-13, ADR-112): el umbral de inasistencias
 * recurrentes que dispara el aviso en la Agenda, en Inicio, al elegir
 * paciente en nueva cita y en la cabecera de la ficha.
 *
 * Llegan el Administrador y el Jefe de área (la ruta va bajo
 * `SoloAdministracion`); el Jefe de área solo la consulta, porque la regla es
 * de todas las sedes (ADR-123). El backend lo exige de verdad. Se guardan los dos valores juntos: son una
 * sola regla («N inasistencias en M meses»), no dos ajustes independientes.
 */
export default function PaginaParametros() {
  const { usuario, token } = useAuth()
  const soloLectura = !esAdministrador(usuario)
  const idCampo = useId()

  const [datos, setDatos] = useState(DATOS_VACIOS)
  const [errores, setErrores] = useState({})
  const [errorAlGuardar, setErrorAlGuardar] = useState(null)
  const [enviando, setEnviando] = useState(false)
  const [guardado, setGuardado] = useState(false)

  const {
    datos: parametros,
    error,
    cargando,
    actualizar,
  } = useConsulta(
    (senal) =>
      obtenerParametros(token, senal).then((cargados) => {
        // Precarga en el mismo lote que la respuesta, para que el formulario
        // nunca se pinte vacio entre la carga y el relleno.
        setDatos(datosDesdeParametros(cargados))
        return cargados
      }),
    [token],
    { traducir: describirError }
  )

  function alCambiar(clave, valor) {
    setDatos((previos) => ({ ...previos, [clave]: valor }))
    setErrores((previos) => sinElCampo(previos, clave))
    setGuardado(false)
  }

  async function alEnviar(evento) {
    evento.preventDefault()

    const problemas = validarDatosParametros(datos)
    setErrores(problemas)
    if (Object.keys(problemas).length > 0) return

    setErrorAlGuardar(null)
    setEnviando(true)
    try {
      const vigentes = await actualizarParametros(datosParaApi(datos), token)
      actualizar(vigentes)
      setDatos(datosDesdeParametros(vigentes))
      setGuardado(true)
    } catch (causa) {
      setErrorAlGuardar(describirError(causa))
    } finally {
      setEnviando(false)
    }
  }

  const umbral = Number.parseInt(datos.umbralInasistencias, 10)
  const meses = Number.parseInt(datos.mesesInasistencias, 10)
  const reglaLegible =
    Number.isInteger(umbral) && Number.isInteger(meses)
      ? `Un paciente con ${umbral} ${umbral === 1 ? 'inasistencia' : 'inasistencias'} o más en los últimos ${meses} ${meses === 1 ? 'mes' : 'meses'} aparece como recurrente.`
      : 'Completa los dos valores para ver la regla.'

  return (
    <div className="pagina parametros">
      <header className="pagina__encabezado">
        <h1 className="pagina__titulo">Parámetros</h1>
        <p className="pagina__subtitulo">
          Reglas del sistema que Administración ajusta sin tocar el código.
        </p>
      </header>

      {cargando && <p className="parametros__vacio">Cargando los parámetros…</p>}

      {error && <Alerta titulo="No se pudieron cargar" {...error} />}

      {!cargando && !error && parametros && (
        <form className="tarjeta parametros__formulario" onSubmit={alEnviar} noValidate>
          <div>
            <h2 className="tarjeta__titulo">Inasistencias recurrentes</h2>
            <p className="tarjeta__descripcion">
              Cuántas inasistencias, en cuántos meses hacia atrás, hacen que un
              paciente aparezca en los avisos de la Agenda, de Inicio, de nueva
              cita y de su ficha. Cambia la regla para todas las sedes
              en cuanto se guarda; no toca las citas ya registradas.
            </p>
          </div>

          {errorAlGuardar && (
            <Alerta titulo="No se pudo guardar" {...errorAlGuardar} />
          )}

          <div className="parametros__campos">
            <div className="campo">
              <label className="campo__etiqueta" htmlFor={`${idCampo}-umbral`}>
                Inasistencias
              </label>
              <input
                id={`${idCampo}-umbral`}
                className="campo__control"
                type="number"
                inputMode="numeric"
                min={UMBRAL_MINIMO}
                max={UMBRAL_MAXIMO}
                step={1}
                value={datos.umbralInasistencias}
                disabled={enviando || soloLectura}
                aria-invalid={errores.umbralInasistencias ? true : undefined}
                aria-describedby={`${idCampo}-umbral-ayuda`}
                onChange={(evento) =>
                  alCambiar('umbralInasistencias', evento.target.value)
                }
              />
              <p id={`${idCampo}-umbral-ayuda`} className="campo__ayuda">
                A partir de cuántas inasistencias se avisa. Entre{' '}
                {UMBRAL_MINIMO} y {UMBRAL_MAXIMO}.
              </p>
              {errores.umbralInasistencias && (
                <p className="campo__error">{errores.umbralInasistencias}</p>
              )}
            </div>

            <div className="campo">
              <label className="campo__etiqueta" htmlFor={`${idCampo}-meses`}>
                Meses hacia atrás
              </label>
              <input
                id={`${idCampo}-meses`}
                className="campo__control"
                type="number"
                inputMode="numeric"
                min={MESES_MINIMO}
                max={MESES_MAXIMO}
                step={1}
                value={datos.mesesInasistencias}
                disabled={enviando || soloLectura}
                aria-invalid={errores.mesesInasistencias ? true : undefined}
                aria-describedby={`${idCampo}-meses-ayuda`}
                onChange={(evento) =>
                  alCambiar('mesesInasistencias', evento.target.value)
                }
              />
              <p id={`${idCampo}-meses-ayuda`} className="campo__ayuda">
                Ventana en la que se cuentan. Entre {MESES_MINIMO} y{' '}
                {MESES_MAXIMO}.
              </p>
              {errores.mesesInasistencias && (
                <p className="campo__error">{errores.mesesInasistencias}</p>
              )}
            </div>
          </div>

          <p className="parametros__regla">{reglaLegible}</p>

          {/* Paquetes en cuotas (reunion del 2026-10-08, ADR-125). */}
          <div>
            <h2 className="tarjeta__titulo">Cuotas por vencer</h2>
            <p className="tarjeta__descripcion">
              Con cuántos días de antelación una cuota de paquete sin pagar
              aparece como «por vencer» en los Avisos y en la ficha del paciente.
              Una cuota vencida solo avisa: no bloquea nada.
            </p>
          </div>
          <div className="parametros__campos">
            <div className="campo">
              <label className="campo__etiqueta" htmlFor={`${idCampo}-dias-cuota`}>
                Días de aviso
              </label>
              <input
                id={`${idCampo}-dias-cuota`}
                className="campo__control"
                type="number"
                inputMode="numeric"
                min={DIAS_CUOTA_MINIMO}
                max={DIAS_CUOTA_MAXIMO}
                step={1}
                value={datos.diasAvisoCuota}
                disabled={enviando || soloLectura}
                aria-invalid={errores.diasAvisoCuota ? true : undefined}
                aria-describedby={`${idCampo}-dias-cuota-ayuda`}
                onChange={(evento) => alCambiar('diasAvisoCuota', evento.target.value)}
              />
              <p id={`${idCampo}-dias-cuota-ayuda`} className="campo__ayuda">
                Entre {DIAS_CUOTA_MINIMO} (solo el mismo día) y {DIAS_CUOTA_MAXIMO}.
              </p>
              {errores.diasAvisoCuota && <p className="campo__error">{errores.diasAvisoCuota}</p>}
            </div>
          </div>

          <p className="parametros__meta">
            {parametros.actualizadoEn
              ? `Última modificación por ${parametros.actualizadoPor ?? '—'} · ${formatearFechaHora(parametros.actualizadoEn)}`
              : 'Valores iniciales; nadie los ha modificado todavía.'}
          </p>

          <div className="parametros__pie">
            {guardado && (
              <p className="parametros__guardado" role="status">
                Cambios guardados.
              </p>
            )}
            {soloLectura ? (
              <p className="campo__ayuda">Los cambia el Administrador: valen para todas las sedes.</p>
            ) : (
              <button
                aria-busy={enviando || undefined}
                type="submit"
                className={`boton${guardado && !enviando ? ' boton--hecho' : ''}`}
                disabled={enviando}
              >
                {enviando ? (
                  'Guardando…'
                ) : guardado ? (
                  <>
                    <Icono nombre="verificado" tamano={18} />
                    Guardado
                  </>
                ) : (
                  'Guardar cambios'
                )}
              </button>
            )}
          </div>
        </form>
      )}
    </div>
  )
}
