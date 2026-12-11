import type { ReactNode } from 'react'
import { Link, Outlet, useLocation } from 'react-router'
import { useAuth } from '../auth/ContextoAuth'
import { AvisoActualizacion } from './AvisoActualizacion'

const svg = (d: ReactNode) => (
  <svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
    {d}
  </svg>
)

const ICONOS = {
  resumen: svg(<path d="M3 12h4l3-8 4 16 3-8h4" />),
  cuentas: svg(<><rect x="3" y="5" width="18" height="14" rx="2" /><path d="M3 10h18" /></>),
  ingresos: svg(<><path d="M12 19V5M5 12l7-7 7 7" /></>),
  gastos: svg(<><path d="M12 5v14M5 12l7 7 7-7" /></>),
  programados: svg(<><rect x="3" y="4" width="18" height="17" rx="2" /><path d="M3 9h18M8 2v4M16 2v4" /></>),
  presupuestos: svg(<><path d="M21 12a9 9 0 1 1-9-9v9z" /><path d="M14 3.2A9 9 0 0 1 20.8 10H14z" /></>),
  transferencias: svg(<><path d="M4 8h14M14 4l4 4-4 4" /><path d="M20 16H6M10 12l-4 4 4 4" /></>),
  deudas: svg(<><path d="M4 7h16M4 12h10M4 17h6" /></>),
  inversiones: svg(<><path d="M3 17l6-6 4 4 8-8" /><path d="M15 7h6v6" /></>),
}

interface Enlace {
  a: string
  texto: string
  icono: ReactNode
}

/** Módulos disponibles. Los de "proximamente" se muestran deshabilitados en el menú lateral. */
const SECCIONES: { titulo?: string; enlaces: Enlace[]; proximamente?: boolean }[] = [
  {
    enlaces: [
      { a: '/', texto: 'Resumen', icono: ICONOS.resumen },
      { a: '/cuentas', texto: 'Cuentas', icono: ICONOS.cuentas },
      { a: '/ingresos', texto: 'Ingresos', icono: ICONOS.ingresos },
      { a: '/gastos', texto: 'Gastos', icono: ICONOS.gastos },
      { a: '/gastos-programados', texto: 'Gastos programados', icono: ICONOS.programados },
      { a: '/presupuestos', texto: 'Presupuestos', icono: ICONOS.presupuestos },
      { a: '/transferencias', texto: 'Transferencias', icono: ICONOS.transferencias },
      { a: '/deudas', texto: 'Deudas', icono: ICONOS.deudas },
    ],
  },
  {
    titulo: 'Próximamente',
    proximamente: true,
    enlaces: [
      { a: '/inversiones', texto: 'Inversiones', icono: ICONOS.inversiones },
    ],
  },
]

const MOVIL: Enlace[] = [
  { a: '/', texto: 'Resumen', icono: ICONOS.resumen },
  { a: '/cuentas', texto: 'Cuentas', icono: ICONOS.cuentas },
  { a: '/ingresos', texto: 'Ingresos', icono: ICONOS.ingresos },
  { a: '/gastos', texto: 'Gastos', icono: ICONOS.gastos },
  { a: '/gastos-programados', texto: 'Programados', icono: ICONOS.programados },
  { a: '/presupuestos', texto: 'Presupuesto', icono: ICONOS.presupuestos },
  { a: '/transferencias', texto: 'Transferir', icono: ICONOS.transferencias },
  { a: '/deudas', texto: 'Deudas', icono: ICONOS.deudas },
]

/** Cada módulo queda activo en todas sus pantallas (listado, detalle, crear y editar). */
function activo(a: string, ruta: string): boolean {
  if (a === '/') return ruta === '/'
  return ruta === a || ruta.startsWith(a + '/')
}

function iniciales(nombre: string): string {
  return nombre
    .split(/\s+/)
    .filter(Boolean)
    .slice(0, 2)
    .map((p) => p[0]!.toUpperCase())
    .join('')
}

export function Plantilla() {
  const { usuario, salir } = useAuth()
  const ruta = useLocation().pathname
  const props = (a: string) => ({
    to: a,
    className: activo(a, ruta) ? 'active' : undefined,
    'aria-current': activo(a, ruta) ? ('page' as const) : undefined,
  })

  return (
    <div className="app">
      <aside className="lateral" aria-label="Menú principal">
        <span className="marca">
          <img src="/icono.svg" alt="" width={30} height={30} />
          Finanzas
        </span>
        <nav className="lateral__nav">
          {SECCIONES.map((s, i) => (
            <div key={i} className="lateral__seccion">
              {s.titulo && <p className="lateral__titulo">{s.titulo}</p>}
              {s.enlaces.map((e) =>
                s.proximamente ? (
                  <span key={e.a} className="lateral__enlace lateral__enlace--off" aria-disabled="true" title="Próximamente">
                    {e.icono}
                    {e.texto}
                  </span>
                ) : (
                  <Link key={e.a} {...props(e.a)} className={`lateral__enlace${activo(e.a, ruta) ? ' active' : ''}`}>
                    {e.icono}
                    {e.texto}
                  </Link>
                ),
              )}
            </div>
          ))}
        </nav>
        <div className="lateral__usuario">
          {usuario && (
            <>
              <span className="avatar" aria-hidden="true">
                {iniciales(usuario.nombre)}
              </span>
              <span className="lateral__datos">
                <strong>{usuario.nombre}</strong>
                <small>{usuario.email}</small>
              </span>
            </>
          )}
          <button type="button" className="boton boton--texto" onClick={salir}>
            Salir
          </button>
        </div>
      </aside>

      <header className="barra">
        <span className="marca">
          <img src="/icono.svg" alt="" width={28} height={28} />
          Finanzas
        </span>
        <button type="button" className="boton boton--texto" onClick={salir}>
          Salir
        </button>
      </header>

      <main className="contenido">
        <Outlet />
      </main>

      <nav className="nav-movil" aria-label="Principal">
        {MOVIL.map((e) => (
          <Link key={e.a} {...props(e.a)}>
            {e.icono}
            {e.texto}
          </Link>
        ))}
      </nav>
      <AvisoActualizacion />
    </div>
  )
}
