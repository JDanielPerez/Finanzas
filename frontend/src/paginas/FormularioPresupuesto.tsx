import { useEffect, useState, type FormEvent } from 'react'
import { Link, useNavigate, useParams, useSearchParams } from 'react-router'
import { ErrorApi } from '../api/cliente'
import { categorias, presupuestos } from '../api/servicios'
import type { Categoria, Presupuesto, SolicitudPresupuesto } from '../api/tipos'
import { Campo } from '../componentes/Campo'
import { Cargando, MensajeError } from '../componentes/Estados'
import { dinero, dosDecimales, entrada, formatearEntrada, leerNumero, mesActual } from '../util/formato'
import { nombreMoneda } from '../util/monedas'

const MONEDAS = ['COP', 'USD']

interface Formulario {
  mes: string
  categoriaId: string
  monto: string
  moneda: string
}

function validar(f: Formulario): { errores: Record<string, string>; solicitud?: SolicitudPresupuesto } {
  const e: Record<string, string> = {}
  const monto = leerNumero(f.monto)
  if (!/^\d{4}-\d{2}$/.test(f.mes)) e.mes = 'Elige el mes'
  if (!f.categoriaId) e.categoriaId = 'Elige una categoría'
  if (monto === null) e.monto = 'Es obligatorio'
  else if (Number.isNaN(monto) || monto <= 0) e.monto = 'Debe ser mayor que 0'
  else if (!dosDecimales(monto)) e.monto = 'Máximo 2 decimales'
  if (Object.keys(e).length) return { errores: e }
  return {
    errores: {},
    solicitud: { mes: f.mes, categoriaId: Number(f.categoriaId), monto: monto!, moneda: f.moneda },
  }
}

