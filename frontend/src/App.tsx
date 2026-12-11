import { Navigate, Route, Routes } from 'react-router'
import { Plantilla } from './componentes/Plantilla'
import { RutaPrivada, RutaPublica } from './componentes/Rutas'
import { DetalleCuenta } from './paginas/DetalleCuenta'
import { FormularioDeuda } from './paginas/FormularioDeuda'
import { ListaDeudas } from './paginas/ListaDeudas'
import { PagarDeuda } from './paginas/PagarDeuda'
import { PlanPagoDeudas } from './paginas/PlanPagoDeudas'
import { FormularioPresupuesto } from './paginas/FormularioPresupuesto'
import { ListaPresupuestos } from './paginas/ListaPresupuestos'
import { FormularioCuenta } from './paginas/FormularioCuenta'
import { FormularioGasto } from './paginas/FormularioGasto'
import { FormularioGastoProgramado } from './paginas/FormularioGastoProgramado'
import { FormularioIngreso } from './paginas/FormularioIngreso'
import { Ingresar } from './paginas/Ingresar'
import { ListaCuentas } from './paginas/ListaCuentas'
import { ListaGastos } from './paginas/ListaGastos'
import { ListaGastosProgramados } from './paginas/ListaGastosProgramados'
import { ListaIngresos } from './paginas/ListaIngresos'
import { ListaTransferencias } from './paginas/ListaTransferencias'
import { FormularioTransferencia } from './paginas/FormularioTransferencia'
import { RegistrarPago } from './paginas/RegistrarPago'
import { Registro } from './paginas/Registro'
import { Resumen } from './paginas/Resumen'

export function App() {
  return (
    <Routes>
      <Route element={<RutaPublica />}>
        <Route path="/ingresar" element={<Ingresar />} />
        <Route path="/registro" element={<Registro />} />
      </Route>
      <Route element={<RutaPrivada />}>
        <Route element={<Plantilla />}>
          <Route index element={<Resumen />} />
          <Route path="cuentas" element={<ListaCuentas />} />
          <Route path="cuentas/nueva" element={<FormularioCuenta key="nueva" />} />
          <Route path="cuentas/:id" element={<DetalleCuenta />} />
          <Route path="cuentas/:id/editar" element={<FormularioCuenta key="editar" />} />
          <Route path="ingresos" element={<ListaIngresos />} />
          <Route path="ingresos/nuevo" element={<FormularioIngreso key="nuevo" />} />
          <Route path="ingresos/:id/editar" element={<FormularioIngreso key="editar" />} />
          <Route path="gastos" element={<ListaGastos />} />
          <Route path="gastos/nuevo" element={<FormularioGasto key="nuevo" />} />
          <Route path="gastos/:id/editar" element={<FormularioGasto key="editar" />} />
          <Route path="gastos-programados" element={<ListaGastosProgramados />} />
          <Route path="gastos-programados/nuevo" element={<FormularioGastoProgramado key="nuevo" />} />
          <Route path="gastos-programados/:id/editar" element={<FormularioGastoProgramado key="editar" />} />
          <Route path="gastos-programados/:id/pagar" element={<RegistrarPago />} />
          <Route path="transferencias" element={<ListaTransferencias />} />
          <Route path="transferencias/nueva" element={<FormularioTransferencia key="nueva" />} />
          <Route path="transferencias/:id/editar" element={<FormularioTransferencia key="editar" />} />
          <Route path="presupuestos" element={<ListaPresupuestos />} />
          <Route path="presupuestos/nuevo" element={<FormularioPresupuesto key="nuevo" />} />
          <Route path="presupuestos/:id/editar" element={<FormularioPresupuesto key="editar" />} />
          <Route path="deudas" element={<ListaDeudas />} />
          <Route path="deudas/plan" element={<PlanPagoDeudas />} />
          <Route path="deudas/nueva" element={<FormularioDeuda key="nueva" />} />
          <Route path="deudas/:id/editar" element={<FormularioDeuda key="editar" />} />
          <Route path="deudas/:id/pagar" element={<PagarDeuda />} />
        </Route>
      </Route>
      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  )
}
