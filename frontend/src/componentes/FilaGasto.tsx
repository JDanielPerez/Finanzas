import type { KeyboardEvent } from 'react'
import { useNavigate } from 'react-router'
import type { Gasto } from '../api/tipos'
import { dinero, fecha } from '../util/formato'
import { useClicFila } from '../util/useClicFila'

interface Props {
  gasto: Gasto
  seleccionado: boolean
  alSeleccionar: () => void
}

/**
 * Una fila de la tabla de gastos (no hay vista de detalle).
 * Mouse: clic → resalta la fila, doble clic → editar. Táctil: toque → editar. Teclado: Enter → editar.
 */
export function FilaGasto({ gasto: g, seleccionado, alSeleccionar }: Props) {
  const navegar = useNavigate()
  const editar = () => navegar(`/gastos/${g.id}/editar`)
  const clics = useClicFila({ alDobleClic: editar, alTocar: editar })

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
        {fecha(g.fecha)}
      </td>
      <td data-etiqueta="Descripción" className="tabla__principal">
        <strong>{g.descripcion || g.categoriaNombre}</strong>
      </td>
      <td data-etiqueta="Categoría">
        <span className="insignia">{g.categoriaNombre}</span>
      </td>
      <td data-etiqueta="Cuenta">
        {g.cuentaNombre}
      </td>
      <td data-etiqueta="Monto" className="tabla__numero tabla__monto negativo">
        <span>
          −{dinero(g.monto, g.moneda)}
          {!g.afectaSaldo && <span className="tenue">no afecta el saldo</span>}
        </span>
      </td>
    </tr>
  )
}
