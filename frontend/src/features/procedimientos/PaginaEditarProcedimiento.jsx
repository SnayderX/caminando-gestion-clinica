import { useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { useAvisos } from '../../shared/avisos.js'
import { useConsulta } from '../../lib/useConsulta.js'
import Alerta from '../../shared/Alerta.jsx'
import { useAuth } from '../auth/useAuth.js'
import { listarEspecialidades } from '../especialistas/api.js'
import { listarProductos } from '../productos/api.js'
import CamposProcedimiento from './CamposProcedimiento.jsx'
import {
  activarProcedimiento,
  desactivarProcedimiento,
  editarProcedimiento,
  obtenerProcedimiento,
} from './api.js'
import {
  DATOS_VACIOS,
  datosDesdeProcedimiento,
  datosParaApi,
  sinElCampo,
  validarDatosProcedimiento,
} from './datosProcedimiento.js'
import { describirError, erroresDeCampo } from './errores.js'
import './procedimientos.css'

/**
 * Edicion de un procedimiento y su activar/desactivar (CU-17). No hay
 * eliminacion: las atenciones pasadas lo referencian.
 */
export default function PaginaEditarProcedimiento() {
  const { id } = useParams()
  const { token } = useAuth()
  const navegar = useNavigate()
  const { avisar } = useAvisos()

  const [datos, setDatos] = useState(DATOS_VACIOS)
  const [errores, setErrores] = useState({})
  const [errorAlGuardar, setErrorAlGuardar] = useState(null)
  const [enviando, setEnviando] = useState(false)

  const {
    datos: cargado,
    error,
    cargando,
    actualizar,
  } = useConsulta(
    (senal) =>
      Promise.all([
        obtenerProcedimiento(id, token, senal),
        listarEspecialidades(token, senal),
        listarProductos({ uso: 'INSUMO' }, token, senal),
      ]).then((resultado) => {
        // Precarga en el mismo lote que la respuesta, para que el formulario
        // nunca se pinte vacio entre la carga y el relleno.
        setDatos(datosDesdeProcedimiento(resultado[0]))
        return resultado
      }),
    [id, token],
    { traducir: describirError }
  )
  const [procedimiento, especialidades, productos] = cargado ?? [null, [], []]

  function alCambiar(clave, valor) {
    setDatos((previos) => ({ ...previos, [clave]: valor }))
    setErrores((previos) => sinElCampo(previos, clave))
  }

  async function alEnviar(evento) {
    evento.preventDefault()
    const problemas = validarDatosProcedimiento(datos)
    setErrores(problemas)
    if (Object.keys(problemas).length > 0) return

    setErrorAlGuardar(null)
    setEnviando(true)
    try {
      await editarProcedimiento(id, datosParaApi(datos), token)
      avisar('Cambios del procedimiento guardados')
      navegar('/procedimientos', { replace: true })
    } catch (causa) {
      setErrorAlGuardar(describirError(causa))
      setErrores((previos) => ({ ...previos, ...erroresDeCampo(causa) }))
    } finally {
      setEnviando(false)
    }
  }

  async function alternarEstado() {
    setErrorAlGuardar(null)
    setEnviando(true)
    try {
      const actualizado = procedimiento.activo
        ? await desactivarProcedimiento(id, token)
        : await activarProcedimiento(id, token)
      actualizar(([, lista, insumos]) => [actualizado, lista, insumos])
    } catch (causa) {
      setErrorAlGuardar(describirError(causa))
    } finally {
      setEnviando(false)
    }
  }

  if (cargando) {
    return (
      <div className="pagina procedimientos">
        <p className="procedimientos__vacio">Cargando el procedimiento…</p>
      </div>
    )
  }

  if (error) {
    return (
      <div className="pagina procedimientos">
        <Link className="procedimientos__volver" to="/procedimientos">
          ← Procedimientos
        </Link>
        <Alerta titulo="No se pudo abrir" {...error} />
      </div>
    )
  }

  return (
    <div className="pagina procedimientos">
      <header className="pagina__encabezado">
        <Link className="procedimientos__volver" to="/procedimientos">
          ← Procedimientos
        </Link>
        <span className={`etiqueta ${procedimiento.activo ? 'etiqueta--exito' : 'etiqueta--error'}`}>
          {procedimiento.activo ? 'Activo' : 'Inactivo'}
        </span>
        <h1 className="pagina__titulo">{procedimiento.nombre}</h1>
        <p className="pagina__subtitulo">
          {procedimiento.activo
            ? 'La atención lo ofrece a los especialistas de su especialidad.'
            : 'Inactivo: la atención ya no lo ofrece; las atenciones pasadas lo conservan.'}
        </p>
      </header>

      <form className="tarjeta procedimientos__formulario" onSubmit={alEnviar} noValidate>
        {errorAlGuardar && <Alerta titulo="No se pudo guardar" {...errorAlGuardar} />}

        <CamposProcedimiento
          datos={datos}
          alCambiar={alCambiar}
          especialidades={especialidades}
          productos={productos}
          deshabilitado={enviando}
          errores={errores}
        />

        <div className="procedimientos__pie-formulario">
          <button
            type="button"
            className="boton boton--fantasma"
            disabled={enviando}
            onClick={alternarEstado}
          >
            {procedimiento.activo ? 'Desactivar' : 'Activar'}
          </button>
          <Link className="boton boton--secundario" to="/procedimientos">
            Cancelar
          </Link>
          <button aria-busy={enviando || undefined} type="submit" className="boton" disabled={enviando}>
            {enviando ? 'Guardando…' : 'Guardar cambios'}
          </button>
        </div>
      </form>
    </div>
  )
}
