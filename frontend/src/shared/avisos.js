import { createContext, useContext } from 'react'

/**
 * Avisos flotantes de «hecho» (shared/ProveedorAvisos.jsx). Sin proveedor
 * (en las pruebas de una pantalla suelta) avisar no hace nada: el aviso es
 * un extra, la pantalla ya muestra el resultado.
 */
export const ContextoAvisos = createContext({ avisar: () => {} })

export function useAvisos() {
  return useContext(ContextoAvisos)
}
