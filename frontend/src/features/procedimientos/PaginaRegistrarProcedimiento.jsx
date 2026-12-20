import { useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { useAvisos } from '../../shared/avisos.js'
import { useConsulta } from '../../lib/useConsulta.js'
import Alerta from '../../shared/Alerta.jsx'
import { useAuth } from '../auth/useAuth.js'
import { listarEspecialidades } from '../especialistas/api.js'
import { listarProductos } from '../productos/api.js'
import CamposProcedimiento from './CamposProcedimiento.jsx'
import { crearProcedimiento } from './api.js'
import {
  DATOS_VACIOS,
  datosParaApi,
  sinElCampo,
  validarDatosProcedimiento,
} from './datosProcedimiento.js'
import { describirError, erroresDeCampo } from './errores.js'
import './procedimientos.css'

/** Alta de un procedimiento del catalogo (CU-17). Solo el Administrador. */
export default function PaginaRegistrarProcedimiento() {
  const { token } = useAuth()
  const navegar = useNavigate()
  const { avisar } = useAvisos()

  const especialidades = useConsulta((senal) => listarEspecialidades(token, senal), [token], {
    traducir: describirError,
  })
  // Solo los productos que sirven como insumo (RB-28); los de venta no se consumen.
  const productos = useConsulta((senal) => listarProductos({ uso: 'INSUMO' }, token, senal), [token], {
    traducir: describirError,
  })
  const [datos, setDatos] = useState(DATOS_VACIOS)
  const [errores, setErrores] = useState({})
  const [error, setError] = useState(null)
  const [enviando, setEnviando] = useState(false)

  function alCambiar(clave, valor) {
    setDatos((previos) => ({ ...previos, [clave]: valor }))
    setErrores((previos) => sinElCampo(previos, clave))
  }

  async function alEnviar(evento) {
    evento.preventDefault()
    const problemas = validarDatosProcedimiento(datos)
    setErrores(problemas)
    if (Object.keys(problemas).length > 0) return

    setError(null)
    setEnviando(true)
    try {
      const creado = await crearProcedimiento(datosParaApi(datos), token)
      avisar('Procedimiento registrado')
      navegar(`/procedimientos/${creado.id}`, { replace: true })
    } catch (causa) {
      setError(describirError(causa))
      setErrores((previos) => ({ ...previos, ...erroresDeCampo(causa) }))
    } finally {
      setEnviando(false)
    }
  }

  return (
    <div className="pagina procedimientos">
      <header className="pagina__encabezado">
        <Link className="procedimientos__volver" to="/procedimientos">
          ← Procedimientos
        </Link>
        <h1 className="pagina__titulo">Nuevo procedimiento</h1>
        <p className="pagina__subtitulo">
          Pertenece a una o varias especialidades; la duración y el precio se pueden completar después.
        </p>
      </header>

      <form className="tarjeta procedimientos__formulario" onSubmit={alEnviar} noValidate>
        {error && <Alerta titulo="No se pudo registrar" {...error} />}
        {!error && (especialidades.error ?? productos.error) && (
          <Alerta titulo="No se pudo cargar el catálogo" {...(especialidades.error ?? productos.error)} />
        )}

        <CamposProcedimiento
          datos={datos}
          alCambiar={alCambiar}
          especialidades={especialidades.datos ?? []}
          productos={productos.datos ?? []}
          deshabilitado={enviando}
          errores={errores}
        />

        <div className="procedimientos__pie-formulario">
          <Link className="boton boton--secundario" to="/procedimientos">
            Cancelar
          </Link>
          <button aria-busy={enviando || undefined} type="submit" className="boton" disabled={enviando}>
            {enviando ? 'Registrando…' : 'Registrar procedimiento'}
          </button>
        </div>
      </form>
    </div>
  )
}
