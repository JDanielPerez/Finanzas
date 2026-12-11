import { useEffect, useState, type ChangeEvent, type FormEvent } from 'react'
import { Link, useNavigate, useParams, useSearchParams } from 'react-router'
import { ErrorApi } from '../api/cliente'
import { cuentas } from '../api/servicios'
import { NOMBRE_TIPO, TIPOS_CUENTA, type Cuenta, type SolicitudCuenta, type TipoCuenta } from '../api/tipos'
import { Campo } from '../componentes/Campo'
import { Cargando, MensajeError } from '../componentes/Estados'
import { dosDecimales, entrada, formatearEntrada, leerNumero } from '../util/formato'

/** Qué campos opcionales usa cada tipo (ver ReglasDeCuenta en el backend). */
const CAMPOS_TIPO: Record<TipoCuenta, { tarjeta: boolean; cdt: boolean }> = {
  AHORROS: { tarjeta: false, cdt: false },
  TARJETA_CREDITO: { tarjeta: true, cdt: false },
  CDT: { tarjeta: false, cdt: true },
  FIDUCUENTA: { tarjeta: false, cdt: false },
  BROKER: { tarjeta: false, cdt: false },
}

const ETIQUETA_SALDO: Record<TipoCuenta, { etiqueta: string; ayuda?: string }> = {
  AHORROS: { etiqueta: 'Saldo actual' },
  TARJETA_CREDITO: { etiqueta: 'Deuda actual', ayuda: 'Lo que debes hoy en la moneda de la tarjeta' },
  CDT: { etiqueta: 'Monto invertido' },
  FIDUCUENTA: { etiqueta: 'Saldo actual' },
  BROKER: { etiqueta: 'Valor del portafolio' },
}

const MONEDAS = ['COP', 'USD', 'EUR']

interface Formulario {
  tipo: TipoCuenta
  nombre: string
  entidad: string
  ultimosDigitos: string
  moneda: string
  saldo: string
  deudaUsd: string
  tasaEa: string
  cupo: string
  diaCorte: string
  diaPago: string
  fechaApertura: string
  fechaVencimiento: string
  activa: boolean
}

const vacio = (tipo: TipoCuenta): Formulario => ({
  tipo,
  nombre: '',
  entidad: '',
  ultimosDigitos: '',
  moneda: 'COP',
  saldo: '',
  deudaUsd: '',
  tasaEa: '',
  cupo: '',
  diaCorte: '',
  diaPago: '',
  fechaApertura: '',
  fechaVencimiento: '',
  activa: true,
})

const texto = (v: number | undefined) => (v === undefined || v === null ? '' : String(v))

function desdeCuenta(c: Cuenta): Formulario {
  return {
    tipo: c.tipo,
    nombre: c.nombre,
    entidad: c.entidad ?? '',
    ultimosDigitos: c.ultimosDigitos ?? '',
    moneda: c.moneda,
    saldo: entrada(c.saldo),
    deudaUsd: entrada(c.deudaUsd),
    tasaEa: entrada(c.tasaEa),
    cupo: entrada(c.cupo),
    diaCorte: texto(c.diaCorte),
    diaPago: texto(c.diaPago),
    fechaApertura: c.fechaApertura ?? '',
    fechaVencimiento: c.fechaVencimiento ?? '',
    activa: c.activa,
  }
}

const numero = leerNumero

/** Campos de valores con 2 decimales y formato 1.000.000,00. */
const CAMPOS_MONTO = ['saldo', 'deudaUsd', 'tasaEa', 'cupo'] as const

