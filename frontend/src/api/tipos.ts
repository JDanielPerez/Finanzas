// Tipos que reflejan los DTO del backend (paquete com.GestionDinero.finanzas).

export type TipoCuenta = 'AHORROS' | 'TARJETA_CREDITO' | 'CDT' | 'FIDUCUENTA' | 'BROKER'

export const TIPOS_CUENTA: TipoCuenta[] = ['AHORROS', 'TARJETA_CREDITO', 'CDT', 'FIDUCUENTA', 'BROKER']

export const NOMBRE_TIPO: Record<TipoCuenta, string> = {
  AHORROS: 'Ahorros',
  TARJETA_CREDITO: 'Tarjeta de crédito',
  CDT: 'CDT',
  FIDUCUENTA: 'Fiducuenta',
  BROKER: 'Broker',
}

/** RespuestaToken */
export interface RespuestaToken {
  token: string
  tipo: string
  expiraEn: string
}

/** SolicitudRegistro */
export interface SolicitudRegistro {
  email: string
  nombre: string
  clave: string
}

/** UsuarioRespuesta */
export interface Usuario {
  id: number
  email: string
  nombre: string
  rol: string
}

/** CuentaRespuesta: los campos que no aplican al tipo no vienen. */
export interface Cuenta {
  id: number
  tipo: TipoCuenta
  nombre: string
  entidad?: string
  ultimosDigitos?: string
  moneda: string
  saldo: number
  tasaEa?: number
  activa: boolean
  // Tarjeta de crédito: saldo es la deuda en la moneda de la tarjeta (pesos)
  deudaUsd?: number
  /** deudaUsd × trm; solo viene si hay deuda en dólares y TRM disponible. */
  deudaUsdEnPesos?: number
  trm?: number
  fechaTrm?: string
  cupo?: number
  diaCorte?: number
  diaPago?: number
  disponible?: number
  proximoCorte?: string
  proximoPago?: string
  // CDT
  fechaApertura?: string
  fechaVencimiento?: string
  plazoDias?: number
  diasParaVencer?: number
  interesEstimado?: number
  valorAlVencimiento?: number
}

/** SolicitudCuenta: los campos que no aplican al tipo deben ir en null. */
export interface SolicitudCuenta {
  tipo: TipoCuenta
  nombre: string
  entidad: string | null
  ultimosDigitos: string | null
  moneda: string
  saldo: number
  deudaUsd: number | null
  tasaEa: number | null
  cupo: number | null
  diaCorte: number | null
  diaPago: number | null
  fechaApertura: string | null
  fechaVencimiento: string | null
  activa: boolean
}

/** ResumenCuentas */
export interface ResumenCuentas {
  moneda: string
  activos: number
  pasivos: number
  neto: number
}

// ---- Categorías ----

export type TipoCategoria = 'INGRESO' | 'GASTO'

/** CategoriaRespuesta */
export interface Categoria {
  id: number
  nombre: string
  tipo: TipoCategoria
  activa: boolean
}

// ---- Ingresos ----

/** Tipos de cuenta que pueden recibir un ingreso (ServicioIngresos.CUENTAS_DESTINO). */
export const CUENTAS_DESTINO_INGRESO: TipoCuenta[] = ['AHORROS', 'FIDUCUENTA', 'BROKER']

/** IngresoRespuesta: la moneda es la de la cuenta destino. */
export interface Ingreso {
  id: number
  fecha: string
  monto: number
  moneda: string
  descripcion?: string | null
  categoriaId: number
  categoriaNombre: string
  cuentaId: number
  cuentaNombre: string
  afectaSaldo: boolean
}

/** SolicitudIngreso */
export interface SolicitudIngreso {
  fecha: string
  monto: number
  descripcion: string | null
  categoriaId: number
  cuentaId: number
  afectaSaldo: boolean
}

/** Filtros de /api/ingresos y /api/ingresos/totales; mes en formato AAAA-MM. */
export interface FiltroIngresos {
  mes?: string
  categoriaId?: number
  cuentaId?: number
}

/** TotalesIngresos: uno por moneda. */
export interface TotalesIngresos {
  moneda: string
  total: number
  cantidad: number
  porCategoria: { categoriaId: number; categoriaNombre: string; total: number; cantidad: number }[]
}

// ---- Gastos ----

