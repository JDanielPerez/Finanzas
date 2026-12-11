import { useEffect, useState, type FormEvent } from 'react'
import { Link, useNavigate, useParams, useSearchParams } from 'react-router'
import { ErrorApi } from '../api/cliente'
import { cuentas, deudas, transferencias } from '../api/servicios'
import {
  NOMBRE_TIPO,
  type Cuenta,
  type Deuda,
  type SolicitudTransferencia,
  type TipoAbono,
  type Transferencia,
} from '../api/tipos'
import { Campo } from '../componentes/Campo'
import { Cargando, MensajeError } from '../componentes/Estados'
import { dinero, dosDecimales, entrada, formatearEntrada, hoyIso, leerNumero, numero } from '../util/formato'
import { monedasDe, nombreMoneda } from '../util/monedas'

/** Valor del selector "Hacia": "c-<id>" para una cuenta, "d-<id>" para una deuda. */
const cuentaClave = (id: number) => `c-${id}`
const deudaClave = (id: number) => `d-${id}`

type Modo = 'monto' | 'trm'

interface Formulario {
  fecha: string
  origenId: string
  destino: string
  monedaDestino: string
  tipoAbono: TipoAbono
  /** Lo que sale de la cuenta origen (en su moneda). */
  monto: string
  /** Lo que llega, si la moneda destino es otra. */
  montoDestino: string
  trm: string
  modo: Modo
  descripcion: string
}

/** true si el cambio es entre pesos y dólares (ahí se puede registrar con la TRM). */
const parCopUsd = (a: string, b: string) => (a === 'COP' && b === 'USD') || (a === 'USD' && b === 'COP')

function redondear(n: number): number {
  return Math.round(n * 100) / 100
}

