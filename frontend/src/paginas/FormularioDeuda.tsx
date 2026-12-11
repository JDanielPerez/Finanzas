import { useEffect, useState, type FormEvent } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { ErrorApi } from '../api/cliente'
import { categorias, cuentas, deudas } from '../api/servicios'
import {
  CUENTAS_ORIGEN_GASTO,
  NOMBRE_TIPO,
  NOMBRE_TIPO_DEUDA,
  TIPOS_DEUDA,
  type Abono,
  type Categoria,
  type Cuenta,
  type Deuda,
  type SolicitudDeuda,
  type TipoDeuda,
} from '../api/tipos'
import { Campo } from '../componentes/Campo'
import { EstadoDeuda } from '../componentes/EstadoDeuda'
import { Cargando, MensajeError } from '../componentes/Estados'
import { textoFin } from '../componentes/FilaDeuda'
import { dinero, dosDecimales, entrada, fecha, formatearEntrada, leerNumero, numero } from '../util/formato'
import { monedasDe, nombreMoneda } from '../util/monedas'

const NUEVA = 'nueva'
const MONEDAS = ['COP', 'USD']

interface Formulario {
  tipo: TipoDeuda
  nombre: string
  acreedor: string
  moneda: string
  montoInicial: string
  saldo: string
  tasaEa: string
  cuota: string
  cargosMensuales: string
  proximaCuota: string
  fechaInicio: string
  plazoMeses: string
  cuentaId: string
  categoriaId: string
  notas: string
}

type CampoTexto = Exclude<keyof Formulario, 'tipo'>

/** Lee un monto opcional; devuelve el error en `e[campo]` si no es válido. */
function monto(e: Record<string, string>, campo: string, texto: string, opciones: { obligatorio?: boolean; cero?: boolean } = {}) {
  const n = leerNumero(texto)
  if (n === null) {
    if (opciones.obligatorio) e[campo] = 'Es obligatorio'
    return null
  }
  if (Number.isNaN(n)) e[campo] = 'No es un número válido'
  else if (n < 0 || (n === 0 && !opciones.cero)) e[campo] = opciones.cero ? 'No puede ser negativo' : 'Debe ser mayor que 0'
  else if (!dosDecimales(n)) e[campo] = 'Máximo 2 decimales'
  return n
}

function validar(f: Formulario): { errores: Record<string, string>; solicitud?: SolicitudDeuda } {
  const e: Record<string, string> = {}
  if (!f.nombre.trim()) e.nombre = 'Es obligatorio'
  const montoInicial = monto(e, 'montoInicial', f.montoInicial)
  const saldo = monto(e, 'saldo', f.saldo, { obligatorio: true, cero: true })
  const tasa = monto(e, 'tasaEa', f.tasaEa, { obligatorio: true, cero: true })
  if (tasa !== null && tasa > 200) e.tasaEa = 'Máximo 200 %'
  const cuota = monto(e, 'cuota', f.cuota)
  const cargos = monto(e, 'cargosMensuales', f.cargosMensuales, { cero: true })
  if (cargos && cuota === null) e.cargosMensuales = 'Solo aplica si hay cuota'
  else if (cargos && cuota !== null && cargos >= cuota) e.cargosMensuales = 'Deben ser menores que la cuota'
  if (f.proximaCuota && cuota === null) e.cuota = 'Indica la cuota para programar el próximo pago'
  const plazo = f.plazoMeses.trim() ? Number(f.plazoMeses) : null
  if (plazo !== null && (!Number.isInteger(plazo) || plazo < 1 || plazo > 600)) e.plazoMeses = 'Entre 1 y 600 meses'
  if (f.categoriaId === NUEVA) e.categoriaId = 'Crea la categoría o elige otra'
  if (Object.keys(e).length) return { errores: e }
  return {
    errores: {},
    solicitud: {
      tipo: f.tipo,
      nombre: f.nombre.trim(),
      acreedor: f.acreedor.trim() || null,
      moneda: f.moneda,
      montoInicial,
      saldo: saldo!,
      tasaEa: tasa!,
      cuota,
      cargosMensuales: cargos || null,
      proximaCuota: f.proximaCuota || null,
      fechaInicio: f.fechaInicio || null,
      plazoMeses: plazo,
      cuentaId: f.cuentaId ? Number(f.cuentaId) : null,
      categoriaId: f.categoriaId ? Number(f.categoriaId) : null,
      notas: f.notas.trim() || null,
    },
  }
}