/** Tipos de cuenta con que se puede pagar un gasto (ServicioGastos.CUENTAS_ORIGEN). */
export const CUENTAS_ORIGEN_GASTO: TipoCuenta[] = ['AHORROS', 'TARJETA_CREDITO', 'FIDUCUENTA']

/**
 * GastoRespuesta. La moneda es la del gasto: la de la cuenta o, en una tarjeta en pesos, también USD
 * (en ese caso el gasto suma a la deuda en dólares de la tarjeta).
 */
export interface Gasto {
  id: number
  fecha: string
  monto: number
  moneda: string
  descripcion?: string | null
  categoriaId: number
  categoriaNombre: string
  cuentaId: number
  cuentaNombre: string
  cuentaTipo: TipoCuenta
  afectaSaldo: boolean
  /** Si el gasto salió de "registrar pago" de un gasto programado. */
  gastoProgramadoId?: number | null
  /** Si el gasto es el pago de una deuda: solo se corrige deshaciendo el pago en Deudas. */
  deudaId?: number | null
}

/** SolicitudGasto: moneda null = la de la cuenta. */
export interface SolicitudGasto {
  fecha: string
  monto: number
  moneda: string | null
  descripcion: string | null
  categoriaId: number
  cuentaId: number
  afectaSaldo: boolean
}

/** Filtros de /api/gastos y /api/gastos/totales (iguales a los de ingresos). */
export type FiltroGastos = FiltroIngresos

/** TotalesGastos: uno por moneda del gasto. */
export type TotalesGastos = TotalesIngresos

// ---- Gastos programados ----

export type Frecuencia = 'SEMANAL' | 'MENSUAL' | 'BIMESTRAL' | 'TRIMESTRAL' | 'SEMESTRAL' | 'ANUAL'

export const FRECUENCIAS: Frecuencia[] = ['MENSUAL', 'SEMANAL', 'BIMESTRAL', 'TRIMESTRAL', 'SEMESTRAL', 'ANUAL']

export const NOMBRE_FRECUENCIA: Record<Frecuencia, string> = {
  SEMANAL: 'Semanal',
  MENSUAL: 'Mensual',
  BIMESTRAL: 'Bimestral',
  TRIMESTRAL: 'Trimestral',
  SEMESTRAL: 'Semestral',
  ANUAL: 'Anual',
}

/** Estado calculado por el backend: VENCIDO (fecha pasada), PROXIMO (≤ 7 días), AL_DIA, TERMINADO, INACTIVO. */
export type EstadoProgramado = 'VENCIDO' | 'PROXIMO' | 'AL_DIA' | 'TERMINADO' | 'INACTIVO'

/** GastoProgramadoRespuesta */
export interface GastoProgramado {
  id: number
  nombre: string
  monto: number
  moneda: string
  montoEstimado: boolean
  categoriaId: number
  categoriaNombre: string
  cuentaId: number
  cuentaNombre: string
  cuentaTipo: TipoCuenta
  frecuencia: Frecuencia
  diaPago: number
  /** null = ya no quedan pagos (se pasó de la fecha fin). */
  proximaFecha: string | null
  fechaFin: string | null
  activo: boolean
  estado: EstadoProgramado
  /** Días hasta la próxima fecha (negativo si está vencido). */
  diasParaPago: number | null
  equivalenteMensual: number
}

/** SolicitudGastoProgramado: moneda null = la de la cuenta. */
export interface SolicitudGastoProgramado {
  nombre: string
  monto: number
  moneda: string | null
  montoEstimado: boolean
  categoriaId: number
  cuentaId: number
  frecuencia: Frecuencia
  proximaFecha: string | null
  fechaFin: string | null
  activo: boolean
}

/** SolicitudPago: lo que no venga se toma del gasto programado. */
export interface SolicitudPago {
  fecha: string
  monto: number
  moneda: string | null
  cuentaId: number
  descripcion: string | null
  afectaSaldo: boolean
}

/** RespuestaPago */
export interface RespuestaPago {
  gasto: Gasto
  programado: GastoProgramado
}

// ---- Deudas ----

export type TipoDeuda = 'LIBRE_INVERSION' | 'HIPOTECARIO' | 'VEHICULO' | 'LIBRANZA' | 'EDUCATIVO' | 'PERSONAL' | 'OTRO'

