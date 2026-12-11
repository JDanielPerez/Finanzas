import { Link, useSearchParams } from 'react-router'
import { cuentas } from '../api/servicios'
import { NOMBRE_TIPO, TIPOS_CUENTA, type TipoCuenta } from '../api/tipos'
import { Cargando, MensajeError } from '../componentes/Estados'
import { FilaCuenta } from '../componentes/FilaCuenta'
import { useCarga } from '../util/useCarga'

export function ListaCuentas() {
  const [parametros, setParametros] = useSearchParams()
  const tipoParam = parametros.get('tipo')
  const tipo = TIPOS_CUENTA.includes(tipoParam as TipoCuenta) ? (tipoParam as TipoCuenta) : undefined
  const { datos, error, cargando, recargar } = useCarga(() => cuentas.listar(tipo), [tipo])

  const elegir = (t?: TipoCuenta) => setParametros(t ? { tipo: t } : {}, { replace: true })

  return (
    <>
      <div className="encabezado">
        <h1>Cuentas</h1>
        <Link to={tipo ? `/cuentas/nueva?tipo=${tipo}` : '/cuentas/nueva'} className="boton boton--primario">
          + Nueva cuenta
        </Link>
      </div>

      <div className="filtros" role="group" aria-label="Filtrar por tipo">
        <button type="button" className={`chip${!tipo ? ' chip--activo' : ''}`} onClick={() => elegir()}>
          Todas
        </button>
        {TIPOS_CUENTA.map((t) => (
          <button
            key={t}
            type="button"
            className={`chip${tipo === t ? ' chip--activo' : ''}`}
            aria-pressed={tipo === t}
            onClick={() => elegir(t)}
          >
            {NOMBRE_TIPO[t]}
          </button>
        ))}
      </div>

      {error && <MensajeError error={error} reintentar={recargar} />}
      {cargando && !datos && <Cargando />}
      {datos && datos.length === 0 && (
        <p className="tarjeta vacio">
          {tipo ? `No tienes cuentas de tipo ${NOMBRE_TIPO[tipo]}.` : 'Aún no tienes cuentas registradas.'}
        </p>
      )}
      {datos && datos.length > 0 && (
        <div className="tarjeta tabla-contenedor">
          <table className="tabla">
            <thead>
              <tr>
                <th scope="col">Tipo de producto</th>
                <th scope="col">Nombre</th>
                <th scope="col">Entidad</th>
                <th scope="col" className="tabla__numero">Últimos 4 dígitos</th>
                <th scope="col" className="tabla__numero">Saldo actual</th>
              </tr>
            </thead>
            <tbody>
              {datos.map((c) => (
                <FilaCuenta key={c.id} cuenta={c} />
              ))}
            </tbody>
          </table>
        </div>
      )}
    </>
  )
}
