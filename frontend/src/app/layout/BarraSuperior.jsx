import { useCallback, useEffect, useLayoutEffect, useRef, useState } from 'react'
import { NavLink, useLocation } from 'react-router-dom'
import { useAuth } from '../../features/auth/useAuth.js'
import { moduloVisible } from '../../features/auth/roles.js'
import Icono from '../../shared/Icono.jsx'
import BotonTema from './BotonTema.jsx'
import Marca from '../../shared/Marca.jsx'
import MenuDesplegable from './MenuDesplegable.jsx'
import { GRUPOS_MODULOS, MENUS_BARRA } from './modulos.js'
import { iniciales } from './iniciales.js'

/**
 * Navegacion principal en escritorio: una barra arriba, en el teal profundo
 * de ADR-092, con la marca, los modulos que se navegan y la persona que esta
 * dentro (ADR-107).
 *
 * Solo lleva los modulos con ruta. Los que se alcanzan desde otra pantalla
 * (Atenciones en la cita, Historia en la ficha...) y los que aun no existen
 * no caben en una fila sin convertirla en ruido; siguen en el cajon lateral,
 * que es el mapa completo y se abre con el boton de menu en pantallas
 * estrechas. Los modulos `soloAdministrador` se ocultan al resto de roles,
 * como en el cajon; el backend lo exige igual.
 *
 * Para que la fila quepa, los modulos relacionados van en desplegables
 * (MENUS_BARRA): Caja y ventas, Catalogo y Administracion. Si aun asi no
 * cabe (pantalla justa, Administrador con todo el catalogo), se desplaza en
 * horizontal. Una flecha fija no basta
 * para taparle el borde a cualquier modulo: "Especialistas" y "Caja" no
 * ocupan lo mismo, y una flecha angosta deja el resto del nombre asomado y
 * roto igual que antes. Por eso el ancho de cada flecha se mide contra el
 * modulo que quede a medias en ese borde (ANCHO_MINIMO_FLECHA de piso, para
 * que siga siendo clicable si el sobrante es minimo) y se recalcula al
 * desplazar, cambiar de rol o de tamano de ventana.
 */
const ANCHO_MINIMO_FLECHA = 28

// El borde (en coordenadas de contenido) donde debe empezar cada flecha:
// arranca en el modulo que queda a medias en ese lado y, si con solo su
// sobrante no llega al ancho minimo para poder pulsarla, sigue tapando el
// modulo entero anterior — nunca solo un pedazo de uno. Ensanchar la flecha
// a un ancho fijo sin esto corta el siguiente modulo entero en su lugar.
function bordeDerecho(items, limite) {
  let indice = items.findIndex((li) => li.offsetLeft + li.offsetWidth > limite)
  if (indice === -1) return limite
  let borde = items[indice].offsetLeft
  while (limite - borde < ANCHO_MINIMO_FLECHA && indice > 0) {
    indice -= 1
    borde = items[indice].offsetLeft
  }
  return borde
}

function bordeIzquierdo(items, scrollLeft) {
  let indice = -1
  items.forEach((li, i) => {
    if (li.offsetLeft < scrollLeft) indice = i
  })
  if (indice === -1) return scrollLeft
  let borde = items[indice].offsetLeft + items[indice].offsetWidth
  while (
    borde - scrollLeft < ANCHO_MINIMO_FLECHA &&
    indice < items.length - 1
  ) {
    indice += 1
    borde = items[indice].offsetLeft + items[indice].offsetWidth
  }
  return borde
}

function EnlaceModulo({ modulo }) {
  return (
    <NavLink to={modulo.ruta} className="superior__enlace">
      <Icono nombre={modulo.icono} tamano={18} />
      <span>{modulo.nombre}</span>
    </NavLink>
  )
}

/** En Mac el atajo se escribe con ⌘; en el resto, con Ctrl. */
function esMac() {
  return (
    typeof navigator !== 'undefined' &&
    /Mac|iPhone|iPad/.test(navigator.platform ?? '')
  )
}

