import type { ReactNode } from 'react'

interface Props {
  etiqueta: string
  id: string
  error?: string
  ayuda?: string
  children: ReactNode
}

/** Etiqueta + control + mensaje de error/ayuda, accesible. */
export function Campo({ etiqueta, id, error, ayuda, children }: Props) {
  return (
    <div className={`campo${error ? ' campo--error' : ''}`}>
      <label htmlFor={id}>{etiqueta}</label>
      {children}
      {error ? (
        <small id={`${id}-error`} className="campo__error">
          {error}
        </small>
      ) : (
        ayuda && <small className="campo__ayuda">{ayuda}</small>
      )}
    </div>
  )
}
