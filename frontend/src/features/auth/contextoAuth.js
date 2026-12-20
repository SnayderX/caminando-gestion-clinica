import { createContext } from 'react'

/**
 * Contexto de sesion: usuario autenticado y operaciones de entrada y salida.
 * Se consume con el hook `useAuth`.
 */
export const ContextoAuth = createContext(null)
