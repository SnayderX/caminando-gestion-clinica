import { Suspense, useEffect, useState } from 'react'
import { Outlet } from 'react-router-dom'
import BarraLateral from './BarraLateral.jsx'
import BarraSuperior from './BarraSuperior.jsx'
import PaletaComandos from './PaletaComandos.jsx'
import EsqueletoListado from '../../shared/EsqueletoListado.jsx'
import './disposicion.css'

/**
 * Armazon de la aplicacion (ADR-107): barra de navegacion arriba y area de
 * trabajo a todo el ancho. En pantallas estrechas la barra solo lleva la
 * marca, la persona y un boton de menu que abre el cajon lateral con el mapa
 * completo de modulos. Ctrl+K (Cmd+K en Mac) abre el buscador global desde
 * cualquier pantalla.
 */
export default function Disposicion() {
  const [cajonAbierto, setCajonAbierto] = useState(false)
  const [buscando, setBuscando] = useState(false)

  useEffect(() => {
    function alTeclear(evento) {
      if (
        (evento.ctrlKey || evento.metaKey) &&
        evento.key.toLowerCase() === 'k'
      ) {
        evento.preventDefault()
        setBuscando((abierto) => !abierto)
      }
    }
    window.addEventListener('keydown', alTeclear)
    return () => window.removeEventListener('keydown', alTeclear)
  }, [])

  return (
    <div className="disposicion">
      <a className="disposicion__salto" href="#contenido">
        Saltar al contenido
      </a>

      <BarraSuperior
        cajonAbierto={cajonAbierto}
        alAlternarCajon={() => setCajonAbierto((valor) => !valor)}
        alBuscar={() => setBuscando(true)}
      />

      <BarraLateral
        abierta={cajonAbierto}
        alNavegar={() => setCajonAbierto(false)}
      />

      {cajonAbierto && (
        <button
          type="button"
          className="disposicion__velo"
          aria-label="Cerrar la navegación"
          onClick={() => setCajonAbierto(false)}
        />
      )}

      <main className="disposicion__contenido" id="contenido">
        {/* La pantalla se descarga al abrirla (pantallas.js): mientras llega, la
            silueta de un listado en lugar de un hueco en blanco. */}
        <Suspense fallback={<CargaPantalla />}>
          <Outlet />
        </Suspense>
      </main>

      <PaletaComandos abierta={buscando} alCerrar={() => setBuscando(false)} />
    </div>
  )
}

/** Espera mientras se descarga una pantalla: la silueta anuncia la carga. */
function CargaPantalla() {
  return (
    <div role="status">
      <span className="solo-lectores">Cargando pantalla…</span>
      <EsqueletoListado />
    </div>
  )
}
