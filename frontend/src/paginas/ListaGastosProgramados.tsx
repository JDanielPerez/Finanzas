import { useState } from 'react'
import { Link, useSearchParams } from 'react-router'
import { gastosProgramados } from '../api/servicios'
import type { GastoProgramado } from '../api/tipos'
import { Cargando, MensajeError } from '../componentes/Estados'
import { FilaGastoProgramado } from '../componentes/FilaGastoProgramado'
import { dinero } from '../util/formato'
import { useCarga } from '../util/useCarga'

type Vista = 'activos' | 'todos' | 'pausados'

const VISTAS: Record<Vista, { texto: string; incluye: (g: GastoProgramado) => boolean }> = {
  activos: { texto: 'Con pagos pendientes', incluye: (g) => g.activo && g.proximaFecha !== null },
  pausados: { texto: 'Pausados y terminados', incluye: (g) => !g.activo || g.proximaFecha === null },
  todos: { texto: 'Todos', incluye: () => true },
}

/** Compromiso mensual por moneda: suma del equivalente mensual de los que tienen pagos pendientes. */
function compromisoMensual(lista: GastoProgramado[]) {
  const porMoneda = new Map<string, { total: number; cantidad: number }>()
  for (const g of lista) {
    if (!VISTAS.activos.incluye(g)) continue
    const t = porMoneda.get(g.moneda) ?? { total: 0, cantidad: 0 }
    t.total += g.equivalenteMensual
    t.cantidad += 1
    porMoneda.set(g.moneda, t)
  }
  return [...porMoneda.entries()].sort(([a], [b]) => a.localeCompare(b))
}

/** Listado de gastos programados: compromiso mensual, vencidos y tabla con "Registrar pago" por fila. */
export function ListaGastosProgramados() {
  const [parametros, setParametros] = useSearchParams()
  const [seleccionado, setSeleccionado] = useState<number | null>(null)
  const vista = (parametros.get('ver') as Vista | null) ?? 'activos'
  const { datos, error, cargando, recargar } = useCarga(() => gastosProgramados.listar(), [])

  const lista = datos ?? []
  const visibles = lista.filter((VISTAS[vista] ?? VISTAS.activos).incluye)
  const compromiso = compromisoMensual(lista)
  const vencidos = lista.filter((g) => g.estado === 'VENCIDO').length
  const proximos = lista.filter((g) => g.estado === 'PROXIMO').length

  return (
    <>
      <div className="encabezado">
        <div>
          <h1>Gastos programados</h1>
          <p className="tenue">Arriendo, servicios, suscripciones y demás pagos que se repiten.</p>
        </div>
        <Link to="/gastos-programados/nuevo" className="boton boton--primario">
          + Nuevo gasto programado
        </Link>
      </div>

      {error && <MensajeError error={error} reintentar={recargar} />}
      {cargando && !datos && <Cargando />}

      {datos && lista.length > 0 && (
        <section className="rejilla-totales" aria-label="Compromiso mensual">
          {compromiso.map(([moneda, t]) => (
            <article key={moneda} className="tarjeta total">
              <h2 className="total__titulo">
                Compromiso mensual {compromiso.length > 1 && <span>{moneda}</span>}
              </h2>
              <p className="total__neto negativo">{dinero(t.total, moneda)}</p>
              <p className="tenue total__cantidad">
                {t.cantidad} {t.cantidad === 1 ? 'gasto programado' : 'gastos programados'} · los semanales, anuales, etc.
                se pasan a su valor mensual
              </p>
            </article>
          ))}
          <article className="tarjeta total">
            <h2 className="total__titulo">Por pagar</h2>
            <dl className="total__desglose">
              <div>
                <dt>Vencidos</dt>
                <dd className={vencidos > 0 ? 'negativo' : ''}>{vencidos}</dd>
              </div>
              <div>
                <dt>Próximos 7 días</dt>
                <dd>{proximos}</dd>
              </div>
            </dl>
          </article>
        </section>
      )}

      {datos && lista.length > 0 && (
        <div className="filtros-select tarjeta" role="group" aria-label="Filtros">
          <div className="campo">
            <label htmlFor="filtro-ver">Mostrar</label>
            <select
              id="filtro-ver"
              value={vista}
              onChange={(e) => setParametros(e.target.value === 'activos' ? {} : { ver: e.target.value }, { replace: true })}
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
              ? 'Aún no tienes gastos programados. Agrega tu arriendo, servicios o suscripciones para ver cuándo toca pagarlos.'
              : 'No hay gastos programados en esta vista.'}
          </p>
        ) : (
          <div className="tarjeta tabla-contenedor">
            <table className="tabla" aria-label="Gastos programados">
              <thead>
                <tr>
                  <th scope="col">Nombre</th>
                  <th scope="col">Próximo pago</th>
                  <th scope="col">Frecuencia</th>
                  <th scope="col">Pagado con</th>
                  <th scope="col" className="tabla__numero">Monto</th>
                  <th scope="col">
                    <span className="sr-only">Acciones</span>
                  </th>
                </tr>
              </thead>
              <tbody>
                {visibles.map((g) => (
                  <FilaGastoProgramado
                    key={g.id}
                    programado={g}
                    seleccionado={seleccionado === g.id}
                    alSeleccionar={() => setSeleccionado(g.id)}
                  />
                ))}
              </tbody>
            </table>
          </div>
        ))}
    </>
  )
}
