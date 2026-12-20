import { useId, useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import { coincide, ordenarPorNombreYActivo } from '../../lib/texto.js'
import { useConsulta } from '../../lib/useConsulta.js'
import Alerta from '../../shared/Alerta.jsx'
import EsqueletoListado from '../../shared/EsqueletoListado.jsx'
import EstadoVacio from '../../shared/EstadoVacio.jsx'
import Icono from '../../shared/Icono.jsx'
import { useAuth } from '../auth/useAuth.js'
import { esAdministracion, esAdministrador } from '../auth/roles.js'
import { listarSedes } from '../pacientes/api.js'
import { describirError } from './errores.js'
import './sedes.css'
import { tonoAvatar } from '../../lib/avatar.js'

/**
 * Listado de sedes (RF-02, CU-03; ADR-111).
 *
 * Solo el Administrador gestiona sedes (RB-17) y el Jefe de área las consulta
 * (ADR-123); el backend es quien lo exige
 * de verdad, esto solo evita mostrar una pantalla que va a fallar en cada
 * peticion. El buscador y el filtro actuan sobre lo ya cargado: las sedes son
 * pocas. Una sede inactiva sigue en el listado porque conserva sus pacientes
 * y citas; solo deja de recibir nuevos.
 */
export default function PaginaSedes() {
  const { usuario, token } = useAuth()
  // El Jefe de área las consulta: son de todas las sedes (ADR-123).
  const administrador = esAdministracion(usuario)
  const puedeEditar = esAdministrador(usuario)
  const idCampo = useId()
  const [busqueda, setBusqueda] = useState('')
  const [estado, setEstado] = useState('')

  const { datos, error, cargando } = useConsulta(
    (senal) => listarSedes(token, senal),
    [token],
    { activa: administrador, traducir: describirError }
  )

  const sedes = useMemo(
    () =>
      ordenarPorNombreYActivo(
        (datos ?? []).map((sede) => ({ ...sede, activo: sede.activa })),
        (una) => una.nombre
      ),
    [datos]
  )
  const visibles = useMemo(
    () =>
      sedes.filter(
        (una) =>
          (!estado || (estado === 'activas' ? una.activa : !una.activa)) &&
          coincide(busqueda, una.nombre, una.codigo)
      ),
    [sedes, busqueda, estado]
  )

  if (!administrador) {
    return (
      <div className="pagina sedes">
        <header className="pagina__encabezado">
          <h1 className="pagina__titulo">Sedes</h1>
        </header>
        <EstadoVacio icono="candado" titulo="Tu usuario no tiene acceso a la gestión de sedes." />
      </div>
    )
  }

  const hayFiltro = Boolean(busqueda || estado)

  return (
    <div className="pagina sedes">
      <header className="sedes__cabecera">
        <div className="pagina__encabezado">
          <h1 className="pagina__titulo">Sedes</h1>
          <p className="pagina__subtitulo">
            {cargando
              ? 'Cargando el listado…'
              : `${sedes.length} ${sedes.length === 1 ? 'sede' : 'sedes'}. El código forma el código de cada paciente y no cambia.`}
          </p>
        </div>
        <div className="pagina__acciones">
          {puedeEditar && (
            <Link className="boton" to="/sedes/nueva">
              <Icono nombre="mas" />
              Nueva sede
            </Link>
          )}
        </div>
      </header>

      {!error && sedes.length > 0 && (
        <div className="listado-herramientas">
          <label className="solo-lectores" htmlFor={`${idCampo}-busqueda`}>
            Buscar sedes
          </label>
          <span className="buscador">
            <Icono nombre="buscar" className="buscador__icono" tamano={18} />
            <input
              id={`${idCampo}-busqueda`}
              className="buscador__control"
              type="search"
              placeholder="Buscar por nombre o código"
              value={busqueda}
              onChange={(evento) => setBusqueda(evento.target.value)}
            />
          </span>
          <select
            className="selector"
            aria-label="Estado"
            value={estado}
            onChange={(evento) => setEstado(evento.target.value)}
          >
            <option value="">Activas e inactivas</option>
            <option value="activas">Solo activas</option>
            <option value="inactivas">Solo inactivas</option>
          </select>
          {hayFiltro && (
            <span className="listado-herramientas__recuento">
              {visibles.length} de {sedes.length}
            </span>
          )}
        </div>
      )}

      {error && <Alerta titulo="No se pudo cargar" {...error} />}

      {!error && cargando && <EsqueletoListado />}

      {!error && !cargando && sedes.length === 0 && (
        <EstadoVacio icono="sedes" titulo="Todavía no hay ninguna sede." />
      )}

      {!error && !cargando && sedes.length > 0 && visibles.length === 0 && (
        <EstadoVacio busqueda titulo="Ninguna sede coincide con los filtros." />
      )}

      {!error && !cargando && visibles.length > 0 && (
        <section className="listado">
          <div className="listado__desplazable">
            <table className="tabla">
              <thead>
                <tr>
                  <th scope="col">Sede</th>
                  <th scope="col">Código</th>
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
                      {(() => {
                        const contenido = (
                          <>
                            <span className={`avatar avatar--sm ${tonoAvatar(fila.codigo)}`} aria-hidden="true">
                              {fila.codigo.slice(0, 2)}
                            </span>
                            <span className="tabla__textos">
                              <span className="tabla__nombre">{fila.nombre}</span>
                            </span>
                          </>
                        )
                        return puedeEditar ? (
                          <Link className="tabla__persona" to={`/sedes/${fila.id}`}>
                            {contenido}
                          </Link>
                        ) : (
                          <span className="tabla__persona">{contenido}</span>
                        )
                      })()}
                    </th>
                    <td className="sedes__codigo">{fila.codigo}</td>
                    <td>
                      <span
                        className={`etiqueta ${fila.activa ? 'etiqueta--exito' : 'etiqueta--error'}`}
                      >
                        {fila.activa ? 'Activa' : 'Inactiva'}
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