function validar(f: Formulario): { errores: Record<string, string>; solicitud?: SolicitudCuenta } {
  const e: Record<string, string> = {}
  const { tarjeta, cdt } = CAMPOS_TIPO[f.tipo]
  const saldo = numero(f.saldo)
  const tasaEa = numero(f.tasaEa)
  const usaDeudaUsd = tarjeta && f.moneda !== 'USD'
  const deudaUsd = usaDeudaUsd ? numero(f.deudaUsd) : null
  const cupo = tarjeta ? numero(f.cupo) : null
  const diaCorte = tarjeta ? numero(f.diaCorte) : null
  const diaPago = tarjeta ? numero(f.diaPago) : null

  if (!f.nombre.trim()) e.nombre = 'Escribe un nombre'
  if (f.ultimosDigitos && !/^\d{4}$/.test(f.ultimosDigitos)) e.ultimosDigitos = 'Deben ser 4 dígitos'
  if (saldo === null) e.saldo = 'Es obligatorio'
  else if (Number.isNaN(saldo) || saldo < 0) e.saldo = 'Debe ser un valor mayor o igual a 0'
  else if (cdt && saldo === 0) e.saldo = 'El monto del CDT debe ser mayor que 0'
  if (tasaEa !== null && (Number.isNaN(tasaEa) || tasaEa < 0)) e.tasaEa = 'Debe ser un porcentaje mayor o igual a 0'
  if (cdt && tasaEa === null) e.tasaEa = 'Es obligatoria para un CDT'
  if (deudaUsd !== null && (Number.isNaN(deudaUsd) || deudaUsd < 0)) e.deudaUsd = 'Debe ser un valor mayor o igual a 0'
  const valores = { saldo, deudaUsd, tasaEa, cupo }
  for (const campo of CAMPOS_MONTO) {
    const v = valores[campo]
    if (!e[campo] && v !== null && !Number.isNaN(v) && !dosDecimales(v)) e[campo] = 'Máximo 2 decimales'
  }

  if (tarjeta) {
    if (cupo === null) e.cupo = 'Es obligatorio'
    else if (Number.isNaN(cupo) || cupo <= 0) e.cupo = 'Debe ser mayor que 0'
    for (const [campo, valor] of [['diaCorte', diaCorte], ['diaPago', diaPago]] as const) {
      if (valor === null) e[campo] = 'Es obligatorio'
      else if (!Number.isInteger(valor) || valor < 1 || valor > 31) e[campo] = 'Un día entre 1 y 31'
    }
  }
  if (cdt) {
    if (!f.fechaApertura) e.fechaApertura = 'Es obligatoria'
    if (!f.fechaVencimiento) e.fechaVencimiento = 'Es obligatoria'
    if (f.fechaApertura && f.fechaVencimiento && f.fechaVencimiento <= f.fechaApertura)
      e.fechaVencimiento = 'Debe ser posterior a la apertura'
  }
  if (Object.keys(e).length) return { errores: e }

  return {
    errores: {},
    solicitud: {
      tipo: f.tipo,
      nombre: f.nombre.trim(),
      entidad: f.entidad.trim() || null,
      ultimosDigitos: f.ultimosDigitos || null,
      moneda: f.moneda,
      saldo: saldo!,
      deudaUsd: deudaUsd || null,
      tasaEa,
      cupo,
      diaCorte,
      diaPago,
      fechaApertura: cdt ? f.fechaApertura : null,
      fechaVencimiento: cdt ? f.fechaVencimiento : null,
      activa: f.activa,
    },
  }
}

