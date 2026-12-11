# Frontend — Finanzas (PWA)

React 19 + Vite 8 + TypeScript. Aplicación web instalable (PWA) para PC y teléfono.

## Requisitos
- Node.js 22 o superior
- El backend corriendo en `http://localhost:8080` (desde IntelliJ con el perfil `dev`)

## Comandos
```bash
cd frontend
npm install        # la primera vez
npm run dev        # http://localhost:5173 (también accesible desde el celular en la misma red)
npm run build      # genera dist/ con el service worker
npm run preview    # sirve dist/ en http://localhost:4173 para probar la PWA
```

En desarrollo, Vite reenvía `/api/*` a `localhost:8080`, así que el navegador no necesita CORS.
Si algún día el frontend se sirve en otro dominio que el backend, define `VITE_API_URL`
(ver `.env.example`) y agrega ese origen a `CORS_ORIGENES` en el backend.

## En Docker
`Dockerfile` compila la app y la sirve con nginx (`nginx.conf`), que reenvía `/api` al contenedor
del backend. Se levanta junto con todo lo demás desde la raíz con `iniciar.ps1` / `iniciar.sh`
(ver el README principal).

## Estructura
```
src/
  api/          cliente HTTP (JWT, errores RFC 9457), tipos que reflejan los DTO del backend
  auth/         contexto de sesión (token en localStorage, cierre al vencer o con 401)
  componentes/  plantilla con navegación (menú lateral en PC, barra inferior en móvil), campos, estados
  paginas/      Ingresar, Registro, Resumen, ListaCuentas, FormularioCuenta, DetalleCuenta
  util/         formato de dinero/fechas (es-CO), hook de carga
public/         íconos de la PWA
```

## Pantallas
| Ruta | Qué muestra |
|---|---|
| `/ingresar`, `/registro` | Login y registro contra `/api/auth` |
| `/` | Patrimonio neto por moneda (`/api/cuentas/resumen`), próximos pagos de tarjeta y CDT por vencer |
| `/cuentas?tipo=…` | Listado con filtro por tipo |
| `/cuentas/nueva`, `/cuentas/:id/editar` | Formulario: los campos cambian según el tipo (tarjeta: cupo, días de corte y pago; CDT: fechas y tasa obligatoria). El tipo no se cambia al editar |
| `/cuentas/:id` | Detalle con los valores calculados por el backend (disponible, próximas fechas, intereses del CDT) |

Los errores de validación del backend (`campos`) se muestran debajo de cada campo.

## PWA
- `vite-plugin-pwa` genera el manifest y el service worker (`registerType: autoUpdate`).
- Solo se guarda en caché la interfaz. Las respuestas de `/api` **nunca** se guardan en el teléfono.
- Para instalarla en el celular el sitio debe servirse por **HTTPS** (o `localhost`). Por la IP
  de la red local (`http://192.168.x.x:5173`) la app funciona, pero el navegador no ofrece instalarla.
  Cuando haya servidor con HTTPS: Android/Chrome → menú → «Instalar aplicación»; iPhone/Safari →
  Compartir → «Agregar a inicio».
- Íconos en `public/` (`icono.svg` y PNG de 192, 512, maskable y apple-touch).
