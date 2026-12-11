import { useEffect, useState, type FormEvent } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { ErrorApi } from '../api/cliente'
import { categorias, cuentas, gastosProgramados } from '../api/servicios'
import {
  CUENTAS_ORIGEN_GASTO,
  FRECUENCIAS,
  NOMBRE_FRECUENCIA,
  NOMBRE_TIPO,
  type Categoria,
  type Cuenta,
  type Frecuencia,
  type Gasto,
  type GastoProgramado,
  type SolicitudGastoProgramado,
} from '../api/tipos'
import { Campo } from '../componentes/Campo'
import { EstadoPago } from '../componentes/EstadoPago'
import { Cargando, MensajeError } from '../componentes/Estados'
import { FilaGasto } from '../componentes/FilaGasto'
import { dinero, dosDecimales, entrada, formatearEntrada, leerNumero } from '../util/formato'
import { monedasDe, nombreMoneda } from '../util/monedas'

const NUEVA = 'nueva'

interface Formulario {
  nombre: string
  monto: string
  moneda: string
  montoEstimado: boolean
  categoriaId: string
  cuentaId: string
  frecuencia: Frecuencia
  proximaFecha: string
  fechaFin: string
  activo: boolean
}

function validar(
  f: Formulario,
  cuenta: Cuenta | undefined,
  edicion: boolean,
): { errores: Record<string, string>; solicitud?: SolicitudGastoProgramado } {
  const e: Record<string, string> = {}
  const monto = leerNumero(f.monto)
  if (!f.nombre.trim()) e.nombre = 'Es obligatorio'
  if (monto === null) e.monto = 'Es obligatorio'
  else if (Number.isNaN(monto) || monto <= 0) e.monto = 'Debe ser mayor que 0'
  else if (!dosDecimales(monto)) e.monto = 'Máximo 2 decimales'
  if (!f.categoriaId || f.categoriaId === NUEVA) e.categoriaId = 'Elige una categoría'
  if (!f.cuentaId) e.cuentaId = 'Elige con qué se paga'
  if (!f.proximaFecha && !edicion) e.proximaFecha = 'Es obligatoria'
  if (f.fechaFin && f.proximaFecha && f.fechaFin < f.proximaFecha)
    e.fechaFin = 'No puede ser anterior al próximo pago'
  if (Object.keys(e).length) return { errores: e }
  const monedas = monedasDe(cuenta)
  return {
    errores: {},
    solicitud: {
      nombre: f.nombre.trim(),
      monto: monto!,
      moneda: monedas.includes(f.moneda) ? f.moneda : null,
      montoEstimado: f.montoEstimado,
      categoriaId: Number(f.categoriaId),
      cuentaId: Number(f.cuentaId),
      frecuencia: f.frecuencia,
      proximaFecha: f.proximaFecha || null,
      fechaFin: f.fechaFin || null,
      activo: f.activo,
    },
  }
}

