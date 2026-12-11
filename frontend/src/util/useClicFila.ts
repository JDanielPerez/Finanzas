import { useEffect, useRef } from 'react'

const ESPERA_DOBLE_CLIC = 250

/** true en pantallas táctiles (sin puntero que pueda "pasar por encima"), donde no hay doble clic. */
export function esTactil(): boolean {
  return typeof window !== 'undefined' && window.matchMedia('(hover: none)').matches
}

interface Opciones {
  /** Clic simple con mouse. Se ejecuta tras una espera corta para no chocar con el doble clic. */
  alClic?: () => void
  /** Doble clic con mouse. */
  alDobleClic: () => void
  /** Toque en pantalla táctil (no existe doble clic). */
  alTocar: () => void
}

/** Manejadores de clic y doble clic para filas de listados. */
export function useClicFila({ alClic, alDobleClic, alTocar }: Opciones) {
  const temporizador = useRef<number | undefined>(undefined)
  useEffect(() => () => window.clearTimeout(temporizador.current), [])

  return {
    onClick: () => {
      if (esTactil()) return alTocar()
      window.clearTimeout(temporizador.current)
      if (alClic) temporizador.current = window.setTimeout(alClic, ESPERA_DOBLE_CLIC)
    },
    onDoubleClick: () => {
      window.clearTimeout(temporizador.current)
      alDobleClic()
    },
  }
}
