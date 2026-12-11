import { useCallback, useEffect, useState } from 'react'
import { ErrorApi } from '../api/cliente'

/** Ejecuta una carga asíncrona y expone datos, error y recarga. */
export function useCarga<T>(cargar: () => Promise<T>, dependencias: unknown[]) {
  const [datos, setDatos] = useState<T | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [cargando, setCargando] = useState(true)
  const [version, setVersion] = useState(0)

  // eslint-disable-next-line react-hooks/exhaustive-deps
  const fn = useCallback(cargar, dependencias)

  useEffect(() => {
    let vigente = true
    setCargando(true)
    setError(null)
    fn()
      .then((d) => vigente && setDatos(d))
      .catch((e) => vigente && setError(e instanceof ErrorApi ? e.message : 'Error inesperado'))
      .finally(() => vigente && setCargando(false))
    return () => {
      vigente = false
    }
  }, [fn, version])

  return { datos, error, cargando, recargar: () => setVersion((v) => v + 1) }
}
