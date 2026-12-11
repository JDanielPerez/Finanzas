import { useEffect, useState, type FormEvent } from 'react'
import { Link } from 'react-router'
import { ErrorApi } from '../api/cliente'
import { deudas } from '../api/servicios'
import { NOMBRE_ESTRATEGIA, type Estrategia, type PlanDePago, type ResultadoPlan } from '../api/tipos'
import { Campo } from '../componentes/Campo'
import { Cargando, MensajeError } from '../componentes/Estados'
import { dinero, dosDecimales, entrada, formatearEntrada, leerNumero, nombreMes, numero } from '../util/formato'

const FILAS_CRONOGRAMA = 24

/** 27 → "2 años y 3 meses". */
function duracion(meses: number | null): string {
  if (meses === null) return 'No se termina'
  const a = Math.floor(meses / 12)
  const m = meses % 12
  const partes = [a ? `${a} ${a === 1 ? 'año' : 'años'}` : '', m ? `${m} ${m === 1 ? 'mes' : 'meses'}` : ''].filter(Boolean)
  return partes.join(' y ') || '0 meses'
}

function motivo(plan: PlanDePago, av: ResultadoPlan, bola: ResultadoPlan): string {
  const diferencia = bola.totalIntereses - av.totalIntereses
  if (plan.recomendada === 'BOLA_DE_NIEVE') {
    const primera = bola.orden[0]
    return `Bola de nieve cuesta solo ${dinero(diferencia)} más en intereses y salda «${primera?.nombre}» en el mes ${primera?.mes} (avalancha salda la primera en el mes ${av.orden[0]?.mes}). Esa victoria temprana ayuda a no abandonar el plan.`
  }
  if (diferencia < 1) return 'Con tus deudas las dos estrategias dan prácticamente lo mismo; avalancha ataca primero la tasa más cara.'
  return `Avalancha te ahorra ${dinero(diferencia)} en intereses frente a bola de nieve, porque ataca primero la deuda con la tasa más alta.`
}

function frenteAMinimos(mejor: ResultadoPlan, minimos: ResultadoPlan): string | null {
  if (minimos.meses === null) return 'Pagando solo los mínimos alguna deuda no se termina nunca.'
  const ahorro = minimos.totalIntereses - mejor.totalIntereses
  const antes = mejor.meses === null ? 0 : minimos.meses - mejor.meses
  if (ahorro < 1 && antes <= 0) return null
  return `Frente a pagar solo los mínimos ahorras ${dinero(ahorro)} en intereses${antes > 0 ? ` y terminas ${duracion(antes)} antes` : ''}.`
}

