import { NavLink } from 'react-router-dom'
import { useAuth } from '../../features/auth/useAuth.js'
import Icono from '../../shared/Icono.jsx'
import BotonTema from './BotonTema.jsx'
import Marca from '../../shared/Marca.jsx'
import { moduloVisible } from '../../features/auth/roles.js'
import { GRUPOS_MODULOS } from './modulos.js'
import { iniciales } from './iniciales.js'

/**
 * Cajon de navegacion: el mapa completo de modulos. Desde ADR-107 solo se
 * abre en pantallas estrechas, con el boton de menu de la barra superior; en
 * escritorio la navegacion es la barra de arriba.
 *
 * Los modulos aun no implementados se muestran deshabilitados en lugar de
 * ocultarse: la interfaz no gestiona permisos, que se validan en el backend y
 * cuya matriz sigue pendiente (ADR-048). La unica excepcion son los modulos
 * `soloAdministrador`, que se ocultan a los demas roles porque el cliente
 * pidio que Recepcion no vea el inventario; el backend lo exige igual.
 *
 * La insignia distingue dos cosas que antes se confundian: un modulo que
 * todavia no existe ("Pendiente") y uno que si existe pero se alcanza desde
 * otra pantalla, como Atenciones o Documentos.
 */
export default function BarraLateral({ abierta, alNavegar }) {
  const { usuario, salir } = useAuth()
  const grupos = GRUPOS_MODULOS.map((grupo) => ({
    ...grupo,
    modulos: grupo.modulos.filter((modulo) => moduloVisible(modulo, usuario)),
  }))

  return (
    <nav
      className={`barra ${abierta ? 'barra--abierta' : ''}`}
      aria-label="Navegación principal"
      id="navegacion-principal"
    >
      <div className="barra__cabecera">
        <Marca tamano={34} conNombre subtitulo="Gestión clínica" />
      </div>

      <div className="barra__contenido">
        <ul className="barra__grupo">
          <li>
            <NavLink to="/" end className="barra__enlace" onClick={alNavegar}>
              <Icono nombre="inicio" />
              <span>Inicio</span>
            </NavLink>
          </li>
        </ul>

        {grupos.map((grupo) => (
          <div key={grupo.titulo}>
            <h2 className="barra__titulo-grupo">{grupo.titulo}</h2>
            <ul className="barra__grupo">
              {grupo.modulos.map((modulo) => (
                <li key={modulo.clave}>
                  {modulo.ruta ? (
                    <NavLink
                      to={modulo.ruta}
                      className="barra__enlace"
                      onClick={alNavegar}
                    >
                      <Icono nombre={modulo.icono} />
                      <span>{modulo.nombre}</span>
                    </NavLink>
                  ) : (
                    <span
                      className="barra__enlace barra__enlace--inactivo"
                      aria-disabled="true"
                      title={modulo.nota ?? 'Disponible en una fase posterior'}
                    >
                      <Icono nombre={modulo.icono} />
                      <span>{modulo.nombre}</span>
                      <span className="etiqueta barra__pendiente">
                        {modulo.insignia ?? 'Pendiente'}
                      </span>
                    </span>
                  )}
                </li>
              ))}
            </ul>
          </div>
        ))}
      </div>

      <div className="barra__pie">
        <span className="avatar avatar--sm barra__avatar" aria-hidden="true">
          {iniciales(usuario.nombre)}
        </span>
        <span className="barra__identidad">
          <span className="barra__usuario">{usuario.nombre}</span>
          <span className="barra__roles">
            {usuario.roles.length > 0
              ? usuario.roles.join(' · ')
              : 'Sin roles asignados'}
          </span>
        </span>
        <BotonTema className="barra__cuenta" />
        <NavLink
          to="/cuenta/contrasena"
          className="barra__cuenta"
          title="Cambiar contraseña"
          onClick={alNavegar}
        >
          <Icono nombre="candado" titulo="Cambiar contraseña" />
        </NavLink>
        <button
          type="button"
          className="barra__salir"
          onClick={salir}
          title="Cerrar sesión"
        >
          <Icono nombre="salir" titulo="Cerrar sesión" />
        </button>
      </div>
    </nav>
  )
}
