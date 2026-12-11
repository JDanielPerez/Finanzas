import { useState } from 'react'
import { Link, useSearchParams } from 'react-router'
import { categorias, cuentas, gastos } from '../api/servicios'
import { CUENTAS_ORIGEN_GASTO, type FiltroGastos } from '../api/tipos'
import { Cargando, MensajeError } from '../componentes/Estados'
import { FilaGasto } from '../componentes/FilaGasto'
import { TotalesPorCategoria } from '../componentes/TotalesPorCategoria'
import { mesActual, nombreMes, ultimosMeses } from '../util/formato'
import { useCarga } from '../util/useCarga'

const TODOS = 'todos'

/** Listado de gastos con filtros (mes, categoría, cuenta) en la URL y totales por categoría del filtro. */
export function ListaGastos() {
  const [parametros, setParametros] = useSearchParams()
  const [seleccionado, setSeleccionado] = useState<number | null>(null)
  // Sin parámetro "mes" se muestra el mes actual; "todos" quita el filtro.
  const mesParam = parametros.get('mes') ?? mesActual()
  const mes = mesParam === TODOS ? undefined : mesParam
  const categoriaId = Number(parametros.get('categoria')) || undefined
  const cuentaId = Number(parametros.get('cuenta')) || undefined
  const filtro: FiltroGastos = { mes, categoriaId, cuentaId }

  const opciones = useCarga(() => Promise.all([categorias.listar('GASTO'), cuentas.listar()]), [])
  const { datos, error, cargando, recargar } = useCarga(
    () => Promise.all([gastos.listar(filtro), gastos.totales(filtro)]),
    [mes, categoriaId, cuentaId],
  )

  const poner = (clave: string, valor: string) => {
    const p = new URLSearchParams(parametros)
    if (valor) p.set(clave, valor)
    else p.delete(clave)
    setParametros(p, { replace: true })
  }

  const meses = [...new Set([...ultimosMeses(24), ...(mes ? [mes] : [])])].sort().reverse()
  const [lista, totales] = datos ?? [[], []]
  const [listaCategorias, todasCuentas] = opciones.datos ?? [[], []]
  const listaCuentas = todasCuentas.filter((c) => CUENTAS_ORIGEN_GASTO.includes(c.tipo))
  const hayFiltroExtra = categoriaId !== undefined || cuentaId !== undefined

  return (
    <>
      <div className="encabezado">
        <h1>Gastos</h1>
        <Link to="/gastos/nuevo" className="boton boton--primario">
          + Nuevo gasto
        </Link>
      </div>

      <div className="filtros-select tarjeta" role="group" aria-label="Filtros">
        <div className="campo">
          <label htmlFor="filtro-mes">Mes</label>
          <select id="filtro-mes" value={mes ?? TODOS} onChange={(e) => poner('mes', e.target.value)}>
            <option value={TODOS}>Todos los meses</option>
            {meses.map((m) => (
              <option key={m} value={m}>
                {nombreMes(m)}
              </option>
            ))}
          </select>
        </div>
        <div className="campo">
          <label htmlFor="filtro-categoria">Categoría</label>
          <select
            id="filtro-categoria"
            value={categoriaId ?? ''}
            onChange={(e) => poner('categoria', e.target.value)}
          >
            <option value="">Todas</option>
            {listaCategorias.map((c) => (
              <option key={c.id} value={c.id}>
                {c.nombre}
                {c.activa ? '' : ' (inactiva)'}
              </option>
            ))}
          </select>
        </div>
        <div className="campo">
          <label htmlFor="filtro-cuenta">Cuenta</label>
          <select id="filtro-cuenta" value={cuentaId ?? ''} onChange={(e) => poner('cuenta', e.target.value)}>
            <option value="">Todas</option>
            {listaCuentas.map((c) => (
              <option key={c.id} value={c.id}>
                {c.nombre}
                {c.activa ? '' : ' (inactiva)'}
              </option>
            ))}
          </select>
        </div>
        {hayFiltroExtra && (
          <button
            type="button"
            className="boton boton--texto filtros-select__limpiar"
            onClick={() => setParametros(mes ? { mes } : { mes: TODOS }, { replace: true })}
          >
            Quitar filtros
          </button>
        )}
      </div>

      {error && <MensajeError error={error} reintentar={recargar} />}
      {cargando && !datos && <Cargando />}

      {datos && (
        <div className="rejilla-ingresos">
          <TotalesPorCategoria
            totales={totales}
            titulo={mes ? `Gastos de ${nombreMes(mes)}` : 'Total de gastos'}
            unidad={['gasto', 'gastos']}
            tono="negativo"
          />

          {lista.length === 0 ? (
            <p className="tarjeta vacio">
              {hayFiltroExtra || mes ? 'No hay gastos con estos filtros.' : 'Aún no has registrado gastos.'}
            </p>
          ) : (
            <div className="tarjeta tabla-contenedor">
              <table className="tabla" aria-label="Gastos">
                <thead>
                  <tr>
                    <th scope="col">Fecha</th>
                    <th scope="col">Descripción</th>
                    <th scope="col">Categoría</th>
                    <th scope="col">Cuenta</th>
                    <th scope="col" className="tabla__numero">Monto</th>
                  </tr>
                </thead>
                <tbody>
                  {lista.map((g) => (
                    <FilaGasto
                      key={g.id}
                      gasto={g}
                      seleccionado={seleccionado === g.id}
                      alSeleccionar={() => setSeleccionado(g.id)}
                    />
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      )}
    </>
  )
}
