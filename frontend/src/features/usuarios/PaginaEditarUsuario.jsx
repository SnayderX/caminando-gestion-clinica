import { useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { useAvisos } from '../../shared/avisos.js'
import { useConsulta } from '../../lib/useConsulta.js'
import Alerta from '../../shared/Alerta.jsx'
import { rolesQueAsigna, sedesAjenas, sedesQueGestiona } from '../auth/roles.js'
import { useAuth } from '../auth/useAuth.js'
import { listarSedes } from '../pacientes/api.js'
import CamposUsuario from './CamposUsuario.jsx'
import { editarUsuario, listarRoles, obtenerUsuario } from './api.js'
import {
  DATOS_VACIOS,
  datosDesdeUsuario,
  datosParaApi,
  sinElCampo,
  validarDatosUsuario,
} from './datosUsuario.js'
import { describirError, erroresDeCampo } from './errores.js'
import './usuarios.css'

/**
 * Edición de la cuenta de usuario (CU-02): nombre, roles y sedes.
 *
 * El identificador de acceso y la contraseña no se tocan aquí; el estado
 * activo/inactivo se cambia desde el detalle, no desde este formulario.
 */
export default function PaginaEditarUsuario() {
  const { id } = useParams()
  const { usuario: sesion, token } = useAuth()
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
  } = useConsulta(
    (senal) =>
      Promise.all([
        obtenerUsuario(id, token, senal),
        listarRoles(token, senal),
        listarSedes(token, senal),
      ]).then((cargado) => {
        // Precarga en el mismo lote que la respuesta, para que el formulario
        // nunca se pinte vacio entre la carga y el relleno.
        setDatos(datosDesdeUsuario(cargado[0]))
        return cargado
      }),
    [id, token],
    { traducir: describirError }
  )
  const [usuario, roles, sedes] = cargado ?? [null, [], []]

  function alCambiar(clave, valor) {
    setDatos((previos) => ({ ...previos, [clave]: valor }))
    setErrores((previos) => sinElCampo(previos, clave))
  }

  async function alEnviar(evento) {
    evento.preventDefault()

    const problemas = validarDatosUsuario(datos)
    setErrores(problemas)
    if (Object.keys(problemas).length > 0) return

    setErrorAlGuardar(null)
    setEnviando(true)
    try {
      await editarUsuario(id, datosParaApi(datos), token)
      avisar('Cambios de la cuenta guardados')
      navegar(`/usuarios/${id}`, { replace: true })
    } catch (causa) {
      setErrorAlGuardar(describirError(causa))
      setErrores((previos) => ({ ...previos, ...erroresDeCampo(causa) }))
    } finally {
      setEnviando(false)
    }
  }

  if (cargando) {
    return (
      <div className="pagina usuarios">
        <p className="usuarios__vacio">Cargando el usuario…</p>
      </div>
    )
  }

  if (error) {
    return (
      <div className="pagina usuarios">
        <Link className="usuarios__volver" to="/usuarios">
          ← Usuarios
        </Link>
        <Alerta titulo="No se pudo abrir" {...error} />
      </div>
    )
  }

  return (
    <div className="pagina usuarios">
      <header className="pagina__encabezado">
        <Link className="usuarios__volver" to={`/usuarios/${id}`}>
          ← Detalle del usuario
        </Link>
        <h1 className="pagina__titulo">Editar usuario</h1>
        <p className="pagina__subtitulo">
          Identificador de acceso: {usuario.identificadorAcceso} (no se
          modifica aquí).
        </p>
      </header>

      <form
        className="tarjeta usuarios__formulario"
        onSubmit={alEnviar}
        noValidate
      >
        {errorAlGuardar && (
          <Alerta titulo="No se pudo guardar" {...errorAlGuardar} />
        )}

        {/* Cuenta compartida con otra sede (ADR-123): esa sede la gestiona el Administrador. */}
        {sedesAjenas(usuario.sedes ?? [], sesion).length > 0 && (
          <p className="campo__ayuda">
            También trabaja en{' '}
            {sedesAjenas(usuario.sedes, sesion)
              .map((sede) => sede.nombre)
              .join(', ')}
            . Esa sede, sus roles y su contraseña los gestiona el Administrador.
          </p>
        )}

        <CamposUsuario
          datos={datos}
          alCambiar={alCambiar}
          roles={rolesQueAsigna(roles, sesion)}
          sedes={sedesQueGestiona(sedes, sesion)}
          deshabilitado={enviando}
          errores={errores}
        />

        <div className="usuarios__pie-formulario">
          <Link className="boton boton--secundario" to={`/usuarios/${id}`}>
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
