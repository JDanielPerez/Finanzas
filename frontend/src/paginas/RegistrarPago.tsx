import { useEffect, useState, type FormEvent } from 'react'
import { Link, useNavigate, useParams, useSearchParams } from 'react-router'
import { ErrorApi } from '../api/cliente'
import { cuentas, gastosProgramados } from '../api/servicios'
import {
  CUENTAS_ORIGEN_GASTO,
  NOMBRE_FRECUENCIA,
  NOMBRE_TIPO,
  type Cuenta,
  type GastoProgramado,
  type SolicitudPago,
} from '../api/tipos'
import { Campo } from '../componentes/Campo'
import { EstadoPago } from '../componentes/EstadoPago'
import { Cargando, MensajeError } from '../componentes/Estados'
import { dinero, dosDecimales, entrada, fecha, formatearEntrada, hoyIso, leerNumero } from '../util/formato'
import { monedasDe, nombreMoneda } from '../util/monedas'

interface Formulario {
  fecha: string
  monto: string
  moneda: string
  cuentaId: string
  descripcion: string
  afectaSaldo: boolean
}

/** Solo rutas internas para el parámetro "volver" (p. ej. "/" desde el resumen). */
function destino(volver: string | null): string {
  return volver && volver.startsWith('/') && !volver.startsWith('//') ? volver : '/gastos-programados'
}

/**
 * Registrar el pago del periodo de un gasto programado: crea un gasto normal (resta del saldo o suma a
 * la deuda de la tarjeta) y la próxima fecha avanza un periodo. También permite omitir el periodo.
 */
