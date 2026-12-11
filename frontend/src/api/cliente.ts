// Cliente HTTP: agrega el JWT y convierte las respuestas de error (RFC 9457) en ErrorApi.

const BASE = (import.meta.env.VITE_API_URL ?? '').replace(/\/$/, '')
const CLAVE_SESION = 'finanzas.sesion'

export interface Sesion {
  token: string
  expiraEn: string
}

export function leerSesion(): Sesion | null {
  try {
    const crudo = localStorage.getItem(CLAVE_SESION)
    if (!crudo) return null
    const sesion = JSON.parse(crudo) as Sesion
    if (new Date(sesion.expiraEn).getTime() <= Date.now()) {
      localStorage.removeItem(CLAVE_SESION)
      return null
    }
    return sesion
  } catch {
    return null
  }
}

export function guardarSesion(sesion: Sesion | null) {
  if (sesion) localStorage.setItem(CLAVE_SESION, JSON.stringify(sesion))
  else localStorage.removeItem(CLAVE_SESION)
}

export class ErrorApi extends Error {
  readonly estado: number
  /** Errores por campo (propiedad "campos" del ProblemDetail). */
  readonly campos: Record<string, string>

  constructor(estado: number, mensaje: string, campos: Record<string, string> = {}) {
    super(mensaje)
    this.estado = estado
    this.campos = campos
  }
}

/** Se llama cuando el backend responde 401 con una sesión abierta (token vencido o inválido). */
let alExpirar: () => void = () => {}
export function alExpirarSesion(fn: () => void) {
  alExpirar = fn
}

export async function api<T>(ruta: string, opciones: { metodo?: string; cuerpo?: unknown } = {}): Promise<T> {
  const sesion = leerSesion()
  const encabezados: Record<string, string> = { Accept: 'application/json' }
  if (opciones.cuerpo !== undefined) encabezados['Content-Type'] = 'application/json'
  if (sesion) encabezados.Authorization = `Bearer ${sesion.token}`

  let respuesta: Response
  try {
    respuesta = await fetch(`${BASE}${ruta}`, {
      method: opciones.metodo ?? 'GET',
      headers: encabezados,
      body: opciones.cuerpo === undefined ? undefined : JSON.stringify(opciones.cuerpo),
    })
  } catch {
    throw new ErrorApi(0, 'No hay conexión con el servidor. Revisa tu red o que el backend esté encendido.')
  }

  if (respuesta.status === 401 && sesion && !ruta.startsWith('/api/auth/')) {
    guardarSesion(null)
    alExpirar()
  }

  if (!respuesta.ok) {
    let mensaje = mensajePorEstado(respuesta.status)
    let campos: Record<string, string> = {}
    try {
      const problema = await respuesta.json()
      if (typeof problema?.detail === 'string' && problema.detail) mensaje = problema.detail
      if (problema?.campos && typeof problema.campos === 'object') campos = problema.campos
    } catch {
      // cuerpo vacío o no JSON
    }
    throw new ErrorApi(respuesta.status, mensaje, campos)
  }

  if (respuesta.status === 204) return undefined as T
  return (await respuesta.json()) as T
}

function mensajePorEstado(estado: number): string {
  if (estado === 401) return 'Tu sesión no es válida. Ingresa de nuevo.'
  if (estado === 403) return 'No tienes permiso para esta acción.'
  if (estado === 404) return 'No se encontró lo que buscabas.'
  if (estado >= 500) return 'El servidor tuvo un problema. Intenta más tarde.'
  return 'No se pudo completar la acción.'
}
