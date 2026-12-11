import { useEffect, useState, type FormEvent } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { ErrorApi } from '../api/cliente'
import { categorias, cuentas, ingresos } from '../api/servicios'
import {
  CUENTAS_DESTINO_INGRESO,
  NOMBRE_TIPO,
  type Categoria,
  type Cuenta,
  type Ingreso,
  type SolicitudIngreso,
} from '../api/tipos'
import { Campo } from '../componentes/Campo'
import { Cargando, MensajeError } from '../componentes/Estados'
import { dinero, dosDecimales, entrada, formatearEntrada, hoyIso, leerNumero } from '../util/formato'

const NUEVA = 'nueva'

interface Formulario {
  fecha: string
  monto: string
  descripcion: string
  categoriaId: string
  cuentaId: string
  afectaSaldo: boolean
}

function validar(f: Formulario): { errores: Record<string, string>; solicitud?: SolicitudIngreso } {
  const e: Record<string, string> = {}
  const monto = leerNumero(f.monto)
  if (!f.fecha) e.fecha = 'Es obligatoria'
  else if (f.fecha > hoyIso()) e.fecha = 'No puede ser una fecha futura'
  if (monto === null) e.monto = 'Es obligatorio'
  else if (Number.isNaN(monto) || monto <= 0) e.monto = 'Debe ser mayor que 0'
  else if (!dosDecimales(monto)) e.monto = 'Máximo 2 decimales'
  if (!f.categoriaId || f.categoriaId === NUEVA) e.categoriaId = 'Elige una categoría'
  if (!f.cuentaId) e.cuentaId = 'Elige la cuenta donde entró el dinero'
  if (Object.keys(e).length) return { errores: e }
  return {
    errores: {},
    solicitud: {
      fecha: f.fecha,
      monto: monto!,
      descripcion: f.descripcion.trim() || null,
      categoriaId: Number(f.categoriaId),
      cuentaId: Number(f.cuentaId),
      afectaSaldo: f.afectaSaldo,
    },
  }
}

