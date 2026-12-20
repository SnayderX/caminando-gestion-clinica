import { useId, useMemo, useState } from 'react'
import { useConsulta } from '../../lib/useConsulta.js'
import Alerta from '../../shared/Alerta.jsx'
import Icono from '../../shared/Icono.jsx'
import { esAdministracion, esAdministrador as esAdministradorGeneral } from '../auth/roles.js'
import { useAuth } from '../auth/useAuth.js'
import { listarProcedimientos } from '../procedimientos/api.js'
import { formatearPrecio } from '../procedimientos/datosProcedimiento.js'
import { crearPaquete, editarPaquete, listarPaquetes } from './api.js'
import {
  DATOS_VACIOS,
  INCLUIDO_VACIO,
  datosDesdePaquete,
  datosParaApi,
  describirProcedimientos,
  importesDeCuotas,
  validarDatosPaquete,
} from './datosPaquete.js'
import { describirError, erroresDeCampo } from './errores.js'
import './paquetes.css'

/**
 * Catalogo de paquetes de procedimientos en cuotas (reunion del 2026-10-08,
 * ADR-125). Lo edita el Administrador; el Jefe de area lo consulta (es de
 * todas las sedes, ADR-123). Cambiar un paquete no toca los ya asignados,
 * que congelaron sus valores. Se desactiva, no se elimina.
 */
