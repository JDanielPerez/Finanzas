import type { GastoProgramado } from '../api/tipos'

/** Texto corto de cuándo toca el próximo pago: "Vencido hace 3 días", "Hoy", "En 5 días", "Terminado"... */
export function textoEstado(g: Pick<GastoProgramado, 'estado' | 'diasParaPago'>): string {
  const d = g.diasParaPago
  switch (g.estado) {
    case 'INACTIVO':
      return 'Pausado'
    case 'TERMINADO':
      return 'Terminado'
    case 'VENCIDO':
      return d === -1 ? 'Venció ayer' : `Vencido hace ${-(d ?? 0)} días`
    default:
      return d === 0 ? 'Hoy' : d === 1 ? 'Mañana' : `En ${d} días`
  }
}

/** Insignia de color según el estado del gasto programado. */
export function EstadoPago({ programado }: { programado: Pick<GastoProgramado, 'estado' | 'diasParaPago'> }) {
  const clase =
    programado.estado === 'VENCIDO'
      ? 'insignia--vencido'
      : programado.estado === 'PROXIMO'
        ? 'insignia--proximo'
        : programado.estado === 'AL_DIA'
          ? ''
          : 'insignia--apagado'
  return <span className={`insignia ${clase}`}>{textoEstado(programado)}</span>
}