export function FormularioIngreso() {
  const { id } = useParams()
  const edicion = id !== undefined
  const navegar = useNavigate()

  const [f, setF] = useState<Formulario>({
    fecha: hoyIso(),
    monto: '',
    descripcion: '',
    categoriaId: '',
    cuentaId: '',
    afectaSaldo: true,
  })
  const [original, setOriginal] = useState<Ingreso | null>(null)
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
    Promise.all([categorias.listar('INGRESO'), cuentas.listar(), edicion ? ingresos.obtener(Number(id)) : null])
      .then(([cats, ctas, ingreso]) => {
        setListaCategorias(cats)
        setListaCuentas(ctas)
        if (ingreso) {
          setOriginal(ingreso)
          setF({
            fecha: ingreso.fecha,
            monto: entrada(ingreso.monto),
            descripcion: ingreso.descripcion ?? '',
            categoriaId: String(ingreso.categoriaId),
            cuentaId: String(ingreso.cuentaId),
            afectaSaldo: ingreso.afectaSaldo,
          })
        } else {
          // Valores iniciales cómodos: la única categoría y la única cuenta posibles, si son una.
          const activasCat = cats.filter((c) => c.activa)
          const destinos = ctas.filter((c) => c.activa && CUENTAS_DESTINO_INGRESO.includes(c.tipo))
          setF((x) => ({
            ...x,
            categoriaId: activasCat.length === 1 ? String(activasCat[0].id) : activasCat.length === 0 ? NUEVA : '',
            cuentaId: destinos.length === 1 ? String(destinos[0].id) : '',
          }))
        }
      })
      .catch((e) => setErrorCarga(e instanceof ErrorApi ? e.message : 'Error inesperado'))
      .finally(() => setCargando(false))
  }, [edicion, id])

  if (cargando) return <Cargando />
  if (errorCarga) return <MensajeError error={errorCarga} />

  // Opciones: las activas, más la que ya tenía el ingreso aunque se haya desactivado.
  const opcionesCategoria = listaCategorias.filter((c) => c.activa || c.id === original?.categoriaId)
  const opcionesCuenta = listaCuentas.filter(
    (c) => CUENTAS_DESTINO_INGRESO.includes(c.tipo) && (c.activa || c.id === original?.cuentaId),
  )
  const cuenta = listaCuentas.find((c) => String(c.id) === f.cuentaId)

  const props = (campo: 'fecha' | 'monto' | 'descripcion' | 'categoriaId' | 'cuentaId') => ({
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
      const c = await categorias.crear(nombre, 'INGRESO')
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
    if (!solicitud) return
    setEnviando(true)
    try {
      const guardado = edicion
        ? await ingresos.actualizar(Number(id), solicitud)
        : await ingresos.crear(solicitud)
      navegar(`/ingresos?mes=${guardado.fecha.slice(0, 7)}`, { replace: true })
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
    const aviso = original.afectaSaldo
      ? ` Se restarán ${dinero(original.monto, original.moneda)} del saldo de «${original.cuentaNombre}».`
      : ''
    if (!window.confirm(`¿Eliminar este ingreso?${aviso}`)) return
    setEliminando(true)
    try {
      await ingresos.eliminar(original.id)
      navegar(`/ingresos?mes=${original.fecha.slice(0, 7)}`, { replace: true })
    } catch (err) {
      setError(err instanceof ErrorApi ? err.message : 'Error inesperado')
      setEliminando(false)
    }
  }

  return (
    <>
      <p className="migas">
        <Link to="/ingresos">← Ingresos</Link>
      </p>
      <h1>{edicion ? 'Editar ingreso' : 'Nuevo ingreso'}</h1>

      {opcionesCuenta.length === 0 ? (
        <section className="tarjeta vacio">
          <p>Para registrar ingresos necesitas una cuenta activa de ahorros, fiducuenta o broker donde llegue el dinero.</p>
          <Link to="/cuentas/nueva" className="boton boton--primario">
            Crear una cuenta
          </Link>
        </section>
      ) : (
        <form className="tarjeta formulario" onSubmit={enviar} noValidate>
          {error && <MensajeError error={error} />}

          <fieldset className="formulario__grupo formulario__columnas">
            <legend>Datos del ingreso</legend>
            <Campo etiqueta="Fecha" id="fecha" error={errores.fecha}>
              <input {...props('fecha')} type="date" max={hoyIso()} required />
            </Campo>
            <Campo
              etiqueta={cuenta ? `Monto (${cuenta.moneda})` : 'Monto'}
              id="monto"
              error={errores.monto}
              ayuda="P. ej. 4.500.000 o 120,50"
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
                    placeholder="P. ej. Salario, Honorarios, Arriendos"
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
            <Campo
              etiqueta="Cuenta destino"
              id="cuentaId"
              error={errores.cuentaId}
              ayuda="Solo ahorros, fiducuentas y brokers"
            >
              <select {...props('cuentaId')}>
                <option value="" disabled>
                  ¿A qué cuenta llegó?
                </option>
                {opcionesCuenta.map((c) => (
                  <option key={c.id} value={c.id}>
                    {c.nombre} · {NOMBRE_TIPO[c.tipo]} ({c.moneda})
                    {c.activa ? '' : ' (inactiva)'}
                  </option>
                ))}
              </select>
            </Campo>
            <Campo etiqueta="Descripción" id="descripcion" error={errores.descripcion} ayuda="Opcional, p. ej. «Quincena 1»">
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
              Sumar al saldo de la cuenta{' '}
              <span className="tenue">
                (desmárcalo si el saldo que digitaste ya incluye este ingreso, p. ej. al cargar meses pasados)
              </span>
            </span>
          </label>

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
            <Link to="/ingresos" className="boton">
              Cancelar
            </Link>
            <button className="boton boton--primario" disabled={enviando}>
              {enviando ? 'Guardando…' : edicion ? 'Guardar cambios' : 'Registrar ingreso'}
            </button>
          </div>
        </form>
      )}
    </>
  )
}
