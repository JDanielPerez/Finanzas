import type { KeyboardEvent } from 'react'
import { Link, useNavigate } from 'react-router'
import { NOMBRE_FRECUENCIA, type GastoProgramado } from '../api/tipos'
import { dinero, fecha } from '../util/formato'
import { useClicFila } from '../util/useClicFila'
import { EstadoPago } from './EstadoPago'

interface Props {
  programado: GastoProgramado
  seleccionado: boolean
  alSeleccionar: () => void
}

/**
 * Una fila de la tabla de gastos programados.
 * Mouse: clic → resalta, doble clic → editar. Táctil: toque → editar. Teclado: Enter → editar.
 * El botón "Registrar pago" abre la pantalla de pago sin pasar por editar.
 */
export function FilaGastoProgramado({ programado: g, seleccionado, alSeleccionar }: Props) {
  const navegar = useNavigate()
  const editar = () => navegar(`/gastos-programados/${g.id}/editar`)
  const clics = useClicFila({ alDobleClic: editar, alTocar: editar })
  const pendiente = g.activo && g.proximaFecha !== null

  const tecla = (e: KeyboardEvent) => {
    if (e.key === 'Enter' && e.target === e.currentTarget) editar()
  }

  return (
    <tr
      tabIndex={0}
      aria-selected={seleccionado}
      title="Doble clic para editar"
      className={`tabla__fila${seleccionado ? ' tabla__fila--seleccionada' : ''}${pendiente ? '' : ' tabla__fila--inactiva'}`}
      onClick={() => {
        alSeleccionar()
        clics.onClick()
      }}
      onDoubleClick={clics.onDoubleClick}
      onKeyDown={tecla}
    >
      <td data-etiqueta="Nombre" className="tabla__principal">
        <strong>{g.nombre}</strong>
        <span className="tabla__secundario tenue">{g.categoriaNombre}</span>
      </td>
      <td data-etiqueta="Próximo pago" className="tabla__fecha">
        <span>
          {g.proximaFecha ? fecha(g.proximaFecha) : '—'}
          <span className="tabla__secundario">
            <EstadoPago programado={g} />
          </span>
        </span>
      </td>
      <td data-etiqueta="Frecuencia">{NOMBRE_FRECUENCIA[g.frecuencia]}</td>
      <td data-etiqueta="Pagado con">{g.cuentaNombre}</td>
      <td data-etiqueta="Monto" className="tabla__numero tabla__monto">
        <span>
          {g.montoEstimado && <span className="tenue tabla__aprox">aprox.</span>}
          {dinero(g.monto, g.moneda)}
        </span>
      </td>
      <td data-etiqueta="" className="tabla__accion">
        {pendiente && (
          <Link
            to={`/gastos-programados/${g.id}/pagar`}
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
