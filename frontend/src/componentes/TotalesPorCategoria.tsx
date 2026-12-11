import type { TotalesIngresos as Totales } from '../api/tipos'
import { dinero } from '../util/formato'

interface Props {
  totales: Totales[]
  titulo: string
  /** Palabra para la cantidad: ['ingreso', 'ingresos'] o ['gasto', 'gastos']. */
  unidad: [string, string]
  /** Color del total: 'positivo' (verde) o 'negativo' (rojo). */
  tono: 'positivo' | 'negativo'
}

/** Total por moneda y desglose por categoría con barras proporcionales (ingresos y gastos). */
export function TotalesPorCategoria({ totales, titulo, unidad, tono }: Props) {
  if (totales.length === 0) {
    return (
      <section className="tarjeta total">
        <h2 className="total__titulo">{titulo}</h2>
        <p className="total__neto">{dinero(0)}</p>
      </section>
    )
  }
  return (
    <div className="totales-ingresos">
      {totales.map((t) => (
        <section key={t.moneda} className="tarjeta total">
          <h2 className="total__titulo">
            {titulo} {totales.length > 1 && <span>{t.moneda}</span>}
          </h2>
          <p className={`total__neto ${tono}`}>{dinero(t.total, t.moneda)}</p>
          <p className="tenue total__cantidad">
            {t.cantidad} {t.cantidad === 1 ? unidad[0] : unidad[1]}
          </p>
          <ul className="desglose">
            {t.porCategoria.map((c) => {
              const pct = t.total > 0 ? (c.total / t.total) * 100 : 0
              return (
                <li key={c.categoriaId}>
                  <span className="desglose__nombre">{c.categoriaNombre}</span>
                  <span className="desglose__valor">
                    {dinero(c.total, t.moneda)} <span className="tenue">· {Math.round(pct)} %</span>
                  </span>
                  <span className="barra-uso desglose__barra" aria-hidden="true">
                    <span className="barra-uso__relleno" style={{ width: `${pct}%`, display: 'block' }} />
                  </span>
                </li>
              )
            })}
          </ul>
        </section>
      ))}
    </div>
  )
}
