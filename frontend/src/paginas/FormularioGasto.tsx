import { useEffect, useState, type FormEvent } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { ErrorApi } from '../api/cliente'
import { categorias, cuentas, gastos } from '../api/servicios'
import {
  CUENTAS_ORIGEN_GASTO,
  NOMBRE_TIPO,
  type Categoria,
  type Cuenta,
  type Gasto,
  type SolicitudGasto,
} from '../api/tipos'
import { Campo } from '../componentes/Campo'
import { Cargando, MensajeError } from '../componentes/Estados'
import { dinero, dosDecimales, entrada, formatearEntrada, hoyIso, leerNumero } from '../util/formato'
import { monedasDe } from '../util/monedas'

const NUEVA = 'nueva'

interface Formulario {
  fecha: string
  monto: string
  moneda: string
  descripcion: string
  categoriaId: string
  cuentaId: string
  afectaSaldo: boolean
}

function validar(f: Formulario, cuenta: Cuenta | undefined): { errores: Record<string, string>; solicitud?: SolicitudGasto } {
  const e: Record<string, string> = {}
  const monto = leerNumero(f.monto)
  if (!f.fecha) e.fecha = 'Es obligatoria'
  else if (f.fecha > hoyIso()) e.fecha = 'No puede ser una fecha futura'
  if (monto === null) e.monto = 'Es obligatorio'
  else if (Number.isNaN(monto) || monto <= 0) e.monto = 'Debe ser mayor que 0'
  else if (!dosDecimales(monto)) e.monto = 'Máximo 2 decimales'
  if (!f.categoriaId || f.categoriaId === NUEVA) e.categoriaId = 'Elige una categoría'
  if (!f.cuentaId) e.cuentaId = 'Elige con qué pagaste'
  if (Object.keys(e).length) return { errores: e }
  const monedas = monedasDe(cuenta)
  return {
    errores: {},
    solicitud: {
      fecha: f.fecha,
      monto: monto!,
      moneda: monedas.includes(f.moneda) ? f.moneda : null,
      descripcion: f.descripcion.trim() || null,
      categoriaId: Number(f.categoriaId),
      cuentaId: Number(f.cuentaId),
      afectaSaldo: f.afectaSaldo,
    },
  }
}

