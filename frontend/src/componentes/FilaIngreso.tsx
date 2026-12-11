import type { KeyboardEvent } from 'react'
import { useNavigate } from 'react-router'
import type { Ingreso } from '../api/tipos'
import { dinero, fecha } from '../util/formato'
import { useClicFila } from '../util/useClicFila'

interface Props {
  ingreso: Ingreso
  seleccionado: boolean
  alSeleccionar: () => void
}

/**
 * Una fila de la tabla de ingresos (no hay vista de detalle).
 * Mouse: clic → resalta la fila, doble clic → editar. Táctil: toque → editar. Teclado: Enter → editar.
 */
export function FilaIngreso({ ingreso: i, seleccionado, alSeleccionar }: Props) {
  const navegar = useNavigate()
  const editar = () => navegar(`/ingresos/${i.id}/editar`)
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
        {fecha(i.fecha)}
      </td>
      <td data-etiqueta="Descripción" className="tabla__principal">
        <strong>{i.descripcion || i.categoriaNombre}</strong>
      </td>
      <td data-etiqueta="Categoría">
        <span className="insignia">{i.categoriaNombre}</span>
      </td>
      <td data-etiqueta="Cuenta">{i.cuentaNombre}</td>
      <td data-etiqueta="Monto" className="tabla__numero tabla__monto positivo">
        <span>
          +{dinero(i.monto, i.moneda)}
          {!i.afectaSaldo && <span className="tenue">no suma al saldo</span>}
        </span>
      </td>
    </tr>
  )
}
