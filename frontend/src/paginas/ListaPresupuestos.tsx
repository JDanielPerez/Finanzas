import { useState } from 'react'
import { Link, useSearchParams } from 'react-router'
import { ErrorApi } from '../api/cliente'
import { presupuestos } from '../api/servicios'
import type { EstadoPresupuesto, Presupuesto, SeguimientoPresupuestos } from '../api/tipos'
import { Cargando, MensajeError } from '../componentes/Estados'
import { dinero, mesActual, nombreMes, ultimosMeses } from '../util/formato'
import { useCarga } from '../util/useCarga'

const ESTADO: Record<EstadoPresupuesto, { texto: string; clase: string }> = {
  BIEN: { texto: 'Vas bien', clase: '' },
  CERCA: { texto: 'Cerca del límite', clase: 'insignia--proximo' },
  EXCEDIDO: { texto: 'Excedido', clase: 'insignia--vencido' },
}

/** 83.333 → "83,3" (porcentaje usado). */
const pct = (n: number) => n.toLocaleString('es-CO', { maximumFractionDigits: 1 })

/** "2026-12" → "2026-11". */
function mesAnterior(mes: string): string {
  const [a, m] = mes.split('-').map(Number)
  const d = new Date(a, m - 2, 1)
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}`
}

/** "2026-12" → "2027-01". */
function mesSiguiente(mes: string): string {
  const [a, m] = mes.split('-').map(Number)
  const d = new Date(a, m, 1)
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}`
}

/** Barra de uso con una marca en el % del mes transcurrido (para comparar el ritmo de gasto). */
function BarraPresupuesto({ porcentaje, estado, avanceMes }: { porcentaje: number; estado: EstadoPresupuesto; avanceMes: number }) {
  const mostrarMarca = avanceMes > 0 && avanceMes < 100
  return (
    <span className="barra-uso barra-presupuesto" aria-hidden="true">
      <span
        className="barra-uso__relleno"
        data-alto={estado === 'EXCEDIDO' ? '' : undefined}
        data-cerca={estado === 'CERCA' ? '' : undefined}
        style={{ width: `${Math.min(porcentaje, 100)}%`, display: 'block' }}
      />
      {mostrarMarca && <span className="barra-presupuesto__marca" style={{ left: `${avanceMes}%` }} />}
    </span>
  )
}

function FilaPresupuesto({ p, avanceMes }: { p: Presupuesto; avanceMes: number }) {
  const estado = ESTADO[p.estado]
  return (
    <li className="presupuesto">
      <div className="presupuesto__cabeza">
        <Link to={`/presupuestos/${p.id}/editar`} className="presupuesto__nombre" title="Editar presupuesto">
          {p.categoriaNombre}
          {!p.categoriaActiva && <span className="tenue"> (inactiva)</span>}
        </Link>
        <span className={`insignia ${estado.clase}`}>{estado.texto}</span>
      </div>
      <p className="presupuesto__montos">
        <strong className={p.estado === 'EXCEDIDO' ? 'negativo' : undefined}>{dinero(p.gastado, p.moneda)}</strong>
        <span className="tenue"> de {dinero(p.monto, p.moneda)} · {pct(p.porcentaje)} %</span>
      </p>
      <BarraPresupuesto porcentaje={p.porcentaje} estado={p.estado} avanceMes={avanceMes} />
      <p className="presupuesto__pie tenue">
        <span>
          {p.restante >= 0
            ? `Quedan ${dinero(p.restante, p.moneda)}`
            : `Te pasaste ${dinero(-p.restante, p.moneda)}`}
          {p.incluyeConversion && ' · incluye gastos convertidos con la TRM'}
          {p.gastosSinConvertir > 0 &&
            ` · ${p.gastosSinConvertir} ${p.gastosSinConvertir === 1 ? 'gasto' : 'gastos'} en otra moneda sin sumar (no hay TRM)`}
        </span>
        <Link to={`/gastos?mes=${p.mes}&categoria=${p.categoriaId}`}>
          {p.cantidadGastos} {p.cantidadGastos === 1 ? 'gasto' : 'gastos'}
        </Link>
      </p>
    </li>
  )
}

function Totales({ datos }: { datos: SeguimientoPresupuestos }) {
  if (datos.totales.length === 0) return null
  return (
    <div className="totales-ingresos">
      {datos.totales.map((t) => {
        const excedido = t.restante < 0
        return (
          <section key={t.moneda} className="tarjeta total">
            <h2 className="total__titulo">
              Presupuesto de {nombreMes(datos.mes)} {datos.totales.length > 1 && <span>{t.moneda}</span>}
            </h2>
            <p className={`total__neto${excedido ? ' negativo' : ''}`}>{dinero(t.gastado, t.moneda)}</p>
            <p className="tenue total__cantidad">
              gastado de {dinero(t.presupuestado, t.moneda)} ({pct(t.porcentaje)} %)
            </p>
            <BarraPresupuesto
              porcentaje={t.porcentaje}
              estado={excedido ? 'EXCEDIDO' : t.porcentaje >= 80 ? 'CERCA' : 'BIEN'}
              avanceMes={datos.avanceMes}
            />
            <p className="presupuesto__pie">
              <span className={excedido ? 'negativo' : 'positivo'}>
                {excedido ? `Excedido en ${dinero(-t.restante, t.moneda)}` : `Disponible ${dinero(t.restante, t.moneda)}`}
              </span>
            </p>
          </section>
        )
      })}
      {datos.avanceMes > 0 && datos.avanceMes < 100 && (
        <p className="tenue presupuesto__nota">
          La marca en cada barra es lo que va del mes ({Math.round(datos.avanceMes)} %): si el gasto la pasa, vas más
          rápido de lo previsto.
        </p>
      )}
      {datos.trm !== null && (
        <p className="tenue presupuesto__nota">Gastos en otra moneda convertidos con la TRM de hoy: {dinero(datos.trm)}.</p>
      )}
    </div>
  )
}

