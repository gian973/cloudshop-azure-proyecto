# CloudShop: demostración de comercio electrónico

Aplicación Spring Boot 4.1.2 y Java 21 con MySQL, Thymeleaf, Spring Security, sesiones JDBC y un pago **simulado**. El pago simulado está desactivado por defecto; solo se activa con `DEMO_PAYMENT_ENABLED=true`. No procesa tarjetas ni contacta con Culqi.

## Estado y recorrido

### Interfaz CloudShop

La tienda principal está en `/shop/`. Su dirección visual sigue la
[referencia Nike de getdesign.md](https://getdesign.md/nike/design-md): blanco
y negro, titulares de campaña grandes, botones en píldora y tarjetas planas.
Los criterios de adaptación están en [design.md](../design.md). Se conservan
CloudShop, los productos de electrónica, precios en soles e ilustraciones locales.
Las páginas Thymeleaf comparten los mismos tokens y controles.

Para compilar, ejecuta `npm.cmd run build` desde `frontend` antes de empaquetar
con Maven. Con Spring iniciado en el puerto 8080, ejecuta `npm.cmd run test:e2e`.
Si usas Chrome instalado en Windows, define `$env:PLAYWRIGHT_CHANNEL='chrome'`
antes de ejecutar las pruebas. Las capturas de 375, 768 y 1366 px se guardan en
`target/visual-review`.

### Arranque con MariaDB de XAMPP

Inicia MySQL en XAMPP. La conexión se configura mediante `DB_URL`, `DB_USERNAME`
y `DB_PASSWORD` en `Ecommerce_Shop/.env` (excluido de Git). La base debe existir y
el usuario necesita permisos sobre ella para ejecutar las migraciones de Flyway.
Desde la carpeta raíz del repositorio, selecciona **CloudShop - MariaDB XAMPP**
en Ejecutar y depurar de VS Code. Desde `Ecommerce_Shop` también puedes ejecutar
`powershell -ExecutionPolicy Bypass -File scripts/start-xampp.ps1` y abrir
`http://localhost:8080/catalog`. Usa `-SkipBuild` para reutilizar el JAR compilado.
El script carga `.env`. Al ejecutar Java sin un perfil explícito, Spring también
carga `.env` desde `Ecommerce_Shop` o desde la raíz del repositorio; esto permite
usar **Run Java** sobre la clase principal. Los perfiles `local` y `test` conservan
su configuración H2.

Para detener MariaDB de XAMPP de forma ordenada, detén primero la aplicación
Java y ejecuta desde `Ecommerce_Shop`:

```powershell
powershell -ExecutionPolicy Bypass -File scripts/stop-xampp.ps1
```

El comando utiliza `mysqladmin shutdown` y espera a que el proceso termine de
cerrar los archivos antes de permitir otro arranque. Si configuraste contraseña
para `root`, añade `-PromptPassword`. Este script solo corresponde a XAMPP en
el puerto 3306; no detiene los otros servicios MySQL instalados.

Si aparece el error 1044, comprueba los permisos del usuario de aplicación. Si
además `CHECK TABLE mysql.db` informa corrupción Aria, conserva un respaldo y
repara fuera de línea; repetir `GRANT` no corrige la tabla dañada. No añadas
reparaciones automáticas ni permisos de administrador al arranque de la tienda.

### Arranque local directo en Windows

Desde `Ecommerce_Shop`, ejecuta `powershell -ExecutionPolicy Bypass -File scripts/start-local.ps1`.
El script compila y arranca en `http://localhost:8080/catalog`. Genera un administrador local
con correo `admin@cloudshop.local` y contraseña aleatoria; las credenciales aparecen en la terminal
y se conservan en `target/local-access.json` (excluido de Git). Entra en `/login` y abre `/admin`.
Registra tus cuentas cliente en `/register`. Para reiniciar sin recompilar usa `-SkipBuild`.
Puedes elegir `-Port 8081`, `-AdminEmail` y `-AdminPassword` al crear una instalación local nueva.
Una cuenta existente conserva su contraseña; el script reutiliza las credenciales guardadas.

Este arranque usa el perfil `local`: H2 persistente en `target/local-data/`, catálogo de ejemplo,
sesiones JDBC y pago simulado activo. Escucha solo en `127.0.0.1`. Conserva `target/local-data/`
y `target/local-access.json` para mantener tus datos y acceso; `mvn clean` elimina `target/`.
La ejecución normal y Compose siguen usando MySQL y requieren sus variables de entorno.

El cliente cuenta con perfil y cambio de contraseña (`/account`), direcciones con edición,
eliminación y selección predeterminada (`/addresses`), favoritos (`/wishlist`), detalle de producto
y reseñas moderadas (`/products/{id}`), notificaciones (`/notifications`), cantidades del carrito,
historial paginado, cancelación de pedidos pendientes y seguimiento de envíos. Los cambios de
correo o contraseña cierran la sesión actual. Deshabilitar una cuenta y cambiar su rol se comprueban
en cada solicitud de una sesión existente. La cancelación y el pago bloquean el mismo pedido.

El cupón es opcional en la compra. Su vigencia, límite y descuento se calculan en el servidor;
su consumo, el pedido y el vaciado del carrito se confirman en la misma transacción. Repetir el
token de compra devuelve el pedido existente sin consumir otro uso. Los usos se consumen al crear
el pedido y no se restituyen al cancelarlo. Las acciones de escritura del administrador se registran
en auditoría sin guardar el cuerpo del formulario ni contraseñas. Pedido, pago, envío y entrega
generan notificaciones para su propietario.

### Controladores JSON

Las rutas `/api/**` usan la misma sesión de `/login` y CSRF. Primero llama a `GET /api/csrf`,
conserva la cookie `SESSION` y envía el token en el encabezado devuelto (`X-CSRF-TOKEN`) en
cada escritura. `/login` recibe formulario `email`, `password` y `_csrf`; después del login
obtén de nuevo el token. Una solicitud API sin sesión devuelve 401; un rol insuficiente, 403.
Los listados paginados aceptan `page` (desde cero), con 20 registros por página.

| Recurso | Rutas disponibles |
|---|---|
| Público | `GET /api/products`, `/api/products/{id}`, `/api/categories`, `/api/products/{id}/reviews`; `POST /api/register` con CSRF |
| Cuenta | `GET/PUT /api/me`, `PUT /api/me/password` |
| Carrito | `GET/DELETE /api/cart`, `POST /api/cart/items`, `PUT/DELETE /api/cart/items/{id}` |
| Direcciones | `GET/POST /api/addresses`, `PUT/DELETE /api/addresses/{id}`, `POST /api/addresses/{id}/default` |
| Favoritos y reseñas | `GET/POST /api/wishlist`, `DELETE /api/wishlist/{id}`, `POST /api/reviews` |
| Compra | `GET /api/checkout/token`, `POST /api/orders` con `addressId`, `checkoutToken`, `couponCode` opcional |
| Pedidos propios | `GET /api/orders`, `/api/orders/{id}`, `/api/orders/{id}/payments`, `/api/orders/{id}/shipment`; `POST /api/orders/{id}/cancel`, `/api/orders/{id}/demo-payment` |
| Notificaciones propias | `GET /api/notifications`, `POST /api/notifications/{id}/read` |
| Administración (rol ADMIN) | `GET /api/admin/{products,categories,orders,shipments,coupons,users,reviews,payments,notifications,audit}` |
| Catálogo admin | `POST /api/admin/products`, `PUT /api/admin/products/{id}`, `POST /api/admin/products/{id}/stock?change=N`, `/active?active=true`; alta, edición y activación equivalentes para `categories` |
| Operación admin | Alta y edición de `shipments`, `POST /api/admin/shipments/{id}/status?status=...`; alta y edición de `coupons`, `/coupons/{id}/active?active=...`; `/orders/{id}/cancel` |
| Cuentas y moderación admin | `POST /api/admin/users/{id}/{enable,disable,promote}`, `POST /api/admin/reviews/{id}/approval?approved=true` |

Los DTO de `dto/request` definen los campos JSON y sus validaciones. La API de pedidos crea
la compra desde el carrito y calcula el total; no acepta importes del cliente. El pago disponible
es simulado: el proyecto no cobra tarjetas ni integra una pasarela real.

El navegador permite registrarse, iniciar sesión, consultar productos, agregar al carrito, seleccionar una dirección, crear un pedido, confirmar un pago de prueba y consultar pedidos propios. Los precios y el total se calculan en el servidor. La compra usa un token único y un bloqueo del carrito; el pago usa un bloqueo del pedido y una clave de idempotencia. Los pedidos, pagos y sesiones se guardan en MySQL. Las tablas las crea Flyway y Hibernate solo valida el esquema.

```mermaid
flowchart LR
    Navegador -->|HTTPS| ALB[Application Load Balancer]
    ALB --> ECS1[ECS Fargate zona A]
    ALB --> ECS2[ECS Fargate zona B]
    ECS1 --> RDS[(RDS MySQL / sesiones JDBC)]
    ECS2 --> RDS
    ECS1 --> VPCE[VPC endpoints]
    ECS2 --> VPCE
    VPCE --> ECR[ECR]
    VPCE --> Secrets[Secrets Manager]
    VPCE --> Logs[CloudWatch Logs]
    GHA[GitHub Actions OIDC] --> ECR
    GHA --> ECS1
```

El perfil `economico` usa una tarea ECS y RDS en una zona. `alta_disponibilidad` inicia dos tareas, activa el equilibrio entre zonas, escala de 2 a 4 tareas y usa RDS Multi-AZ. Las sesiones se comparten mediante `SPRING_SESSION` y `SPRING_SESSION_ATTRIBUTES`, creadas por [V1__initial_schema.sql](src/main/resources/db/migration/V1__initial_schema.sql).

## Requisitos y ejecución local

Desde un clon limpio se necesitan Java 21, Python 3 y Docker con Compose. Para ejecutar solo las pruebas no se necesita Docker ni MySQL: `./mvnw verify` en Bash o `.\mvnw.cmd verify` en PowerShell. El Maven Wrapper de Windows incluye una corrección para carpetas `.m2` normales.

```powershell
Copy-Item .env.example .env
# Edita .env y usa dos contraseñas distintas, largas y aleatorias.
docker compose up -d --build --wait
python scripts/smoke.py --base-url http://localhost:8080 --restart
docker compose down
```

Abre `http://localhost:8080/catalog`. `docker compose down` conserva el volumen MySQL. `docker compose down --volumes` borra **la base de demostración**. El script HTTP registra códigos, comprueba propiedad de pedidos, repeticiones de compra y pago, y comprueba que pedido y sesión sobreviven al reinicio de la aplicación.

## Panel de administración

El panel conserva la paleta de la tienda: barra lateral oscura, módulos blancos
y fondo gris. El resumen muestra indicadores reales, pedidos de los últimos
siete días, calendario con consulta por fecha, stock bajo y auditoría reciente.
El buscador superior encuentra productos por nombre o SKU, incluidos los
inactivos. El menú se convierte en un panel lateral en tablet y móvil.

La revisión de navegador del panel se ejecuta desde `frontend` con
`npm.cmd run test:e2e -- tests/admin.spec.ts`. Define `SHOP_ADMIN_EMAIL` y
`SHOP_ADMIN_PASSWORD` en el entorno del proceso de pruebas, con una cuenta
administradora del servidor indicado por `SHOP_BASE_URL`. No guardes las
credenciales en los archivos de pruebas. Con Chrome instalado puedes definir
`PLAYWRIGHT_CHANNEL=chrome`. Las capturas se guardan en `target/admin-visual-review`.

Antes de iniciar Compose, define `ADMIN_EMAIL` y `ADMIN_PASSWORD` en `.env` (la contraseña debe tener al menos 12 caracteres). La aplicación crea esa cuenta con rol `ADMIN` al arrancar si el correo aún no existe. No cambia la contraseña ni eleva automáticamente una cuenta de cliente existente. Entra por `/login` y abre `/admin` desde el enlace **Administración** del catálogo. Sin ambas variables no se crea un administrador inicial.

El panel incluye resumen, productos, categorías, pedidos, envíos, cupones, usuarios, reseñas, pagos, notificaciones y auditoría. Productos y categorías tienen formularios de alta y edición; el stock se ajusta por separado. Los pedidos muestran artículos, pagos y envío; se pueden cancelar mientras esperan pago. Los envíos permiten alta, edición y cambios de estado válidos. Los cupones permiten alta, edición y activación. Los usuarios cliente pueden habilitarse, deshabilitarse o promoverse a administrador. Las reseñas se pueden aprobar o retirar. Pagos, notificaciones y auditoría son consultas de solo lectura. Todas las rutas `/admin/**` requieren rol `ADMIN` y los formularios conservan CSRF. Los listados tienen páginas de 20 registros.

Compose usa un contenedor de migración con credenciales de administración. El usuario `cloudshop_app` queda limitado a `SELECT`, `INSERT`, `UPDATE` y `DELETE` sobre `cloudshop_demo`. La aplicación no ejecuta Flyway en Compose. La configuración se toma de `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `FLYWAY_ENABLED`, `DEMO_FLYWAY_LOCATION`, `DEMO_PAYMENT_ENABLED` y `SESSION_COOKIE_SECURE`; véase [application.properties](src/main/resources/application.properties) y [.env.example](.env.example). Los productos ficticios están en [V2__demo_catalog.sql](src/main/resources/db/demo/V2__demo_catalog.sql), que solo se aplica cuando se agrega `classpath:db/demo` a las ubicaciones Flyway.

## Base MySQL existente

La migración V1 está pensada para una **base vacía**. `baseline-on-migrate=false` impide que Flyway adopte automáticamente una base antigua. Antes de usar una base existente:

1. Haz una copia y ensaya su restauración en otra base: `mysqldump --single-transaction --routines --triggers --events -u ADMIN -p BASE_EXISTENTE > respaldo.sql`.
2. Exporta solo su estructura: `mysqldump --no-data -u ADMIN -p BASE_EXISTENTE > esquema-actual.sql`. Compara tablas, columnas, tipos, claves e índices con V1; revisa especialmente `customer_orders.checkout_token`, `customer_orders.delivery_address` y las tablas de sesión.
3. Si el esquema difiere, prepara una migración de adaptación y ejecútala primero en la copia restaurada. Solo usa `flyway baseline -baselineVersion=1` cuando hayas comprobado que esa copia coincide con V1. Después ejecuta `flyway validate` y una prueba de compra sobre la copia. No apliques V1 sobre la base original con tablas preexistentes.

Las contraseñas de la base no deben pasarse como argumentos de línea de comandos ni guardarse en el repositorio. Para AWS se usa un usuario de migración separado y un usuario de aplicación con permisos de datos.

## Demostración en Azure con plan gratuito

`scripts/deploy-azure-demo.ps1` publica el JAR en Azure App Service **F1 Free**
con Java 21. Crea únicamente el plan y la aplicación; no crea una base MySQL,
registro de contenedores ni servicios de monitorización de pago. Si F1 no está
disponible o no tiene cuota, el script se detiene sin cambiar a un plan de pago.
La región debe estar entre las autorizadas por tu suscripción.

El perfil `azure-demo` usa H2 en `/home/cloudshop-data`, fuera del directorio
de publicación. Incluye el catálogo de demostración y pago simulado; la base
MySQL local no se copia ni modifica. Los datos se conservan al reiniciar o
volver a publicar la misma app. Eliminar la app elimina también estos datos.
Esta configuración utiliza una sola instancia y es solo para demostraciones.

F1 tiene recursos compartidos, 1 GB de almacenamiento y límites de CPU; puede
dormirse por inactividad. Consulta las [tarifas y límites de App Service](https://azure.microsoft.com/en-us/pricing/details/app-service/linux/).
Mantén activo el límite de gasto de tu suscripción con créditos, si lo incluye.
La disponibilidad de la aplicación depende de que la suscripción siga activa.

Desde `Ecommerce_Shop`, con [Azure CLI](https://learn.microsoft.com/en-us/cli/azure/install-azure-cli-windows)
instalada y acceso a tu suscripción:

```powershell
$env:AZURE_CONFIG_DIR=Join-Path (Get-Location) 'target/azure-config'
az login --use-device-code
az account list --output table
powershell -ExecutionPolicy Bypass -File scripts/deploy-azure-demo.ps1 -PlanOnly -Location chilecentral -SubscriptionId TU_ID
powershell -ExecutionPolicy Bypass -File scripts/deploy-azure-demo.ps1 -Location chilecentral -SubscriptionId TU_ID
```

Si utilizas la CLI portátil, sustituye `az` por
`& './target/tools/azure-cli/bin/az.cmd'`; el script la detecta automáticamente.
El modo `-PlanOnly` guarda el destino sin crear recursos ni generar claves.
La publicación normal compila el frontend y ejecuta `mvn verify` antes de crear
recursos. Usa `-SkipBuild` solo si ya verificaste y empaquetaste el JAR actual.

Se generan credenciales nuevas de administrador y de H2, diferentes de las
locales, en `.azure/cloudshop/azure-demo-access-<app>.json`. Este directorio
privado está excluido de Git y Docker, y se conserva al ejecutar `mvn clean`.
El informe y la URL quedan en `.azure/cloudshop/azure-demo-deployment.json`.
La sesión de la CLI permanece en `target/azure-config`; si limpias `target`,
inicia sesión otra vez antes de publicar. A Azure se publica solo el JAR;
no se suben `.env`, respaldos ni las bases locales.

La aplicación usa HTTPS, cookies de sesión seguras y el dominio proporcionado
por Azure. La documentación de [Java SE en App Service](https://learn.microsoft.com/en-us/azure/app-service/configure-language-java-deploy-run)
describe el despliegue de JAR y el almacenamiento persistente de `/home`.

## Proyecto académico Azure: contenedores y alta disponibilidad temporal

Esta variante se prepara para una exposición con un presupuesto máximo de **US$20
de créditos**. Se separa de la tienda F1: `rg-cloudshop-demo` conserva la tienda
publicada y sus datos; `rg-cloudshop-ha` contiene exclusivamente el laboratorio
temporal, con una base nueva y un catálogo de demostración. Los usuarios y pedidos
de la tienda gratuita no se migran automáticamente.

**Estado observado:** las plantillas Bicep compilan sin advertencias; pasan
21 pruebas Java y 20 pruebas de automatización Python. El repositorio privado
[cloudshop-azure-proyecto](https://github.com/gian973/cloudshop-azure-proyecto)
está conectado y el workflow de activación está activo. GitHub construyó el
contenedor y pasó el escaneo de vulnerabilidades críticas, la autenticación OIDC
y la validación ARM. La [validación previa](https://github.com/gian973/cloudshop-azure-proyecto/actions/runs/47034620710)
registra esos pasos; el validador de contraseñas MySQL añadido después también
pasó las pruebas locales. Esta variante **todavía no
está desplegada**: su activación está programada para el 7 de diciembre. No se han
probado todavía la capacidad de aprovisionamiento ni el failover real en Azure.
La tienda F1 ya publicada sigue siendo el entorno disponible.

```mermaid
flowchart LR
  GH[GitHub Actions: pruebas y escaneo] -->|OIDC| ACR[Azure Container Registry]
  ACR --> CA[Container Apps: HTTPS y balanceo]
  CA --> A[Tienda: réplica 1]
  CA --> B[Tienda: réplica 2]
  A --> DB[MySQL primario: red privada]
  B --> DB
  DB --- SB[MySQL standby: otra zona]
  KV[Key Vault] -->|Identidad administrada| CA
  TIMER[Logic App: caducidad] -->|Retirar laboratorio| RG[Grupo rg-cloudshop-ha]
```

| Competencia | Implementación y evidencia prevista |
|---|---|
| Industria / comercio electrónico | Catálogo, stock, cuentas, carrito, pedidos, pago simulado y panel de administración. |
| IaC | `infra/azure/ha/foundation.bicep` y `service.bicep`; red, DNS, MySQL, ACR, Key Vault, identidades, logs, presupuesto y retirada automática. |
| Contenedores | Dockerfile con compilación React/TypeScript, Maven y Java 21; ejecución como usuario sin privilegios. |
| Automatización | `.github/workflows/azure-ha.yml`: pruebas, OIDC, build, escaneo, push ACR, migración única, despliegue y comprobaciones. |
| Seguridad | HTTPS; MySQL privado con TLS y verificación del servidor; aplicación con permisos SQL de datos; migrador separado; secretos en Key Vault; ACR sin usuario administrador. |
| Disponibilidad | Entorno Container Apps redundante entre zonas con mínimo 2 réplicas; MySQL General Purpose `Standard_D2ads_v5` con `ZoneRedundant`; sesiones JDBC compartidas. |
| Observabilidad | Actuator, Log Analytics con cuota diaria de 0,1 GB y reportes JSON del despliegue y las réplicas. |

La identidad OIDC de GitHub tiene Contributor **solo en el grupo temporal**, más
AcrPush en el registro. La identidad de ejecución tiene AcrPull en ACR y lectura
de secretos en el Key Vault de esta demostración. El endpoint de Key Vault es
público y está protegido con RBAC; la base MySQL no tiene acceso público.

### Costo y caducidad

Para Canada Central, la consulta a la API oficial de precios de Azure del
2 de diciembre de 2026 devolvió US$0,0945 por vCore/hora para MySQL Dadsv5:
2 vCore × primario y standby = **US$0,378/hora solo de cómputo MySQL**.
El estimado conservador del script es US$0,80/hora más US$1 de margen por ventana:
**US$4,20 para 4 horas**. Incluye margen para contenedores, almacenamiento, registro,
logs y operaciones; no es una cotización ni un límite de facturación garantizado.
Consulta los [precios oficiales MySQL](https://azure.microsoft.com/pricing/details/mysql/)
y [Container Apps](https://azure.microsoft.com/pricing/details/container-apps/)
antes de activar.

El script permite ventanas de 1 a 10 horas y rechaza estimaciones superiores al
presupuesto indicado, hasta US$20. Un presupuesto de Azure **no detiene el gasto**;
Microsoft explica su [funcionamiento](https://learn.microsoft.com/azure/cost-management-billing/costs/tutorial-acm-create-budgets).
La retirada se implementa mediante una Logic App alojada en Azure: cada 5 minutos
comprueba la fecha UTC y, al vencer, elimina únicamente el grupo del laboratorio.
Funciona aunque se cierre este ordenador. La base de datos del laboratorio y sus
pedidos se eliminan con ese grupo: guarda reportes y evidencia antes del vencimiento.
La creación de MySQL, ACR y logs depende del permiso de retirada automática.
Comprueba en Azure que la eliminación realmente terminó; un error de permisos o de
la plataforma puede retrasarla. Los secretos del Key Vault quedan bajo soft delete
durante 7 días; no se purgan automáticamente.

### Preparación y activación

Desde `Ecommerce_Shop`, con Azure CLI, Python y sesión de Azure iniciada:

```powershell
$env:AZURE_CONFIG_DIR = Join-Path (Get-Location) 'target/azure-config'
$azCli = './target/tools/azure-cli/bin/az.cmd' # O usa az si está instalado globalmente.
& $azCli bicep install
# Verifica el código y prepara un plan local. No crea recursos en Azure.
python scripts/deploy_azure_ha.py --plan-only --hours 4 --budget-usd 20
```

El plan y las credenciales generadas se guardan en `.azure/cloudshop-ha/`, excluido
de Git y Docker. Conserva ese directorio para actualizar un entorno existente.
El plan local no consulta saldo ni cuota y no sustituye la validación contra Azure.
Una vez acordada la ventana de exposición y autorizados los costos:

```powershell
# CREA RECURSOS DE PAGO y una fecha de retirada automática cuatro horas después.
python scripts/deploy_azure_ha.py --hours 4 --budget-usd 20 --github-repository TU_USUARIO/TU_REPO
```

Los proveedores necesarios son Microsoft.App, Microsoft.DBforMySQL,
Microsoft.ContainerRegistry, Microsoft.KeyVault, Microsoft.ManagedIdentity,
Microsoft.Network, Microsoft.OperationalInsights y Microsoft.Logic. Canada Central
está entre las regiones permitidas que se consultaron en esta suscripción. Las
cuotas, la capacidad y las restricciones de Azure for Students aún deben validarse
en el despliegue. El script no cambia automáticamente a otro tamaño, región o plan.

### Activación programada del lunes 7 de diciembre

La activación usa **West US 2** y el prefijo `cloudshop-ha-w2` desde el
7/12/2026: Azure rechazó MySQL en Canada Central y la consulta de capacidades
confirmó el tamaño Standard_D2ads_v5 y ZoneRedundant en West US 2. Los recursos
parciales de Canadá conservan su retirada de las 20:30 dentro de `rg-cloudshop-ha`.
El grupo conserva su ubicación administrativa; los contenedores y la base usan
la región publicada por el despliegue `foundation`. La estimación sigue siendo
una reserva de planificación, no una tarifa regional ni una factura confirmada.

El usuario autorizó programar la activación para su exposición de las 18:30
del **lunes 7 de diciembre de 2026**, hora de Perú. La configuración en
`infra/azure/ha/activation.json` fija estos límites:

| Evento | Hora de Perú | UTC |
|---|---|---|
| Inicio solicitado | 7 diciembre, 11:00 | 7 diciembre, 16:00 |
| Segundo intento de programación | 7 diciembre, 11:15 | 7 diciembre, 16:15 |
| Último inicio admitido | 7 diciembre, 16:00 | 7 diciembre, 21:00 |
| Exposición | 7 diciembre, 18:30 | 7 diciembre, 23:30 |
| Retirada automática | 7 diciembre, 20:30 | 8 diciembre, 01:30 |

La ventana de nueve horas y media tiene un estimado conservador de **US$8,60**, dentro del
presupuesto de US$20. La retirada elimina los datos del laboratorio temporal; la
tienda gratuita conserva su aplicación y su base separadas.

`scripts/setup_azure_activation.py` crea un repositorio **privado**, publica el
código tras revisar que no incluya contraseñas locales, guarda las credenciales
del laboratorio como un secret cifrado de GitHub y conecta OIDC. Prepara dos grupos
sin aplicaciones ni bases de pago: el grupo temporal y un grupo para la identidad
de programación. La identidad OIDC de arranque recibe **Owner solo en
`rg-cloudshop-ha`** porque el despliegue inicial debe asignar roles de ACR,
Key Vault y retirada. Solo confía en la rama `main` del repositorio indicado;
no tiene acceso a `rg-cloudshop-demo`. Retira esa identidad y su federación al
terminar el proyecto.

La federación utiliza el `sub_claim_prefix` consultado en la API de GitHub,
incluidos los identificadores inmutables de propietario y repositorio. Así coincide
con el formato OIDC de los repositorios nuevos, sin depender solamente del nombre.

El workflow `.github/workflows/azure-activation.yml` se ejecuta en GitHub, sin
necesitar que este ordenador permanezca encendido. Su modo `validate` ejecuta
pruebas, construye y escanea Docker y valida ARM **sin crear los servicios de
pago**. Su modo `activate` solo puede iniciar dentro de la fecha y franja
autorizadas; no vuelve a activar el año siguiente. El segundo intento comprueba
si la tienda ya está saludable antes de volver a desplegar.

GitHub advierte que las ejecuciones cron [pueden retrasarse o descartarse con
carga elevada](https://docs.github.com/en/actions/reference/workflows-and-actions/events-that-trigger-workflows#schedule).
La fecha indica el comienzo solicitado del despliegue, no garantiza que la tienda
esté lista a esa misma hora. Consulta Actions para confirmar el resultado y el
enlace del laboratorio. El despliegue sigue dependiendo de permisos, cuota y
capacidad de Azure, que una validación no puede garantizar por adelantado.

```powershell
# Registra el repositorio privado, la identidad limitada al grupo temporal y el cron.
# No inicia MySQL, ACR ni Container Apps; solicita una validación sin esos servicios.
python scripts/setup_azure_activation.py
```

La programación quedó registrada; para comprobarla o repetir la configuración,
ese comando debe terminar correctamente y
`gh workflow view azure-activation.yml --repo gian973/cloudshop-azure-proyecto`
confirma el workflow activo en GitHub. Su comprobante local se escribe en
`.azure/cloudshop-ha/schedule.json`. Para cancelar antes del lunes:

```powershell
gh workflow disable azure-activation.yml --repo gian973/cloudshop-azure-proyecto
```

### Conectar GitHub Actions

Usa un repositorio cuyo directorio raíz sea `Ecommerce_Shop`. Crea en GitHub el
environment `azure-ha` y configura estas **variables de repositorio**, obtenidas
de `.azure/cloudshop-ha/foundation.json` después de crear la infraestructura:

| Variable | Valor |
|---|---|
| `AZURE_CLIENT_ID` | `deployClientId` |
| `AZURE_TENANT_ID` | `tenantId` |
| `AZURE_SUBSCRIPTION_ID` | `subscriptionId` |
| `AZURE_RESOURCE_GROUP` | `rg-cloudshop-ha` |

El repositorio debe coincidir con `--github-repository`; la federación OIDC acepta
solo el environment `azure-ha` de ese repositorio. No subas `.env`, `.azure/`,
`target/` ni contraseñas. No hacen falta secretos de cliente Azure en GitHub.
Ejecuta **Azure HA - contenedor, migración y despliegue** desde Actions. Después,
los cambios a `main` en las rutas del workflow vuelven a desplegar dentro de la
ventana activa; el workflow se niega a reactivar una demostración vencida.

La migración corre como un único Container Apps Job con usuario SQL de migración;
crea el usuario `cloudshop_app` con SELECT/INSERT/UPDATE/DELETE. Solo cuando ese
job termina correctamente se publican las dos réplicas, con Flyway desactivado.
En modo de revisión única, Container Apps espera readiness para cambiar tráfico;
un fallo de migración impide actualizar el servicio. Las migraciones futuras deben
ser compatibles con la revisión previa. No se implementa reversión de esquema.

### Evidencia para la exposición

Cuando el entorno esté desplegado:

```powershell
# Lectura: confirma configuración de zonas, dos réplicas listas y salud HTTP.
python scripts/verify_azure_ha.py
# Escritura de datos de prueba: registro, compra, pago, idempotencia y acceso por dueño.
python scripts/smoke.py --base-url https://URL_DE_CONTAINER_APPS
```

Los reportes `target/azure-ha-deployment-report.json` y
`target/azure-ha-runtime-evidence.json` se guardan como artifacts de Actions.
La comprobación de réplicas **no simula la caída de una zona**. Las pruebas de
fallo de contenedor y failover de MySQL deben ejecutarse y registrarse aparte
dentro de la ventana autorizada; no se presentan como resultados ya obtenidos.

Para una exposición de 5–7 minutos: muestra el diagrama y las plantillas; enseña
la ejecución de Actions y la imagen ACR; presenta HTTPS, roles y CSRF en una compra;
abre las dos réplicas y el standby MySQL en Azure; termina con el costo, la fecha
de caducidad y los reportes. Distingue la tienda gratuita del laboratorio HA.

## Infraestructura AWS

### Primer despliegue desde Windows

Trabaja desde la carpeta **Ecommerce_Shop**; esta carpeta debe ser la raíz del repositorio
GitHub para que se detecten los workflows de `.github/workflows`.
Instala Java 21, Python 3, AWS CLI v2, Terraform >= 1.10 y Docker Desktop con contenedores Linux.
Configura tu sesión AWS (`aws configure sso` y `aws sso login --profile TU_PERFIL`,
seguido de `$env:AWS_PROFILE='TU_PERFIL'`). Necesitas un dominio y una zona pública de Route 53.

1. Copia `infra/terraform/terraform.tfvars.example` a `infra/terraform/terraform.tfvars`.
   Completa región, dominio, zona, repositorio GitHub y correo del administrador.
   `demo_payment_enabled=false` y `seed_demo_catalog=false` son los valores de AWS por defecto.
   Usa ambos en `true` únicamente si quieres una demostración con productos ficticios y pagos simulados.
   Elige la carga de datos antes de la primera migración; no retires una ubicación Flyway ya aplicada.
2. Crea el bucket de estado cifrado, privado y con versionado como se indica abajo.
   En regiones diferentes de `us-east-1`, agrega `--create-bucket-configuration LocationConstraint=REGION`
   al comando de creación del bucket. La región del bucket debe coincidir con `-Region` del script.
3. Ejecuta el primer despliegue (crea recursos facturables):

```powershell
powershell -ExecutionPolicy Bypass -File scripts/deploy-aws.ps1 `
  -StateBucket TU_BUCKET_DE_ESTADO -Region us-east-1 -ImageTag release-001
```

El script verifica la aplicación, inicializa Terraform, publica una imagen Linux AMD64 en ECR,
crea el servicio con cero tareas, ejecuta Flyway con esa misma imagen y comprueba su código de salida.
Solo después inicia el servicio y espera su estado saludable. Terraform muestra sus planes y pide
la confirmación habitual antes de crear recursos. Si falla la migración, el servicio permanece detenido.
No uses este script sobre un servicio activo; para actualizar usa GitHub Actions o `deploy_ecs.py`.
Al terminar, guarda `image_uri` y `start_service=true` en tu archivo tfvars como indica el script.
Las etiquetas ECR son inmutables: usa una etiqueta nueva si repites un intento que ya publicó imagen.

### Actualizaciones y configuración de GitHub

Crea el entorno **aws-demo**, limita sus despliegues a la rama `main` y configura las variables
descritas abajo con los valores de `terraform output`. Si cambias `github_environment`, cambia también
`environment` y `concurrency.group` en el workflow. `github_branch` indica la rama que debes permitir
en las reglas de protección del entorno; AWS confía en el entorno, no recibe esa rama en el subject.
Si tu repositorio utiliza IDs inmutables en su subject OIDC, configura `github_oidc_subject` con
el valor exacto. Consulta [la documentación de OIDC de GitHub](https://docs.github.com/en/actions/how-tos/secure-your-work/security-harden-deployments/oidc-in-aws).

El workflow comprueba las pruebas, publica la imagen y ejecuta la migración **antes** de actualizar
el servicio. Serializa los despliegues, mantiene el número de tareas actual y comprueba que la revisión
solicitada quedó activa: que ECS haya vuelto a la revisión anterior no se informa como éxito.
Ante un fallo restaura la revisión previa y espera su recuperación. ECS también tiene activado
el [circuit breaker con rollback](https://docs.aws.amazon.com/AmazonECS/latest/developerguide/deployment-circuit-breaker.html).
El resultado se conserva en el artefacto `deployment-report`.

Para actualizar desde una terminal autenticada, publica primero una imagen ECR con etiqueta nueva:

```powershell
python scripts/deploy_ecs.py --cluster cloudshop-demo --service cloudshop-demo `
  --migration-task cloudshop-demo-migrate --image CUENTA.dkr.ecr.us-east-1.amazonaws.com/cloudshop-demo:COMMIT
```

Las migraciones deben ser compatibles con la revisión anterior mientras conviven las tareas.
El rollback revierte la aplicación; no deshace cambios de esquema ni elimina datos.
La comprobación de readiness incluye la conexión a MySQL; liveness se mantiene independiente.
El cierre graceful deja hasta 25 segundos para terminar solicitudes antes de salir.

Comprobaciones realizadas en esta revisión: build Maven y 18 pruebas de aplicación correctas,
10 pruebas de automatización con respuestas AWS simuladas y validación Terraform correcta.
No se ha creado infraestructura ni se ha verificado el contenedor en AWS. En esta máquina faltan
Docker y AWS CLI. El pago real sigue pendiente de una integración con una pasarela.

Terraform está en [infra/terraform](infra/terraform). Se requiere una cuenta AWS, AWS CLI, Terraform 1.10 o posterior, Docker, `jq`, una zona de Route 53 y un dominio. Los siguientes comandos Bash usan **us-east-1**. Revisa el plan y el costo antes de cualquier `apply`; crear estos recursos genera cargos.

```bash
cp infra/terraform/terraform.tfvars.example infra/terraform/terraform.tfvars
# Edita región, dominio, zona Route 53, repositorio GitHub y nombre de imagen.
export TF_STATE_BUCKET=nombre-unico-para-estado-cloudshop
aws s3api create-bucket --bucket "$TF_STATE_BUCKET" --region us-east-1
aws s3api put-bucket-versioning --bucket "$TF_STATE_BUCKET" --versioning-configuration Status=Enabled
aws s3api put-bucket-encryption --bucket "$TF_STATE_BUCKET" --server-side-encryption-configuration '{"Rules":[{"ApplyServerSideEncryptionByDefault":{"SSEAlgorithm":"AES256"}}]}'
aws s3api put-public-access-block --bucket "$TF_STATE_BUCKET" --public-access-block-configuration BlockPublicAcls=true,IgnorePublicAcls=true,BlockPublicPolicy=true,RestrictPublicBuckets=true
terraform -chdir=infra/terraform init -backend-config="bucket=$TF_STATE_BUCKET" -backend-config="key=cloudshop/demo.tfstate" -backend-config="region=us-east-1" -backend-config="use_lockfile=true"
terraform -chdir=infra/terraform fmt -check -recursive
terraform -chdir=infra/terraform validate
terraform -chdir=infra/terraform plan -var-file=terraform.tfvars
```

Si la cuenta ya tiene el proveedor OIDC de GitHub, fija `github_oidc_provider_arn` en `terraform.tfvars`. El estado remoto contiene la contraseña generada del usuario de aplicación: restringe el acceso al bucket y conserva su cifrado y versionado.

### Primer despliegue

El primer `apply` crea ECR. Se publica la imagen antes de crear el servicio. La aplicación inicia con cero tareas hasta que la migración termina correctamente.

```bash
terraform -chdir=infra/terraform apply -target=aws_ecr_repository.app -var-file=terraform.tfvars
ECR_URL=$(terraform -chdir=infra/terraform output -raw ecr_repository_url)
REGISTRY=${ECR_URL%%/*}
IMAGE_URI="$ECR_URL:$(git rev-parse HEAD)"
aws ecr get-login-password --region us-east-1 | docker login --username AWS --password-stdin "$REGISTRY"
docker build -t "$IMAGE_URI" .
docker push "$IMAGE_URI"
terraform -chdir=infra/terraform plan -var-file=terraform.tfvars -var="image_uri=$IMAGE_URI"
terraform -chdir=infra/terraform apply -var-file=terraform.tfvars -var="image_uri=$IMAGE_URI"
CLUSTER=$(terraform -chdir=infra/terraform output -raw ecs_cluster_name)
MIGRATION_TASK=$(terraform -chdir=infra/terraform output -raw ecs_migration_task_definition)
SERVICE=$(terraform -chdir=infra/terraform output -raw ecs_service_name)
python3 scripts/deploy_ecs.py --cluster "$CLUSTER" --service "$SERVICE" --migration-task "$MIGRATION_TASK" --image "$IMAGE_URI" --migrate-only
# Continúa solo si el comando anterior termina con código 0.
terraform -chdir=infra/terraform apply -var-file=terraform.tfvars -var="image_uri=$IMAGE_URI" -var=start_service=true
aws ecs wait services-stable --cluster "$CLUSTER" --services "$(terraform -chdir=infra/terraform output -raw ecs_service_name)"
```

La tarea de migración usa el secreto administrador de RDS, aplica Flyway y crea `cloudshop_app` con permisos solo de datos. La tarea web solo puede leer su propio secreto. ECS en subredes privadas usa endpoints de interfaz para **ECR API, ECR Docker, Secrets Manager y CloudWatch Logs**, más un endpoint S3 de gateway para las capas de imágenes; no depende de NAT. El ALB público usa certificado ACM validado por DNS. RDS, ECR, Secrets Manager y el estado remoto usan cifrado en reposo. Las alarmas CloudWatch cubren errores 5xx del ALB y destinos no saludables. [AWS explica los endpoints requeridos para Fargate](https://docs.aws.amazon.com/AmazonECS/latest/developerguide/vpc-endpoints.html).

Terraform genera la contraseña inicial del administrador y la guarda en Secrets Manager; configura `admin_email` en `terraform.tfvars` antes del despliegue. Tras iniciar el servicio, obtén la contraseña para el primer acceso con `aws secretsmanager get-secret-value --secret-id "$(terraform -chdir=infra/terraform output -raw admin_secret_arn)" --query SecretString --output text`. Restringe quién puede ejecutar ese comando. Reiniciar tareas no restablece la contraseña de una cuenta ya creada.

### GitHub Actions y reversión

[CI](.github/workflows/ci.yml) ejecuta build, pruebas JUnit, validación Terraform, escaneo Trivy y una prueba HTTP sobre MySQL con reinicio de la aplicación. [Deploy](.github/workflows/deploy.yml) se inicia manualmente desde `main`, usa OIDC, etiqueta ECR con el SHA del commit y actualiza ECS. Configura un entorno GitHub `aws-demo` con aprobación y estas variables de repositorio: `AWS_REGION`, `AWS_DEPLOY_ROLE_ARN`, `ECR_REPOSITORY_URL`, `ECS_CLUSTER`, `ECS_SERVICE`, `ECS_TASK_FAMILY`. Usa los valores de `terraform output`; `ECS_TASK_FAMILY` vale `cloudshop-demo` con los valores de ejemplo.

El workflow imprime la revisión anterior. Para revertir:

```bash
aws ecs update-service --cluster CLUSTER --service SERVICIO --task-definition ARN_REVISION_ANTERIOR
aws ecs wait services-stable --cluster CLUSTER --services SERVICIO
```

### Pruebas controladas de alta disponibilidad

Con `profile="alta_disponibilidad"`, registra la cookie `SESSION` de una sesión de prueba y un pedido propio confirmado. Estos scripts detienen recursos y solo deben ejecutarse en el entorno de demostración:

```bash
export ECS_CLUSTER=cloudshop-demo ECS_SERVICE=cloudshop-demo
export ORDER_URL=https://tienda.ejemplo.com/orders/ID_PEDIDO
export SESSION_COOKIE=VALOR_DE_LA_COOKIE_SESSION
bash scripts/ecs-failure-test.sh | tee ecs-failure.csv
```

El CSV incluye hora UTC, HTTP, número de tareas en ejecución y tiempo de recuperación. Para RDS, prepara un carrito y obtén del formulario de compra `addressId`, `checkoutToken` y `_csrf`; conserva el ID de un pedido ya pagado:

```bash
export RDS_ID=cloudshop-demo BASE_URL=https://tienda.ejemplo.com
export ADDRESS_ID=ID_DIRECCION CHECKOUT_TOKEN=UUID_DEL_FORMULARIO CSRF_TOKEN=TOKEN_DEL_FORMULARIO
export EXISTING_ORDER_ID=ID_PEDIDO_PAGADO
bash scripts/rds-failover-test.sh | tee rds-failover.csv
```

El script fuerza el failover de RDS Multi-AZ, repite la compra con el **mismo token** hasta que funcione, confirma el pago simulado y comprueba que el pedido anterior sigue accesible. Guarda los CSV como evidencia. Ninguna de estas pruebas AWS se ha ejecutado en este repositorio.

### Costos orientativos y limpieza

Estimación de **us-east-1**, 730 horas al mes y tráfico bajo; incluye ALB, Fargate, RDS, cuatro endpoints de interfaz en dos zonas, IPv4 y secretos. No incluye dominio, impuestos, transferencia variable ni cargos de logs/almacenamiento superiores a los mínimos:

| Perfil | Configuración | Estimación mensual |
|---|---|---:|
| `economico` | 1 tarea de 0.5 vCPU/1 GiB, RDS `db.t4g.micro` Single-AZ | **USD 110–170** |
| `alta_disponibilidad` | 2 tareas de 0.5 vCPU/1 GiB, RDS `db.t4g.small` Multi-AZ | **USD 180–300** |

Son rangos de planificación, no una cotización. Comprueba los importes de tu cuenta y región en [AWS Pricing Calculator](https://calculator.aws/). Como referencia, [AWS publica tarifas de Fargate y ALB](https://docs.aws.amazon.com/solutions/latest/prebid-server-deployment-on-aws/cost1.html), [PrivateLink se cobra por endpoint y zona](https://aws.amazon.com/vpc/pricing/) y [RDS cambia según instancia, almacenamiento y Multi-AZ](https://aws.amazon.com/rds/mysql/pricing/).

Antes de destruir, guarda datos y comprueba la copia. En alta disponibilidad desactiva temporalmente la protección de borrado con `terraform -chdir=infra/terraform apply -var-file=terraform.tfvars -var="image_uri=$IMAGE_URI" -var=start_service=false -var=allow_destroy=true`. Luego ejecuta `terraform -chdir=infra/terraform destroy -var-file=terraform.tfvars -var="image_uri=$IMAGE_URI" -var=allow_destroy=true`. El snapshot final de RDS y el bucket S3 de estado quedan fuera de la destrucción automática; revísalos y elimínalos manualmente solo cuando ya no necesites la copia.

## Evidencias y límites observados

| Competencia | Archivos / comando | Resultado observado |
|---|---|---|
| Aplicación | `mvnw.cmd verify`, [PurchaseFlowTests.java](src/test/java/com/example/Ecommerce_Shop/pe/cloudshop/web/PurchaseFlowTests.java), [AdminPanelTests.java](src/test/java/com/example/Ecommerce_Shop/pe/cloudshop/web/AdminPanelTests.java) | 21 pruebas JUnit con H2, Flyway y mocks de concurrencia; se verificaron compra, pago idempotente, páginas admin, roles, CSRF y arranque simultáneo del administrador. |
| Infraestructura como código | [infra/terraform](infra/terraform), `terraform fmt`, `terraform init -backend=false`, `terraform validate` | Formato aplicado; validación exitosa con AWS provider 6.73.0 y random 3.9.1. No se ejecutó `plan` con credenciales AWS ni `apply`. |
| Contenedores y MySQL | [Dockerfile](Dockerfile), [compose.yaml](compose.yaml), [smoke.py](scripts/smoke.py) | Docker no está instalado en esta máquina; build y Compose quedan pendientes. El recorrido HTTP sí pasó contra una instancia MySQL 8.0.46 aislada en `target/`, con migraciones Flyway y usuario de aplicación limitado a datos. |
| Automatización | [ci.yml](.github/workflows/ci.yml), [deploy.yml](.github/workflows/deploy.yml) | Workflows preparados. El directorio actual no tiene `.git` ni conexión a un repositorio GitHub para ejecutarlos. |
| Seguridad | [WebSecurityConfiguration.java](src/main/java/com/example/Ecommerce_Shop/pe/cloudshop/config/WebSecurityConfiguration.java), migración, Terraform IAM | BCrypt, CSRF, comprobación de dueño y roles probados localmente; permisos y secretos AWS declarados, pendientes de prueba en cuenta. |
| Alta disponibilidad | Sesión JDBC, [ecs-failure-test.sh](scripts/ecs-failure-test.sh), [rds-failover-test.sh](scripts/rds-failover-test.sh) | Tras reiniciar la aplicación local, el mismo cookie de sesión abrió el pedido pagado con HTTP 200 en MySQL. Pérdida de tarea ECS y failover RDS pendientes de AWS. |

Perfil, favoritos, direcciones, reseñas y notificaciones tienen pantallas y controladores JSON.
La integración real con Culqi y las pruebas de carga quedan fuera de esta demostración.