/** Crear o editar una deuda; al editar muestra sus valores calculados y los pagos registrados. */
export function FormularioDeuda() {
  const { id } = useParams()
  const edicion = id !== undefined
  const navegar = useNavigate()

  const [f, setF] = useState<Formulario>({
    tipo: 'LIBRE_INVERSION',
    nombre: '',
    acreedor: '',
    moneda: 'COP',
    montoInicial: '',
    saldo: '',
    tasaEa: '',
    cuota: '',
    cargosMensuales: '',
    proximaCuota: '',
    fechaInicio: '',
    plazoMeses: '',
    cuentaId: '',
    categoriaId: '',
    notas: '',
  })
  const [original, setOriginal] = useState<Deuda | null>(null)
  const [pagos, setPagos] = useState<Abono[]>([])
  const [listaCategorias, setListaCategorias] = useState<Categoria[]>([])
  const [listaCuentas, setListaCuentas] = useState<Cuenta[]>([])
  const [cargando, setCargando] = useState(true)
  const [errorCarga, setErrorCarga] = useState<string | null>(null)
  const [errores, setErrores] = useState<Record<string, string>>({})
  const [error, setError] = useState<string | null>(null)
  const [enviando, setEnviando] = useState(false)
  const [eliminando, setEliminando] = useState(false)
  const [deshaciendo, setDeshaciendo] = useState(false)
  const [nuevaCategoria, setNuevaCategoria] = useState('')
  const [creandoCategoria, setCreandoCategoria] = useState(false)

  const cargarDeuda = (d: Deuda) => {
    setOriginal(d)
    setF({
      tipo: d.tipo,
      nombre: d.nombre,
      acreedor: d.acreedor ?? '',
      moneda: d.moneda,
      montoInicial: entrada(d.montoInicial),
      saldo: entrada(d.saldo),
      tasaEa: entrada(d.tasaEa),
      cuota: entrada(d.cuota),
      cargosMensuales: entrada(d.cargosMensuales),
      proximaCuota: d.proximaCuota ?? '',
      fechaInicio: d.fechaInicio ?? '',
      plazoMeses: d.plazoMeses ? String(d.plazoMeses) : '',
      cuentaId: d.cuentaId ? String(d.cuentaId) : '',
      categoriaId: d.categoriaId ? String(d.categoriaId) : '',
      notas: d.notas ?? '',
    })
  }

  useEffect(() => {
    Promise.all([
      categorias.listar('GASTO'),
      cuentas.listar(),
      edicion ? deudas.obtener(Number(id)) : null,
      edicion ? deudas.abonos(Number(id)) : [],
    ])
      .then(([cats, ctas, deuda, historial]) => {
        setListaCategorias(cats)
        setListaCuentas(ctas)
        setPagos(historial)
        if (deuda) cargarDeuda(deuda)
      })
      .catch((e) => setErrorCarga(e instanceof ErrorApi ? e.message : 'Error inesperado'))
      .finally(() => setCargando(false))
  }, [edicion, id])

  if (cargando) return <Cargando />
  if (errorCarga) return <MensajeError error={errorCarga} />

  const opcionesCategoria = listaCategorias.filter((c) => c.activa || c.id === original?.categoriaId)
  const opcionesCuenta = listaCuentas.filter(
    (c) =>
      CUENTAS_ORIGEN_GASTO.includes(c.tipo) &&
      monedasDe(c).includes(f.moneda) &&
      (c.activa || c.id === original?.cuentaId),
  )
  const ultimoPago = pagos.reduce<Abono | null>((u, p) => (u === null || p.id > u.id ? p : u), null)
  const saldada = original?.estado === 'SALDADA'

  const props = (campo: CampoTexto) => ({
    id: campo,
    name: campo,
    value: f[campo],
    onChange: (e: { target: { value: string } }) => setF((x) => ({ ...x, [campo]: e.target.value })),
    'aria-invalid': errores[campo] ? true : undefined,
    'aria-describedby': errores[campo] ? `${campo}-error` : undefined,
  })
  const propsMonto = (campo: CampoTexto) => ({
    ...props(campo),
    inputMode: 'decimal' as const,
    onBlur: () => setF((x) => ({ ...x, [campo]: formatearEntrada(x[campo]) })),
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
    const { errores: locales, solicitud } = validar(f)
    setErrores(locales)
    if (!solicitud) {
      setError('Revisa los campos marcados.')
      return
    }
    setEnviando(true)
    try {
      if (edicion) await deudas.actualizar(Number(id), solicitud)
      else await deudas.crear(solicitud)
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

  async function eliminar() {
    if (!original) return
    const aviso = pagos.length
      ? ` Se borran sus ${pagos.length} pagos registrados; los gastos que crearon en tus cuentas se conservan.`
      : ''
    if (!window.confirm(`¿Eliminar «${original.nombre}»?${aviso}`)) return
    setEliminando(true)
    try {
      await deudas.eliminar(original.id)
      navegar('/deudas', { replace: true })
    } catch (err) {
      setError(err instanceof ErrorApi ? err.message : 'Error inesperado')
      setEliminando(false)
    }
  }

  async function deshacer(p: Abono) {
    if (!original) return
    const cuenta = p.gastoId ? ' También se elimina el gasto y el dinero vuelve a la cuenta.' : ''
    if (!window.confirm(`¿Deshacer el pago del ${fecha(p.fecha)} por ${dinero(p.monto, original.moneda)}? El saldo vuelve a ${dinero(p.saldoAnterior, original.moneda)}.${cuenta}`))
      return
    setDeshaciendo(true)
    try {
      const d = await deudas.deshacerPago(original.id, p.id)
      cargarDeuda(d)
      setPagos((l) => l.filter((x) => x.id !== p.id))
    } catch (err) {
      setError(err instanceof ErrorApi ? err.message : 'Error inesperado')
    } finally {
      setDeshaciendo(false)
    }
  }

  const personal = f.tipo === 'PERSONAL'

  return (
    <>
      <p className="migas">
        <Link to="/deudas">← Deudas</Link>
      </p>
      <div className="encabezado">
        <h1>{edicion ? `Editar «${original?.nombre ?? ''}»` : 'Nueva deuda'}</h1>
        {original && !saldada && (
          <Link to={`/deudas/${original.id}/pagar`} className="boton boton--primario">
            Registrar pago
          </Link>
        )}
      </div>

      {original && (
        <section className="tarjeta">
          <dl className="ficha-pago" style={{ marginBottom: 0 }}>
            <div>
              <dt>Saldo de capital</dt>
              <dd className={saldada ? undefined : 'negativo'}>{dinero(original.saldo, original.moneda)}</dd>
            </div>
            <div>
              <dt>Próxima cuota</dt>
              <dd>
                {original.proximaCuota ? `${fecha(original.proximaCuota)} ` : ''}
                <EstadoDeuda deuda={original} />
              </dd>
            </div>
            <div>
              <dt>Intereses de este mes</dt>
              <dd>
                {dinero(original.interesMes, original.moneda)}{' '}
                <span className="tenue">({numero(original.tasaMensual)} % M.V.)</span>
              </dd>
            </div>
            {original.capitalMes !== null && (
              <div>
                <dt>Abono a capital en la cuota</dt>
                <dd>{dinero(original.capitalMes, original.moneda)}</dd>
              </div>
            )}
            <div>
              <dt>Termina</dt>
              <dd className={original.cuotaInsuficiente ? 'negativo' : undefined}>{textoFin(original)}</dd>
            </div>
            {original.interesesRestantes !== null && (
              <div>
                <dt>Intereses que faltan (estimado)</dt>
                <dd>{dinero(original.interesesRestantes, original.moneda)}</dd>
              </div>
            )}
            <div>
              <dt>Pagado hasta hoy</dt>
              <dd>
                {dinero(original.totalPagado, original.moneda)}
                {original.progreso !== null && <span className="tenue"> · {numero(original.progreso)} % del monto prestado</span>}
              </dd>
            </div>
          </dl>
        </section>
      )}

      <form className="tarjeta formulario" onSubmit={enviar} noValidate>
        {error && <MensajeError error={error} />}

        <fieldset className="formulario__grupo formulario__columnas">
          <legend>La deuda</legend>
          <Campo etiqueta="Tipo" id="tipo">
            <select
              id="tipo"
              name="tipo"
              value={f.tipo}
              onChange={(e) => {
                const tipo = e.target.value as TipoDeuda
                setF((x) => ({ ...x, tipo, tasaEa: tipo === 'PERSONAL' && !x.tasaEa ? '0,00' : x.tasaEa }))
              }}
            >
              {TIPOS_DEUDA.map((t) => (
                <option key={t} value={t}>
                  {NOMBRE_TIPO_DEUDA[t]}
                </option>
              ))}
            </select>
          </Campo>
          <Campo etiqueta="Nombre" id="nombre" error={errores.nombre} ayuda="P. ej. Crédito del carro, Préstamo de mamá">
            <input {...props('nombre')} maxLength={80} required autoFocus={!edicion} />
          </Campo>
          <Campo etiqueta={personal ? 'A quién le debes' : 'Banco o entidad'} id="acreedor" error={errores.acreedor}>
            <input {...props('acreedor')} maxLength={80} />
          </Campo>
          <Campo etiqueta="Moneda" id="moneda" error={errores.moneda}>
            <select
              id="moneda"
              name="moneda"
              value={f.moneda}
              onChange={(e) => {
                const moneda = e.target.value
                setF((x) => {
                  const c = listaCuentas.find((c) => String(c.id) === x.cuentaId)
                  return { ...x, moneda, cuentaId: c && !monedasDe(c).includes(moneda) ? '' : x.cuentaId }
                })
              }}
            >
              {MONEDAS.map((m) => (
                <option key={m} value={m}>
                  {nombreMoneda(m)}
                </option>
              ))}
            </select>
          </Campo>
          <Campo etiqueta={`Saldo de capital hoy (${f.moneda})`} id="saldo" error={errores.saldo} ayuda="Lo que falta por pagar sin intereses futuros (en el extracto: saldo a capital)">
            <input {...propsMonto('saldo')} required />
          </Campo>
          <Campo etiqueta={`Monto prestado (${f.moneda}, opcional)`} id="montoInicial" error={errores.montoInicial} ayuda="Para ver cuánto llevas pagado">
            <input {...propsMonto('montoInicial')} />
          </Campo>
          <Campo etiqueta="Tasa efectiva anual (%)" id="tasaEa" error={errores.tasaEa} ayuda="P. ej. 24,5. Usa 0 si no cobra intereses">
            <input {...propsMonto('tasaEa')} required />
          </Campo>
        </fieldset>

        <fieldset className="formulario__grupo formulario__columnas">
          <legend>Cuota</legend>
          <Campo
            etiqueta={`Cuota mensual (${f.moneda})`}
            id="cuota"
            error={errores.cuota}
            ayuda={personal ? 'Déjala vacía si pagas cuando puedes' : 'Lo que pagas cada mes, con seguros incluidos'}
          >
            <input {...propsMonto('cuota')} />
          </Campo>
          <Campo
            etiqueta={`Seguros y otros cargos (${f.moneda})`}
            id="cargosMensuales"
            error={errores.cargosMensuales}
            ayuda="Parte de la cuota que no es capital ni intereses (opcional)"
          >
            <input {...propsMonto('cargosMensuales')} />
          </Campo>
          <Campo
            etiqueta="Próxima cuota"
            id="proximaCuota"
            error={errores.proximaCuota}
            ayuda="Las siguientes caen el mismo día de cada mes (si el mes es más corto, el último día)"
          >
            <input {...props('proximaCuota')} type="date" />
          </Campo>
          <Campo etiqueta="Fecha de desembolso (opcional)" id="fechaInicio" error={errores.fechaInicio}>
            <input {...props('fechaInicio')} type="date" />
          </Campo>
          <Campo etiqueta="Plazo en meses (opcional)" id="plazoMeses" error={errores.plazoMeses} ayuda="El pactado al inicio, solo como referencia">
            <input {...props('plazoMeses')} inputMode="numeric" />
          </Campo>
        </fieldset>

        <fieldset className="formulario__grupo formulario__columnas">
          <legend>Al registrar pagos</legend>
          <Campo
            etiqueta="Pagas con"
            id="cuentaId"
            error={errores.cuentaId}
            ayuda="Cuenta que se propone al registrar un pago; el pago se registra como gasto en ella"
          >
            <select {...props('cuentaId')}>
              <option value="">Elegir al pagar</option>
              {opcionesCuenta.map((c) => (
                <option key={c.id} value={c.id}>
                  {c.nombre} · {NOMBRE_TIPO[c.tipo]} ({c.moneda})
                  {c.activa ? '' : ' (inactiva)'}
                </option>
              ))}
            </select>
          </Campo>
          <Campo etiqueta="Categoría del gasto" id="categoriaId" error={errores.categoriaId} ayuda="P. ej. Créditos o Vivienda">
            <select {...props('categoriaId')}>
              <option value="">Elegir al pagar</option>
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
                  placeholder="P. ej. Créditos"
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
          <Campo etiqueta="Notas (opcional)" id="notas" error={errores.notas}>
            <input {...props('notas')} maxLength={255} />
          </Campo>
        </fieldset>

        {!edicion && (
          <p className="nota">
            Si ya tienes la cuota de esta deuda como gasto programado, pausa ese gasto programado: la deuda ya te avisa cuándo
            pagar y registra el pago como gasto.
          </p>
        )}

        <div className="formulario__acciones">
          {edicion && (
            <button type="button" className="boton boton--peligro formulario__eliminar" onClick={eliminar} disabled={eliminando}>
              {eliminando ? 'Eliminando…' : 'Eliminar'}
            </button>
          )}
          <Link to="/deudas" className="boton">
            Cancelar
          </Link>
          <button className="boton boton--primario" disabled={enviando}>
            {enviando ? 'Guardando…' : edicion ? 'Guardar cambios' : 'Guardar'}
          </button>
        </div>
      </form>

      {original && (
        <section className="tarjeta" style={{ marginTop: '1rem' }}>
          <h2 style={{ marginTop: 0 }}>Pagos registrados</h2>
          {pagos.length === 0 ? (
            <p className="tenue">Aún no has registrado pagos de esta deuda.</p>
          ) : (
            <>
              <p className="tenue" style={{ marginTop: 0 }}>
                {pagos.length} {pagos.length === 1 ? 'pago' : 'pagos'}. Para corregir un pago, deshaz el último y vuelve a
                registrarlo.
              </p>
              <div className="tabla-contenedor">
                <table className="tabla" aria-label="Pagos registrados">
                  <thead>
                    <tr>
                      <th scope="col">Fecha</th>
                      <th scope="col">Tipo</th>
                      <th scope="col" className="tabla__numero">Pagado</th>
                      <th scope="col" className="tabla__numero">A capital</th>
                      <th scope="col" className="tabla__numero">Intereses y cargos</th>
                      <th scope="col" className="tabla__numero">Saldo después</th>
                      <th scope="col">
                        <span className="sr-only">Acciones</span>
                      </th>
                    </tr>
                  </thead>
                  <tbody>
                    {pagos.map((p) => (
                      <tr key={p.id} className="tabla__fila">
                        <td data-etiqueta="Fecha">{fecha(p.fecha)}</td>
                        <td data-etiqueta="Tipo">
                          {p.tipo === 'CUOTA' ? 'Cuota' : 'Abono a capital'}
                          {p.transferenciaId ? (
                            <span className="tabla__secundario tenue">Con una transferencia</span>
                          ) : (
                            !p.gastoId && <span className="tabla__secundario tenue">Sin descontar de una cuenta</span>
                          )}
                        </td>
                        <td data-etiqueta="Pagado" className="tabla__numero">{dinero(p.monto, original.moneda)}</td>
                        <td data-etiqueta="A capital" className="tabla__numero">{dinero(p.capital, original.moneda)}</td>
                        <td data-etiqueta="Intereses y cargos" className="tabla__numero">
                          {dinero(p.intereses + p.cargos, original.moneda)}
                        </td>
                        <td data-etiqueta="Saldo después" className="tabla__numero">{dinero(p.saldoDespues, original.moneda)}</td>
                        <td data-etiqueta="" className="tabla__accion">
                          {p.id === ultimoPago?.id && p.transferenciaId && (
                            <Link to={`/transferencias/${p.transferenciaId}/editar`} className="boton boton--chico">
                              Ver transferencia
                            </Link>
                          )}
                          {p.id === ultimoPago?.id && !p.transferenciaId && (
                            <button type="button" className="boton boton--chico" onClick={() => deshacer(p)} disabled={deshaciendo}>
                              {deshaciendo ? 'Deshaciendo…' : 'Deshacer'}
                            </button>
                          )}
                        </td>
                      </tr>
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