/** Crear o editar el presupuesto de una categoría de gastos para un mes. */
export function FormularioPresupuesto() {
  const { id } = useParams()
  const [parametros] = useSearchParams()
  const edicion = id !== undefined
  const navegar = useNavigate()

  const [f, setF] = useState<Formulario>({
    mes: parametros.get('mes') ?? mesActual(),
    categoriaId: parametros.get('categoria') ?? '',
    monto: '',
    moneda: 'COP',
  })
  const [original, setOriginal] = useState<Presupuesto | null>(null)
  const [listaCategorias, setListaCategorias] = useState<Categoria[]>([])
  /** Categorías que ya tienen presupuesto en el mes elegido (salvo el que se edita). */
  const [ocupadas, setOcupadas] = useState<Set<number>>(new Set())
  const [cargando, setCargando] = useState(true)
  const [errorCarga, setErrorCarga] = useState<string | null>(null)
  const [errores, setErrores] = useState<Record<string, string>>({})
  const [error, setError] = useState<string | null>(null)
  const [enviando, setEnviando] = useState(false)
  const [eliminando, setEliminando] = useState(false)

  useEffect(() => {
    Promise.all([categorias.listar('GASTO'), edicion ? presupuestos.obtener(Number(id)) : null])
      .then(([cats, p]) => {
        setListaCategorias(cats)
        if (p) {
          setOriginal(p)
          setF({ mes: p.mes, categoriaId: String(p.categoriaId), monto: entrada(p.monto), moneda: p.moneda })
        }
      })
      .catch((e) => setErrorCarga(e instanceof ErrorApi ? e.message : 'Error inesperado'))
      .finally(() => setCargando(false))
  }, [edicion, id])

  useEffect(() => {
    if (!/^\d{4}-\d{2}$/.test(f.mes)) return
    let vigente = true
    presupuestos
      .seguimiento(f.mes)
      .then((s) => {
        if (vigente) setOcupadas(new Set(s.presupuestos.filter((p) => p.id !== Number(id)).map((p) => p.categoriaId)))
      })
      .catch(() => vigente && setOcupadas(new Set()))
    return () => {
      vigente = false
    }
  }, [f.mes, id])

  if (cargando) return <Cargando />
  if (errorCarga) return <MensajeError error={errorCarga} />

  const volver = `/presupuestos?mes=${original?.mes ?? f.mes}`
  // Opciones: las activas, más la que ya tenía el presupuesto aunque se haya desactivado.
  const opcionesCategoria = listaCategorias.filter((c) => c.activa || c.id === original?.categoriaId)
  const categoriaOcupada = f.categoriaId !== '' && ocupadas.has(Number(f.categoriaId))

  const props = (campo: 'mes' | 'monto' | 'categoriaId' | 'moneda') => ({
    id: campo,
    name: campo,
    value: f[campo],
    onChange: (e: { target: { value: string } }) => setF((x) => ({ ...x, [campo]: e.target.value })),
    'aria-invalid': errores[campo] ? true : undefined,
    'aria-describedby': errores[campo] ? `${campo}-error` : undefined,
  })

  async function enviar(e: FormEvent) {
    e.preventDefault()
    setError(null)
    const { errores: locales, solicitud } = validar(f)
    if (!locales.categoriaId && categoriaOcupada) locales.categoriaId = 'Ya tiene presupuesto ese mes'
    setErrores(locales)
    if (!solicitud || Object.keys(locales).length) return
    setEnviando(true)
    try {
      const guardado = edicion
        ? await presupuestos.actualizar(Number(id), solicitud)
        : await presupuestos.crear(solicitud)
      navegar(`/presupuestos?mes=${guardado.mes}`, { replace: true })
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
    if (!window.confirm(`¿Eliminar el presupuesto de «${original.categoriaNombre}»? Los gastos no se borran.`)) return
    setEliminando(true)
    try {
      await presupuestos.eliminar(original.id)
      navegar(volver, { replace: true })
    } catch (err) {
      setError(err instanceof ErrorApi ? err.message : 'Error inesperado')
      setEliminando(false)
    }
  }

  return (
    <>
      <p className="migas">
        <Link to={volver}>← Presupuestos</Link>
      </p>
      <h1>{edicion ? 'Editar presupuesto' : 'Nuevo presupuesto'}</h1>

      {listaCategorias.length === 0 ? (
        <section className="tarjeta vacio">
          <p>Para crear un presupuesto necesitas al menos una categoría de gastos. Se crean al registrar un gasto.</p>
          <Link to="/gastos/nuevo" className="boton boton--primario">
            Registrar un gasto
          </Link>
        </section>
      ) : (
        <form className="tarjeta formulario" onSubmit={enviar} noValidate>
          {error && <MensajeError error={error} />}

          {original && (
            <p className="tenue">
              Llevas {dinero(original.gastado, original.moneda)} gastados en {original.cantidadGastos}{' '}
              {original.cantidadGastos === 1 ? 'gasto' : 'gastos'} ese mes.
            </p>
          )}

          <fieldset className="formulario__grupo formulario__columnas">
            <legend>Datos del presupuesto</legend>
            <Campo etiqueta="Mes" id="mes" error={errores.mes}>
              <input {...props('mes')} type="month" required />
            </Campo>
            <Campo
              etiqueta="Categoría"
              id="categoriaId"
              error={errores.categoriaId ?? (categoriaOcupada ? 'Ya tiene presupuesto ese mes: edítalo desde la lista' : undefined)}
            >
              <select {...props('categoriaId')}>
                <option value="" disabled>
                  Elige una categoría…
                </option>
                {opcionesCategoria.map((c) => (
                  <option key={c.id} value={c.id}>
                    {c.nombre}
                    {c.activa ? '' : ' (inactiva)'}
                    {ocupadas.has(c.id) ? ' · ya tiene presupuesto' : ''}
                  </option>
                ))}
              </select>
            </Campo>
            <Campo etiqueta="Moneda" id="moneda" error={errores.moneda} ayuda="Los gastos en la otra moneda se convierten con la TRM">
              <select {...props('moneda')}>
                {MONEDAS.map((m) => (
                  <option key={m} value={m}>
                    {nombreMoneda(m)}
                  </option>
                ))}
              </select>
            </Campo>
            <Campo etiqueta={`Monto (${f.moneda})`} id="monto" error={errores.monto} ayuda="Cuánto piensas gastar en el mes">
              <input
                {...props('monto')}
                inputMode="decimal"
                required
                autoFocus={!edicion}
                onBlur={() => setF((x) => ({ ...x, monto: formatearEntrada(x.monto) }))}
              />
            </Campo>
          </fieldset>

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
            <Link to={volver} className="boton">
              Cancelar
            </Link>
            <button className="boton boton--primario" disabled={enviando}>
              {enviando ? 'Guardando…' : edicion ? 'Guardar cambios' : 'Crear presupuesto'}
            </button>
          </div>
        </form>
      )}
    </>
  )
}
