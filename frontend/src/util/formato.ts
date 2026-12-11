const formatos = new Map<string, Intl.NumberFormat>()

/** Siempre 2 decimales y punto de miles, también en números de 4 cifras (1.000,00). */
const DOS_DECIMALES: Intl.NumberFormatOptions = {
  minimumFractionDigits: 2,
  maximumFractionDigits: 2,
  // 'always' (ES2023): agrupa también los números de 4 cifras; los tipos de TS aún lo declaran boolean.
  useGrouping: 'always' as unknown as boolean,
}

const numeroEsCo = new Intl.NumberFormat('es-CO', DOS_DECIMALES)

/** 1000000 → "1.000.000,00". */
export function numero(valor: number | undefined | null): string {
  if (valor === undefined || valor === null) return '—'
  return numeroEsCo.format(valor)
}

/** 1234567.5 → "$ 1.234.567,50" en COP, "US$ 1.234.567,50" en USD. */
export function dinero(valor: number | undefined | null, moneda = 'COP'): string {
  if (valor === undefined || valor === null) return '—'
  let f = formatos.get(moneda)
  if (!f) {
    try {
      f = new Intl.NumberFormat('es-CO', { ...DOS_DECIMALES, style: 'currency', currency: moneda })
    } catch {
      f = numeroEsCo
    }
    formatos.set(moneda, f)
  }
  return f.format(valor)
}

export function porcentaje(valor: number | undefined | null): string {
  if (valor === undefined || valor === null) return '—'
  return `${numero(valor)} % E.A.`
}

/** "2026-12-15" → "15 dic 2026" (sin desfase de zona horaria). */
export function fecha(iso: string | undefined | null): string {
  if (!iso) return '—'
  const [a, m, d] = iso.split('-').map(Number)
  return new Date(a, m - 1, d).toLocaleDateString('es-CO', { day: 'numeric', month: 'short', year: 'numeric' })
}

export function diasHasta(iso: string | undefined): number | null {
  if (!iso) return null
  const [a, m, d] = iso.split('-').map(Number)
  const hoy = new Date()
  hoy.setHours(0, 0, 0, 0)
  return Math.round((new Date(a, m - 1, d).getTime() - hoy.getTime()) / 86_400_000)
}

export function textoDias(dias: number | null): string {
  if (dias === null) return ''
  if (dias === 0) return 'hoy'
  if (dias === 1) return 'mañana'
  return `en ${dias} días`
}

const dosDigitos = (n: number) => String(n).padStart(2, '0')

/** Fecha local de hoy en formato AAAA-MM-DD. */
export function hoyIso(): string {
  const h = new Date()
  return `${h.getFullYear()}-${dosDigitos(h.getMonth() + 1)}-${dosDigitos(h.getDate())}`
}

/** Mes actual en formato AAAA-MM. */
export function mesActual(): string {
  return hoyIso().slice(0, 7)
}

/** "2026-12" → "diciembre de 2026". */
export function nombreMes(mes: string): string {
  const [a, m] = mes.split('-').map(Number)
  return new Date(a, m - 1, 1).toLocaleDateString('es-CO', { month: 'long', year: 'numeric' })
}

/** Los últimos n meses (AAAA-MM), del más reciente al más antiguo. */
export function ultimosMeses(n: number): string[] {
  const h = new Date()
  return Array.from({ length: n }, (_, i) => {
    const d = new Date(h.getFullYear(), h.getMonth() - i, 1)
    return `${d.getFullYear()}-${dosDigitos(d.getMonth() + 1)}`
  })
}

/** true si el número tiene como máximo 2 decimales. */
export function dosDecimales(n: number): boolean {
  return Math.abs(Math.round(n * 100) - n * 100) < 1e-6
}

/**
 * Para campos de monto: al salir del campo, "1000000" o "1000000.5" queda "1.000.000,00" / "1.000.000,50".
 * Si el texto no es un número válido lo deja igual para que la validación lo marque.
 */
export function formatearEntrada(texto: string): string {
  const n = leerNumero(texto)
  return n === null || Number.isNaN(n) ? texto : numero(n)
}

/** Valor de un número para precargar un campo de monto ("" si no hay valor). */
export function entrada(valor: number | undefined | null): string {
  return valor === undefined || valor === null ? '' : numero(valor)
}

/** Acepta "1.234.567,89", "1234567.89" o "1,5" y devuelve número (null si está vacío, NaN si no es válido). */
export function leerNumero(v: string): number | null {
  let s = v.trim().replace(/\s|\$/g, '')
  if (!s) return null
  if (s.includes(',')) s = s.replace(/\./g, '').replace(',', '.')
  else if (/^\d{1,3}(\.\d{3})+$/.test(s)) s = s.replace(/\./g, '')
  const n = Number(s)
  return Number.isFinite(n) ? n : NaN
}
