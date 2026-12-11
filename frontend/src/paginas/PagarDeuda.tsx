import { useEffect, useState, type FormEvent } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { ErrorApi } from '../api/cliente'
import { categorias, cuentas, deudas } from '../api/servicios'
import {
  CUENTAS_ORIGEN_GASTO,
  NOMBRE_TIPO,
  type Categoria,
  type Cuenta,
  type Deuda,
  type SolicitudAbono,
  type TipoAbono,
} from '../api/tipos'
import { Campo } from '../componentes/Campo'
import { EstadoDeuda } from '../componentes/EstadoDeuda'
import { Cargando, MensajeError } from '../componentes/Estados'
import { dinero, dosDecimales, entrada, fecha, formatearEntrada, hoyIso, leerNumero } from '../util/formato'
import { monedasDe } from '../util/monedas'

const NINGUNA = 'ninguna'
const redondear = (n: number) => Math.round(n * 100) / 100

interface Formulario {
  tipo: TipoAbono
  fecha: string
  monto: string
  cuentaId: string
  categoriaId: string
  afectaSaldo: boolean
  descripcion: string
  reducir: 'PLAZO' | 'CUOTA'
  conDetalle: boolean
  capital: string
  intereses: string
  cargos: string
}

/** Lo máximo que se puede pagar en una cuota: el saldo más los intereses y cargos del mes. */
function maximoCuota(d: Deuda): number {
  return redondear(d.saldo + d.interesMes + (d.cargosMensuales ?? 0))
}

/** Reparto que hará el backend si no se digita el del extracto (mismo orden: cargos, intereses, capital). */
function repartoEstimado(d: Deuda, tipo: TipoAbono, monto: number) {
  if (tipo === 'ABONO_CAPITAL') return { capital: monto, intereses: 0, cargos: 0 }
  const cargos = Math.min(d.cargosMensuales ?? 0, monto)
  const intereses = Math.min(d.interesMes, redondear(monto - cargos))
  return { capital: redondear(monto - cargos - intereses), intereses, cargos }
}

/**
 * Registrar un pago a una deuda: cuota del mes (cargos + intereses + capital; la próxima cuota avanza un
 * mes) o abono extra a capital (reduce plazo o cuota). Si se elige una cuenta, el pago queda como gasto.
 */