export function FormularioTransferencia() {
  const { id } = useParams()
  const edicion = id !== undefined
  const navegar = useNavigate()
  const [consulta] = useSearchParams()

  const [f, setF] = useState<Formulario>({
    fecha: hoyIso(),
    origenId: consulta.get('origen') ?? '',
    destino: consulta.get('destino') ?? '',
    monedaDestino: '',
    tipoAbono: 'CUOTA',
    monto: '',
    montoDestino: '',
    trm: '',
    modo: 'monto',
    descripcion: '',
  })
  const [original, setOriginal] = useState<Transferencia | null>(null)
  const [listaCuentas, setListaCuentas] = useState<Cuenta[]>([])
  const [listaDeudas, setListaDeudas] = useState<Deuda[]>([])
  const [cargando, setCargando] = useState(true)
  const [errorCarga, setErrorCarga] = useState<string | null>(null)
  const [errores, setErrores] = useState<Record<string, string>>({})
  const [error, setError] = useState<string | null>(null)
  const [enviando, setEnviando] = useState(false)
  const [eliminando, setEliminando] = useState(false)

  useEffect(() => {
    Promise.all([cuentas.listar(), deudas.listar(), edicion ? transferencias.obtener(Number(id)) : null])
      .then(([ctas, dds, t]) => {
        setListaCuentas(ctas)
        setListaDeudas(dds)
        if (t) {
          setOriginal(t)
          setF({
            fecha: t.fecha,
            origenId: String(t.cuentaOrigenId),
            destino: t.cuentaDestinoId ? cuentaClave(t.cuentaDestinoId) : t.deudaId ? deudaClave(t.deudaId) : '',
            monedaDestino: t.monedaDestino,
            tipoAbono: t.tipoAbono ?? 'CUOTA',
            monto: entrada(t.monto),
            montoDestino: t.monedaDestino === t.moneda ? '' : entrada(t.montoDestino),
            trm: entrada(t.trm),
            modo: 'monto',
            descripcion: t.descripcion ?? '',
          })
        }
      })
      .catch((e) => setErrorCarga(e instanceof ErrorApi ? e.message : 'Error inesperado'))
      .finally(() => setCargando(false))
  }, [edicion, id])

  if (cargando) return <Cargando />
  if (errorCarga) return <MensajeError error={errorCarga} />

  // Opciones: las activas, más las que ya tenía la transferencia aunque se hayan desactivado o saldado.
  const opcionesOrigen = listaCuentas.filter((c) => c.activa || c.id === original?.cuentaOrigenId)
  const opcionesCuentaDestino = listaCuentas.filter(
    (c) => (c.activa || c.id === original?.cuentaDestinoId) && String(c.id) !== f.origenId,
  )
  const opcionesDeuda = listaDeudas.filter((d) => d.estado !== 'SALDADA' || d.id === original?.deudaId)

  const origen = listaCuentas.find((c) => String(c.id) === f.origenId)
  const cuentaDestino = f.destino.startsWith('c-') ? listaCuentas.find((c) => cuentaClave(c.id) === f.destino) : undefined
  const deuda = f.destino.startsWith('d-') ? listaDeudas.find((d) => deudaClave(d.id) === f.destino) : undefined

  // Moneda en que llega: la de la deuda, o una de las que acepta la cuenta destino (tarjeta en pesos: COP o USD).
  const monedasDestino = deuda ? [deuda.moneda] : monedasDe(cuentaDestino)
  const monedaDestino = monedasDestino.includes(f.monedaDestino) ? f.monedaDestino : (monedasDestino[0] ?? '')
  const monedaOrigen = origen?.moneda ?? ''
  const cambio = Boolean(monedaOrigen && monedaDestino && monedaOrigen !== monedaDestino)
  const conTrm = cambio && parCopUsd(monedaOrigen, monedaDestino)
  const modo: Modo = conTrm ? f.modo : 'monto'
  const esTarjeta = cuentaDestino?.tipo === 'TARJETA_CREDITO'

  // Con TRM, lo que sale se calcula: pesos = dólares × TRM (o al revés si el origen está en dólares).
  const montoCalculado = (() => {
    if (modo !== 'trm') return null
    const destino = leerNumero(f.montoDestino)
    const trm = leerNumero(f.trm)
    if (!destino || !trm || Number.isNaN(destino) || Number.isNaN(trm)) return null
    return redondear(monedaOrigen === 'COP' ? destino * trm : destino / trm)
  })()

  function validar(): { errores: Record<string, string>; solicitud?: SolicitudTransferencia } {
    const e: Record<string, string> = {}
    const positivo = (campo: string, texto: string) => {
      const n = leerNumero(texto)
      if (n === null) e[campo] = 'Es obligatorio'
      else if (Number.isNaN(n) || n <= 0) e[campo] = 'Debe ser mayor que 0'
      else if (!dosDecimales(n)) e[campo] = 'Máximo 2 decimales'
      return n ?? NaN
    }
    if (!f.fecha) e.fecha = 'Es obligatoria'
    else if (f.fecha > hoyIso()) e.fecha = 'No puede ser una fecha futura'
    if (!origen) e.cuentaOrigenId = 'Elige de dónde sale el dinero'
    if (!cuentaDestino && !deuda) e.cuentaDestinoId = 'Elige a dónde va el dinero'
    let monto = NaN
    let montoDestino: number | null = null
    if (cambio) {
      montoDestino = positivo('montoDestino', f.montoDestino)
      if (modo === 'trm') {
        positivo('trm', f.trm)
        monto = montoCalculado ?? NaN
      } else monto = positivo('monto', f.monto)
    } else monto = positivo('monto', f.monto)
    if (Object.keys(e).length) return { errores: e }
    return {
      errores: {},
      solicitud: {
        fecha: f.fecha,
        cuentaOrigenId: origen!.id,
        monto,
        cuentaDestinoId: cuentaDestino?.id ?? null,
        deudaId: deuda?.id ?? null,
        monedaDestino: monedaDestino || null,
        montoDestino: cambio ? montoDestino : null,
        tipoAbono: deuda ? f.tipoAbono : null,
        descripcion: f.descripcion.trim() || null,
      },
    }
  }

  async function enviar(e: FormEvent) {
    e.preventDefault()
    setError(null)
    const { errores: locales, solicitud } = validar()
    setErrores(locales)
    if (!solicitud) return
    setEnviando(true)
    try {
      const guardada = edicion
        ? await transferencias.actualizar(Number(id), solicitud)
        : await transferencias.crear(solicitud)
      navegar(`/transferencias?mes=${guardada.fecha.slice(0, 7)}`, { replace: true })
    } catch (err) {
      if (err instanceof ErrorApi) {
        // Los errores del pago de la deuda vienen como "monto": es lo que llega a la deuda.
        const campos = { ...err.campos }
        if (deuda && cambio && campos.monto && !campos.montoDestino) {
          campos.montoDestino = campos.monto
          delete campos.monto
        }
        setErrores(campos)
        setError(Object.keys(campos).length ? 'Revisa los campos marcados.' : err.message)
      } else setError('Error inesperado')
    } finally {
      setEnviando(false)
    }
  }

  async function eliminar() {
    if (!original) return
    const destino = original.cuentaDestinoNombre ?? original.deudaNombre
    const aviso = `Se devolverán ${dinero(original.monto, original.moneda)} a «${original.cuentaOrigenNombre}»${
      destino ? ` y se revertirá lo que llegó a «${destino}»` : ''
    }.`
    if (!window.confirm(`¿Eliminar esta transferencia? ${aviso}`)) return
    setEliminando(true)
    try {
      await transferencias.eliminar(original.id)
      navegar(`/transferencias?mes=${original.fecha.slice(0, 7)}`, { replace: true })
    } catch (err) {
      setError(err instanceof ErrorApi ? err.message : 'Error inesperado')
      setEliminando(false)
    }
  }

  const texto = (campo: 'fecha' | 'monto' | 'montoDestino' | 'trm' | 'descripcion', errorCampo: string = campo) => ({
    id: campo,
    name: campo,
    value: f[campo],
    onChange: (e: { target: { value: string } }) => setF((x) => ({ ...x, [campo]: e.target.value })),
    'aria-invalid': errores[errorCampo] ? true : undefined,
    'aria-describedby': errores[errorCampo] ? `${campo}-error` : undefined,
  })
  const alSalir = (campo: 'monto' | 'montoDestino' | 'trm') => () =>
    setF((x) => ({ ...x, [campo]: formatearEntrada(x[campo]) }))

  // Ayuda con lo que hay hoy en el destino.
  const ayudaDestino = (() => {
    if (deuda) return `Debes ${dinero(deuda.saldo, deuda.moneda)}${deuda.cuota ? ` · cuota ${dinero(deuda.cuota, deuda.moneda)}` : ''}`
    if (esTarjeta) {
      const usd = cuentaDestino!.deudaUsd ? ` y ${dinero(cuentaDestino!.deudaUsd, 'USD')}` : ''
      return `Deuda: ${dinero(cuentaDestino!.saldo, cuentaDestino!.moneda)}${usd}`
    }
    if (cuentaDestino) return `Saldo: ${dinero(cuentaDestino.saldo, cuentaDestino.moneda)}`
    return 'Otra cuenta, una tarjeta para pagarla o un préstamo'
  })()

  return (
    <>
      <p className="migas">
        <Link to="/transferencias">← Transferencias</Link>
      </p>
      <h1>{edicion ? 'Editar transferencia' : 'Nueva transferencia'}</h1>

      {original && !original.cuentaDestinoId && !original.deudaId && (
        <p className="alerta">
          La deuda a la que iba esta transferencia se eliminó. Puedes eliminarla para devolver el dinero a la cuenta, o
          elegir otro destino.
        </p>
      )}

      {listaCuentas.length < 1 ? (
        <section className="tarjeta vacio">
          <p>Para transferir necesitas al menos una cuenta.</p>
          <Link to="/cuentas/nueva" className="boton boton--primario">
            Crear una cuenta
          </Link>
        </section>
      ) : (
        <form className="tarjeta formulario" onSubmit={enviar} noValidate>
          {error && <MensajeError error={error} />}

          <fieldset className="formulario__grupo formulario__columnas">
            <legend>Datos de la transferencia</legend>
            <Campo etiqueta="Fecha" id="fecha" error={errores.fecha}>
              <input {...texto('fecha')} type="date" max={hoyIso()} required />
            </Campo>
            <Campo
              etiqueta="Desde"
              id="cuentaOrigenId"
              error={errores.cuentaOrigenId}
              ayuda={origen ? `Saldo: ${dinero(origen.saldo, origen.moneda)}` : 'Cuenta de donde sale el dinero'}
            >
              <select
                id="cuentaOrigenId"
                value={f.origenId}
                aria-invalid={errores.cuentaOrigenId ? true : undefined}
                aria-describedby={errores.cuentaOrigenId ? 'cuentaOrigenId-error' : undefined}
                onChange={(e) =>
                  setF((x) => ({
                    ...x,
                    origenId: e.target.value,
                    // La cuenta destino no puede ser la misma.
                    destino: x.destino === cuentaClave(Number(e.target.value)) ? '' : x.destino,
                  }))
                }
              >
                <option value="" disabled>
                  ¿De dónde sale?
                </option>
                {opcionesOrigen.map((c) => (
                  <option key={c.id} value={c.id}>
                    {c.nombre} · {NOMBRE_TIPO[c.tipo]} ({c.moneda})
                    {c.activa ? '' : ' (inactiva)'}
                  </option>
                ))}
              </select>
            </Campo>
            <Campo etiqueta="Hacia" id="cuentaDestinoId" error={errores.cuentaDestinoId ?? errores.deudaId} ayuda={ayudaDestino}>
              <select
                id="cuentaDestinoId"
                value={f.destino}
                aria-invalid={errores.cuentaDestinoId || errores.deudaId ? true : undefined}
                aria-describedby={errores.cuentaDestinoId || errores.deudaId ? 'cuentaDestinoId-error' : undefined}
                onChange={(e) => setF((x) => ({ ...x, destino: e.target.value }))}
              >
                <option value="" disabled>
                  ¿A dónde va?
                </option>
                <optgroup label="Cuentas">
                  {opcionesCuentaDestino.map((c) => (
                    <option key={c.id} value={cuentaClave(c.id)}>
                      {c.tipo === 'TARJETA_CREDITO' ? 'Pagar ' : ''}
                      {c.nombre} · {NOMBRE_TIPO[c.tipo]} ({c.moneda})
                      {c.activa ? '' : ' (inactiva)'}
                    </option>
                  ))}
                </optgroup>
                {opcionesDeuda.length > 0 && (
                  <optgroup label="Préstamos (Deudas)">
                    {opcionesDeuda.map((d) => (
                      <option key={d.id} value={deudaClave(d.id)}>
                        Pagar {d.nombre} ({d.moneda})
                        {d.estado === 'SALDADA' ? ' (saldada)' : ''}
                      </option>
                    ))}
                  </optgroup>
                )}
              </select>
            </Campo>

            {esTarjeta && monedasDestino.length > 1 && (
              <Campo
                etiqueta="Abonar a la deuda en"
                id="monedaDestino"
                error={errores.monedaDestino}
                ayuda="La tarjeta lleva la deuda en pesos y en dólares por separado"
              >
                <select
                  id="monedaDestino"
                  value={monedaDestino}
                  onChange={(e) => setF((x) => ({ ...x, monedaDestino: e.target.value }))}
                >
                  {monedasDestino.map((m) => (
                    <option key={m} value={m}>
                      {nombreMoneda(m)}
                    </option>
                  ))}
                </select>
              </Campo>
            )}

            {deuda && (
              <Campo etiqueta="Tipo de pago" id="tipoAbono" error={errores.tipoAbono}>
                <select
                  id="tipoAbono"
                  value={f.tipoAbono}
                  onChange={(e) => setF((x) => ({ ...x, tipoAbono: e.target.value as TipoAbono }))}
                >
                  <option value="CUOTA">Cuota del mes</option>
                  <option value="ABONO_CAPITAL">Abono extra a capital</option>
                </select>
              </Campo>
            )}

            {cambio && (
              <Campo
                etiqueta={`${deuda || esTarjeta ? 'Monto a abonar' : 'Monto que llega'} (${monedaDestino})`}
                id="montoDestino"
                error={errores.montoDestino}
              >
                <input {...texto('montoDestino')} inputMode="decimal" required onBlur={alSalir('montoDestino')} />
              </Campo>
            )}

            {conTrm && (
              <Campo etiqueta="Registrar con" id="modo" ayuda="Lo que te debitaron en la cuenta, o la TRM que te aplicaron">
                <select id="modo" value={modo} onChange={(e) => setF((x) => ({ ...x, modo: e.target.value as Modo }))}>
                  <option value="monto">Monto debitado ({monedaOrigen})</option>
                  <option value="trm">TRM aplicada</option>
                </select>
              </Campo>
            )}

            {modo === 'trm' ? (
              <Campo
                etiqueta="TRM (pesos por dólar)"
                id="trm"
                error={errores.trm ?? errores.monto}
                ayuda={montoCalculado !== null ? `Salen ${dinero(montoCalculado, monedaOrigen)}` : 'P. ej. 4.050,25'}
              >
                <input {...texto('trm')} inputMode="decimal" required onBlur={alSalir('trm')} />
              </Campo>
            ) : (
              <Campo
                etiqueta={
                  cambio ? `Monto debitado (${monedaOrigen})` : monedaOrigen ? `Monto (${monedaOrigen})` : 'Monto'
                }
                id="monto"
                error={errores.monto}
                ayuda={
                  cambio && leerNumero(f.monto) && leerNumero(f.montoDestino)
                    ? `TRM equivalente: ${numero(
                        monedaOrigen === 'COP'
                          ? leerNumero(f.monto)! / leerNumero(f.montoDestino)!
                          : leerNumero(f.montoDestino)! / leerNumero(f.monto)!,
                      )}`
                    : 'P. ej. 500.000 o 120,50'
                }
              >
                <input
                  {...texto('monto')}
                  inputMode="decimal"
                  required
                  autoFocus={!edicion && Boolean(f.origenId && f.destino)}
                  onBlur={alSalir('monto')}
                />
              </Campo>
            )}

            <Campo etiqueta="Descripción" id="descripcion" error={errores.descripcion} ayuda="Opcional, p. ej. «Pago tarjeta diciembre»">
              <input {...texto('descripcion')} maxLength={160} />
            </Campo>
          </fieldset>

          <p className="nota">
            {deuda
              ? 'Se registra como pago del préstamo (baja su saldo) sin crear un gasto.'
              : esTarjeta
                ? `Baja la deuda de la tarjeta${monedaDestino === 'USD' && cuentaDestino?.moneda !== 'USD' ? ' en dólares' : ''}. No cuenta como gasto.`
                : 'Resta de la cuenta origen y suma a la cuenta destino. No cuenta como ingreso ni como gasto.'}
          </p>

          <div className="formulario__acciones">
            {edicion && (
              <button
                type="button"
                className="boton boton--peligro formulario__eliminar"
                onClick={eliminar}
                disabled={eliminando}
              >
                {eliminando ? 'Eliminando…' : 'Eliminar'}
              </button>
            )}
            <Link to="/transferencias" className="boton">
              Cancelar
            </Link>
            <button className="boton boton--primario" disabled={enviando}>
              {enviando ? 'Guardando…' : edicion ? 'Guardar cambios' : 'Registrar transferencia'}
            </button>
          </div>
        </form>
      )}
    </>
  )
}
