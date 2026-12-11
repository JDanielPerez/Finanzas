import { api } from './cliente'
import type {
  Abono,
  Categoria,
  Deuda,
  Presupuesto,
  ResultadoCopia,
  SeguimientoPresupuestos,
  SolicitudPresupuesto,
  PlanDePago,
  RespuestaAbono,
  SolicitudAbono,
  SolicitudDeuda,
  Cuenta,
  FiltroGastos,
  FiltroIngresos,
  FiltroTransferencias,
  Gasto,
  SolicitudTransferencia,
  Transferencia,
  GastoProgramado,
  RespuestaPago,
  SolicitudGastoProgramado,
  SolicitudPago,
  SolicitudGasto,
  TotalesGastos,
  Ingreso,
  SolicitudIngreso,
  TipoCategoria,
  TotalesIngresos,
  ResumenCuentas,
  RespuestaToken,
  SolicitudCuenta,
  SolicitudRegistro,
  TipoCuenta,
  Usuario,
} from './tipos'

export const auth = {
  login: (email: string, clave: string) =>
    api<RespuestaToken>('/api/auth/login', { metodo: 'POST', cuerpo: { email, clave } }),
  registro: (datos: SolicitudRegistro) =>
    api<RespuestaToken>('/api/auth/registro', { metodo: 'POST', cuerpo: datos }),
  yo: () => api<Usuario>('/api/usuarios/yo'),
}

export const cuentas = {
  listar: (tipo?: TipoCuenta) => api<Cuenta[]>(`/api/cuentas${tipo ? `?tipo=${tipo}` : ''}`),
  resumen: () => api<ResumenCuentas[]>('/api/cuentas/resumen'),
  obtener: (id: number) => api<Cuenta>(`/api/cuentas/${id}`),
  crear: (datos: SolicitudCuenta) => api<Cuenta>('/api/cuentas', { metodo: 'POST', cuerpo: datos }),
  actualizar: (id: number, datos: SolicitudCuenta) =>
    api<Cuenta>(`/api/cuentas/${id}`, { metodo: 'PUT', cuerpo: datos }),
  eliminar: (id: number) => api<void>(`/api/cuentas/${id}`, { metodo: 'DELETE' }),
}

export const categorias = {
  listar: (tipo?: TipoCategoria) => api<Categoria[]>(`/api/categorias${tipo ? `?tipo=${tipo}` : ''}`),
  crear: (nombre: string, tipo: TipoCategoria) =>
    api<Categoria>('/api/categorias', { metodo: 'POST', cuerpo: { nombre, tipo } }),
}

function consulta(f: FiltroIngresos | FiltroGastos | FiltroTransferencias): string {
  const p = new URLSearchParams()
  if (f.mes) p.set('mes', f.mes)
  if ('categoriaId' in f && f.categoriaId) p.set('categoriaId', String(f.categoriaId))
  if (f.cuentaId) p.set('cuentaId', String(f.cuentaId))
  const q = p.toString()
  return q ? `?${q}` : ''
}

export const ingresos = {
  listar: (filtro: FiltroIngresos = {}) => api<Ingreso[]>(`/api/ingresos${consulta(filtro)}`),
  totales: (filtro: FiltroIngresos = {}) => api<TotalesIngresos[]>(`/api/ingresos/totales${consulta(filtro)}`),
  obtener: (id: number) => api<Ingreso>(`/api/ingresos/${id}`),
  crear: (datos: SolicitudIngreso) => api<Ingreso>('/api/ingresos', { metodo: 'POST', cuerpo: datos }),
  actualizar: (id: number, datos: SolicitudIngreso) =>
    api<Ingreso>(`/api/ingresos/${id}`, { metodo: 'PUT', cuerpo: datos }),
  eliminar: (id: number) => api<void>(`/api/ingresos/${id}`, { metodo: 'DELETE' }),
}

export const gastos = {
  listar: (filtro: FiltroGastos = {}) => api<Gasto[]>(`/api/gastos${consulta(filtro)}`),
  totales: (filtro: FiltroGastos = {}) => api<TotalesGastos[]>(`/api/gastos/totales${consulta(filtro)}`),
  obtener: (id: number) => api<Gasto>(`/api/gastos/${id}`),
  crear: (datos: SolicitudGasto) => api<Gasto>('/api/gastos', { metodo: 'POST', cuerpo: datos }),
  actualizar: (id: number, datos: SolicitudGasto) =>
    api<Gasto>(`/api/gastos/${id}`, { metodo: 'PUT', cuerpo: datos }),
  eliminar: (id: number) => api<void>(`/api/gastos/${id}`, { metodo: 'DELETE' }),
}

