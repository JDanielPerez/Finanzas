import { useRegisterSW } from 'virtual:pwa-register/react'

/** Avisa cuando la app queda lista para usarse sin conexión (solo la interfaz, no los datos). */
export function AvisoActualizacion() {
  const {
    offlineReady: [listaOffline, setListaOffline],
  } = useRegisterSW()

  if (!listaOffline) return null
  return (
    <div className="aviso" role="status">
      <span>La app quedó instalada en este dispositivo.</span>
      <button type="button" className="boton boton--texto" onClick={() => setListaOffline(false)}>
        Cerrar
      </button>
    </div>
  )
}
