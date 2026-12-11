import type { MouseEvent } from 'react'
import { Link, useNavigate } from 'react-router'
import { NOMBRE_TIPO, type Cuenta } from '../api/tipos'
import { dinero } from '../util/formato'
import { useClicFila } from '../util/useClicFila'

/**
 * Una fila de la tabla de cuentas.
 * Mouse: clic → detalle, doble clic → editar. Táctil: toque → detalle (allí está "Editar").
 */
export function FilaCuenta({ cuenta: c }: { cuenta: Cuenta }) {
  const navegar = useNavigate()
  const esTarjeta = c.tipo === 'TARJETA_CREDITO'
  const detalle = `/cuentas/${c.id}`
  const clics = useClicFila({
    alClic: () => navegar(detalle),
    alDobleClic: () => navegar(`/cuentas/${c.id}/editar`),
    alTocar: () => navegar(detalle),
  })

  // El enlace del nombre sirve para teclado y para abrir en otra pestaña (Ctrl/clic medio);
  // el clic normal lo maneja la fila para poder distinguir el doble clic.
  const clicEnlace = (e: MouseEvent) => {
    if (e.ctrlKey || e.metaKey || e.shiftKey || e.button !== 0) e.stopPropagation()
    else e.preventDefault()
  }

  return (
    <tr className={`tabla__fila${c.activa ? '' : ' tabla__fila--inactiva'}`} title="Doble clic para editar" {...clics}>
      <td data-etiqueta="Tipo de producto">
        <span className={`insignia insignia--${c.tipo.toLowerCase()}`}>{NOMBRE_TIPO[c.tipo]}</span>
      </td>
      <td data-etiqueta="Nombre" className="tabla__principal">
        <Link to={detalle} onClick={clicEnlace}>
          {c.nombre}
        </Link>
        {!c.activa && <span className="tenue"> (inactiva)</span>}
      </td>
      <td data-etiqueta="Entidad">{c.entidad ?? <span className="tenue">—</span>}</td>
      <td data-etiqueta="Últimos 4 dígitos" className="tabla__numero">
        {c.ultimosDigitos ? `···${c.ultimosDigitos}` : <span className="tenue">—</span>}
      </td>
      <td data-etiqueta="Saldo actual" className={`tabla__numero tabla__saldo${esTarjeta && c.saldo > 0 ? ' negativo' : ''}`}>
        {esTarjeta && c.saldo > 0 ? '−' : ''}
        {dinero(c.saldo, c.moneda)}
        {c.deudaUsd !== undefined && (
          <span className="tabla__secundario">−{dinero(c.deudaUsd, 'USD')}</span>
        )}
      </td>
    </tr>
  )
}