export const gastosProgramados = {
  listar: () => api<GastoProgramado[]>('/api/gastos-programados'),
  /** Pendientes hasta dentro de `dias` días, incluidos los vencidos. */
  proximos: (dias = 30) => api<GastoProgramado[]>(`/api/gastos-programados/proximos?dias=${dias}`),
  obtener: (id: number) => api<GastoProgramado>(`/api/gastos-programados/${id}`),
  pagos: (id: number) => api<Gasto[]>(`/api/gastos-programados/${id}/pagos`),
  crear: (datos: SolicitudGastoProgramado) =>
    api<GastoProgramado>('/api/gastos-programados', { metodo: 'POST', cuerpo: datos }),
  actualizar: (id: number, datos: SolicitudGastoProgramado) =>
    api<GastoProgramado>(`/api/gastos-programados/${id}`, { metodo: 'PUT', cuerpo: datos }),
  eliminar: (id: number) => api<void>(`/api/gastos-programados/${id}`, { metodo: 'DELETE' }),
  pagar: (id: number, datos: SolicitudPago) =>
    api<RespuestaPago>(`/api/gastos-programados/${id}/pagos`, { metodo: 'POST', cuerpo: datos }),
  omitir: (id: number) => api<GastoProgramado>(`/api/gastos-programados/${id}/omitir`, { metodo: 'POST' }),
}

export const transferencias = {
  listar: (filtro: FiltroTransferencias = {}) => api<Transferencia[]>(`/api/transferencias${consulta(filtro)}`),
  obtener: (id: number) => api<Transferencia>(`/api/transferencias/${id}`),
  crear: (datos: SolicitudTransferencia) =>
    api<Transferencia>('/api/transferencias', { metodo: 'POST', cuerpo: datos }),
  actualizar: (id: number, datos: SolicitudTransferencia) =>
    api<Transferencia>(`/api/transferencias/${id}`, { metodo: 'PUT', cuerpo: datos }),
  eliminar: (id: number) => api<void>(`/api/transferencias/${id}`, { metodo: 'DELETE' }),
}

export const deudas = {
  listar: () => api<Deuda[]>('/api/deudas'),
  obtener: (id: number) => api<Deuda>(`/api/deudas/${id}`),
  crear: (datos: SolicitudDeuda) => api<Deuda>('/api/deudas', { metodo: 'POST', cuerpo: datos }),
  actualizar: (id: number, datos: SolicitudDeuda) =>
    api<Deuda>(`/api/deudas/${id}`, { metodo: 'PUT', cuerpo: datos }),
  eliminar: (id: number) => api<void>(`/api/deudas/${id}`, { metodo: 'DELETE' }),
  abonos: (id: number) => api<Abono[]>(`/api/deudas/${id}/abonos`),
  pagar: (id: number, datos: SolicitudAbono) =>
    api<RespuestaAbono>(`/api/deudas/${id}/abonos`, { metodo: 'POST', cuerpo: datos }),
  deshacerPago: (id: number, abonoId: number) =>
    api<Deuda>(`/api/deudas/${id}/abonos/${abonoId}`, { metodo: 'DELETE' }),
  /** pagoMensual vacío = la suma de los pagos mínimos. */
  plan: (pagoMensual: number | null, incluirTarjetas: boolean) => {
    const p = new URLSearchParams({ incluirTarjetas: String(incluirTarjetas) })
    if (pagoMensual !== null) p.set('pagoMensual', String(pagoMensual))
    return api<PlanDePago>(`/api/deudas/plan?${p}`)
  },
}

export const presupuestos = {
  /** Seguimiento del mes (AAAA-MM); sin mes, el actual. */
  seguimiento: (mes?: string) => api<SeguimientoPresupuestos>(`/api/presupuestos${mes ? `?mes=${mes}` : ''}`),
  obtener: (id: number) => api<Presupuesto>(`/api/presupuestos/${id}`),
  crear: (datos: SolicitudPresupuesto) => api<Presupuesto>('/api/presupuestos', { metodo: 'POST', cuerpo: datos }),
  actualizar: (id: number, datos: SolicitudPresupuesto) =>
    api<Presupuesto>(`/api/presupuestos/${id}`, { metodo: 'PUT', cuerpo: datos }),
  eliminar: (id: number) => api<void>(`/api/presupuestos/${id}`, { metodo: 'DELETE' }),
  copiar: (desde: string, hacia: string) =>
    api<ResultadoCopia>('/api/presupuestos/copiar', { metodo: 'POST', cuerpo: { desde, hacia } }),
}
