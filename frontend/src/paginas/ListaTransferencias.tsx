import { useState } from 'react'
import { Link, useSearchParams } from 'react-router'
import { cuentas, transferencias } from '../api/servicios'
import type { FiltroTransferencias } from '../api/tipos'
import { Cargando, MensajeError } from '../componentes/Estados'
import { FilaTransferencia } from '../componentes/FilaTransferencia'
import { mesActual, nombreMes, ultimosMeses } from '../util/formato'
import { useCarga } from '../util/useCarga'

const TODOS = 'todos'

/**
 * Listado de transferencias entre productos con filtros (mes, cuenta) en la URL.
 * No tienen totales: no son ingresos ni gastos, solo mueven dinero.
 */
export function ListaTransferencias() {
  const [parametros, setParametros] = useSearchParams()
  const [seleccionado, setSeleccionado] = useState<number | null>(null)
  // Sin parámetro "mes" se muestra el mes actual; "todos" quita el filtro.
  const mesParam = parametros.get('mes') ?? mesActual()
  const mes = mesParam === TODOS ? undefined : mesParam
  const cuentaId = Number(parametros.get('cuenta')) || undefined
  const filtro: FiltroTransferencias = { mes, cuentaId }

  const opciones = useCarga(() => cuentas.listar(), [])
  const { datos: lista, error, cargando, recargar } = useCarga(() => transferencias.listar(filtro), [mes, cuentaId])

  const poner = (clave: string, valor: string) => {
    const p = new URLSearchParams(parametros)
    if (valor) p.set(clave, valor)
    else p.delete(clave)
    setParametros(p, { replace: true })
  }

  const meses = [...new Set([...ultimosMeses(24), ...(mes ? [mes] : [])])].sort().reverse()
  const listaCuentas = opciones.datos ?? []

  return (
    <>
      <div className="encabezado">
        <div>
          <h1>Transferencias</h1>
          <p className="tenue">Dinero que mueves entre tus productos. No cuenta como ingreso ni como gasto.</p>
        </div>
        <Link to="/transferencias/nueva" className="boton boton--primario">
          + Nueva transferencia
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
          <label htmlFor="filtro-cuenta">Cuenta (origen o destino)</label>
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
        {cuentaId !== undefined && (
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
      {cargando && !lista && <Cargando />}

      {lista &&
        (lista.length === 0 ? (
          <p className="tarjeta vacio">
            {cuentaId !== undefined || mes ? 'No hay transferencias con estos filtros.' : 'Aún no has registrado transferencias.'}
          </p>
        ) : (
          <div className="tarjeta tabla-contenedor">
            <table className="tabla" aria-label="Transferencias">
              <thead>
                <tr>
                  <th scope="col">Fecha</th>
                  <th scope="col">Desde</th>
                  <th scope="col">Hacia</th>
                  <th scope="col">Descripción</th>
                  <th scope="col" className="tabla__numero">Monto</th>
                </tr>
              </thead>
              <tbody>
                {lista.map((t) => (
                  <FilaTransferencia
                    key={t.id}
                    transferencia={t}
                    seleccionado={seleccionado === t.id}
                    alSeleccionar={() => setSeleccionado(t.id)}
                  />
                ))}
              </tbody>
            </table>
          </div>
        ))}
    </>
  )
}
