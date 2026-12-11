import { useState } from 'react'
import { useNavigate } from 'react-router'
import { gastos, ingresos, transferencias } from '../api/servicios'
import type { Cuenta } from '../api/tipos'
import { dinero, fecha } from '../util/formato'
import { useCarga } from '../util/useCarga'
import { useClicFila } from '../util/useClicFila'
import { Cargando, MensajeError } from './Estados'
import { conversionTransferencia, destinoTransferencia } from './FilaTransferencia'

const MAXIMO = 50

interface Movimiento {
  clave: string
  fecha: string
  id: number
  tipo: 'Ingreso' | 'Gasto' | 'Transferencia'
  descripcion: string
  detalle: string | null
  monto: number
  moneda: string
  /** true si el dinero entra a la cuenta (o baja la deuda de la tarjeta). */
  entra: boolean
  editar: string
}

/**
 * Últimos movimientos de una cuenta: ingresos, gastos y transferencias (enviadas y recibidas), del más reciente
 * al más antiguo. Doble clic (o toque) abre el movimiento para editarlo.
 */
export function HistorialCuenta({ cuenta }: { cuenta: Cuenta }) {
  const id = cuenta.id
  const { datos, error, cargando, recargar } = useCarga(
    () => Promise.all([ingresos.listar({ cuentaId: id }), gastos.listar({ cuentaId: id }), transferencias.listar({ cuentaId: id })]),
    [id],
  )
  const [seleccionado, setSeleccionado] = useState<string | null>(null)

  if (cargando && !datos) return <Cargando />
  if (error) return <MensajeError error={error} reintentar={recargar} />
  if (!datos) return null

  const [listaIngresos, listaGastos, listaTransferencias] = datos
  const esTarjeta = cuenta.tipo === 'TARJETA_CREDITO'
  const movimientos: Movimiento[] = [
    ...listaIngresos.map((i) => ({
      clave: `i-${i.id}`,
      fecha: i.fecha,
      id: i.id,
      tipo: 'Ingreso' as const,
      descripcion: i.descripcion || i.categoriaNombre,
      detalle: i.categoriaNombre,
      monto: i.monto,
      moneda: i.moneda,
      entra: true,
      editar: `/ingresos/${i.id}/editar`,
    })),
    ...listaGastos.map((g) => ({
      clave: `g-${g.id}`,
      fecha: g.fecha,
      id: g.id,
      tipo: 'Gasto' as const,
      descripcion: g.descripcion || g.categoriaNombre,
      detalle: g.categoriaNombre,
      monto: g.monto,
      moneda: g.moneda,
      entra: false,
      editar: `/gastos/${g.id}/editar`,
    })),
    ...listaTransferencias.map((t) => {
      const sale = t.cuentaOrigenId === id
      return {
        clave: `t-${t.id}`,
        fecha: t.fecha,
        id: t.id,
        tipo: 'Transferencia' as const,
        descripcion: t.descripcion || (sale ? `A ${destinoTransferencia(t)}` : `Desde ${t.cuentaOrigenNombre}`),
        detalle: sale ? `Hacia ${destinoTransferencia(t)}${conversionTransferencia(t) ? ` · ${conversionTransferencia(t)}` : ''}` : `Desde ${t.cuentaOrigenNombre}`,
        monto: sale ? t.monto : t.montoDestino,
        moneda: sale ? t.moneda : t.monedaDestino,
        entra: !sale,
        editar: `/transferencias/${t.id}/editar`,
      }
    }),
  ].sort((a, b) => (a.fecha === b.fecha ? b.id - a.id : b.fecha.localeCompare(a.fecha)))

  return (
    <section className="tarjeta">
      <h2>Movimientos</h2>
      {movimientos.length === 0 ? (
        <p className="tenue">Esta cuenta aún no tiene ingresos, gastos ni transferencias.</p>
      ) : (
        <>
          <div className="tabla-contenedor">
            <table className="tabla" aria-label="Movimientos de la cuenta">
              <thead>
                <tr>
                  <th scope="col">Fecha</th>
                  <th scope="col">Tipo</th>
                  <th scope="col">Descripción</th>
                  <th scope="col" className="tabla__numero">Monto</th>
                </tr>
              </thead>
              <tbody>
                {movimientos.slice(0, MAXIMO).map((m) => (
                  <FilaMovimiento
                    key={m.clave}
                    m={m}
                    esTarjeta={esTarjeta}
                    seleccionado={seleccionado === m.clave}
                    alSeleccionar={() => setSeleccionado(m.clave)}
                  />
                ))}
              </tbody>
            </table>
          </div>
          {movimientos.length > MAXIMO && (
            <p className="nota">Se muestran los {MAXIMO} más recientes de {movimientos.length}.</p>
          )}
        </>
      )}
    </section>
  )
}

function FilaMovimiento({
  m,
  esTarjeta,
  seleccionado,
  alSeleccionar,
}: {
  m: Movimiento
  esTarjeta: boolean
  seleccionado: boolean
  alSeleccionar: () => void
}) {
  const navegar = useNavigate()
  const editar = () => navegar(m.editar)
  const clics = useClicFila({ alDobleClic: editar, alTocar: editar })
  // En una tarjeta, lo que "entra" es un pago (baja la deuda) y lo que sale aumenta la deuda.
  const nota = esTarjeta ? (m.entra ? 'baja la deuda' : 'sube la deuda') : null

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
      onKeyDown={(e) => e.key === 'Enter' && editar()}
    >
      <td data-etiqueta="Fecha" className="tenue tabla__fecha">
        {fecha(m.fecha)}
      </td>
      <td data-etiqueta="Tipo">
        <span className="insignia">{m.tipo}</span>
      </td>
      <td data-etiqueta="Descripción" className="tabla__principal">
        <strong>{m.descripcion}</strong>
        {m.detalle && m.detalle !== m.descripcion && <span className="tabla__secundario tenue">{m.detalle}</span>}
      </td>
      <td data-etiqueta="Monto" className={`tabla__numero tabla__monto ${m.entra ? 'positivo' : 'negativo'}`}>
        <span>
          {m.entra ? '+' : '−'}
          {dinero(m.monto, m.moneda)}
          {nota && <span className="tabla__secundario tenue">{nota}</span>}
        </span>
      </td>
    </tr>
  )
}
