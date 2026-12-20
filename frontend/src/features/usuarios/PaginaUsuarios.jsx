import { useId, useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import { coincide, ordenarPorNombreYActivo } from '../../lib/texto.js'
import { useConsulta } from '../../lib/useConsulta.js'
import Alerta from '../../shared/Alerta.jsx'
import EsqueletoListado from '../../shared/EsqueletoListado.jsx'
import EstadoVacio from '../../shared/EstadoVacio.jsx'
import Icono from '../../shared/Icono.jsx'
import { esAdministracion } from '../auth/roles.js'
import { useAuth } from '../auth/useAuth.js'
import { listarUsuarios } from './api.js'
import { describirError } from './errores.js'
import './usuarios.css'
import { tonoAvatar } from '../../lib/avatar.js'


/**
 * Listado de cuentas de usuario (RF-01, RF-03; CU-02).
 *
 * Solo el Administrador gestiona cuentas (RB-17); el backend es quien lo
 * exige de verdad (`acceso_denegado` si falta), esto solo evita mostrar una
 * pantalla que va a fallar en cada petición.
 *
 * Buscador y filtros actuan sobre lo ya cargado: las cuentas son pocas. El
 * identificador de acceso va bajo el nombre porque dos personas pueden
 * llamarse igual y la cuenta es lo que las distingue.
 */
export default function PaginaUsuarios() {
  const { usuario, token } = useAuth()
  // El Jefe de área gestiona los de su sede; el backend acota el listado (ADR-123).
  const esAdministrador = esAdministracion(usuario)
  const idCampo = useId()
  const [busqueda, setBusqueda] = useState('')
  const [rol, setRol] = useState('')
  const [estado, setEstado] = useState('')

  const { datos, error, cargando } = useConsulta(
    (senal) => listarUsuarios(token, senal),
    [token],
    { activa: esAdministrador, traducir: describirError }
  )

  const usuarios = useMemo(
    () => ordenarPorNombreYActivo(datos ?? [], (uno) => uno.nombreParaMostrar),
    [datos]
  )
  const roles = useMemo(
    () =>
      [
        ...new Set(usuarios.flatMap((uno) => uno.roles.map((r) => r.nombre))),
      ].sort(),
    [usuarios]
  )
  const visibles = useMemo(
    () =>
      usuarios.filter(
        (uno) =>
          (!rol || uno.roles.some((r) => r.nombre === rol)) &&
          (!estado || (estado === 'activos' ? uno.activo : !uno.activo)) &&
          coincide(
            busqueda,
            uno.nombreParaMostrar,
            uno.identificadorAcceso,
            uno.roles.map((r) => r.nombre),
            uno.sedes.map((sede) => sede.codigo)
          )
      ),
    [usuarios, busqueda, rol, estado]
  )

  if (!esAdministrador) {
    return (
      <div className="pagina usuarios">
        <header className="pagina__encabezado">
          <h1 className="pagina__titulo">Usuarios y roles</h1>
        </header>
        <EstadoVacio icono="candado" titulo="Tu usuario no tiene acceso a la gestión de cuentas." />
      </div>
    )
  }

  const hayFiltro = Boolean(busqueda || rol || estado)

  return (
    <div className="pagina usuarios">
      <header className="usuarios__cabecera">
        <div className="pagina__encabezado">
          <h1 className="pagina__titulo">Usuarios y roles</h1>
          <p className="pagina__subtitulo">
            {cargando
              ? 'Cargando el listado…'
              : `${usuarios.length} ${usuarios.length === 1 ? 'cuenta' : 'cuentas'}.`}
          </p>
        </div>
        <div className="pagina__acciones">
          <Link className="boton" to="/usuarios/nuevo">
            <Icono nombre="mas" />
            Nuevo usuario
          </Link>
        </div>
      </header>

      {!error && usuarios.length > 0 && (
        <div className="listado-herramientas">
          <label className="solo-lectores" htmlFor={`${idCampo}-busqueda`}>
            Buscar cuentas
          </label>
          <span className="buscador">
            <Icono nombre="buscar" className="buscador__icono" tamano={18} />
            <input
              id={`${idCampo}-busqueda`}
              className="buscador__control"
              type="search"
              placeholder="Buscar por nombre, identificador, rol o sede"
              value={busqueda}
              onChange={(evento) => setBusqueda(evento.target.value)}
            />
          </span>
          <select
            className="selector"
            aria-label="Rol"
            value={rol}
            onChange={(evento) => setRol(evento.target.value)}
          >
            <option value="">Todos los roles</option>
            {roles.map((nombre) => (
              <option key={nombre} value={nombre}>
                {nombre}
              </option>
            ))}
          </select>
          <select
            className="selector"
            aria-label="Estado"
            value={estado}
            onChange={(evento) => setEstado(evento.target.value)}
          >
            <option value="">Activos e inactivos</option>
            <option value="activos">Solo activos</option>
            <option value="inactivos">Solo inactivos</option>
          </select>
          {hayFiltro && (
            <span className="listado-herramientas__recuento">
              {visibles.length} de {usuarios.length}
            </span>
          )}
        </div>
      )}

      {error && <Alerta titulo="No se pudo cargar" {...error} />}

      {!error && cargando && <EsqueletoListado />}

      {!error && !cargando && usuarios.length === 0 && (
        <EstadoVacio icono="usuarios" titulo="Todavía no hay ninguna cuenta." />
      )}

      {!error && !cargando && usuarios.length > 0 && visibles.length === 0 && (
        <EstadoVacio busqueda titulo="Ninguna cuenta coincide con los filtros." />
      )}

      {!error && !cargando && visibles.length > 0 && (
        <section className="listado">
          <div className="listado__desplazable">
            <table className="tabla">
              <thead>
                <tr>
                  <th scope="col">Usuario</th>
                  <th scope="col">Roles</th>
                  <th scope="col">Sedes</th>
                  <th scope="col">Estado</th>
                  <th scope="col">
                    <span className="solo-lectores">Abrir</span>
                  </th>
                </tr>
              </thead>
              <tbody>
                {visibles.map((fila) => (
                  <tr key={fila.id}>
                    <th scope="row">
                      <Link
                        className="tabla__persona"
                        to={`/usuarios/${fila.id}`}
                      >
                        <span
                          className={`avatar avatar--sm ${tonoAvatar(fila.nombreParaMostrar)}`}
                          aria-hidden="true"
                        >
                          {fila.nombreParaMostrar.slice(0, 2).toUpperCase()}
                        </span>
                        <span className="tabla__textos">
                          <span className="tabla__nombre">
                            {fila.nombreParaMostrar}
                          </span>
                          <span className="tabla__detalle">
                            {fila.identificadorAcceso}
                          </span>
                        </span>
                      </Link>
                    </th>
                    <td>
                      {fila.roles.map((r) => (
                        <span key={r.id} className="etiqueta tabla__insignia">
                          {r.nombre}
                        </span>
                      ))}
                    </td>
                    <td>
                      {fila.sedes.length === 0
                        ? '—'
                        : fila.sedes.map((sede) => (
                            <span
                              key={sede.id}
                              className="etiqueta tabla__insignia"
                            >
                              {sede.codigo}
                            </span>
                          ))}
                    </td>
                    <td>
                      <span
                        className={`etiqueta ${fila.activo ? 'etiqueta--exito' : 'etiqueta--error'}`}
                      >
                        {fila.activo ? 'Activo' : 'Inactivo'}
                      </span>
                    </td>
                    <td className="tabla__ir">
                      <Icono nombre="despues" tamano={18} />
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
