# Finanzas

App de control financiero personal: cuentas bancarias, tarjetas de crédito, CDT, ingresos, gastos, gastos programados, deudas, transferencias y presupuestos, en pesos y dólares (con la TRM oficial).

- **Backend:** API REST con Spring Boot 4.2, Java 21, MariaDB 11.8, Flyway y JWT.
- **Frontend:** PWA con React 19, Vite 8 y TypeScript (se instala en PC y celular). Ver [frontend/README.md](frontend/README.md).

## Arranque rápido (todo en Docker)

Solo necesitas **Docker Desktop** (o Docker Engine con Compose v2) y Git.

```bash
git clone https://github.com/<tu-usuario>/finanzas.git
cd finanzas
```

En Windows (PowerShell):

```powershell
.\iniciar.ps1
```

En Linux o macOS:

```bash
./iniciar.sh
```

El script crea el archivo `.env` con claves aleatorias (solo la primera vez) y levanta tres contenedores: MariaDB, el backend y el frontend. La primera vez tarda unos minutos porque compila todo.

Cuando termine, abre <http://localhost:8081> y crea tu usuario en **Registro**.

| Servicio | Dirección |
|---|---|
| App (frontend) | <http://localhost:8081> |
| API (backend) | <http://localhost:8080> |
| MariaDB | `localhost:3307` (usuario y clave en tu `.env`) |

> Si PowerShell no deja correr el script, ejecuta una vez `Set-ExecutionPolicy -Scope CurrentUser RemoteSigned`.

### Sin los scripts

```bash
cp .env.example .env    # y define JWT_SECRET (mínimo 32 caracteres) y las claves
docker compose --profile app up -d --build
```

### Comandos útiles

```bash
docker compose --profile app logs -f app     # ver el log del backend
docker compose --profile app down            # apagar (los datos se conservan)
docker compose --profile app up -d --build   # actualizar después de un git pull
docker compose --profile app down -v         # apagar y BORRAR la base de datos
```

## Desarrollo

### Requisitos

- JDK 21
- Node.js 22 o superior
- Docker Desktop (para la base de datos local y las pruebas con Testcontainers)
- No hace falta instalar Maven: usa `mvnw` / `mvnw.cmd`

### Backend

1. Abre el proyecto en IntelliJ y ejecuta `FinanzasApplication` (perfil `dev` por defecto).
2. Spring Boot lee `compose.yaml`, levanta solo MariaDB en Docker y aplica las migraciones de Flyway.
3. Abre Swagger en <http://localhost:8080/swagger-ui.html>.

Desde la terminal: `./mvnw spring-boot:run` (en Windows `mvnw.cmd spring-boot:run`).

En `dev` no hace falta `.env`: la base queda en `localhost:3307` (usuario `finanzas`, clave `finanzas_dev`) y el JWT usa un secreto de desarrollo.

Si quieres arrancar sin Docker Compose (por ejemplo con un MariaDB propio), usa `TestFinanzasApplication` en `src/test`, que levanta la base con Testcontainers.

### Frontend

```bash
cd frontend
npm install
npm run dev      # http://localhost:5173, reenvía /api a localhost:8080
```

### Probar la API a mano

1. `POST /api/auth/registro` con `{"email": "...", "nombre": "...", "clave": "minimo-10-caracteres"}` devuelve un token.
2. En Swagger pulsa **Authorize** y pega el token.
3. Prueba `GET /api/usuarios/yo` y los demás endpoints.

### Pruebas

```bash
./mvnw verify                      # backend (necesita Docker corriendo)
cd frontend && npm run build       # frontend: chequeo de tipos y compilación
```

Las pruebas de integración usan un MariaDB real en contenedor (Testcontainers).

## Variables de entorno

Ver [.env.example](.env.example). El archivo `.env` está en `.gitignore`: **nunca subas secretos al repositorio**.

| Variable | Para qué |
|---|---|
| `DB_NOMBRE`, `DB_USUARIO`, `DB_CLAVE`, `DB_CLAVE_ROOT` | Base de datos MariaDB |
| `DB_URL` | Solo si el backend corre fuera de Docker Compose con perfil `prod` |
| `JWT_SECRET` | Firma de los tokens. Mínimo 32 caracteres (`openssl rand -base64 48`). La app no arranca sin él en `prod` |
| `JWT_EXPIRACION` | Duración del token, formato ISO-8601 (`PT8H`) |
| `CORS_ORIGENES` | Orígenes del frontend, separados por coma |
| `APP_PUERTO`, `WEB_PUERTO`, `DB_PUERTO_LOCAL` | Puertos en tu máquina |
| `SWAGGER_HABILITADO` | `true` para ver Swagger en `prod` |
| `TRM_HABILITADA` | Consulta la TRM oficial en datos.gov.co (`false` usa la última guardada) |

## Estructura

```
src/main/java/com/GestionDinero/finanzas/   backend, un paquete por dominio
src/main/resources/db/migration/             migraciones Flyway
frontend/                                    PWA (React + Vite), se sirve con nginx en Docker
compose.yaml                                 MariaDB + backend + frontend
iniciar.ps1, iniciar.sh                      arranque en un paso
```

Paquetes del backend:

| Paquete | Contenido |
|---|---|
| `comun` | Seguridad (JWT, BCrypt, CORS), errores, OpenAPI y entidades base |
| `auth`, `usuarios` | Registro, inicio de sesión y `GET /api/usuarios/yo` |
| `categorias` | Categorías de ingresos y gastos |
| `cuentas` | Productos bancarios: ahorros, TC, CDT, fiducuentas, brokers |
| `ingresos`, `gastos`, `gastosprogramados` | Movimientos |
| `transferencias` | Movimientos entre cuentas propias y pagos de tarjeta o deuda |
| `deudas` | Préstamos y su plan de pagos |
| `presupuestos` | Un presupuesto por categoría y mes |
| `tasacambio` | TRM COP/USD |
| `inversiones` | Fase posterior |

Cada módulo sigue la misma forma: entidad, repositorio, servicio, controlador y DTOs (`record`).

### Reglas multiusuario

- Cada tabla con datos del usuario tiene `usuario_id` con FK a `usuarios`; la entidad extiende `EntidadDeUsuario`.
- El id del usuario sale **siempre** del token (`UsuarioActual.id()`), nunca del cuerpo ni de la URL.
- Los repositorios solo exponen consultas filtradas por `usuarioId` (`findByIdAndUsuarioId`, etc.).
- Un recurso ajeno responde 404, igual que uno inexistente.
- `CategoriaControladorTest.unUsuarioNoVeNiTocaLasCategoriasDeOtro` es la prueba modelo para cada módulo nuevo.

### Migraciones (Flyway)

En `src/main/resources/db/migration`, con el formato `V<n>__descripcion.sql`. Nunca edites una migración ya aplicada: crea una nueva. Hibernate solo valida el esquema (`ddl-auto: validate`).

## CI

- **GitHub:** `.github/workflows/ci.yml` corre `./mvnw verify` y compila el frontend en cada push a `main` y en cada pull request.
- **GitLab:** `.gitlab-ci.yml` compila, prueba y publica la imagen en el registro de GitLab (runner Docker con `privileged = true`).