export const TIPOS_DEUDA: TipoDeuda[] = ['LIBRE_INVERSION', 'HIPOTECARIO', 'VEHICULO', 'LIBRANZA', 'EDUCATIVO', 'PERSONAL', 'OTRO']

export const NOMBRE_TIPO_DEUDA: Record<TipoDeuda, string> = {
  LIBRE_INVERSION: 'Libre inversión',
  HIPOTECARIO: 'Hipotecario',
  VEHICULO: 'Vehículo',
  LIBRANZA: 'Libranza',
  EDUCATIVO: 'Educativo',
  PERSONAL: 'Préstamo personal',
  OTRO: 'Otro',
}

/** Estado calculado: VENCIDA, PROXIMA (≤ 7 días), AL_DIA, SIN_FECHA (sin cuota o fecha), SALDADA. */
export type EstadoDeuda = 'VENCIDA' | 'PROXIMA' | 'AL_DIA' | 'SIN_FECHA' | 'SALDADA'

/** DeudaRespuesta. Los valores proyectados son estimados con cuota fija. */
export interface Deuda {
  id: number
  tipo: TipoDeuda
  nombre: string
  acreedor: string | null
  moneda: string
  montoInicial: number | null
  /** Capital que se debe hoy. */
  saldo: number
  tasaEa: number
  /** Tasa mes vencido equivalente, en %. */
  tasaMensual: number
  cuota: number | null
  cargosMensuales: number | null
  diaPago: number | null
  proximaCuota: string | null
  fechaInicio: string | null
  plazoMeses: number | null
  cuentaId: number | null
  cuentaNombre: string | null
  categoriaId: number | null
  categoriaNombre: string | null
  notas: string | null
  estado: EstadoDeuda
  diasParaPago: number | null
  /** Intereses de la próxima cuota (saldo × tasa mensual). */
  interesMes: number
  capitalMes: number | null
  cuotasRestantes: number | null
  fechaFinEstimada: string | null
  interesesRestantes: number | null
  /** La cuota no alcanza a cubrir los intereses: la deuda nunca se termina. */
  cuotaInsuficiente: boolean
  totalPagado: number
  /** % del monto inicial ya pagado. */
  progreso: number | null
}

/** SolicitudDeuda: los opcionales van en null. */
export interface SolicitudDeuda {
  tipo: TipoDeuda
  nombre: string
  acreedor: string | null
  moneda: string
  montoInicial: number | null
  saldo: number
  tasaEa: number
  cuota: number | null
  cargosMensuales: number | null
  proximaCuota: string | null
  fechaInicio: string | null
  plazoMeses: number | null
  cuentaId: number | null
  categoriaId: number | null
  notas: string | null
}

export type TipoAbono = 'CUOTA' | 'ABONO_CAPITAL'

/** AbonoRespuesta: un pago a una deuda. */
export interface Abono {
  id: number
  deudaId: number
  fecha: string
  tipo: TipoAbono
  monto: number
  capital: number
  intereses: number
  cargos: number
  saldoAnterior: number
  saldoDespues: number
  gastoId: number | null
  /** Si el pago se hizo con una transferencia: se corrige desde Transferencias. */
  transferenciaId: number | null
}

/**
 * SolicitudAbono. capital/intereses/cargos: los tres (del extracto) o ninguno (se calculan).
 * cuentaId null = no se descuenta de ninguna cuenta (no se crea gasto).
 */
export interface SolicitudAbono {
  fecha: string
  tipo: TipoAbono
  monto: number
  capital: number | null
  intereses: number | null
  cargos: number | null
  cuentaId: number | null
  categoriaId: number | null
  afectaSaldo: boolean
  descripcion: string | null
  reducir: 'PLAZO' | 'CUOTA' | null
}

export interface RespuestaAbono {
  abono: Abono
  deuda: Deuda
}

export type Estrategia = 'AVALANCHA' | 'BOLA_DE_NIEVE' | 'SOLO_MINIMOS'

export const NOMBRE_ESTRATEGIA: Record<Estrategia, string> = {
  AVALANCHA: 'Avalancha',
  BOLA_DE_NIEVE: 'Bola de nieve',
  SOLO_MINIMOS: 'Solo los mínimos',
}

