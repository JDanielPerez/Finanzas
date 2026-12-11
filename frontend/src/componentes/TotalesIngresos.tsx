import type { TotalesIngresos as Totales } from '../api/tipos'
import { TotalesPorCategoria } from './TotalesPorCategoria'

/** Total por moneda y desglose por categoría de los ingresos. */
export function TotalesIngresos({ totales, titulo }: { totales: Totales[]; titulo: string }) {
  return <TotalesPorCategoria totales={totales} titulo={titulo} unidad={['ingreso', 'ingresos']} tono="positivo" />
}
