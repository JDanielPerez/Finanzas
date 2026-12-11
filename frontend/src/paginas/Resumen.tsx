import type { MouseEvent, ReactNode } from 'react'
import { Link, useNavigate } from 'react-router'
import { cuentas, deudas, gastos, gastosProgramados, ingresos } from '../api/servicios'
import { useAuth } from '../auth/ContextoAuth'
import { EstadoDeuda } from '../componentes/EstadoDeuda'
import { EstadoPago } from '../componentes/EstadoPago'
import { Cargando, MensajeError } from '../componentes/Estados'
import { dinero, diasHasta, fecha, mesActual, nombreMes, textoDias } from '../util/formato'
import { useCarga } from '../util/useCarga'

/** Días hacia adelante de los pagos programados que se muestran (los vencidos siempre salen). */
const DIAS_PROXIMOS = 30

/**
 * Abre `a` al hacer clic en cualquier parte del elemento, salvo sobre un enlace o botón interno
 * (esos llevan a su propio destino) o si el usuario está seleccionando texto.
 */
function useAbrir(a: string) {
  const navegar = useNavigate()
  return (e: MouseEvent<HTMLElement>) => {
    if ((e.target as HTMLElement).closest('a, button')) return
    if (window.getSelection()?.toString()) return
    navegar(a)
  }
}

/**
 * Tarjeta del resumen que se abre completa con un clic. El título, centrado en su cuadro,
 * lleva el enlace para teclado y lectores de pantalla; las filas internas abren su propio destino.
 */
function TarjetaEnlace({ a, titulo, acciones, children }: {
  a: string
  titulo: ReactNode
  acciones?: ReactNode
  children?: ReactNode
}) {
  const abrir = useAbrir(a)
  return (
    <section className="tarjeta tarjeta--enlace" onClick={abrir}>
      <h2 className="tarjeta__titulo">
        <Link to={a}>{titulo}</Link>
      </h2>
      {children}
      {acciones && <div className="tarjeta__acciones">{acciones}</div>}
    </section>
  )
}

/** Tarjeta de patrimonio neto de una moneda; abre el listado de cuentas. */
function TarjetaTotal({ children, titulo }: { children: ReactNode; titulo: ReactNode }) {
  const abrir = useAbrir('/cuentas')
  return (
    <article className="tarjeta tarjeta--enlace total" onClick={abrir}>
      <h2 className="tarjeta__titulo total__titulo">
        <Link to="/cuentas">{titulo}</Link>
      </h2>
      {children}
    </article>
  )
}