export function FormularioGasto() {
  const { id } = useParams()
  const edicion = id !== undefined
  const navegar = useNavigate()

  const [f, setF] = useState<Formulario>({
    fecha: hoyIso(),
    monto: '',
    moneda: '',
    descripcion: '',
    categoriaId: '',
    cuentaId: '',
    afectaSaldo: true,
  })
  const [original, setOriginal] = useState<Gasto | null>(null)
  const [listaCategorias, setListaCategorias] = useState<Categoria[]>([])
  const [listaCuentas, setListaCuentas] = useState<Cuenta[]>([])
  const [cargando, setCargando] = useState(true)
  const [errorCarga, setErrorCarga] = useState<string | null>(null)
  const [errores, setErrores] = useState<Record<string, string>>({})
  const [error, setError] = useState<string | null>(null)
  const [enviando, setEnviando] = useState(false)
  const [eliminando, setEliminando] = useState(false)
  const [nuevaCategoria, setNuevaCategoria] = useState('')
  const [creandoCategoria, setCreandoCategoria] = useState(false)

  useEffect(() => {
    Promise.all([categorias.listar('GASTO'), cuentas.listar(), edicion ? gastos.obtener(Number(id)) : null])
      .then(([cats, ctas, gasto]) => {
        setListaCategorias(cats)
        setListaCuentas(ctas)
        if (gasto) {
          setOriginal(gasto)
          setF({
            fecha: gasto.fecha,
            monto: entrada(gasto.monto),
            moneda: gasto.moneda,
            descripcion: gasto.descripcion ?? '',
            categoriaId: String(gasto.categoriaId),
            cuentaId: String(gasto.cuentaId),
            afectaSaldo: gasto.afectaSaldo,
          })
        } else {
          // Valores iniciales cómodos: la única categoría y la única cuenta posibles, si son una.
          const activasCat = cats.filter((c) => c.activa)
          const origenes = ctas.filter((c) => c.activa && CUENTAS_ORIGEN_GASTO.includes(c.tipo))
          setF((x) => ({
            ...x,
            categoriaId: activasCat.length === 1 ? String(activasCat[0].id) : activasCat.length === 0 ? NUEVA : '',
            cuentaId: origenes.length === 1 ? String(origenes[0].id) : '',
            moneda: origenes.length === 1 ? origenes[0].moneda : '',
          }))
        }
      })
      .catch((e) => setErrorCarga(e instanceof ErrorApi ? e.message : 'Error inesperado'))
      .finally(() => setCargando(false))
  }, [edicion, id])

  if (cargando) return <Cargando />
  if (errorCarga) return <MensajeError error={errorCarga} />

  // Opciones: las activas, más la que ya tenía el gasto aunque se haya desactivado.
  const opcionesCategoria = listaCategorias.filter((c) => c.activa || c.id === original?.categoriaId)
  const opcionesCuenta = listaCuentas.filter(
    (c) => CUENTAS_ORIGEN_GASTO.includes(c.tipo) && (c.activa || c.id === original?.cuentaId),
  )
  const cuenta = listaCuentas.find((c) => String(c.id) === f.cuentaId)
  const monedas = monedasDe(cuenta)
  const moneda = monedas.includes(f.moneda) ? f.moneda : (cuenta?.moneda ?? '')
  const esTarjeta = cuenta?.tipo === 'TARJETA_CREDITO'

  const props = (campo: 'fecha' | 'monto' | 'descripcion' | 'categoriaId') => ({
    id: campo,
    name: campo,
    value: f[campo],
    onChange: (e: { target: { value: string } }) => setF((x) => ({ ...x, [campo]: e.target.value })),
    'aria-invalid': errores[campo] ? true : undefined,
    'aria-describedby': errores[campo] ? `${campo}-error` : undefined,
  })

  async function crearCategoria() {
    const nombre = nuevaCategoria.trim()
    if (!nombre) {
      setErrores((x) => ({ ...x, categoriaId: 'Escribe el nombre de la categoría' }))
      return
    }
    setCreandoCategoria(true)
    try {
      const c = await categorias.crear(nombre, 'GASTO')
      setListaCategorias((l) => [...l, c].sort((a, b) => a.nombre.localeCompare(b.nombre)))
      setF((x) => ({ ...x, categoriaId: String(c.id) }))
      setNuevaCategoria('')
      setErrores(({ categoriaId: _, ...resto }) => resto)
    } catch (err) {
      setErrores((x) => ({ ...x, categoriaId: err instanceof ErrorApi ? err.message : 'Error inesperado' }))
    } finally {
      setCreandoCategoria(false)
    }
  }

  async function enviar(e: FormEvent) {
    e.preventDefault()
    setError(null)
    const { errores: locales, solicitud } = validar({ ...f, moneda }, cuenta)
    setErrores(locales)
    if (!solicitud) return
    setEnviando(true)
    try {
      const guardado = edicion ? await gastos.actualizar(Number(id), solicitud) : await gastos.crear(solicitud)
      navegar(`/gastos?mes=${guardado.fecha.slice(0, 7)}`, { replace: true })
    } catch (err) {
      if (err instanceof ErrorApi) {
        setErrores(err.campos)
        setError(Object.keys(err.campos).length ? 'Revisa los campos marcados.' : err.message)
      } else setError('Error inesperado')
    } finally {
      setEnviando(false)
    }
  }

  async function eliminar() {
    if (!original) return
    const valor = dinero(original.monto, original.moneda)
    const aviso = !original.afectaSaldo
      ? ''
      : original.cuentaTipo === 'TARJETA_CREDITO'
        ? ` Se restarán ${valor} de la deuda de «${original.cuentaNombre}».`
        : ` Se devolverán ${valor} al saldo de «${original.cuentaNombre}».`
    if (!window.confirm(`¿Eliminar este gasto?${aviso}`)) return
    setEliminando(true)
    try {
      await gastos.eliminar(original.id)
      navegar(`/gastos?mes=${original.fecha.slice(0, 7)}`, { replace: true })
    } catch (err) {
      setError(err instanceof ErrorApi ? err.message : 'Error inesperado')
      setEliminando(false)
    }
  }

  return (
    <>
      <p className="migas">
        <Link to="/gastos">← Gastos</Link>
      </p>
      <h1>{edicion ? 'Editar gasto' : 'Nuevo gasto'}</h1>

      {original?.deudaId && (
        <p className="alerta">
          <span>
            Este gasto es el pago de una deuda y no se puede cambiar aquí: también bajó el saldo de la deuda. Para
            corregirlo, deshaz el pago desde la deuda.
          </span>
          <Link to={`/deudas/${original.deudaId}/editar`} className="boton boton--chico">
            Ir a la deuda
          </Link>
        </p>
      )}

      {opcionesCuenta.length === 0 ? (
        <section className="tarjeta vacio">
          <p>Para registrar gastos necesitas una cuenta activa de ahorros, tarjeta de crédito o fiducuenta con la que pagues.</p>
          <Link to="/cuentas/nueva" className="boton boton--primario">
            Crear una cuenta
          </Link>
        </section>
      ) : (
        <form className="tarjeta formulario" onSubmit={enviar} noValidate>
          {error && <MensajeError error={error} />}

          <fieldset className="formulario__grupo formulario__columnas">
            <legend>Datos del gasto</legend>
            <Campo etiqueta="Fecha" id="fecha" error={errores.fecha}>
              <input {...props('fecha')} type="date" max={hoyIso()} required />
            </Campo>
            <Campo
              etiqueta="Pagado con"
              id="cuentaId"
              error={errores.cuentaId}
              ayuda="Ahorros, tarjeta de crédito o fiducuenta"
            >
              <select
                id="cuentaId"
                name="cuentaId"
                value={f.cuentaId}
                aria-invalid={errores.cuentaId ? true : undefined}
                aria-describedby={errores.cuentaId ? 'cuentaId-error' : undefined}
                onChange={(e) => {
                  const nueva = listaCuentas.find((c) => String(c.id) === e.target.value)
                  // Al cambiar de cuenta se conserva la moneda si la nueva la acepta; si no, la de la cuenta.
                  setF((x) => ({
                    ...x,
                    cuentaId: e.target.value,
                    moneda: monedasDe(nueva).includes(x.moneda) ? x.moneda : (nueva?.moneda ?? ''),
                  }))
                }}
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
              </select>
            </Campo>
            {monedas.length > 1 && (
              <Campo
                etiqueta="Moneda del gasto"
                id="moneda"
                error={errores.moneda}
                ayuda="En dólares suma a la deuda en USD de la tarjeta"
              >
                <select
                  id="moneda"
                  name="moneda"
                  value={moneda}
                  onChange={(e) => setF((x) => ({ ...x, moneda: e.target.value }))}
                >
                  {monedas.map((m) => (
                    <option key={m} value={m}>
                      {m === 'USD' ? 'Dólares (USD)' : m === 'COP' ? 'Pesos (COP)' : m}
                    </option>
                  ))}
                </select>
              </Campo>
            )}
            <Campo
              etiqueta={moneda ? `Monto (${moneda})` : 'Monto'}
              id="monto"
              error={errores.monto}
              ayuda="P. ej. 85.000 o 120,50"
            >
              <input
                {...props('monto')}
                inputMode="decimal"
                required
                autoFocus={!edicion}
                onBlur={() => setF((x) => ({ ...x, monto: formatearEntrada(x.monto) }))}
              />
            </Campo>
            <Campo etiqueta="Categoría" id="categoriaId" error={errores.categoriaId}>
              <select {...props('categoriaId')}>
                <option value="" disabled>
                  Elige una categoría…
                </option>
                {opcionesCategoria.map((c) => (
                  <option key={c.id} value={c.id}>
                    {c.nombre}
                    {c.activa ? '' : ' (inactiva)'}
                  </option>
                ))}
                <option value={NUEVA}>+ Nueva categoría…</option>
              </select>
            </Campo>
            {f.categoriaId === NUEVA && (
              <div className="campo">
                <label htmlFor="nuevaCategoria">Nombre de la nueva categoría</label>
                <div className="en-linea">
                  <input
                    id="nuevaCategoria"
                    value={nuevaCategoria}
                    maxLength={80}
                    placeholder="P. ej. Mercado, Transporte, Restaurantes"
                    onChange={(e) => setNuevaCategoria(e.target.value)}
                    onKeyDown={(e) => {
                      if (e.key === 'Enter') {
                        e.preventDefault()
                        void crearCategoria()
                      }
                    }}
                  />
                  <button type="button" className="boton" onClick={crearCategoria} disabled={creandoCategoria}>
                    {creandoCategoria ? 'Creando…' : 'Crear'}
                  </button>
                </div>
              </div>
            )}
            <Campo etiqueta="Descripción" id="descripcion" error={errores.descripcion} ayuda="Opcional, p. ej. «Mercado del mes»">
              <input {...props('descripcion')} maxLength={160} />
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
              <span className="tenue">
                (desmárcalo si el saldo que digitaste ya incluye este gasto, p. ej. al cargar meses pasados)
              </span>
            </span>
          </label>

          <div className="formulario__acciones">
            {edicion && !original?.deudaId && (
              <button
                type="button"
                className="boton boton--peligro formulario__eliminar"
                onClick={eliminar}
                disabled={eliminando}
              >
                {eliminando ? 'Eliminando…' : 'Eliminar'}
              </button>
            )}
            <Link to="/gastos" className="boton">
              Cancelar
            </Link>
            <button className="boton boton--primario" disabled={enviando || Boolean(original?.deudaId)}>
              {enviando ? 'Guardando…' : edicion ? 'Guardar cambios' : 'Registrar gasto'}
            </button>
          </div>
        </form>
      )}
    </>
  )
}
