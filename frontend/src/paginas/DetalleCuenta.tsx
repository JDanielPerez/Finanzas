import { useState, type ReactNode } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { ErrorApi } from '../api/cliente'
import { cuentas } from '../api/servicios'
import { NOMBRE_TIPO } from '../api/tipos'
import { Cargando, MensajeError } from '../componentes/Estados'
import { HistorialCuenta } from '../componentes/HistorialCuenta'
import { dinero, diasHasta, fecha, numero, porcentaje, textoDias } from '../util/formato'
import { useCarga } from '../util/useCarga'

function Dato({ etiqueta, children, destacado }: { etiqueta: string; children: ReactNode; destacado?: boolean }) {
  return (
    <div className={`dato${destacado ? ' dato--destacado' : ''}`}>
      <dt>{etiqueta}</dt>
      <dd>{children}</dd>
    </div>
  )
}

export function DetalleCuenta() {
  const id = Number(useParams().id)
  const navegar = useNavigate()
  const { datos: c, error, cargando, recargar } = useCarga(() => cuentas.obtener(id), [id])
  const [eliminando, setEliminando] = useState(false)
  const [errorEliminar, setErrorEliminar] = useState<string | null>(null)

  if (cargando && !c) return <Cargando />
  if (error) return <MensajeError error={error} reintentar={recargar} />
  if (!c) return null

  async function eliminar() {
    if (!window.confirm(`¿Eliminar la cuenta «${c!.nombre}»? Esta acción no se puede deshacer.`)) return
    setEliminando(true)
    try {
      await cuentas.eliminar(id)
      navegar('/cuentas', { replace: true })
    } catch (e) {
      setErrorEliminar(e instanceof ErrorApi ? e.message : 'Error inesperado')
      setEliminando(false)
    }
  }

  const m = c.moneda
  const esTarjeta = c.tipo === 'TARJETA_CREDITO'
  const esCdt = c.tipo === 'CDT'
  const deudaTotal = c.saldo + (c.deudaUsdEnPesos ?? 0)
  const usoCupo = esTarjeta && c.cupo ? Math.min(100, Math.round((deudaTotal / c.cupo) * 100)) : 0

  return (
    <>
      <p className="migas">
        <Link to="/cuentas">← Cuentas</Link>
      </p>
      <div className="encabezado">
        <div>
          <span className={`insignia insignia--${c.tipo.toLowerCase()}`}>{NOMBRE_TIPO[c.tipo]}</span>
          <h1>
            {c.nombre}
            {c.ultimosDigitos && <span className="tenue"> ···{c.ultimosDigitos}</span>}
          </h1>
          {c.entidad && <p className="tenue">{c.entidad}</p>}
          {!c.activa && <p className="alerta">Cuenta inactiva: no suma en el resumen.</p>}
        </div>
        <div className="acciones">
          {c.activa && (
            <Link
              to={esTarjeta ? `/transferencias/nueva?destino=c-${c.id}` : `/transferencias/nueva?origen=${c.id}`}
              className="boton boton--primario"
            >
              {esTarjeta ? 'Pagar tarjeta' : 'Transferir'}
            </Link>
          )}
          <Link to={`/cuentas/${c.id}/editar`} className="boton">
            Editar
          </Link>
          <button type="button" className="boton boton--peligro" onClick={eliminar} disabled={eliminando}>
            {eliminando ? 'Eliminando…' : 'Eliminar'}
          </button>
        </div>
      </div>
      {errorEliminar && <MensajeError error={errorEliminar} />}

      <div className="rejilla-2">
      <section className="tarjeta">
        <dl className="datos">
          <Dato etiqueta={esTarjeta ? `Deuda en ${m}` : esCdt ? 'Monto invertido' : 'Saldo'} destacado>
            <span className={esTarjeta ? 'negativo' : ''}>{dinero(c.saldo, m)}</span>
          </Dato>
          {c.deudaUsd !== undefined && (
            <Dato etiqueta="Deuda en USD" destacado>
              <span className="negativo">{dinero(c.deudaUsd, 'USD')}</span>
            </Dato>
          )}
          {c.tasaEa !== undefined && <Dato etiqueta="Tasa">{porcentaje(c.tasaEa)}</Dato>}
          <Dato etiqueta="Moneda">{m}</Dato>
        </dl>
      </section>

      {esTarjeta && (
        <section className="tarjeta">
          <h2>Tarjeta de crédito</h2>
          <div className="barra-uso" aria-label={`Uso del cupo: ${usoCupo} %`}>
            <div className="barra-uso__relleno" style={{ width: `${usoCupo}%` }} data-alto={usoCupo >= 70 || undefined} />
          </div>
          <p className="tenue">Usas el {usoCupo} % del cupo</p>
          {c.deudaUsd !== undefined && c.deudaUsdEnPesos === undefined && (
            <p className="alerta">No se pudo obtener la TRM: el disponible no descuenta la deuda en dólares.</p>
          )}
          <dl className="datos">
            <Dato etiqueta="Disponible" destacado>
              {dinero(c.disponible, m)}
            </Dato>
            <Dato etiqueta="Cupo total">{dinero(c.cupo, m)}</Dato>
            {c.deudaUsdEnPesos !== undefined && (
              <Dato etiqueta="Deuda en USD convertida">
                {dinero(c.deudaUsdEnPesos, m)}{' '}
                <span className="tenue">
                  (TRM {numero(c.trm)} del {fecha(c.fechaTrm)})
                </span>
              </Dato>
            )}
            <Dato etiqueta="Próximo corte">
              {fecha(c.proximoCorte)} <span className="tenue">({textoDias(diasHasta(c.proximoCorte))})</span>
            </Dato>
            <Dato etiqueta="Próximo pago">
              {fecha(c.proximoPago)} <span className="tenue">({textoDias(diasHasta(c.proximoPago))})</span>
            </Dato>
            <Dato etiqueta="Día de corte">{c.diaCorte}</Dato>
            <Dato etiqueta="Día de pago">{c.diaPago}</Dato>
          </dl>
        </section>
      )}

      {esCdt && (
        <section className="tarjeta">
          <h2>CDT</h2>
          <dl className="datos">
            <Dato etiqueta="Valor al vencimiento" destacado>
              {dinero(c.valorAlVencimiento, m)}
            </Dato>
            <Dato etiqueta="Intereses estimados">{dinero(c.interesEstimado, m)}</Dato>
            <Dato etiqueta="Apertura">{fecha(c.fechaApertura)}</Dato>
            <Dato etiqueta="Vencimiento">{fecha(c.fechaVencimiento)}</Dato>
            <Dato etiqueta="Plazo">{c.plazoDias} días</Dato>
            <Dato etiqueta="Faltan">{c.diasParaVencer === 0 ? 'Vencido' : `${c.diasParaVencer} días`}</Dato>
          </dl>
          <p className="nota">Intereses con interés compuesto sobre la tasa E.A., antes de retención en la fuente.</p>
        </section>
      )}
      </div>

      <HistorialCuenta cuenta={c} />
    </>
  )
}