export default function PaginaPaquetes() {
  const { usuario, token } = useAuth()
  const puedeVer = esAdministracion(usuario)
  const puedeEditar = esAdministradorGeneral(usuario)
  // null: sin formulario; 'nuevo' o el paquete que se edita.
  const [editando, setEditando] = useState(null)

  const { datos, error, cargando, recargar } = useConsulta(
    (senal) => listarPaquetes(token, senal),
    [token],
    { activa: puedeVer, traducir: describirError }
  )
  const paquetes = datos ?? []

  if (!puedeVer) {
    return (
      <div className="pagina paquetes">
        <header className="pagina__encabezado">
          <h1 className="pagina__titulo">Paquetes</h1>
        </header>
        <p className="paquetes__vacio">Tu usuario no tiene acceso al catálogo de paquetes.</p>
      </div>
    )
  }

  return (
    <div className="pagina paquetes">
      <header className="paquetes__cabecera">
        <div className="pagina__encabezado">
          <h1 className="pagina__titulo">Paquetes</h1>
          <p className="pagina__subtitulo">
            Sesiones de uno o varios procedimientos que se pagan en cuotas. Cambiar un paquete no toca los ya asignados a
            pacientes.
          </p>
        </div>
        {puedeEditar && editando === null && (
          <div className="pagina__acciones">
            <button type="button" className="boton" onClick={() => setEditando('nuevo')}>
              <Icono nombre="mas" />
              Nuevo paquete
            </button>
          </div>
        )}
      </header>

      {editando !== null && (
        <FormularioPaquete
          key={editando === 'nuevo' ? 'nuevo' : editando.id}
          paquete={editando === 'nuevo' ? null : editando}
          token={token}
          alGuardar={() => {
            setEditando(null)
            recargar()
          }}
          alCancelar={() => setEditando(null)}
        />
      )}

      {error && <Alerta titulo="No se pudo cargar" {...error} />}
      {!error && cargando && <p className="paquetes__vacio">Cargando el catálogo…</p>}
      {!error && !cargando && paquetes.length === 0 && (
        <p className="paquetes__vacio">Todavía no hay paquetes en el catálogo.</p>
      )}

      {!error && !cargando && paquetes.length > 0 && (
        <section className="listado">
          <div className="listado__desplazable">
            <table className="tabla">
              <thead>
                <tr>
                  <th scope="col">Paquete</th>
                  <th scope="col">Procedimientos</th>
                  <th scope="col">Sesiones</th>
                  <th scope="col">Precio</th>
                  <th scope="col">Cuotas</th>
                  <th scope="col">Estado</th>
                </tr>
              </thead>
              <tbody>
                {paquetes.map((paquete) => (
                  <tr key={paquete.id}>
                    <th scope="row">
                      {puedeEditar ? (
                        <button
                          type="button"
                          className="tabla__persona paquetes__abrir"
                          onClick={() => setEditando(paquete)}
                        >
                          <span className="tabla__nombre">{paquete.nombre}</span>
                        </button>
                      ) : (
                        <span className="tabla__persona">
                          <span className="tabla__nombre">{paquete.nombre}</span>
                        </span>
                      )}
                    </th>
                    <td>{describirProcedimientos(paquete)}</td>
                    <td>{paquete.sesiones}</td>
                    <td>{formatearPrecio(paquete.precio)}</td>
                    <td>
                      {paquete.numeroCuotas} de {formatearPrecio(importesDeCuotas(paquete.precio, paquete.numeroCuotas)[0])}
                    </td>
                    <td>
                      <span className={`etiqueta ${paquete.activo ? 'etiqueta--exito' : 'etiqueta--error'}`}>
                        {paquete.activo ? 'Activo' : 'Inactivo'}
                      </span>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </section>
      )}
    </div>
  )
}

function FormularioPaquete({ paquete, token, alGuardar, alCancelar }) {
  const idCampo = useId()
  const [valores, setValores] = useState(() => (paquete ? datosDesdePaquete(paquete) : DATOS_VACIOS))
  const [errores, setErrores] = useState({})
  const [error, setError] = useState(null)
  const [enviando, setEnviando] = useState(false)

  const consultaProcedimientos = useConsulta((senal) => listarProcedimientos({}, token, senal), [token], {
    traducir: describirError,
  })
  // Se ofrecen los activos; los desactivados que el paquete ya tenia se conservan en la lista.
  const procedimientos = useMemo(() => {
    const activos = consultaProcedimientos.datos ?? []
    const conservados = (paquete?.procedimientos ?? [])
      .map((uno) => uno.procedimiento)
      .filter((procedimiento) => !activos.some((uno) => uno.id === procedimiento.id))
    return [...conservados, ...activos]
  }, [consultaProcedimientos.datos, paquete])

  function cambiarIncluido(indice, clave, valor) {
    cambiar(
      'procedimientos',
      valores.procedimientos.map((uno, actual) => (actual === indice ? { ...uno, [clave]: valor } : uno))
    )
  }

  const totalSesiones = valores.procedimientos.reduce(
    (suma, uno) => suma + (Number.isInteger(Number(uno.sesiones)) ? Number(uno.sesiones) : 0),
    0
  )

  function cambiar(clave, valor) {
    setValores((previos) => ({ ...previos, [clave]: valor }))
  }

  async function alEnviar(evento) {
    evento.preventDefault()
    const problemas = validarDatosPaquete(valores)
    setErrores(problemas)
    if (Object.keys(problemas).length > 0) return
    setError(null)
    setEnviando(true)
    try {
      if (paquete) {
        await editarPaquete(paquete.id, datosParaApi(valores), token)
      } else {
        await crearPaquete(datosParaApi(valores), token)
      }
      alGuardar()
    } catch (causa) {
      setErrores(erroresDeCampo(causa))
      setError(describirError(causa))
      setEnviando(false)
    }
  }

  const campo = (clave, etiqueta, control) => (
    <div className="campo">
      <label className="campo__etiqueta" htmlFor={`${idCampo}-${clave}`}>
        {etiqueta}
      </label>
      {control}
      {errores[clave] && <p className="campo__error">{errores[clave]}</p>}
    </div>
  )

  return (
    <form className="tarjeta paquetes__formulario" onSubmit={alEnviar} noValidate>
      <h2 className="tarjeta__titulo">{paquete ? `Editar ${paquete.nombre}` : 'Nuevo paquete'}</h2>
      {error && <Alerta titulo="No se pudo guardar" {...error} />}
      <div className="paquetes__campos">
        {campo(
          'nombre',
          'Nombre',
          <input
            id={`${idCampo}-nombre`}
            className="campo__control"
            maxLength={120}
            value={valores.nombre}
            disabled={enviando}
            onChange={(evento) => cambiar('nombre', evento.target.value)}
          />
        )}
        {campo(
          'precio',
          'Precio total (S/)',
          <input
            id={`${idCampo}-precio`}
            className="campo__control"
            type="number"
            min="0.01"
            step="0.01"
            value={valores.precio}
            disabled={enviando}
            onChange={(evento) => cambiar('precio', evento.target.value)}
          />
        )}
        {campo(
          'numeroCuotas',
          'Número de cuotas',
          <input
            id={`${idCampo}-numeroCuotas`}
            className="campo__control"
            type="number"
            min="1"
            max="36"
            value={valores.numeroCuotas}
            disabled={enviando}
            onChange={(evento) => cambiar('numeroCuotas', evento.target.value)}
          />
        )}
      </div>
      <fieldset className="paquetes__incluidos">
        <legend className="campo__etiqueta">Procedimientos y sesiones</legend>
        <p className="campo__ayuda">
          Cada atención descuenta una sesión del procedimiento que se hizo.
          {totalSesiones > 0 && ` Total: ${totalSesiones} ${totalSesiones === 1 ? 'sesión' : 'sesiones'}.`}
        </p>
        {valores.procedimientos.map((incluido, indice) => (
          <div key={indice} className="paquetes__incluido">
            <select
              aria-label={`Procedimiento ${indice + 1}`}
              className="campo__control"
              value={incluido.idProcedimiento}
              disabled={enviando}
              onChange={(evento) => cambiarIncluido(indice, 'idProcedimiento', evento.target.value)}
            >
              <option value="">Elige un procedimiento</option>
              {procedimientos.map((uno) => (
                <option key={uno.id} value={uno.id}>
                  {uno.nombre}
                </option>
              ))}
            </select>
            <input
              aria-label={`Sesiones del procedimiento ${indice + 1}`}
              placeholder="Sesiones"
              className="campo__control"
              type="number"
              min="1"
              max="100"
              inputMode="numeric"
              value={incluido.sesiones}
              disabled={enviando}
              onChange={(evento) => cambiarIncluido(indice, 'sesiones', evento.target.value)}
            />
            <button
              type="button"
              className="boton boton--fantasma paquetes__quitar"
              aria-label={`Quitar el procedimiento ${indice + 1}`}
              disabled={enviando || valores.procedimientos.length === 1}
              onClick={() =>
                cambiar(
                  'procedimientos',
                  valores.procedimientos.filter((_, actual) => actual !== indice)
                )
              }
            >
              <Icono nombre="cerrar" tamano={16} />
            </button>
          </div>
        ))}
        {errores.procedimientos && <p className="campo__error">{errores.procedimientos}</p>}
        <div>
          <button
            type="button"
            className="boton boton--fantasma"
            disabled={enviando || valores.procedimientos.length >= 10}
            onClick={() => cambiar('procedimientos', [...valores.procedimientos, INCLUIDO_VACIO])}
          >
            <Icono nombre="mas" tamano={16} />
            Añadir procedimiento
          </button>
        </div>
      </fieldset>
      {paquete && (
        <label className="casilla">
          <input
            type="checkbox"
            checked={valores.activo}
            disabled={enviando}
            onChange={(evento) => cambiar('activo', evento.target.checked)}
          />
          Activo: se puede asignar a pacientes
        </label>
      )}
      <div className="paquetes__pie">
        <button type="button" className="boton boton--secundario" onClick={alCancelar} disabled={enviando}>
          Cancelar
        </button>
        <button aria-busy={enviando || undefined} type="submit" className="boton" disabled={enviando}>
          {enviando ? 'Guardando…' : 'Guardar paquete'}
        </button>
      </div>
    </form>
  )
}