/** Recomendación de pago: compara avalancha, bola de nieve y solo mínimos con el mismo pago mensual. */
export function PlanPagoDeudas() {
  const [pagoTexto, setPagoTexto] = useState('')
  const [incluirTarjetas, setIncluirTarjetas] = useState(true)
  const [plan, setPlan] = useState<PlanDePago | null>(null)
  const [cargando, setCargando] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const [errorPago, setErrorPago] = useState<string | undefined>()
  const [ver, setVer] = useState<Estrategia | null>(null)
  const [todo, setTodo] = useState(false)

  async function calcular(pago: number | null, tarjetas: boolean) {
    setCargando(true)
    setError(null)
    setErrorPago(undefined)
    try {
      const p = await deudas.plan(pago, tarjetas)
      setPlan(p)
      setPagoTexto(entrada(p.pagoMensual))
      setVer(p.recomendada)
      setTodo(false)
    } catch (err) {
      if (err instanceof ErrorApi && err.campos.pagoMensual) setErrorPago(err.campos.pagoMensual)
      else setError(err instanceof ErrorApi ? err.message : 'Error inesperado')
    } finally {
      setCargando(false)
    }
  }

  useEffect(() => {
    void calcular(null, true)
  }, [])

  function enviar(e: FormEvent) {
    e.preventDefault()
    const n = leerNumero(pagoTexto)
    if (n !== null && (Number.isNaN(n) || n <= 0)) return setErrorPago('Debe ser un monto mayor que 0')
    if (n !== null && !dosDecimales(n)) return setErrorPago('Máximo 2 decimales')
    void calcular(n, incluirTarjetas)
  }

  const av = plan?.estrategias.find((e) => e.estrategia === 'AVALANCHA')
  const bola = plan?.estrategias.find((e) => e.estrategia === 'BOLA_DE_NIEVE')
  const minimos = plan?.estrategias.find((e) => e.estrategia === 'SOLO_MINIMOS')
  const elegida = plan?.estrategias.find((e) => e.estrategia === ver)
  const recomendada = plan?.estrategias.find((e) => e.estrategia === plan.recomendada)

  return (
    <>
      <p className="migas">
        <Link to="/deudas">← Deudas</Link>
      </p>
      <div className="encabezado">
        <div>
          <h1>Plan de pago</h1>
          <p className="tenue">
            Con un pago mensual fijo para deudas: primero cubres los mínimos y lo que sobra va a una deuda a la vez. Cuando
            terminas una, su cuota se suma al extra.
          </p>
        </div>
      </div>

      <form className="tarjeta formulario" onSubmit={enviar} noValidate>
        <div className="formulario__columnas">
          <Campo
            etiqueta="Cuánto puedes pagar al mes en deudas (COP)"
            id="pagoMensual"
            error={errorPago}
            ayuda={plan ? `Mínimo ${dinero(plan.pagoMinimo)} (la suma de las cuotas). Vacío = solo los mínimos` : undefined}
          >
            <input
              id="pagoMensual"
              inputMode="decimal"
              value={pagoTexto}
              aria-invalid={errorPago ? true : undefined}
              onChange={(e) => setPagoTexto(e.target.value)}
              onBlur={() => setPagoTexto((t) => formatearEntrada(t))}
            />
          </Campo>
        </div>
        <label className="casilla">
          <input
            type="checkbox"
            checked={incluirTarjetas}
            onChange={(e) => {
              setIncluirTarjetas(e.target.checked)
              void calcular(leerNumero(pagoTexto), e.target.checked)
            }}
          />
          <span>
            Incluir tarjetas de crédito <span className="tenue">(su deuda se toma de Cuentas)</span>
          </span>
        </label>
        <div className="formulario__acciones">
          <button className="boton boton--primario" disabled={cargando}>
            {cargando ? 'Calculando…' : 'Calcular'}
          </button>
        </div>
      </form>

      {error && <MensajeError error={error} />}
      {cargando && !plan && <Cargando />}

      {plan && plan.deudas.length === 0 && (
        <p className="tarjeta vacio">
          No tienes deudas por pagar{incluirTarjetas ? ' ni tarjetas con saldo' : ''}. <Link to="/deudas/nueva">Agrega una deuda</Link>.
        </p>
      )}

      {plan && av && bola && minimos && recomendada && (
        <>
          <section className="tarjeta">
            <h2 style={{ marginTop: 0 }}>Te recomendamos: {NOMBRE_ESTRATEGIA[recomendada.estrategia]}</h2>
            <p style={{ margin: '0 0 0.5rem' }}>{motivo(plan, av, bola)}</p>
            {frenteAMinimos(recomendada, minimos) && <p className="tenue" style={{ margin: 0 }}>{frenteAMinimos(recomendada, minimos)}</p>}
          </section>

          <section className="rejilla-totales" aria-label="Comparación de estrategias">
            {[av, bola, minimos].map((r) => (
              <article key={r.estrategia} className={`tarjeta total${r.estrategia === plan.recomendada ? ' total--destacado' : ''}`}>
                <h2 className="total__titulo">
                  {NOMBRE_ESTRATEGIA[r.estrategia]}
                  {r.estrategia === plan.recomendada && <span className="insignia" style={{ marginLeft: '0.5rem' }}>Recomendada</span>}
                </h2>
                <p className="total__neto">{duracion(r.meses)}</p>
                <dl className="total__desglose">
                  <div>
                    <dt>Sin deudas en</dt>
                    <dd>{r.fechaLibre ? nombreMes(r.fechaLibre) : '—'}</dd>
                  </div>
                  <div>
                    <dt>Intereses en total</dt>
                    <dd className="negativo">{dinero(r.totalIntereses)}</dd>
                  </div>
                </dl>
                <p className="tenue total__cantidad" style={{ marginTop: '0.75rem' }}>
                  {r.estrategia === 'AVALANCHA'
                    ? 'El extra va primero a la tasa más alta.'
                    : r.estrategia === 'BOLA_DE_NIEVE'
                      ? 'El extra va primero al saldo más pequeño.'
                      : 'Solo las cuotas; lo que se libera no se reinvierte.'}
                </p>
              </article>
            ))}
          </section>

          {plan.avisos.length > 0 && (
            <div className="alerta" role="note">
              <ul style={{ margin: 0, paddingLeft: '1.1rem' }}>
                {plan.avisos.map((a) => (
                  <li key={a}>{a}</li>
                ))}
              </ul>
            </div>
          )}

          <section className="tarjeta">
            <h2 style={{ marginTop: 0 }}>Deudas incluidas</h2>
            <p className="tenue" style={{ marginTop: 0 }}>
              Total {dinero(plan.saldoTotal)}
              {plan.trm !== null && <> · dólares convertidos con TRM {dinero(plan.trm)}</>}
            </p>
            <div className="tabla-contenedor">
              <table className="tabla" aria-label="Deudas incluidas">
                <thead>
                  <tr>
                    <th scope="col">Deuda</th>
                    <th scope="col" className="tabla__numero">Tasa E.A.</th>
                    <th scope="col" className="tabla__numero">Pago mínimo</th>
                    <th scope="col" className="tabla__numero">Saldo</th>
                  </tr>
                </thead>
                <tbody>
                  {plan.deudas.map((d) => (
                    <tr key={`${d.origen}-${d.id}`} className="tabla__fila">
                      <td data-etiqueta="Deuda" className="tabla__principal">
                        <strong>{d.nombre}</strong>
                        <span className="tabla__secundario tenue">{d.origen === 'TARJETA' ? 'Tarjeta de crédito' : 'Crédito o préstamo'}</span>
                      </td>
                      <td data-etiqueta="Tasa E.A." className="tabla__numero">{numero(d.tasaEa)} %</td>
                      <td data-etiqueta="Pago mínimo" className="tabla__numero">
                        {d.minimoEstimado && <span className="tenue tabla__aprox">aprox.</span>}
                        {dinero(d.minimo)}
                      </td>
                      <td data-etiqueta="Saldo" className="tabla__numero negativo">{dinero(d.saldo)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </section>

          <div className="filtros-select tarjeta" role="group" aria-label="Estrategia">
            <div className="campo">
              <label htmlFor="ver">Ver detalle de</label>
              <select id="ver" value={ver ?? ''} onChange={(e) => setVer(e.target.value as Estrategia)}>
                {plan.estrategias.map((r) => (
                  <option key={r.estrategia} value={r.estrategia}>
                    {NOMBRE_ESTRATEGIA[r.estrategia]}
                    {r.estrategia === plan.recomendada ? ' (recomendada)' : ''}
                  </option>
                ))}
              </select>
            </div>
          </div>

          {elegida && (
            <>
              <section className="tarjeta">
                <h2 style={{ marginTop: 0 }}>Orden en que terminas</h2>
                <div className="tabla-contenedor">
                  <table className="tabla" aria-label="Orden de pago">
                    <thead>
                      <tr>
                        <th scope="col">#</th>
                        <th scope="col">Deuda</th>
                        <th scope="col">Saldada en</th>
                        <th scope="col" className="tabla__numero">Intereses pagados</th>
                      </tr>
                    </thead>
                    <tbody>
                      {elegida.orden.map((o, i) => (
                        <tr key={`${o.origen}-${o.id}`} className="tabla__fila">
                          <td data-etiqueta="#">{i + 1}</td>
                          <td data-etiqueta="Deuda">{o.nombre}</td>
                          <td data-etiqueta="Saldada en">
                            {o.fecha ? `${nombreMes(o.fecha)} (mes ${o.mes})` : <span className="negativo">No se termina</span>}
                          </td>
                          <td data-etiqueta="Intereses pagados" className="tabla__numero">{dinero(o.intereses)}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              </section>

              <section className="tarjeta">
                <h2 style={{ marginTop: 0 }}>Mes a mes</h2>
                <div className="tabla-contenedor">
                  <table className="tabla" aria-label="Cronograma">
                    <thead>
                      <tr>
                        <th scope="col">Mes</th>
                        <th scope="col" className="tabla__numero">Pago</th>
                        <th scope="col" className="tabla__numero">Intereses</th>
                        <th scope="col">Extra va a</th>
                        <th scope="col" className="tabla__numero">Deuda restante</th>
                      </tr>
                    </thead>
                    <tbody>
                      {(todo ? elegida.cronograma : elegida.cronograma.slice(0, FILAS_CRONOGRAMA)).map((m) => (
                        <tr key={m.numero} className="tabla__fila">
                          <td data-etiqueta="Mes">
                            {nombreMes(m.mes)}
                            {m.saldadas.length > 0 && (
                              <span className="tabla__secundario positivo">Terminas: {m.saldadas.join(', ')}</span>
                            )}
                          </td>
                          <td data-etiqueta="Pago" className="tabla__numero">{dinero(m.pago)}</td>
                          <td data-etiqueta="Intereses" className="tabla__numero">{dinero(m.intereses)}</td>
                          <td data-etiqueta="Extra va a">{m.enfoque ?? '—'}</td>
                          <td data-etiqueta="Deuda restante" className="tabla__numero">{dinero(m.saldo)}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
                {!todo && elegida.cronograma.length > FILAS_CRONOGRAMA && (
                  <button type="button" className="boton boton--texto" onClick={() => setTodo(true)}>
                    Ver los {elegida.cronograma.length} meses
                  </button>
                )}
              </section>
            </>
          )}

          <p className="nota">
            Es una proyección: usa la tasa efectiva anual de cada deuda pasada a mensual y supone que no adquieres deudas nuevas
            ni usas más las tarjetas. Los valores reales dependen de tu banco.
          </p>
        </>
      )}
    </>
  )
}