export function PagarDeuda() {
  const { id } = useParams()
  const navegar = useNavigate()

  const [deuda, setDeuda] = useState<Deuda | null>(null)
  const [listaCuentas, setListaCuentas] = useState<Cuenta[]>([])
  const [listaCategorias, setListaCategorias] = useState<Categoria[]>([])
  const [f, setF] = useState<Formulario>({
    tipo: 'CUOTA',
    fecha: hoyIso(),
    monto: '',
    cuentaId: '',
    categoriaId: '',
    afectaSaldo: true,
    descripcion: '',
    reducir: 'PLAZO',
    conDetalle: false,
    capital: '',
    intereses: '',
    cargos: '',
  })
  const [cargando, setCargando] = useState(true)
  const [errorCarga, setErrorCarga] = useState<string | null>(null)
  const [errores, setErrores] = useState<Record<string, string>>({})
  const [error, setError] = useState<string | null>(null)
  const [enviando, setEnviando] = useState(false)

  useEffect(() => {
    Promise.all([deudas.obtener(Number(id)), cuentas.listar(), categorias.listar('GASTO')])
      .then(([d, ctas, cats]) => {
        setDeuda(d)
        setListaCuentas(ctas)
        setListaCategorias(cats)
        const tipo: TipoAbono = d.cuota === null ? 'ABONO_CAPITAL' : 'CUOTA'
        setF((x) => ({
          ...x,
          tipo,
          monto: d.cuota === null ? '' : entrada(Math.min(d.cuota, maximoCuota(d))),
          cuentaId: d.cuentaId ? String(d.cuentaId) : '',
          categoriaId: d.categoriaId ? String(d.categoriaId) : '',
        }))
      })
      .catch((e) => setErrorCarga(e instanceof ErrorApi ? e.message : 'Error inesperado'))
      .finally(() => setCargando(false))
  }, [id])

  if (cargando) return <Cargando />
  if (errorCarga) return <MensajeError error={errorCarga} />
  if (!deuda) return null

  const d = deuda
  const saldada = d.estado === 'SALDADA'
  const opcionesCuenta = listaCuentas.filter(
    (c) => CUENTAS_ORIGEN_GASTO.includes(c.tipo) && monedasDe(c).includes(d.moneda) && (c.activa || c.id === d.cuentaId),
  )
  const opcionesCategoria = listaCategorias.filter((c) => c.activa || c.id === d.categoriaId)
  const cuenta = listaCuentas.find((c) => String(c.id) === f.cuentaId)
  const conCuenta = f.cuentaId !== '' && f.cuentaId !== NINGUNA
  const montoNum = leerNumero(f.monto)
  const montoValido = montoNum !== null && !Number.isNaN(montoNum) && montoNum > 0
  const reparto = f.conDetalle
    ? { capital: leerNumero(f.capital) ?? 0, intereses: leerNumero(f.intereses) ?? 0, cargos: leerNumero(f.cargos) ?? 0 }
    : montoValido
      ? repartoEstimado(d, f.tipo, montoNum!)
      : null
  const saldoDespues = reparto && !Number.isNaN(reparto.capital) ? redondear(d.saldo - reparto.capital) : null

  function cambiarTipo(tipo: TipoAbono) {
    setF((x) => ({
      ...x,
      tipo,
      monto: tipo === 'CUOTA' && d.cuota !== null ? entrada(Math.min(d.cuota, maximoCuota(d))) : '',
      conDetalle: tipo === 'CUOTA' ? x.conDetalle : false,
    }))
  }

  async function registrar(e: FormEvent) {
    e.preventDefault()
    setError(null)
    const errs: Record<string, string> = {}
    if (!f.fecha) errs.fecha = 'Es obligatoria'
    else if (f.fecha > hoyIso()) errs.fecha = 'No puede ser una fecha futura'
    if (montoNum === null) errs.monto = 'Es obligatorio'
    else if (Number.isNaN(montoNum) || montoNum <= 0) errs.monto = 'Debe ser mayor que 0'
    else if (!dosDecimales(montoNum)) errs.monto = 'Máximo 2 decimales'
    if (!f.cuentaId) errs.cuentaId = 'Elige con qué pagaste'
    if (conCuenta && !f.categoriaId) errs.categoriaId = 'Elige la categoría del gasto'
    let detalle: { capital: number; intereses: number; cargos: number } | null = null
    if (f.conDetalle) {
      const valores = { capital: leerNumero(f.capital), intereses: leerNumero(f.intereses), cargos: leerNumero(f.cargos) ?? 0 }
      for (const [k, v] of Object.entries(valores)) {
        if (v === null) errs[k] = 'Es obligatorio'
        else if (Number.isNaN(v) || v < 0) errs[k] = 'No es válido'
        else if (!dosDecimales(v)) errs[k] = 'Máximo 2 decimales'
      }
      if (!errs.capital && !errs.intereses && !errs.cargos && montoNum !== null) {
        detalle = { capital: valores.capital!, intereses: valores.intereses!, cargos: valores.cargos }
        if (redondear(detalle.capital + detalle.intereses + detalle.cargos) !== redondear(montoNum))
          errs.capital = 'Capital + intereses + cargos debe ser igual al monto pagado'
      }
    }
    setErrores(errs)
    if (Object.keys(errs).length) return
    const solicitud: SolicitudAbono = {
      fecha: f.fecha,
      tipo: f.tipo,
      monto: montoNum!,
      capital: detalle?.capital ?? null,
      intereses: detalle?.intereses ?? null,
      cargos: detalle?.cargos ?? null,
      cuentaId: conCuenta ? Number(f.cuentaId) : null,
      categoriaId: conCuenta ? Number(f.categoriaId) : null,
      afectaSaldo: f.afectaSaldo,
      descripcion: f.descripcion.trim() || null,
      reducir: f.tipo === 'ABONO_CAPITAL' && d.cuota !== null ? f.reducir : null,
    }
    setEnviando(true)
    try {
      await deudas.pagar(d.id, solicitud)
      navegar('/deudas', { replace: true })
    } catch (err) {
      if (err instanceof ErrorApi) {
        setErrores(err.campos)
        setError(Object.keys(err.campos).length ? 'Revisa los campos marcados.' : err.message)
      } else setError('Error inesperado')
    } finally {
      setEnviando(false)
    }
  }

  const propsMonto = (campo: 'monto' | 'capital' | 'intereses' | 'cargos') => ({
    id: campo,
    inputMode: 'decimal' as const,
    value: f[campo],
    'aria-invalid': errores[campo] ? true : undefined,
    onChange: (e: { target: { value: string } }) => setF((x) => ({ ...x, [campo]: e.target.value })),
    onBlur: () => setF((x) => ({ ...x, [campo]: formatearEntrada(x[campo]) })),
  })

  return (
    <>
      <p className="migas">
        <Link to="/deudas">← Deudas</Link>
      </p>
      <h1>Registrar pago: {d.nombre}</h1>

      <section className="tarjeta">
        <dl className="ficha-pago">
          <div>
            <dt>Saldo de capital</dt>
            <dd className="negativo">{dinero(d.saldo, d.moneda)}</dd>
          </div>
          <div>
            <dt>Próxima cuota</dt>
            <dd>
              {d.proximaCuota ? `${fecha(d.proximaCuota)} ` : ''}
              <EstadoDeuda deuda={d} />
            </dd>
          </div>
          <div>
            <dt>Cuota</dt>
            <dd>{d.cuota === null ? 'Sin cuota fija' : dinero(d.cuota, d.moneda)}</dd>
          </div>
          <div>
            <dt>Intereses de este mes</dt>
            <dd>{dinero(d.interesMes, d.moneda)}</dd>
          </div>
        </dl>

        {saldada ? (
          <p className="alerta">Esta deuda ya está saldada.</p>
        ) : (
          <form className="formulario" onSubmit={registrar} noValidate>
            {error && <MensajeError error={error} />}
            <fieldset className="formulario__grupo formulario__columnas">
              <legend>Datos del pago</legend>
              <Campo
                etiqueta="Tipo de pago"
                id="tipo"
                ayuda={
                  f.tipo === 'CUOTA'
                    ? 'Paga intereses y seguros del mes, el resto va a capital; la próxima cuota pasa al mes siguiente'
                    : 'Todo va a capital; la fecha de la próxima cuota no cambia'
                }
              >
                <select id="tipo" value={f.tipo} onChange={(e) => cambiarTipo(e.target.value as TipoAbono)}>
                  <option value="CUOTA">Cuota del mes</option>
                  <option value="ABONO_CAPITAL">Abono extra a capital</option>
                </select>
              </Campo>
              <Campo etiqueta="Fecha en que pagaste" id="fecha" error={errores.fecha}>
                <input
                  id="fecha"
                  type="date"
                  value={f.fecha}
                  max={hoyIso()}
                  aria-invalid={errores.fecha ? true : undefined}
                  onChange={(e) => setF((x) => ({ ...x, fecha: e.target.value }))}
                />
              </Campo>
              <Campo
                etiqueta={`Monto pagado (${d.moneda})`}
                id="monto"
                error={errores.monto}
                ayuda={f.tipo === 'CUOTA' ? `Máximo ${dinero(maximoCuota(d), d.moneda)} para saldarla` : `Máximo ${dinero(d.saldo, d.moneda)}`}
              >
                <input {...propsMonto('monto')} autoFocus={f.tipo === 'ABONO_CAPITAL'} />
              </Campo>
              {f.tipo === 'ABONO_CAPITAL' && d.cuota !== null && (
                <Campo etiqueta="Después del abono" id="reducir" ayuda="En Colombia puedes elegir">
                  <select
                    id="reducir"
                    value={f.reducir}
                    onChange={(e) => setF((x) => ({ ...x, reducir: e.target.value as 'PLAZO' | 'CUOTA' }))}
                  >
                    <option value="PLAZO">Reducir el plazo (misma cuota, terminas antes)</option>
                    <option value="CUOTA">Reducir la cuota (terminas en la misma fecha)</option>
                  </select>
                </Campo>
              )}
              <Campo etiqueta="Pagado con" id="cuentaId" error={errores.cuentaId}>
                <select
                  id="cuentaId"
                  value={f.cuentaId}
                  aria-invalid={errores.cuentaId ? true : undefined}
                  onChange={(e) => setF((x) => ({ ...x, cuentaId: e.target.value }))}
                >
                  <option value="" disabled>
                    ¿Con qué pagaste?
                  </option>
                  {opcionesCuenta.map((c) => (
                    <option key={c.id} value={c.id}>
                      {c.nombre} · {NOMBRE_TIPO[c.tipo]} ({c.moneda})
                      {c.activa ? '' : ' (inactiva)'}
                    </option>
                  ))}
                  <option value={NINGUNA}>No descontar de ninguna cuenta</option>
                </select>
              </Campo>
              {conCuenta && (
                <Campo etiqueta="Categoría del gasto" id="categoriaId" error={errores.categoriaId}>
                  <select
                    id="categoriaId"
                    value={f.categoriaId}
                    aria-invalid={errores.categoriaId ? true : undefined}
                    onChange={(e) => setF((x) => ({ ...x, categoriaId: e.target.value }))}
                  >
                    <option value="" disabled>
                      Elige una categoría…
                    </option>
                    {opcionesCategoria.map((c) => (
                      <option key={c.id} value={c.id}>
                        {c.nombre}
                        {c.activa ? '' : ' (inactiva)'}
                      </option>
                    ))}
                  </select>
                </Campo>
              )}
              {conCuenta && (
                <Campo etiqueta="Descripción del gasto" id="descripcion">
                  <input
                    id="descripcion"
                    maxLength={160}
                    placeholder={`${f.tipo === 'CUOTA' ? 'Cuota' : 'Abono a capital'} ${d.nombre}`}
                    value={f.descripcion}
                    onChange={(e) => setF((x) => ({ ...x, descripcion: e.target.value }))}
                  />
                </Campo>
              )}
            </fieldset>

            {conCuenta && (
              <label className="casilla">
                <input type="checkbox" checked={f.afectaSaldo} onChange={(e) => setF((x) => ({ ...x, afectaSaldo: e.target.checked }))} />
                <span>
                  {cuenta?.tipo === 'TARJETA_CREDITO' ? 'Sumar a la deuda de la tarjeta' : 'Descontar del saldo de la cuenta'}{' '}
                  <span className="tenue">(desmárcalo si el saldo que digitaste ya incluye este pago)</span>
                </span>
              </label>
            )}
            {f.cuentaId === NINGUNA && (
              <p className="nota">
                El saldo de la deuda baja, pero no se registra ningún gasto (útil si alguien más lo pagó o si es un pago viejo).
              </p>
            )}

            {f.tipo === 'CUOTA' && (
              <label className="casilla">
                <input
                  type="checkbox"
                  checked={f.conDetalle}
                  onChange={(e) => {
                    const conDetalle = e.target.checked
                    setF((x) => {
                      if (!conDetalle || !reparto) return { ...x, conDetalle }
                      return {
                        ...x,
                        conDetalle,
                        capital: entrada(reparto.capital),
                        intereses: entrada(reparto.intereses),
                        cargos: entrada(reparto.cargos),
                      }
                    })
                  }}
                />
                <span>
                  Digitar el reparto de mi extracto <span className="tenue">(si no, se calcula con la tasa)</span>
                </span>
              </label>
            )}
            {f.conDetalle && (
              <fieldset className="formulario__grupo formulario__columnas">
                <legend>Reparto según el extracto</legend>
                <Campo etiqueta={`Abono a capital (${d.moneda})`} id="capital" error={errores.capital}>
                  <input {...propsMonto('capital')} />
                </Campo>
                <Campo etiqueta={`Intereses (${d.moneda})`} id="intereses" error={errores.intereses}>
                  <input {...propsMonto('intereses')} />
                </Campo>
                <Campo etiqueta={`Seguros y otros cargos (${d.moneda})`} id="cargos" error={errores.cargos}>
                  <input {...propsMonto('cargos')} />
                </Campo>
              </fieldset>
            )}

            {reparto && saldoDespues !== null && (
              <p className="alerta">
                <span>
                  De este pago van <strong>{dinero(reparto.capital, d.moneda)}</strong> a capital
                  {reparto.intereses > 0 && <>, {dinero(reparto.intereses, d.moneda)} a intereses</>}
                  {reparto.cargos > 0 && <> y {dinero(reparto.cargos, d.moneda)} a seguros y cargos</>}. Saldo después del pago:{' '}
                  <strong>{dinero(Math.max(saldoDespues, 0), d.moneda)}</strong>
                  {saldoDespues <= 0 && ' (queda saldada)'}.
                </span>
              </p>
            )}

            <div className="formulario__acciones">
              <Link to="/deudas" className="boton">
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
