import type { Cuenta } from '../api/tipos'

/** Monedas en que se puede pagar con una cuenta: la suya; una tarjeta de crédito en pesos acepta además USD. */
export function monedasDe(cuenta: Cuenta | undefined): string[] {
  if (!cuenta) return []
  if (cuenta.tipo === 'TARJETA_CREDITO' && cuenta.moneda !== 'USD') return [cuenta.moneda, 'USD']
  return [cuenta.moneda]
}

export function nombreMoneda(m: string): string {
  return m === 'USD' ? 'Dólares (USD)' : m === 'COP' ? 'Pesos (COP)' : m
}
