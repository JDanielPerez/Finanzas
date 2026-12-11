import { useState, type FormEvent } from 'react'
import { Link, useLocation, useNavigate } from 'react-router'
import { ErrorApi } from '../api/cliente'
import { useAuth } from '../auth/ContextoAuth'
import { Campo } from '../componentes/Campo'
import { MensajeError } from '../componentes/Estados'

export function Ingresar() {
  const { ingresar, expirada } = useAuth()
  const navegar = useNavigate()
  const desde = (useLocation().state as { desde?: string } | null)?.desde ?? '/'
  const [email, setEmail] = useState('')
  const [clave, setClave] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [enviando, setEnviando] = useState(false)

  async function enviar(e: FormEvent) {
    e.preventDefault()
    setError(null)
    setEnviando(true)
    try {
      await ingresar(email, clave)
      navegar(desde, { replace: true })
    } catch (err) {
      setError(
        err instanceof ErrorApi && err.estado === 401
          ? 'Correo o contraseña incorrectos.'
          : err instanceof ErrorApi
            ? err.message
            : 'Error inesperado',
      )
    } finally {
      setEnviando(false)
    }
  }

  return (
    <div className="acceso">
      <form className="tarjeta acceso__caja" onSubmit={enviar} noValidate>
        <img src="/icono.svg" alt="" width={56} height={56} className="acceso__logo" />
        <h1>Ingresar</h1>
        {expirada && !error && <p className="alerta">Tu sesión venció. Ingresa de nuevo.</p>}
        {error && <MensajeError error={error} />}
        <Campo etiqueta="Correo" id="email">
          <input
            id="email"
            type="email"
            autoComplete="email"
            inputMode="email"
            required
            value={email}
            onChange={(e) => setEmail(e.target.value)}
          />
        </Campo>
        <Campo etiqueta="Contraseña" id="clave">
          <input
            id="clave"
            type="password"
            autoComplete="current-password"
            required
            value={clave}
            onChange={(e) => setClave(e.target.value)}
          />
        </Campo>
        <button className="boton boton--primario boton--ancho" disabled={enviando || !email || !clave}>
          {enviando ? 'Ingresando…' : 'Ingresar'}
        </button>
        <p className="acceso__pie">
          ¿No tienes cuenta? <Link to="/registro">Regístrate</Link>
        </p>
      </form>
    </div>
  )
}