/** Inicio: patrimonio por moneda (/api/cuentas/resumen) y próximos pagos y vencimientos. */
export function Resumen() {
  const { usuario } = useAuth()
  const { datos, error, cargando, recargar } = useCarga(
    () =>
      Promise.all([
        cuentas.resumen(),
        cuentas.listar(),
        ingresos.totales({ mes: mesActual() }),
        gastos.totales({ mes: mesActual() }),
        gastosProgramados.proximos(DIAS_PROXIMOS),
        deudas.listar(),
      ]),
    [],
  )

  if (cargando && !datos) return <Cargando />
  if (error) return <MensajeError error={error} reintentar={recargar} />
  if (!datos) return null
  const [totales, lista, ingresosMes, gastosMes, programados, listaDeudas] = datos
  const cuotas = listaDeudas.filter(
    (d) => d.proximaCuota && d.diasParaPago !== null && d.diasParaPago <= DIAS_PROXIMOS && d.estado !== 'SALDADA',
  )
  const deudaPorMoneda = new Map<string, number>()
  for (const d of listaDeudas) deudaPorMoneda.set(d.moneda, (deudaPorMoneda.get(d.moneda) ?? 0) + d.saldo)
  const activas = lista.filter((c) => c.activa)

  const pagos = activas
    .filter((c) => c.tipo === 'TARJETA_CREDITO' && c.saldo > 0 && c.proximoPago)
    .sort((a, b) => a.proximoPago!.localeCompare(b.proximoPago!))
  const vencimientos = activas
    .filter((c) => c.tipo === 'CDT' && c.fechaVencimiento)
    .sort((a, b) => a.fechaVencimiento!.localeCompare(b.fechaVencimiento!))

  const totalProgramado = new Map<string, number>()
  for (const g of programados) totalProgramado.set(g.moneda, (totalProgramado.get(g.moneda) ?? 0) + g.monto)

  return (
    <>
      <h1>{usuario ? `Hola, ${usuario.nombre.split(' ')[0]}` : 'Resumen'}</h1>

      {totales.length === 0 ? (
        <section className="tarjeta vacio">
          <p>Aún no tienes cuentas registradas.</p>
          <Link to="/cuentas/nueva" className="boton boton--primario">
            Agregar mi primera cuenta
          </Link>
        </section>
      ) : (
        <section className="rejilla-totales" aria-label="Totales por moneda">
          {totales.map((t) => (
            <TarjetaTotal
              key={t.moneda}
              titulo={<>Patrimonio neto {totales.length > 1 && <span>{t.moneda}</span>}</>}
            >
              <p className={`total__neto${t.neto < 0 ? ' negativo' : ''}`}>{dinero(t.neto, t.moneda)}</p>
              <dl className="total__desglose">
                <div>
                  <dt>Activos</dt>
                  <dd>{dinero(t.activos, t.moneda)}</dd>
                </div>
                <div>
                  <dt>Deuda en tarjetas</dt>
                  <dd className={t.pasivos > 0 ? 'negativo' : ''}>{dinero(t.pasivos, t.moneda)}</dd>
                </div>
              </dl>
            </TarjetaTotal>
          ))}
        </section>
      )}

      <div className="rejilla-2">
      {totales.length > 0 && (
        <TarjetaEnlace
          a="/gastos-programados"
          titulo="Próximos pagos programados"
          acciones={
            <Link to="/gastos-programados/nuevo" className="boton boton--chico">
              Programar uno
            </Link>
          }
        >
          {programados.length === 0 ? (
            <p className="tenue">No tienes pagos programados en los próximos {DIAS_PROXIMOS} días.</p>
          ) : (
            <ul className="lista-simple resumen-pagos">
              {programados.map((g) => (
                <li key={g.id}>
                  <Link to={`/gastos-programados/${g.id}/pagar?volver=/`} className="fila-enlace" title="Registrar pago">
                    <span className="fila-enlace__nombre">{g.nombre}</span>
                    <span className="resumen-pagos__dato">
                      <span>
                        {g.montoEstimado && <span className="tenue">aprox. </span>}
                        {dinero(g.monto, g.moneda)} · {fecha(g.proximaFecha)}
                      </span>
                      <EstadoPago programado={g} />
                    </span>
                  </Link>
                </li>
              ))}
              {[...totalProgramado.entries()].map(([moneda, total]) => (
                <li key={moneda} className="resumen-pagos__total">
                  <span>Total{totalProgramado.size > 1 ? ` ${moneda}` : ''}</span>
                  <strong className="negativo">{dinero(total, moneda)}</strong>
                </li>
              ))}
            </ul>
          )}
        </TarjetaEnlace>
      )}

      {listaDeudas.some((d) => d.estado !== 'SALDADA') && (
        <TarjetaEnlace
          a="/deudas"
          titulo="Cuotas de deudas"
          acciones={
            <Link to="/deudas/plan" className="boton boton--chico">
              Plan de pago
            </Link>
          }
        >
          {cuotas.length === 0 ? (
            <p className="tenue">No tienes cuotas en los próximos {DIAS_PROXIMOS} días.</p>
          ) : (
            <ul className="lista-simple resumen-pagos">
              {cuotas.map((d) => (
                <li key={d.id}>
                  <Link to={`/deudas/${d.id}/pagar`} className="fila-enlace" title="Registrar pago">
                    <span className="fila-enlace__nombre">{d.nombre}</span>
                    <span className="resumen-pagos__dato">
                      <span>
                        {dinero(d.cuota, d.moneda)} · {fecha(d.proximaCuota)}
                      </span>
                      <EstadoDeuda deuda={d} />
                    </span>
                  </Link>
                </li>
              ))}
            </ul>
          )}
          <ul className="lista-simple">
            {[...deudaPorMoneda.entries()].map(([moneda, total]) => (
              <li key={moneda} className="resumen-pagos__total">
                <span>Saldo en créditos{deudaPorMoneda.size > 1 ? ` ${moneda}` : ''}</span>
                <strong className="negativo">{dinero(total, moneda)}</strong>
              </li>
            ))}
          </ul>
        </TarjetaEnlace>
      )}

      {totales.length > 0 && (
        <TarjetaEnlace
          a="/ingresos"
          titulo={`Ingresos de ${nombreMes(mesActual())}`}
          acciones={
            <Link to="/ingresos/nuevo" className="boton boton--chico">
              Registrar uno
            </Link>
          }
        >
          {ingresosMes.length === 0 ? (
            <p className="tenue">Aún no registras ingresos este mes.</p>
          ) : (
            <ul className="lista-simple">
              {ingresosMes.map((t) => (
                <li key={t.moneda}>
                  <span>
                    {t.porCategoria.slice(0, 3).map((c) => c.categoriaNombre).join(', ')}
                    {t.porCategoria.length > 3 ? '…' : ''}
                  </span>
                  <strong className="positivo">{dinero(t.total, t.moneda)}</strong>
                </li>
              ))}
            </ul>
          )}
        </TarjetaEnlace>
      )}

      {totales.length > 0 && (
        <TarjetaEnlace
          a="/gastos"
          titulo={`Gastos de ${nombreMes(mesActual())}`}
          acciones={
            <Link to="/gastos/nuevo" className="boton boton--chico">
              Registrar uno
            </Link>
          }
        >
          {gastosMes.length === 0 ? (
            <p className="tenue">Aún no registras gastos este mes.</p>
          ) : (
            <ul className="lista-simple">
              {gastosMes.map((t) => (
                <li key={t.moneda}>
                  <span>
                    {t.porCategoria.slice(0, 3).map((c) => c.categoriaNombre).join(', ')}
                    {t.porCategoria.length > 3 ? '…' : ''}
                  </span>
                  <strong className="negativo">{dinero(t.total, t.moneda)}</strong>
                </li>
              ))}
            </ul>
          )}
        </TarjetaEnlace>
      )}

      {pagos.length > 0 && (
        <TarjetaEnlace a="/cuentas" titulo="Próximos pagos de tarjeta">
          <ul className="lista-simple">
            {pagos.map((c) => (
              <li key={c.id}>
                <Link to={`/cuentas/${c.id}`} className="fila-enlace">
                  <span className="fila-enlace__nombre">{c.nombre}</span>
                  <span>
                    {dinero(c.saldo, c.moneda)}
                    {c.deudaUsd !== undefined && <> + {dinero(c.deudaUsd, 'USD')}</>} · {fecha(c.proximoPago)}{' '}
                    <span className="tenue">({textoDias(diasHasta(c.proximoPago))})</span>
                  </span>
                </Link>
              </li>
            ))}
          </ul>
        </TarjetaEnlace>
      )}

      {vencimientos.length > 0 && (
        <TarjetaEnlace a="/cuentas" titulo="CDT por vencer">
          <ul className="lista-simple">
            {vencimientos.map((c) => (
              <li key={c.id}>
                <Link to={`/cuentas/${c.id}`} className="fila-enlace">
                  <span className="fila-enlace__nombre">{c.nombre}</span>
                  <span>
                    {dinero(c.valorAlVencimiento, c.moneda)} · {fecha(c.fechaVencimiento)}{' '}
                    <span className="tenue">({textoDias(c.diasParaVencer ?? null)})</span>
                  </span>
                </Link>
              </li>
            ))}
          </ul>
        </TarjetaEnlace>
      )}

      </div>

      <p className="nota">Los totales incluyen solo cuentas activas. Los saldos se digitan a mano.</p>
    </>
  )
}
