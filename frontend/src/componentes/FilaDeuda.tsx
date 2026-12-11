import type { KeyboardEvent } from 'react'
import { Link, useNavigate } from 'react-router'
import { NOMBRE_TIPO_DEUDA, type Deuda } from '../api/tipos'
import { dinero, fecha, numero } from '../util/formato'
import { useClicFila } from '../util/useClicFila'
import { EstadoDeuda } from './EstadoDeuda'

interface Props {
  deuda: Deuda
  seleccionado: boolean
  alSeleccionar: () => void
}

/** Cuándo se termina de pagar, en texto corto. */
export function textoFin(d: Deuda): string {
  if (d.estado === 'SALDADA') return 'Pagada'
  if (d.cuotaInsuficiente) return 'La cuota no cubre los intereses'
  if (d.cuotasRestantes === null) return 'Sin cuota fija'
  const cuotas = `${d.cuotasRestantes} ${d.cuotasRestantes === 1 ? 'cuota' : 'cuotas'}`
  return d.fechaFinEstimada ? `${cuotas} · ${fecha(d.fechaFinEstimada)}` : cuotas
}

/**
 * Una fila de la tabla de deudas.
 * Mouse: clic → resalta, doble clic → editar. Táctil: toque → editar. Teclado: Enter → editar.
 */
export function FilaDeuda({ deuda: d, seleccionado, alSeleccionar }: Props) {
  const navegar = useNavigate()
  const editar = () => navegar(`/deudas/${d.id}/editar`)
  const clics = useClicFila({ alDobleClic: editar, alTocar: editar })
  const saldada = d.estado === 'SALDADA'

  const tecla = (e: KeyboardEvent) => {
    if (e.key === 'Enter' && e.target === e.currentTarget) editar()
  }

  return (
    <tr
      tabIndex={0}
      aria-selected={seleccionado}
      title="Doble clic para editar"
      className={`tabla__fila${seleccionado ? ' tabla__fila--seleccionada' : ''}${saldada ? ' tabla__fila--inactiva' : ''}`}
      onClick={() => {
        alSeleccionar()
        clics.onClick()
      }}
      onDoubleClick={clics.onDoubleClick}
      onKeyDown={tecla}
    >
      <td data-etiqueta="Deuda" className="tabla__principal">
        <strong>{d.nombre}</strong>
        <span className="tabla__secundario tenue">
          {NOMBRE_TIPO_DEUDA[d.tipo]}
          {d.acreedor ? ` · ${d.acreedor}` : ''}
        </span>
      </td>
      <td data-etiqueta="Próxima cuota" className="tabla__fecha">
        <span>
          {d.proximaCuota ? fecha(d.proximaCuota) : '—'}
          <span className="tabla__secundario">
            <EstadoDeuda deuda={d} />
          </span>
        </span>
      </td>
      <td data-etiqueta="Tasa E.A." className="tabla__numero">
        {numero(d.tasaEa)} %
      </td>
      <td data-etiqueta="Cuota" className="tabla__numero">
        {d.cuota === null ? '—' : dinero(d.cuota, d.moneda)}
      </td>
      <td data-etiqueta="Termina">
        <span className={d.cuotaInsuficiente ? 'negativo' : undefined}>{textoFin(d)}</span>
      </td>
      <td data-etiqueta="Saldo" className="tabla__numero tabla__monto">
        <span className={saldada ? undefined : 'negativo'}>{dinero(d.saldo, d.moneda)}</span>
      </td>
      <td data-etiqueta="" className="tabla__accion">
        {!saldada && (
          <Link
            to={`/deudas/${d.id}/pagar`}
            className="boton boton--chico"
            onClick={(e) => e.stopPropagation()}
            onDoubleClick={(e) => e.stopPropagation()}
          >
            Registrar pago
          </Link>
        )}
      </td>
    </tr>
  )
}
