import type { KeyboardEvent } from 'react'
import { useNavigate } from 'react-router'
import type { Transferencia } from '../api/tipos'
import { dinero, fecha, numero } from '../util/formato'
import { useClicFila } from '../util/useClicFila'

/** A dónde fue el dinero: la cuenta, la deuda o, si la deuda se borró, un texto. */
export function destinoTransferencia(t: Transferencia): string {
  return t.cuentaDestinoNombre ?? t.deudaNombre ?? 'Deuda eliminada'
}

/** "US$ 100,00 (TRM 4.000,00)" si se cambió de moneda; null si llegó lo mismo que salió. */
export function conversionTransferencia(t: Transferencia): string | null {
  if (t.monedaDestino === t.moneda) return null
  return `Llegan ${dinero(t.montoDestino, t.monedaDestino)}${t.trm ? ` (TRM ${numero(t.trm)})` : ''}`
}

interface Props {
  transferencia: Transferencia
  seleccionado: boolean
  alSeleccionar: () => void
}

/**
 * Una fila de la tabla de transferencias (no hay vista de detalle).
 * Mouse: clic → resalta la fila, doble clic → editar. Táctil: toque → editar. Teclado: Enter → editar.
 */
export function FilaTransferencia({ transferencia: t, seleccionado, alSeleccionar }: Props) {
  const navegar = useNavigate()
  const editar = () => navegar(`/transferencias/${t.id}/editar`)
  const clics = useClicFila({ alDobleClic: editar, alTocar: editar })
  const conversion = conversionTransferencia(t)

  const tecla = (e: KeyboardEvent) => {
    if (e.key === 'Enter') editar()
  }

  return (
    <tr
      tabIndex={0}
      aria-selected={seleccionado}
      title="Doble clic para editar"
      className={`tabla__fila${seleccionado ? ' tabla__fila--seleccionada' : ''}`}
      onClick={() => {
        alSeleccionar()
        clics.onClick()
      }}
      onDoubleClick={clics.onDoubleClick}
      onKeyDown={tecla}
    >
      <td data-etiqueta="Fecha" className="tenue tabla__fecha">
        {fecha(t.fecha)}
      </td>
      <td data-etiqueta="Desde">{t.cuentaOrigenNombre}</td>
      <td data-etiqueta="Hacia" className="tabla__principal">
        <strong>{destinoTransferencia(t)}</strong>
        {t.tipoAbono && (
          <span className="tabla__secundario tenue">{t.tipoAbono === 'CUOTA' ? 'Pago de cuota' : 'Abono a capital'}</span>
        )}
        {t.cuentaDestinoTipo === 'TARJETA_CREDITO' && <span className="tabla__secundario tenue">Pago de tarjeta</span>}
      </td>
      <td data-etiqueta="Descripción">{t.descripcion ?? <span className="tenue">—</span>}</td>
      <td data-etiqueta="Monto" className="tabla__numero tabla__monto">
        <span>
          {dinero(t.monto, t.moneda)}
          {conversion && <span className="tabla__secundario tenue">{conversion}</span>}
        </span>
      </td>
    </tr>
  )
}