/** Presupuestos del mes (en la URL) con su avance, los gastos sin presupuesto y copiar del mes anterior. */
export function ListaPresupuestos() {
  const [parametros, setParametros] = useSearchParams()
  const mes = parametros.get('mes') ?? mesActual()
  const { datos, error, cargando, recargar } = useCarga(() => presupuestos.seguimiento(mes), [mes])
  const [copiando, setCopiando] = useState(false)
  const [aviso, setAviso] = useState<string | null>(null)
  const [errorCopia, setErrorCopia] = useState<string | null>(null)

  const anterior = mesAnterior(mes)
  const meses = [...new Set([mesSiguiente(mesActual()), ...ultimosMeses(24), mes])].sort().reverse()

  async function copiar() {
    setCopiando(true)
    setAviso(null)
    setErrorCopia(null)
    try {
      const r = await presupuestos.copiar(anterior, mes)
      setAviso(
        r.copiados === 0 && r.omitidos === 0
          ? `${nombreMes(anterior)} no tiene presupuestos para copiar.`
          : `Se copiaron ${r.copiados} ${r.copiados === 1 ? 'presupuesto' : 'presupuestos'}` +
              (r.omitidos ? ` (${r.omitidos} ya existían o su categoría está inactiva).` : '.'),
      )
      recargar()
    } catch (e) {
      setErrorCopia(e instanceof ErrorApi ? e.message : 'Error inesperado')
    } finally {
      setCopiando(false)
    }
  }

  return (
    <>
      <div className="encabezado">
        <h1>Presupuestos</h1>
        <div className="en-linea acciones">
          <button type="button" className="boton" onClick={copiar} disabled={copiando}>
            {copiando ? 'Copiando…' : `Copiar de ${nombreMes(anterior)}`}
          </button>
          <Link to={`/presupuestos/nuevo?mes=${mes}`} className="boton boton--primario">
            + Nuevo presupuesto
          </Link>
        </div>
      </div>

      <div className="filtros-select tarjeta" role="group" aria-label="Filtros">
        <div className="campo">
          <label htmlFor="filtro-mes">Mes</label>
          <select id="filtro-mes" value={mes} onChange={(e) => setParametros({ mes: e.target.value }, { replace: true })}>
            {meses.map((m) => (
              <option key={m} value={m}>
                {nombreMes(m)}
              </option>
            ))}
          </select>
        </div>
      </div>

      {aviso && (
        <p className="alerta" role="status">
          <span>{aviso}</span>
          <button type="button" className="boton boton--texto" onClick={() => setAviso(null)}>
            Cerrar
          </button>
        </p>
      )}
      {errorCopia && <MensajeError error={errorCopia} />}
      {error && <MensajeError error={error} reintentar={recargar} />}
      {cargando && !datos && <Cargando />}

      {datos && (
        <div className="rejilla-ingresos">
          {datos.presupuestos.length === 0 ? (
            <section className="tarjeta vacio">
              <p>No tienes presupuestos para {nombreMes(datos.mes)}.</p>
              <p>Define cuánto quieres gastar en cada categoría o copia los del mes anterior.</p>
              <Link to={`/presupuestos/nuevo?mes=${mes}`} className="boton boton--primario">
                Crear un presupuesto
              </Link>
            </section>
          ) : (
            <Totales datos={datos} />
          )}

          <div className="presupuestos-columna">
            {datos.presupuestos.length > 0 && (
              <ul className="tarjeta lista-presupuestos" aria-label="Presupuestos del mes">
                {datos.presupuestos.map((p) => (
                  <FilaPresupuesto key={p.id} p={p} avanceMes={datos.avanceMes} />
                ))}
              </ul>
            )}

            {datos.sinPresupuesto.length > 0 && (
              <section className="tarjeta">
                <h2>Gastos sin presupuesto</h2>
                <ul className="lista-simple">
                  {datos.sinPresupuesto.map((s) => (
                    <li key={`${s.categoriaId}-${s.moneda}`}>
                      <Link to={`/gastos?mes=${datos.mes}&categoria=${s.categoriaId}`}>{s.categoriaNombre}</Link>
                      <span className="resumen-pagos__dato">
                        <strong className="negativo">{dinero(s.gastado, s.moneda)}</strong>
                        <Link
                          to={`/presupuestos/nuevo?mes=${datos.mes}&categoria=${s.categoriaId}`}
                          className="boton boton--chico"
                        >
                          Presupuestar
                        </Link>
                      </span>
                    </li>
                  ))}
                </ul>
              </section>
            )}
          </div>
        </div>
      )}
    </>
  )
}