/** Crear o editar un gasto programado; al editar muestra además sus pagos registrados. */
export function FormularioGastoProgramado() {
  const { id } = useParams()
  const edicion = id !== undefined
  const navegar = useNavigate()

  const [f, setF] = useState<Formulario>({
    nombre: '',
    monto: '',
    moneda: '',
    montoEstimado: false,
    categoriaId: '',
    cuentaId: '',
    frecuencia: 'MENSUAL',
    proximaFecha: '',
    fechaFin: '',
    activo: true,
  })
  const [original, setOriginal] = useState<GastoProgramado | null>(null)
  const [pagos, setPagos] = useState<Gasto[]>([])
  const [pagoSeleccionado, setPagoSeleccionado] = useState<number | null>(null)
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
    Promise.all([
      categorias.listar('GASTO'),
      cuentas.listar(),
      edicion ? gastosProgramados.obtener(Number(id)) : null,
      edicion ? gastosProgramados.pagos(Number(id)) : [],
    ])
      .then(([cats, ctas, programado, historial]) => {
        setListaCategorias(cats)
        setListaCuentas(ctas)
        setPagos(historial)
        if (programado) {
          setOriginal(programado)
          setF({
            nombre: programado.nombre,
            monto: entrada(programado.monto),
            moneda: programado.moneda,
            montoEstimado: programado.montoEstimado,
            categoriaId: String(programado.categoriaId),
            cuentaId: String(programado.cuentaId),
            frecuencia: programado.frecuencia,
            proximaFecha: programado.proximaFecha ?? '',
            fechaFin: programado.fechaFin ?? '',
            activo: programado.activo,
          })
        } else {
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

  const opcionesCategoria = listaCategorias.filter((c) => c.activa || c.id === original?.categoriaId)
  const opcionesCuenta = listaCuentas.filter(
    (c) => CUENTAS_ORIGEN_GASTO.includes(c.tipo) && (c.activa || c.id === original?.cuentaId),
  )
  const cuenta = listaCuentas.find((c) => String(c.id) === f.cuentaId)
  const monedas = monedasDe(cuenta)
  const moneda = monedas.includes(f.moneda) ? f.moneda : (cuenta?.moneda ?? '')
  const pendiente = original !== null && original.activo && original.proximaFecha !== null

  const props = (campo: 'nombre' | 'monto' | 'categoriaId' | 'proximaFecha' | 'fechaFin') => ({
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
    const { errores: locales, solicitud } = validar({ ...f, moneda }, cuenta, edicion)
    setErrores(locales)
    if (!solicitud) return
    setEnviando(true)
    try {
      if (edicion) await gastosProgramados.actualizar(Number(id), solicitud)
      else await gastosProgramados.crear(solicitud)
      navegar('/gastos-programados', { replace: true })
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
    const aviso = pagos.length
      ? ` Los ${pagos.length} pagos ya registrados se conservan como gastos.`
      : ''
    if (!window.confirm(`¿Eliminar «${original.nombre}»?${aviso}`)) return
    setEliminando(true)
    try {
      await gastosProgramados.eliminar(original.id)
      navegar('/gastos-programados', { replace: true })
    } catch (err) {
      setError(err instanceof ErrorApi ? err.message : 'Error inesperado')
      setEliminando(false)
    }
  }

  return (
    <>
      <p className="migas">
        <Link to="/gastos-programados">← Gastos programados</Link>
      </p>
      <div className="encabezado">
        <h1>{edicion ? `Editar «${original?.nombre ?? ''}»` : 'Nuevo gasto programado'}</h1>
        {pendiente && (
          <Link to={`/gastos-programados/${original!.id}/pagar`} className="boton boton--primario">
            Registrar pago
          </Link>
        )}
      </div>

      {opcionesCuenta.length === 0 ? (
        <section className="tarjeta vacio">
          <p>Para programar gastos necesitas una cuenta activa de ahorros, tarjeta de crédito o fiducuenta con la que pagues.</p>
          <Link to="/cuentas/nueva" className="boton boton--primario">
            Crear una cuenta
          </Link>
        </section>
      ) : (
        <form className="tarjeta formulario" onSubmit={enviar} noValidate>
          {error && <MensajeError error={error} />}

          <fieldset className="formulario__grupo formulario__columnas">
            <legend>Qué se paga</legend>
            <Campo etiqueta="Nombre" id="nombre" error={errores.nombre} ayuda="P. ej. Arriendo, Internet, Netflix">
              <input {...props('nombre')} maxLength={80} required autoFocus={!edicion} />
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
                    placeholder="P. ej. Vivienda, Servicios, Suscripciones"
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
            <Campo etiqueta="Pagado con" id="cuentaId" error={errores.cuentaId} ayuda="Ahorros, tarjeta de crédito o fiducuenta">
              <select
                id="cuentaId"
                name="cuentaId"
                value={f.cuentaId}
                aria-invalid={errores.cuentaId ? true : undefined}
                aria-describedby={errores.cuentaId ? 'cuentaId-error' : undefined}
                onChange={(e) => {
                  const nueva = listaCuentas.find((c) => String(c.id) === e.target.value)
                  setF((x) => ({
                    ...x,
                    cuentaId: e.target.value,
                    moneda: monedasDe(nueva).includes(x.moneda) ? x.moneda : (nueva?.moneda ?? ''),
                  }))
                }}
              >
                <option value="" disabled>
                  ¿Con qué se paga?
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
              <Campo etiqueta="Moneda del pago" id="moneda" error={errores.moneda} ayuda="En dólares suma a la deuda en USD de la tarjeta">
                <select id="moneda" name="moneda" value={moneda} onChange={(e) => setF((x) => ({ ...x, moneda: e.target.value }))}>
                  {monedas.map((m) => (
                    <option key={m} value={m}>
                      {nombreMoneda(m)}
                    </option>
                  ))}
                </select>
              </Campo>
            )}
            <Campo
              etiqueta={moneda ? `Monto (${moneda})` : 'Monto'}
              id="monto"
              error={errores.monto}
              ayuda={f.montoEstimado ? 'Valor aproximado; al pagar digitas el real' : 'P. ej. 1.500.000 o 15,99'}
            >
              <input
                {...props('monto')}
                inputMode="decimal"
                required
                onBlur={() => setF((x) => ({ ...x, monto: formatearEntrada(x.monto) }))}
              />
            </Campo>
          </fieldset>

          <label className="casilla">
            <input
              type="checkbox"
              checked={f.montoEstimado}
              onChange={(e) => setF((x) => ({ ...x, montoEstimado: e.target.checked }))}
            />
            <span>
              El monto cambia cada vez <span className="tenue">(p. ej. servicios públicos: se muestra como aproximado)</span>
            </span>
          </label>

          <fieldset className="formulario__grupo formulario__columnas">
            <legend>Cuándo se paga</legend>
            <Campo etiqueta="Frecuencia" id="frecuencia" error={errores.frecuencia}>
              <select
                id="frecuencia"
                name="frecuencia"
                value={f.frecuencia}
                onChange={(e) => setF((x) => ({ ...x, frecuencia: e.target.value as Frecuencia }))}
              >
                {FRECUENCIAS.map((fr) => (
                  <option key={fr} value={fr}>
                    {NOMBRE_FRECUENCIA[fr]}
                  </option>
                ))}
              </select>
            </Campo>
            <Campo
              etiqueta="Próximo pago"
              id="proximaFecha"
              error={errores.proximaFecha}
              ayuda={
                edicion && !f.proximaFecha
                  ? 'Sin pagos pendientes. Pon una fecha para reanudarlo.'
                  : 'Los siguientes pagos caen el mismo día (si el mes es más corto, el último día del mes)'
              }
            >
              <input {...props('proximaFecha')} type="date" required={!edicion} />
            </Campo>
            <Campo
              etiqueta="Hasta (opcional)"
              id="fechaFin"
              error={errores.fechaFin}
              ayuda="Fin del contrato o fecha de la última cuota; vacío = sin fin"
            >
              <input {...props('fechaFin')} type="date" min={f.proximaFecha || undefined} />
            </Campo>
          </fieldset>

          {edicion && (
            <label className="casilla">
              <input type="checkbox" checked={f.activo} onChange={(e) => setF((x) => ({ ...x, activo: e.target.checked }))} />
              <span>
                Activo <span className="tenue">(desmárcalo para pausarlo sin borrar su historial)</span>
              </span>
            </label>
          )}

          <div className="formulario__acciones">
            {edicion && (
              <button type="button" className="boton boton--peligro formulario__eliminar" onClick={eliminar} disabled={eliminando}>
                {eliminando ? 'Eliminando…' : 'Eliminar'}
              </button>
            )}
            <Link to="/gastos-programados" className="boton">
              Cancelar
            </Link>
            <button className="boton boton--primario" disabled={enviando}>
              {enviando ? 'Guardando…' : edicion ? 'Guardar cambios' : 'Guardar'}
            </button>
          </div>
        </form>
      )}

      {original && (
        <section className="tarjeta" style={{ marginTop: '1rem' }}>
          <div className="encabezado" style={{ marginBottom: '0.5rem' }}>
            <h2 style={{ margin: 0 }}>Pagos registrados</h2>
            <EstadoPago programado={original} />
          </div>
          {pagos.length === 0 ? (
            <p className="tenue">Aún no has registrado pagos de este gasto.</p>
          ) : (
            <>
              <p className="tenue" style={{ marginTop: 0 }}>
                {pagos.length} {pagos.length === 1 ? 'pago' : 'pagos'} · total{' '}
                {[...new Set(pagos.map((p) => p.moneda))]
                  .map((m) => dinero(pagos.filter((p) => p.moneda === m).reduce((s, p) => s + p.monto, 0), m))
                  .join(' + ')}
                . Doble clic en un pago para editarlo.
              </p>
              <div className="tabla-contenedor">
                <table className="tabla" aria-label="Pagos registrados">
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
                    {pagos.map((g) => (
                      <FilaGasto
                        key={g.id}
                        gasto={g}
                        seleccionado={pagoSeleccionado === g.id}
                        alSeleccionar={() => setPagoSeleccionado(g.id)}
                      />
                    ))}
                  </tbody>
                </table>
              </div>
            </>
          )}
        </section>
      )}
    </>
  )
}
