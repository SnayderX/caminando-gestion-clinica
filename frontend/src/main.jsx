import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { BrowserRouter } from 'react-router-dom'
import App from './App.jsx'
import { precargarPantallasFrecuentes } from './app/precarga.js'
import ProveedorAuth from './features/auth/ProveedorAuth.jsx'
import LimiteErrores from './shared/LimiteErrores.jsx'
import ProveedorAvisos from './shared/ProveedorAvisos.jsx'
import '@fontsource-variable/lexend'
import '@fontsource-variable/source-sans-3'
import './index.css'
import './shared/ui.css'
import './shared/marca.css'

createRoot(document.getElementById('root')).render(
  <StrictMode>
    <BrowserRouter>
      <ProveedorAuth>
        <ProveedorAvisos>
          <LimiteErrores>
            <App />
          </LimiteErrores>
        </ProveedorAvisos>
      </ProveedorAuth>
    </BrowserRouter>
  </StrictMode>
)

// Tras un despliegue, una pestaña abierta pide archivos que ya no existen y
// la pantalla quedaba en blanco: se recarga una vez para traer la version nueva.
window.addEventListener('vite:preloadError', (evento) => {
  if (sessionStorage.getItem('recargadaPorVersion')) return
  evento.preventDefault()
  sessionStorage.setItem('recargadaPorVersion', '1')
  window.location.reload()
})
window.addEventListener('load', () => {
  window.setTimeout(() => sessionStorage.removeItem('recargadaPorVersion'), 10000)
})

precargarPantallasFrecuentes()