export default function BarraSuperior({
  cajonAbierto,
  alAlternarCajon,
  alBuscar = null,
}) {
  const { usuario, salir } = useAuth()
  const navRef = useRef(null)
  const [anchoIzquierda, setAnchoIzquierda] = useState(0)
  const [anchoDerecha, setAnchoDerecha] = useState(0)
  const [menuAbierto, setMenuAbierto] = useState(null)

  const cerrarMenu = useCallback(() => setMenuAbierto(null), [])

  const itemsDelNav = useCallback(() => {
    const el = navRef.current
    return el ? Array.from(el.querySelectorAll(':scope > ul > li')) : []
  }, [])

  const actualizarDesborde = useCallback(() => {
    const el = navRef.current
    if (!el) return
    const { scrollLeft, clientWidth, scrollWidth } = el
    const items = itemsDelNav()

    setAnchoIzquierda(
      scrollLeft <= 1 ? 0 : bordeIzquierdo(items, scrollLeft) - scrollLeft
    )

    const limite = scrollLeft + clientWidth
    setAnchoDerecha(
      limite >= scrollWidth - 1 ? 0 : limite - bordeDerecho(items, limite)
    )
  }, [itemsDelNav])

  const visibles = GRUPOS_MODULOS.flatMap((grupo) => grupo.modulos).filter(
    (modulo) => modulo.ruta && moduloVisible(modulo, usuario)
  )
  const enMenu = new Set(MENUS_BARRA.flatMap((menu) => menu.claves))
  const directos = visibles.filter((modulo) => !enMenu.has(modulo.clave))
  const menus = MENUS_BARRA.map((menu) => ({
    ...menu,
    modulos: menu.claves
      .map((clave) => visibles.find((modulo) => modulo.clave === clave))
      .filter(Boolean),
  })).filter((menu) => menu.modulos.length > 0)

  // Recalcula tras cada render (cambia el numero de modulos segun el rol) y
  // cuando el usuario se desplaza o cambia el tamano de la ventana.
  useEffect(() => {
    actualizarDesborde()
  })

  // La pastilla del modulo activo es una sola que se desliza de un modulo a
  // otro al navegar. Se coloca a mano tras pintar (DOM, no estado) y sin
  // transicion la primera vez, para que no entre volando desde la izquierda.
  const { pathname } = useLocation()
  const indicadorRef = useRef(null)
  useLayoutEffect(() => {
    const nav = navRef.current
    const indicador = indicadorRef.current
    if (!nav || !indicador) return undefined
    const colocar = () => {
      const activo = nav.querySelector('.superior__enlace.active')
      if (!activo) {
        indicador.classList.remove('superior__indicador--visible')
        return
      }
      const caja = activo.getBoundingClientRect()
      const base = nav.getBoundingClientRect()
      indicador.style.width = `${caja.width}px`
      indicador.style.height = `${caja.height}px`
      indicador.style.transform = `translate(${caja.left - base.left + nav.scrollLeft}px, ${caja.top - base.top}px)`
      indicador.classList.add('superior__indicador--visible')
    }
    colocar()
    const cuadro = requestAnimationFrame(() => indicador.classList.add('superior__indicador--listo'))
    window.addEventListener('resize', colocar)
    document.fonts?.ready.then(colocar)
    return () => {
      cancelAnimationFrame(cuadro)
      window.removeEventListener('resize', colocar)
    }
  }, [pathname, usuario])

  useEffect(() => {
    const el = navRef.current
    if (!el) return
    // El panel de un desplegable se posiciona contra su boton al abrirse: si
    // la fila se mueve, se cierra en vez de quedar flotando lejos de el.
    const alMover = () => {
      actualizarDesborde()
      cerrarMenu()
    }
    el.addEventListener('scroll', alMover, { passive: true })
    window.addEventListener('resize', alMover)
    return () => {
      el.removeEventListener('scroll', alMover)
      window.removeEventListener('resize', alMover)
    }
  }, [actualizarDesborde, cerrarMenu])

  // Nunca desplaza un ancho fijo: busca el modulo que sigue a medias en ese
  // borde y lo deja del todo a la vista, para no cambiar un modulo cortado
  // por otro.
  const desplazar = (sentido) => {
    const el = navRef.current
    if (!el) return
    const items = itemsDelNav()
    if (sentido > 0) {
      const limite = el.scrollLeft + el.clientWidth
      const objetivo = items.find(
        (li) => li.offsetLeft + li.offsetWidth > limite
      )
      el.scrollTo({
        left: objetivo ? objetivo.offsetLeft : el.scrollWidth,
        behavior: 'smooth',
      })
    } else {
      const objetivo = [...items]
        .reverse()
        .find((li) => li.offsetLeft < el.scrollLeft)
      const nuevo = objetivo
        ? Math.max(
            objetivo.offsetLeft + objetivo.offsetWidth - el.clientWidth,
            0
          )
        : 0
      el.scrollTo({ left: nuevo, behavior: 'smooth' })
    }
  }

  return (
    <header className="superior">
      <button
        type="button"
        className="superior__menu"
        aria-expanded={cajonAbierto}
        aria-controls="navegacion-principal"
        onClick={alAlternarCajon}
      >
        <Icono nombre={cajonAbierto ? 'cerrar' : 'menu'} tamano={22} />
        <span className="solo-lectores">
          {cajonAbierto ? 'Cerrar la navegación' : 'Abrir la navegación'}
        </span>
      </button>

      <div className="superior__marca">
        <Marca tamano={30} conNombre />
      </div>

      <div className="superior__nav-envoltorio">
        {anchoIzquierda > 0 && (
          <button
            type="button"
            className="superior__desplazar superior__desplazar--izquierda"
            style={{ width: anchoIzquierda }}
            onClick={() => desplazar(-1)}
          >
            <Icono nombre="antes" tamano={16} />
            <span className="solo-lectores">Ver módulos anteriores</span>
          </button>
        )}

        <nav className="superior__nav" aria-label="Módulos" ref={navRef}>
          <span className="superior__indicador" ref={indicadorRef} aria-hidden="true" />
          <ul className="superior__grupo">
            <li>
              <NavLink to="/" end className="superior__enlace">
                <Icono nombre="inicio" tamano={18} />
                <span>Inicio</span>
              </NavLink>
            </li>
          </ul>
          {directos.length > 0 && (
            <ul className="superior__grupo">
              {directos.map((modulo) => (
                <li key={modulo.clave}>
                  <EnlaceModulo modulo={modulo} />
                </li>
              ))}
            </ul>
          )}
          {menus.length > 0 && (
            <ul className="superior__grupo">
              {menus.map((menu) => (
                <li key={menu.titulo}>
                  {menu.modulos.length === 1 ? (
                    <EnlaceModulo modulo={menu.modulos[0]} />
                  ) : (
                    <MenuDesplegable
                      titulo={menu.titulo}
                      icono={menu.icono}
                      modulos={menu.modulos}
                      abierto={menuAbierto === menu.titulo}
                      alAlternar={() =>
                        setMenuAbierto((actual) =>
                          actual === menu.titulo ? null : menu.titulo
                        )
                      }
                      alCerrar={cerrarMenu}
                    />
                  )}
                </li>
              ))}
            </ul>
          )}
        </nav>

        {anchoDerecha > 0 && (
          <button
            type="button"
            className="superior__desplazar superior__desplazar--derecha"
            style={{ width: anchoDerecha }}
            onClick={() => desplazar(1)}
          >
            <Icono nombre="despues" tamano={16} />
            <span className="solo-lectores">Ver más módulos</span>
          </button>
        )}
      </div>

      {alBuscar && (
        <button
          type="button"
          className="superior__buscar"
          aria-label="Buscar"
          title={`Buscar (${esMac() ? '⌘' : 'Ctrl'}+K)`}
          aria-keyshortcuts="Control+K Meta+K"
          onClick={alBuscar}
        >
          <Icono nombre="buscar" tamano={18} />
          <span className="superior__buscar-texto">Buscar</span>
          <kbd className="superior__buscar-tecla" aria-hidden="true">
            {esMac() ? '⌘ K' : 'Ctrl K'}
          </kbd>
        </button>
      )}

      <div className="superior__persona">
        <span
          className="avatar avatar--sm superior__avatar"
          aria-hidden="true"
          title={[usuario.nombre, ...usuario.roles].join(' · ')}
        >
          {iniciales(usuario.nombre)}
        </span>
        <span className="superior__identidad">
          <span className="superior__usuario">{usuario.nombre}</span>
          <span className="superior__roles">
            {usuario.roles.length > 0
              ? usuario.roles.join(' · ')
              : 'Sin roles asignados'}
          </span>
        </span>
        <BotonTema className="superior__cuenta" />
        <NavLink
          to="/cuenta/contrasena"
          className="superior__cuenta"
          title="Cambiar contraseña"
        >
          <Icono nombre="candado" titulo="Cambiar contraseña" />
        </NavLink>
        <button
          type="button"
          className="superior__salir"
          onClick={salir}
          title="Cerrar sesión"
        >
          <Icono nombre="salir" titulo="Cerrar sesión" />
        </button>
      </div>
    </header>
  )
}
