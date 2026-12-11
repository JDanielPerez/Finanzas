export function Cargando({ texto = 'Cargando…' }: { texto?: string }) {
  return (
    <p className="cargando" role="status">
      {texto}
    </p>
  )
}

export function MensajeError({ error, reintentar }: { error: string; reintentar?: () => void }) {
  return (
    <div className="alerta alerta--error" role="alert">
      <span>{error}</span>
      {reintentar && (
        <button type="button" className="boton boton--texto" onClick={reintentar}>
          Reintentar
        </button>
      )}
    </div>
  )
}
