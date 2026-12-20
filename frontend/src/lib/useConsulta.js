import { useCallback, useEffect, useRef, useState } from 'react'
import { describirErrorApi } from './erroresApi.js'

/**
 * Capa de datos del frontend (ADR-095): una consulta de lectura ligada a
 * sus dependencias.
 *
 * Reune lo que cada pantalla repetia a mano: abortar la peticion anterior
 * cuando cambian las dependencias o se desmonta el componente, descartar la
 * respuesta de una consulta que ya no es la vigente (para que no "vuelva"
 * un resultado viejo por encima del nuevo), y traducir el error a un
 * mensaje mostrable.
 *
 * @param {(senal: AbortSignal) => Promise<any>} cargar funcion que hace la
 *     peticion; recibe la senal de aborto para pasarla al `api.js`
 * @param {any[]} dependencias valores que, al cambiar, disparan otra carga
 *     (token, ids, filtros). Solo primitivas.
 * @param {{activa?: boolean, conservarAlRecargar?: boolean, traducir?: (causa: unknown) => {mensaje: string, detalles: string[]}}} opciones
 *     `activa=false` no consulta nada (por ejemplo, hasta elegir una sede);
 *     `conservarAlRecargar` sigue mostrando los datos vigentes mientras
 *     `recargar` trae los nuevos, sin pasar por «cargando» (la agenda, para
 *     no volver a la primera hora tras cada accion, pedido del 2026-12-16);
 *     si cambian las dependencias, carga como siempre.
 *     `traducir` es el `describirError` de la feature, por defecto el comun.
 * @returns {{datos: any, error: {mensaje: string, detalles: string[]}|null, cargando: boolean, recargar: () => void, actualizar: (valor: any) => void}}
 *     `datos` es nulo mientras carga o si fallo. `recargar` repite la misma
 *     consulta. `actualizar` reemplaza los datos vigentes (o los transforma,
 *     si se pasa una funcion) tras una accion que ya devolvio la entidad
 *     actualizada, sin volver a pedirla.
 */
export function useConsulta(
  cargar,
  dependencias,
  { activa = true, conservarAlRecargar = false, traducir = describirErrorApi } = {}
) {
  const [version, setVersion] = useState(0)
  const delMismoPedido = JSON.stringify(dependencias)
  const clave = `${version}:${delMismoPedido}`
  const [respuesta, setRespuesta] = useState(null)

  // `cargar` y `traducir` cambian de identidad en cada render (son closures);
  // se leen desde una ref para que el efecto dependa solo de la clave.
  const referencias = useRef({ cargar, traducir })
  useEffect(() => {
    referencias.current = { cargar, traducir }
  })

  useEffect(() => {
    if (!activa) return undefined
    const control = new AbortController()

    Promise.resolve()
      .then(() => referencias.current.cargar(control.signal))
      .then((datos) => setRespuesta({ clave, pedido: delMismoPedido, datos, error: null }))
      .catch((causa) => {
        if (causa?.name === 'AbortError') return
        setRespuesta({
          clave,
          pedido: delMismoPedido,
          datos: null,
          error: referencias.current.traducir(causa),
        })
      })

    return () => control.abort()
  }, [clave, delMismoPedido, activa])

  const recargar = useCallback(() => setVersion((actual) => actual + 1), [])

  const actualizar = useCallback(
    (valor) =>
      setRespuesta((previa) => {
        if (previa === null) return previa
        const datos = typeof valor === 'function' ? valor(previa.datos) : valor
        return { ...previa, datos, error: null }
      }),
    []
  )

  if (!activa) {
    return { datos: null, error: null, cargando: false, recargar, actualizar }
  }

  const vigente =
    respuesta?.clave === clave ||
    (conservarAlRecargar && respuesta?.pedido === delMismoPedido && respuesta.error === null)
      ? respuesta
      : null
  return {
    datos: vigente?.datos ?? null,
    error: vigente?.error ?? null,
    cargando: vigente === null,
    recargar,
    actualizar,
  }
}