export function FormularioCuenta() {
  const { id } = useParams()
  const edicion = id !== undefined
  const [parametros] = useSearchParams()
  const tipoInicial = (TIPOS_CUENTA.find((t) => t === parametros.get('tipo')) ?? 'AHORROS') as TipoCuenta
  const navegar = useNavigate()

  const [f, setF] = useState<Formulario>(() => vacio(tipoInicial))
  const [cargando, setCargando] = useState(edicion)
  const [errorCarga, setErrorCarga] = useState<string | null>(null)
  const [errores, setErrores] = useState<Record<string, string>>({})
  const [error, setError] = useState<string | null>(null)
  const [enviando, setEnviando] = useState(false)

  useEffect(() => {
    if (!edicion) return
    cuentas
      .obtener(Number(id))
      .then((c) => setF(desdeCuenta(c)))
      .catch((e) => setErrorCarga(e instanceof ErrorApi ? e.message : 'Error inesperado'))
      .finally(() => setCargando(false))
  }, [edicion, id])

  if (cargando) return <Cargando />
  if (errorCarga) return <MensajeError error={errorCarga} />

  const { tarjeta, cdt } = CAMPOS_TIPO[f.tipo]
  const saldo = ETIQUETA_SALDO[f.tipo]
  const poner = (campo: keyof Formulario) => (e: ChangeEvent<HTMLInputElement | HTMLSelectElement>) =>
    setF((x) => ({ ...x, [campo]: e.target.value }))
  const props = (campo: keyof Formulario) => ({
    id: campo,
    name: campo,
    value: f[campo] as string,
    onChange: poner(campo),
    'aria-invalid': errores[campo] ? true : undefined,
    'aria-describedby': errores[campo] ? `${campo}-error` : undefined,
  })
  /** Igual que props, pero al salir del campo muestra el valor como 1.000.000,00. */
  const propsMonto = (campo: (typeof CAMPOS_MONTO)[number]) => ({
    ...props(campo),
    inputMode: 'decimal' as const,
    onBlur: () => setF((x) => ({ ...x, [campo]: formatearEntrada(x[campo]) })),
  })

  async function enviar(e: FormEvent) {
    e.preventDefault()
    setError(null)
    const { errores: locales, solicitud } = validar(f)
    setErrores(locales)
    if (!solicitud) return
    setEnviando(true)
    try {
      const guardada = edicion ? await cuentas.actualizar(Number(id), solicitud) : await cuentas.crear(solicitud)
      navegar(`/cuentas/${guardada.id}`, { replace: true })
    } catch (err) {
      if (err instanceof ErrorApi) {
        setErrores(err.campos)
        setError(err.estado === 409 ? err.message : Object.keys(err.campos).length ? 'Revisa los campos marcados.' : err.message)
      } else setError('Error inesperado')
    } finally {
      setEnviando(false)
    }
  }

  return (
    <>
      <h1>{edicion ? 'Editar cuenta' : 'Nueva cuenta'}</h1>
      <form className="tarjeta formulario" onSubmit={enviar} noValidate>
        {error && <MensajeError error={error} />}

        <fieldset className="formulario__grupo formulario__columnas">
          <legend>Datos generales</legend>
          <Campo
            etiqueta="Tipo de producto"
            id="tipo"
            ayuda={edicion ? 'El tipo no se puede cambiar' : 'Los campos cambian según el tipo'}
          >
            <select
              id="tipo"
              name="tipo"
              value={f.tipo}
              disabled={edicion}
              onChange={(e) => {
                setF((x) => ({ ...x, tipo: e.target.value as TipoCuenta }))
                setErrores({})
              }}
            >
              {TIPOS_CUENTA.map((t) => (
                <option key={t} value={t}>
                  {NOMBRE_TIPO[t]}
                </option>
              ))}
            </select>
          </Campo>
          <Campo etiqueta="Nombre" id="nombre" error={errores.nombre} ayuda="Cómo la reconoces, p. ej. «Ahorros nómina»">
            <input {...props('nombre')} maxLength={80} required />
          </Campo>
          <Campo etiqueta="Entidad" id="entidad" error={errores.entidad} ayuda="Banco o comisionista (opcional)">
            <input {...props('entidad')} maxLength={80} />
          </Campo>
          <Campo etiqueta="Últimos 4 dígitos" id="ultimosDigitos" error={errores.ultimosDigitos} ayuda="Opcional">
            <input {...props('ultimosDigitos')} inputMode="numeric" maxLength={4} pattern="\d{4}" />
          </Campo>
          <Campo etiqueta="Moneda" id="moneda" error={errores.moneda}>
            <select {...props('moneda')}>
              {[...new Set([...MONEDAS, f.moneda])].map((m) => (
                <option key={m}>{m}</option>
              ))}
            </select>
          </Campo>
          <Campo etiqueta={`${saldo.etiqueta} (${f.moneda})`} id="saldo" error={errores.saldo} ayuda={saldo.ayuda}>
            <input {...propsMonto('saldo')} required />
          </Campo>
          <Campo
            etiqueta={cdt ? 'Tasa E.A. (%)' : 'Tasa E.A. (%) — opcional'}
            id="tasaEa"
            error={errores.tasaEa}
            ayuda={tarjeta ? 'Tasa de interés de la tarjeta' : 'Rendimiento efectivo anual, p. ej. 11,5'}
          >
            <input {...propsMonto('tasaEa')} />
          </Campo>
        </fieldset>

        {tarjeta && (
          <fieldset className="formulario__grupo formulario__columnas">
            <legend>Tarjeta de crédito</legend>
            <Campo etiqueta="Cupo total" id="cupo" error={errores.cupo}>
              <input {...propsMonto('cupo')} />
            </Campo>
            {f.moneda !== 'USD' && (
              <Campo
                etiqueta="Deuda en dólares (USD) — opcional"
                id="deudaUsd"
                error={errores.deudaUsd}
                ayuda="Compras en dólares; se convierten con la TRM del día para el disponible"
              >
                <input {...propsMonto('deudaUsd')} />
              </Campo>
            )}
            <Campo etiqueta="Día de corte" id="diaCorte" error={errores.diaCorte} ayuda="Día del mes (1 a 31)">
              <input {...props('diaCorte')} type="number" min={1} max={31} inputMode="numeric" />
            </Campo>
            <Campo etiqueta="Día de pago" id="diaPago" error={errores.diaPago} ayuda="Día del mes (1 a 31)">
              <input {...props('diaPago')} type="number" min={1} max={31} inputMode="numeric" />
            </Campo>
          </fieldset>
        )}

        {cdt && (
          <fieldset className="formulario__grupo formulario__columnas">
            <legend>CDT</legend>
            <Campo etiqueta="Fecha de apertura" id="fechaApertura" error={errores.fechaApertura}>
              <input {...props('fechaApertura')} type="date" />
            </Campo>
            <Campo etiqueta="Fecha de vencimiento" id="fechaVencimiento" error={errores.fechaVencimiento}>
              <input {...props('fechaVencimiento')} type="date" min={f.fechaApertura || undefined} />
            </Campo>
          </fieldset>
        )}

        <label className="casilla">
          <input type="checkbox" checked={f.activa} onChange={(e) => setF((x) => ({ ...x, activa: e.target.checked }))} />
          Cuenta activa <span className="tenue">(las inactivas no suman en el resumen)</span>
        </label>

        <div className="formulario__acciones">
          <Link to={edicion ? `/cuentas/${id}` : '/cuentas'} className="boton">
            Cancelar
          </Link>
          <button className="boton boton--primario" disabled={enviando}>
            {enviando ? 'Guardando…' : edicion ? 'Guardar cambios' : 'Crear cuenta'}
          </button>
        </div>
      </form>
    </>
  )
}
