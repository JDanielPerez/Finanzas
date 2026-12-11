import { Navigate, Outlet, useLocation } from 'react-router'
import { useAuth } from '../auth/ContextoAuth'

/** Solo deja pasar con sesión; si no, manda al login y recuerda a dónde iba. */
export function RutaPrivada() {
  const { sesion } = useAuth()
  const ubicacion = useLocation()
  if (!sesion) return <Navigate to="/ingresar" replace state={{ desde: ubicacion.pathname }} />
  return <Outlet />
}

/** Login y registro: si ya hay sesión, va al inicio. */
export function RutaPublica() {
  const { sesion } = useAuth()
  if (sesion) return <Navigate to="/" replace />
  return <Outlet />
}