export function RegistrarPago() {
  const { id } = useParams()
  const [parametros] = useSearchParams()
  const volver = destino(parametros.get('volver'))
  const navegar = useNavigate()

  const [programado, setProgramado] = useState<GastoProgramado | null>(null)
  const [listaCuentas, setListaCuentas] = useState<Cuenta[]>([])
  const [f, setF] = useState<Formulario>({ fecha: hoyIso(), monto: '', moneda: '', cuentaId: '', descripcion: '', afectaSaldo: true })
  const [cargando, setCargando] = useState(true)
  const [errorCarga, setErrorCarga] = useState<string | null>(null)
  const [errores, setErrores] = useState<Record<string, string>>({})
  const [error, setError] = useState<string | null>(null)
  const [enviando, setEnviando] = useState(false)

  useEffect(() => {
    Promise.all([gastosProgramados.obtener(Number(id)), cuentas.listar()])
      .then(([g, ctas]) => {
        setProgramado(g)
        setListaCuentas(ctas)
        // La fecha del pago es cuándo salió la plata: por defecto hoy (vencido o adelantado).
        setF({
          fecha: hoyIso(),
          monto: entrada(g.monto),
          moneda: g.moneda,
          cuentaId: String(g.cuentaId),
          descripcion: g.nombre,
          afectaSaldo: true,
        })
      })
      .catch((e) => setErrorCarga(e instanceof ErrorApi ? e.message : 'Error inesperado'))
      .finally(() => setCargando(false))
  }, [id])

  if (cargando) return <Cargando />
  if (errorCarga) return <MensajeError error={errorCarga} />
  if (!programado) return null

  const g = programado
  const pendiente = g.activo && g.proximaFecha !== null
  const opcionesCuenta = listaCuentas.filter(
    (c) => CUENTAS_ORIGEN_GASTO.includes(c.tipo) && (c.activa || c.id === g.cuentaId),
  )
  const cuenta = listaCuentas.find((c) => String(c.id) === f.cuentaId)
  const monedas = monedasDe(cuenta)
  const moneda = monedas.includes(f.moneda) ? f.moneda : (cuenta?.moneda ?? '')
  const esTarjeta = cuenta?.tipo === 'TARJETA_CREDITO'

  async function registrar(e: FormEvent) {
    e.preventDefault()
    setError(null)
    const errs: Record<string, string> = {}
    const monto = leerNumero(f.monto)
    if (!f.fecha) errs.fecha = 'Es obligatoria'
    else if (f.fecha > hoyIso()) errs.fecha = 'No puede ser una fecha futura'
    if (monto === null) errs.monto = 'Es obligatorio'
    else if (Number.isNaN(monto) || monto <= 0) errs.monto = 'Debe ser mayor que 0'
    else if (!dosDecimales(monto)) errs.monto = 'Máximo 2 decimales'
    if (!f.cuentaId) errs.cuentaId = 'Elige con qué pagaste'
    setErrores(errs)
    if (Object.keys(errs).length) return
    const solicitud: SolicitudPago = {
      fecha: f.fecha,
      monto: monto!,
      moneda: moneda || null,
      cuentaId: Number(f.cuentaId),
      descripcion: f.descripcion.trim() || null,
      afectaSaldo: f.afectaSaldo,
    }
    setEnviando(true)
    try {
      await gastosProgramados.pagar(g.id, solicitud)
      navegar(volver, { replace: true })
    } catch (err) {
      if (err instanceof ErrorApi) {
        setErrores(err.campos)
        setError(Object.keys(err.campos).length ? 'Revisa los campos marcados.' : err.message)
      } else setError('Error inesperado')
    } finally {
      setEnviando(false)
    }
  }

  async function omitir() {
    if (!window.confirm(`¿Omitir el pago del ${fecha(g.proximaFecha)}? No se registra ningún gasto y pasa al siguiente periodo.`))
      return
    setEnviando(true)
    try {
      await gastosProgramados.omitir(g.id)
      navegar(volver, { replace: true })
    } catch (err) {
      setError(err instanceof ErrorApi ? err.message : 'Error inesperado')
      setEnviando(false)
    }
  }

  return (
    <>
      <p className="migas">
        <Link to={volver}>← {volver === '/' ? 'Resumen' : 'Gastos programados'}</Link>
      </p>
      <h1>Registrar pago: {g.nombre}</h1>

      <section className="tarjeta">
        <dl className="ficha-pago">
          <div>
            <dt>Pago programado para</dt>
            <dd>
              {fecha(g.proximaFecha)} <EstadoPago programado={g} />
            </dd>
          </div>
          <div>
            <dt>Monto {g.montoEstimado ? 'aproximado' : 'programado'}</dt>
            <dd>{dinero(g.monto, g.moneda)}</dd>
          </div>
          <div>
            <dt>Frecuencia</dt>
            <dd>{NOMBRE_FRECUENCIA[g.frecuencia]}</dd>
          </div>
          <div>
            <dt>Categoría</dt>
            <dd>{g.categoriaNombre}</dd>
          </div>
        </dl>

        {!pendiente ? (
          <p className="alerta alerta--error">
            {g.activo ? 'Este gasto ya no tiene pagos pendientes.' : 'Este gasto está pausado.'}{' '}
            <Link to={`/gastos-programados/${g.id}/editar`}>Editarlo</Link>
          </p>
        ) : (
          <form className="formulario" onSubmit={registrar} noValidate>
            {error && <MensajeError error={error} />}
            <fieldset className="formulario__grupo formulario__columnas">
              <legend>Datos del pago</legend>
              <Campo etiqueta="Fecha en que pagaste" id="fecha" error={errores.fecha}>
                <input
                  id="fecha"
                  type="date"
                  value={f.fecha}
                  max={hoyIso()}
                  onChange={(e) => setF((x) => ({ ...x, fecha: e.target.value }))}
                  aria-invalid={errores.fecha ? true : undefined}
                />
              </Campo>
              <Campo etiqueta="Pagado con" id="cuentaId" error={errores.cuentaId}>
                <select
                  id="cuentaId"
                  value={f.cuentaId}
                  aria-invalid={errores.cuentaId ? true : undefined}
                  onChange={(e) => {
                    const nueva = listaCuentas.find((c) => String(c.id) === e.target.value)
                    setF((x) => ({
                      ...x,
                      cuentaId: e.target.value,
                      moneda: monedasDe(nueva).includes(x.moneda) ? x.moneda : (nueva?.moneda ?? ''),
                    }))
                  }}
                >
                  {opcionesCuenta.map((c) => (
                    <option key={c.id} value={c.id}>
                      {c.nombre} · {NOMBRE_TIPO[c.tipo]} ({c.moneda})
                      {c.activa ? '' : ' (inactiva)'}
                    </option>
                  ))}
                </select>
              </Campo>
              {monedas.length > 1 && (
                <Campo etiqueta="Moneda del pago" id="moneda" error={errores.moneda}>
                  <select id="moneda" value={moneda} onChange={(e) => setF((x) => ({ ...x, moneda: e.target.value }))}>
                    {monedas.map((m) => (
                      <option key={m} value={m}>
                        {nombreMoneda(m)}
                      </option>
                    ))}
                  </select>
                </Campo>
              )}
              <Campo
                etiqueta={moneda ? `Monto pagado (${moneda})` : 'Monto pagado'}
                id="monto"
                error={errores.monto}
                ayuda={g.montoEstimado ? 'Digita el valor real de este periodo' : undefined}
              >
                <input
                  id="monto"
                  inputMode="decimal"
                  value={f.monto}
                  autoFocus={g.montoEstimado}
                  aria-invalid={errores.monto ? true : undefined}
                  onChange={(e) => setF((x) => ({ ...x, monto: e.target.value }))}
                  onBlur={() => setF((x) => ({ ...x, monto: formatearEntrada(x.monto) }))}
                />
              </Campo>
              <Campo etiqueta="Descripción" id="descripcion" error={errores.descripcion}>
                <input
                  id="descripcion"
                  maxLength={160}
                  value={f.descripcion}
                  onChange={(e) => setF((x) => ({ ...x, descripcion: e.target.value }))}
                />
              </Campo>
            </fieldset>

            <label className="casilla">
              <input
                type="checkbox"
                checked={f.afectaSaldo}
                onChange={(e) => setF((x) => ({ ...x, afectaSaldo: e.target.checked }))}
              />
              <span>
                {esTarjeta
                  ? `Sumar a la deuda de la tarjeta${moneda === 'USD' && cuenta?.moneda !== 'USD' ? ' en dólares' : ''}`
                  : 'Descontar del saldo de la cuenta'}{' '}
                <span className="tenue">(desmárcalo si el saldo que digitaste ya incluye este pago)</span>
              </span>
            </label>

            <div className="formulario__acciones">
              <button type="button" className="boton formulario__eliminar" onClick={omitir} disabled={enviando}>
                Omitir este pago
              </button>
              <Link to={volver} className="boton">
                Cancelar
              </Link>
              <button className="boton boton--primario" disabled={enviando}>
                {enviando ? 'Registrando…' : 'Registrar pago'}
              </button>
            </div>
          </form>
        )}
      </section>
    </>
  )
}
