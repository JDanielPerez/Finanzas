import { useState, type ChangeEvent, type FormEvent } from 'react'
import { Link, useNavigate } from 'react-router'
import { ErrorApi } from '../api/cliente'
import { useAuth } from '../auth/ContextoAuth'
import { Campo } from '../componentes/Campo'
import { MensajeError } from '../componentes/Estados'

export function Registro() {
  const { registrarse } = useAuth()
  const navegar = useNavigate()
  const [datos, setDatos] = useState({ nombre: '', email: '', clave: '', confirmacion: '' })
  const [errores, setErrores] = useState<Record<string, string>>({})
  const [error, setError] = useState<string | null>(null)
  const [enviando, setEnviando] = useState(false)

  const cambiar = (campo: keyof typeof datos) => (e: ChangeEvent<HTMLInputElement>) =>
    setDatos((d) => ({ ...d, [campo]: e.target.value }))

  async function enviar(e: FormEvent) {
    e.preventDefault()
    const locales: Record<string, string> = {}
    if (!datos.nombre.trim()) locales.nombre = 'Escribe tu nombre'
    if (!/^\S+@\S+\.\S+$/.test(datos.email)) locales.email = 'Escribe un correo válido'
    if (datos.clave.length < 10 || datos.clave.length > 72)
      locales.clave = 'La contraseña debe tener entre 10 y 72 caracteres'
    if (datos.confirmacion !== datos.clave) locales.confirmacion = 'Las contraseñas no coinciden'
    setErrores(locales)
    setError(null)
    if (Object.keys(locales).length) return

    setEnviando(true)
    try {
      await registrarse({ nombre: datos.nombre.trim(), email: datos.email.trim(), clave: datos.clave })
      navegar('/', { replace: true })
    } catch (err) {
      if (err instanceof ErrorApi) {
        setErrores(err.campos)
        setError(err.message)
      } else {
        setError('Error inesperado')
      }
    } finally {
      setEnviando(false)
    }
  }

  return (
    <div className="acceso">
      <form className="tarjeta acceso__caja" onSubmit={enviar} noValidate>
        <img src="/icono.svg" alt="" width={56} height={56} className="acceso__logo" />
        <h1>Crear cuenta</h1>
        {error && <MensajeError error={error} />}
        <Campo etiqueta="Nombre" id="nombre" error={errores.nombre}>
          <input id="nombre" autoComplete="name" maxLength={120} value={datos.nombre} onChange={cambiar('nombre')} />
        </Campo>
        <Campo etiqueta="Correo" id="email" error={errores.email}>
          <input
            id="email"
            type="email"
            inputMode="email"
            autoComplete="email"
            maxLength={160}
            value={datos.email}
            onChange={cambiar('email')}
          />
        </Campo>
        <Campo etiqueta="Contraseña" id="clave" error={errores.clave} ayuda="Entre 10 y 72 caracteres">
          <input
            id="clave"
            type="password"
            autoComplete="new-password"
            maxLength={72}
            value={datos.clave}
            onChange={cambiar('clave')}
          />
        </Campo>
        <Campo etiqueta="Repite la contraseña" id="confirmacion" error={errores.confirmacion}>
          <input
            id="confirmacion"
            type="password"
            autoComplete="new-password"
            maxLength={72}
            value={datos.confirmacion}
            onChange={cambiar('confirmacion')}
          />
        </Campo>
        <button className="boton boton--primario boton--ancho" disabled={enviando}>
          {enviando ? 'Creando…' : 'Crear cuenta'}
        </button>
        <p className="acceso__pie">
          ¿Ya tienes cuenta? <Link to="/ingresar">Ingresa</Link>
        </p>
      </form>
    </div>
  )
}
