import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from 'react'
import { alExpirarSesion, guardarSesion, leerSesion, type Sesion } from '../api/cliente'
import { auth } from '../api/servicios'
import type { RespuestaToken, SolicitudRegistro, Usuario } from '../api/tipos'

interface ValorAuth {
  sesion: Sesion | null
  usuario: Usuario | null
  /** true si la sesión se cerró porque el token venció. */
  expirada: boolean
  ingresar: (email: string, clave: string) => Promise<void>
  registrarse: (datos: SolicitudRegistro) => Promise<void>
  salir: () => void
}

const ContextoAuth = createContext<ValorAuth | null>(null)

export function ProveedorAuth({ children }: { children: ReactNode }) {
  const [sesion, setSesion] = useState<Sesion | null>(() => leerSesion())
  const [usuario, setUsuario] = useState<Usuario | null>(null)
  const [expirada, setExpirada] = useState(false)

  const abrir = useCallback((r: RespuestaToken) => {
    const nueva = { token: r.token, expiraEn: r.expiraEn }
    guardarSesion(nueva)
    setExpirada(false)
    setSesion(nueva)
  }, [])

  const salir = useCallback(() => {
    guardarSesion(null)
    setSesion(null)
    setUsuario(null)
  }, [])

  // Si el backend responde 401, se cierra la sesión.
  useEffect(() => {
    alExpirarSesion(() => {
      setExpirada(true)
      setSesion(null)
      setUsuario(null)
    })
  }, [])

  // Cierre automático cuando llegue la hora de expiración del token.
  useEffect(() => {
    if (!sesion) return
    const ms = new Date(sesion.expiraEn).getTime() - Date.now()
    const t = window.setTimeout(() => {
      guardarSesion(null)
      setExpirada(true)
      setSesion(null)
      setUsuario(null)
    }, Math.max(0, Math.min(ms, 2_147_000_000)))
    return () => window.clearTimeout(t)
  }, [sesion])

  useEffect(() => {
    if (!sesion) return
    let vigente = true
    auth.yo().then((u) => vigente && setUsuario(u)).catch(() => {})
    return () => {
      vigente = false
    }
  }, [sesion])

  const valor = useMemo<ValorAuth>(
    () => ({
      sesion,
      usuario,
      expirada,
      ingresar: async (email, clave) => abrir(await auth.login(email, clave)),
      registrarse: async (datos) => abrir(await auth.registro(datos)),
      salir,
    }),
    [sesion, usuario, expirada, abrir, salir],
  )

  return <ContextoAuth.Provider value={valor}>{children}</ContextoAuth.Provider>
}

export function useAuth(): ValorAuth {
  const valor = useContext(ContextoAuth)
  if (!valor) throw new Error('useAuth debe usarse dentro de ProveedorAuth')
  return valor
}
