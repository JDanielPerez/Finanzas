import { useState } from 'react'
import { Link, useSearchParams } from 'react-router'
import { cuentas, deudas } from '../api/servicios'
import type { Deuda } from '../api/tipos'
import { Cargando, MensajeError } from '../componentes/Estados'
import { FilaDeuda } from '../componentes/FilaDeuda'
import { dinero } from '../util/formato'
import { useCarga } from '../util/useCarga'

type Vista = 'activas' | 'saldadas' | 'todas'

const VISTAS: Record<Vista, { texto: string; incluye: (d: Deuda) => boolean }> = {
  activas: { texto: 'Por pagar', incluye: (d) => d.estado !== 'SALDADA' },
  saldadas: { texto: 'Saldadas', incluye: (d) => d.estado === 'SALDADA' },
  todas: { texto: 'Todas', incluye: () => true },
}

interface Totales {
  saldo: number
  cuotas: number
  intereses: number
  cantidad: number
}

/** Totales por moneda de las deudas por pagar. */
function totalesPorMoneda(lista: Deuda[]): [string, Totales][] {
  const m = new Map<string, Totales>()
  for (const d of lista) {
    if (d.estado === 'SALDADA') continue
    const t = m.get(d.moneda) ?? { saldo: 0, cuotas: 0, intereses: 0, cantidad: 0 }
    t.saldo += d.saldo
    t.cuotas += d.cuota ?? 0
    t.intereses += d.interesMes
    t.cantidad += 1
    m.set(d.moneda, t)
  }
  return [...m.entries()].sort(([a], [b]) => a.localeCompare(b))
}

/** Listado de deudas: totales, deuda en tarjetas (de Cuentas) y tabla con "Registrar pago" por fila. */
export function ListaDeudas() {
  const [parametros, setParametros] = useSearchParams()
  const [seleccionado, setSeleccionado] = useState<number | null>(null)
  const vista = (parametros.get('ver') as Vista | null) ?? 'activas'
  const { datos, error, cargando, recargar } = useCarga(
    () => Promise.all([deudas.listar(), cuentas.listar('TARJETA_CREDITO')]),
    [],
  )

  const [lista, tarjetas] = datos ?? [[], []]
  const visibles = lista.filter((VISTAS[vista] ?? VISTAS.activas).incluye)
  const totales = totalesPorMoneda(lista)
  const conDeuda = tarjetas.filter((c) => c.activa && (c.saldo > 0 || (c.deudaUsd ?? 0) > 0))
  const deudaTarjetas = new Map<string, number>()
  for (const c of conDeuda) {
    if (c.saldo > 0) deudaTarjetas.set(c.moneda, (deudaTarjetas.get(c.moneda) ?? 0) + c.saldo)
    if (c.deudaUsd) deudaTarjetas.set('USD', (deudaTarjetas.get('USD') ?? 0) + c.deudaUsd)
  }
  const vencidas = lista.filter((d) => d.estado === 'VENCIDA').length
  const proximas = lista.filter((d) => d.estado === 'PROXIMA').length
  const hayAlgo = lista.length > 0 || conDeuda.length > 0

  return (
    <>
      <div className="encabezado">
        <div>
          <h1>Deudas</h1>
          <p className="tenue">Créditos y préstamos: cuánto debes, cuándo pagas y en qué orden conviene salir de ellos.</p>
        </div>
        <div className="acciones">
          {hayAlgo && (
            <Link to="/deudas/plan" className="boton">
              Plan de pago
            </Link>
          )}
          <Link to="/deudas/nueva" className="boton boton--primario">
            + Nueva deuda
          </Link>
        </div>
      </div>

      {error && <MensajeError error={error} reintentar={recargar} />}
      {cargando && !datos && <Cargando />}

      {datos && hayAlgo && (
        <section className="rejilla-totales" aria-label="Totales de deudas">
          {totales.map(([moneda, t]) => (
            <article key={moneda} className="tarjeta total">
              <h2 className="total__titulo">
                Deuda en créditos {totales.length > 1 && <span>{moneda}</span>}
              </h2>
              <p className="total__neto negativo">{dinero(t.saldo, moneda)}</p>
              <dl className="total__desglose">
                <div>
                  <dt>Cuotas al mes</dt>
                  <dd>{dinero(t.cuotas, moneda)}</dd>
                </div>
                <div>
                  <dt>Intereses este mes</dt>
                  <dd className="negativo">{dinero(t.intereses, moneda)}</dd>
                </div>
              </dl>
            </article>
          ))}
          {conDeuda.length > 0 && (
            <article className="tarjeta total">
              <h2 className="total__titulo">En tarjetas de crédito</h2>
              <p className="total__neto negativo" style={deudaTarjetas.size > 1 ? { fontSize: '1.5rem' } : undefined}>
                {[...deudaTarjetas.entries()].map(([m, v], i) => (
                  <span key={m}>
                    {i > 0 && <span className="tenue"> + </span>}
                    {dinero(v, m)}
                  </span>
                ))}
              </p>
              <p className="tenue total__cantidad">
                {conDeuda.length} {conDeuda.length === 1 ? 'tarjeta' : 'tarjetas'} · se manejan en{' '}
                <Link to="/cuentas">Cuentas</Link> y entran al plan de pago
              </p>
            </article>
          )}
          {lista.length > 0 && (
            <article className="tarjeta total">
              <h2 className="total__titulo">Cuotas por pagar</h2>
              <dl className="total__desglose">
                <div>
                  <dt>Vencidas</dt>
                  <dd className={vencidas > 0 ? 'negativo' : ''}>{vencidas}</dd>
                </div>
                <div>
                  <dt>Próximos 7 días</dt>
                  <dd>{proximas}</dd>
                </div>
              </dl>
            </article>
          )}
        </section>
      )}

      {datos && lista.length > 0 && (
        <div className="filtros-select tarjeta" role="group" aria-label="Filtros">
          <div className="campo">
            <label htmlFor="filtro-ver">Mostrar</label>
            <select
              id="filtro-ver"
              value={vista}
              onChange={(e) => setParametros(e.target.value === 'activas' ? {} : { ver: e.target.value }, { replace: true })}
            >
              {(Object.keys(VISTAS) as Vista[]).map((v) => (
                <option key={v} value={v}>
                  {VISTAS[v].texto}
                </option>
              ))}
            </select>
          </div>
        </div>
      )}

      {datos &&
        (visibles.length === 0 ? (
          <p className="tarjeta vacio">
            {lista.length === 0
              ? 'Aún no tienes créditos ni préstamos registrados. Agrega el de libre inversión, el del carro, la hipoteca o lo que le debas a alguien para ver cuándo terminas y cuánto pagas en intereses.'
              : 'No hay deudas en esta vista.'}
          </p>
        ) : (
          <div className="tarjeta tabla-contenedor">
            <table className="tabla" aria-label="Deudas">
              <thead>
                <tr>
                  <th scope="col">Deuda</th>
                  <th scope="col">Próxima cuota</th>
                  <th scope="col" className="tabla__numero">Tasa E.A.</th>
                  <th scope="col" className="tabla__numero">Cuota</th>
                  <th scope="col">Termina</th>
                  <th scope="col" className="tabla__numero">Saldo</th>
                  <th scope="col">
                    <span className="sr-only">Acciones</span>
                  </th>
                </tr>
              </thead>
              <tbody>
                {visibles.map((d) => (
                  <FilaDeuda key={d.id} deuda={d} seleccionado={seleccionado === d.id} alSeleccionar={() => setSeleccionado(d.id)} />
                ))}
              </tbody>
            </table>
          </div>
        ))}
    </>
  )
}