/** PlanDePago (todo en pesos). */
export interface PlanDePago {
  moneda: string
  pagoMensual: number
  pagoMinimo: number
  saldoTotal: number
  trm: number | null
  recomendada: Estrategia | null
  deudas: {
    origen: 'DEUDA' | 'TARJETA'
    id: number
    nombre: string
    saldo: number
    tasaEa: number
    minimo: number
    minimoEstimado: boolean
  }[]
  estrategias: ResultadoPlan[]
  avisos: string[]
}

export interface ResultadoPlan {
  estrategia: Estrategia
  /** null = con ese pago alguna deuda no se termina. */
  meses: number | null
  /** AAAA-MM */
  fechaLibre: string | null
  totalIntereses: number
  totalPagado: number
  orden: { origen: 'DEUDA' | 'TARJETA'; id: number; nombre: string; mes: number | null; fecha: string | null; intereses: number }[]
  cronograma: { numero: number; mes: string; pago: number; intereses: number; saldo: number; enfoque: string | null; saldadas: string[] }[]
}

// ---- Transferencias ----

/**
 * TransferenciaRespuesta. monto sale de la cuenta origen en su moneda; montoDestino llega en monedaDestino.
 * Si el destino era una deuda que se eliminó, cuentaDestinoId y deudaId vienen en null.
 */
export interface Transferencia {
  id: number
  fecha: string
  cuentaOrigenId: number
  cuentaOrigenNombre: string
  cuentaOrigenTipo: TipoCuenta
  monto: number
  moneda: string
  cuentaDestinoId: number | null
  cuentaDestinoNombre: string | null
  cuentaDestinoTipo: TipoCuenta | null
  deudaId: number | null
  deudaNombre: string | null
  montoDestino: number
  monedaDestino: string
  /** Pesos por dólar si se cambió entre COP y USD. */
  trm: number | null
  tipoAbono: TipoAbono | null
  descripcion: string | null
}

/**
 * SolicitudTransferencia. Destino: cuentaDestinoId o deudaId. montoDestino solo si la moneda destino
 * es distinta a la de la cuenta origen. tipoAbono solo con deuda.
 */
export interface SolicitudTransferencia {
  fecha: string
  cuentaOrigenId: number
  monto: number
  cuentaDestinoId: number | null
  deudaId: number | null
  monedaDestino: string | null
  montoDestino: number | null
  tipoAbono: TipoAbono | null
  descripcion: string | null
}

/** Filtros de /api/transferencias: cuentaId busca en origen o destino. */
export interface FiltroTransferencias {
  mes?: string
  cuentaId?: number
}

// ---- Presupuestos ----

/** BIEN: menos del 80 % usado. CERCA: del 80 % al 100 %. EXCEDIDO: se gastó más del presupuesto. */
export type EstadoPresupuesto = 'BIEN' | 'CERCA' | 'EXCEDIDO'

/**
 * PresupuestoRespuesta. gastado está en la moneda del presupuesto (los gastos en la otra moneda se
 * convierten con la TRM); restante es negativo si se pasó. Las transferencias no cuentan.
 */
export interface Presupuesto {
  id: number
  categoriaId: number
  categoriaNombre: string
  categoriaActiva: boolean
  /** AAAA-MM */
  mes: string
  monto: number
  moneda: string
  gastado: number
  restante: number
  porcentaje: number
  estado: EstadoPresupuesto
  cantidadGastos: number
  incluyeConversion: boolean
  /** Gastos en otra moneda que no se sumaron porque no hay TRM. */
  gastosSinConvertir: number
}

/** SolicitudPresupuesto: moneda null = COP. */
export interface SolicitudPresupuesto {
  categoriaId: number
  mes: string
  monto: number
  moneda: string | null
}

/** SeguimientoPresupuestos: los presupuestos de un mes con sus totales y los gastos sin presupuesto. */
export interface SeguimientoPresupuestos {
  mes: string
  /** % del mes transcurrido (100 en meses pasados, 0 en futuros). */
  avanceMes: number
  /** Pesos por dólar usados para convertir; null si no hizo falta o no hay. */
  trm: number | null
  presupuestos: Presupuesto[]
  totales: { moneda: string; presupuestado: number; gastado: number; restante: number; porcentaje: number }[]
  sinPresupuesto: { categoriaId: number; categoriaNombre: string; moneda: string; gastado: number; cantidad: number }[]
}

export interface ResultadoCopia {
  copiados: number
  omitidos: number
}
