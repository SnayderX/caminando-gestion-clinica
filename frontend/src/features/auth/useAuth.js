import { useContext } from 'react'
import { ContextoAuth } from './contextoAuth.js'

/**
 * Acceso a la sesion. Solo valido dentro de `ProveedorAuth`.
 *
 * Lleva el prefijo `use` porque React exige esa convencion para reconocerlo
 * como hook; el resto del codigo se mantiene en castellano.
 */
export function useAuth() {
  const contexto = useContext(ContextoAuth)
  if (!contexto) {
    throw new Error('useAuth requiere estar dentro de ProveedorAuth.')
  }
  return contexto
}
