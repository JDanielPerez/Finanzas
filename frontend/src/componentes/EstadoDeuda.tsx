import type { Deuda } from '../api/tipos'

type ConEstado = Pick<Deuda, 'estado' | 'diasParaPago'>

/** Texto corto de la próxima cuota: "Vencida hace 3 días", "Hoy", "En 5 días", "Saldada"... */
export function textoEstadoDeuda(d: ConEstado): string {
  const dias = d.diasParaPago
  switch (d.estado) {
    case 'SALDADA':
      return 'Saldada'
    case 'SIN_FECHA':
      return 'Sin fecha de pago'
    case 'VENCIDA':
      return dias === -1 ? 'Venció ayer' : `Vencida hace ${-(dias ?? 0)} días`
    default:
      return dias === 0 ? 'Hoy' : dias === 1 ? 'Mañana' : `En ${dias} días`
  }
}

/** Insignia de color según el estado de la deuda. */
export function EstadoDeuda({ deuda }: { deuda: ConEstado }) {
  const clase =
    deuda.estado === 'VENCIDA'
      ? 'insignia--vencido'
      : deuda.estado === 'PROXIMA'
        ? 'insignia--proximo'
        : deuda.estado === 'AL_DIA' || deuda.estado === 'SALDADA'
          ? ''
          : 'insignia--apagado'
  return <span className={`insignia ${clase}`}>{textoEstadoDeuda(deuda)}</span>
}
