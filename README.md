# AulaLógica Web — Aprende Java con tu gato

Página web local para aprender Java estilo Duolingo. Cada estudiante recibe un **gato al azar** que
tiene que cuidar: sus barras bajan mientras está activo en la página y se pone feliz cuando responde bien.

- **Backend:** Java puro (servidor `HttpServer` que ya viene en el JDK). No necesita Maven, Spring ni librerías.
- **Frontend:** HTML, CSS y JavaScript (sin frameworks). El gato se dibuja en un `<canvas>`, sin imágenes.
- **Datos:** en tu PC, los usuarios se guardan en archivos dentro de `datos/usuarios/`. Publicada en internet,
  se guardan en una base de datos **PostgreSQL** (Neon) usando **JDBC**. La materia está en `contenido/`.

## Requisitos

1. **JDK 17 o superior** (probado con JDK 21). Comprueba en PowerShell:
   ```powershell
   java -version
   javac -version
   ```
2. **Visual Studio Code** con la extensión **Extension Pack for Java** (`vscjava.vscode-java-pack`).

## Cómo abrirlo en VS Code

1. Descomprime `AulaLogicaWeb.zip`.
2. En VS Code: **File → Open Folder…** y elige la carpeta `AulaLogicaWeb` (la que contiene `src`, `web` y `contenido`).
3. Espera a que Java termine de cargar (abajo a la derecha dice *Java: Ready*).
4. Ve a **Run and Debug** (Ctrl + Shift + D), elige **"AulaLógica (abre el navegador)"** y presiona ▶.
5. Se abre el navegador en **http://localhost:8080**. Si no se abre solo, copia esa dirección en Chrome o Edge.
6. Para detenerla: botón **Stop** (cuadrado rojo) de VS Code.

> Si el puerto 8080 está ocupado, el programa prueba 8081, 8082… La dirección exacta aparece en la terminal.

## Cómo ejecutarlo desde PowerShell (opcional)

Dentro de la carpeta `AulaLogicaWeb`:

```powershell
javac -encoding UTF-8 -d out -sourcepath src src/ec/edu/uta/aulalogica/Main.java
java -cp out ec.edu.uta.aulalogica.Main
```

Pruebas automáticas de la lógica (69 pruebas):

```powershell
javac -encoding UTF-8 -d out -sourcepath src src/ec/edu/uta/aulalogica/pruebas/PruebasAulaLogica.java
java -cp out ec.edu.uta.aulalogica.pruebas.PruebasAulaLogica
```

## ¿Por qué en tu PC es `http://localhost` y no `https`?

Para `https` hace falta un certificado. Uno creado en tu propia PC no lo valida nadie, así que el navegador
mostraría el aviso "La conexión no es privada". En tu PC la página solo escucha en `127.0.0.1`:
nadie de la red puede entrar, y los navegadores tratan `http://localhost` como un sitio seguro.
Cuando la publicas en Render, Render pone el `https` con un certificado válido.

## Publicarla en internet (link para cualquier laptop)

Se usan dos servicios gratuitos:

| Servicio | Para qué | Plan gratis |
|---|---|---|
| **Neon** (neon.com) | Base de datos PostgreSQL donde se guardan cuentas, progreso y gatos. | 1 GB, no caduca. |
| **Render** (render.com) | Ejecuta el servidor Java y da el link `https://….onrender.com`. | Se duerme tras 15 min sin visitas; la primera visita después tarda hasta ~1 min. |

Además necesitas una cuenta de **GitHub** y **Git** instalado (`git --version` en PowerShell).

### Paso 1 — Crear la base de datos en Neon
1. Entra a https://neon.com y crea una cuenta (puedes usar tu cuenta de GitHub).
2. Crea un proyecto llamado `aulalogica`. En la región elige **AWS US East (Ohio)**.
3. Pulsa **Connect**, **apaga "Connection pooling"** y copia la cadena que empieza con `postgresql://`.
4. Esa cadena tiene tu contraseña: **no la subas a GitHub ni la compartas en chats**.

(Opcional) Probarla desde tu PC: copia `.env.ejemplo` como `.env`, pega tu cadena en `DATABASE_URL=` y en
VS Code ejecuta **"AulaLógica con base de datos (.env)"**. En la terminal debe salir
`Datos guardados en: PostgreSQL en ...`. El archivo `.env` no se sube a GitHub.

### Paso 2 — Subir el proyecto a GitHub
1. En https://github.com crea un repositorio vacío llamado `aulalogica` (sin README).
2. En PowerShell, dentro de la carpeta `AulaLogicaWeb` (cambia `TU_USUARIO`):
   ```powershell
   git init
   git add .
   git commit -m "AulaLogica web"
   git branch -M main
   git remote add origin https://github.com/TU_USUARIO/aulalogica.git
   git push -u origin main
   ```
   Si Git pide tu nombre la primera vez:
   ```powershell
   git config --global user.name "Tu Nombre"
   git config --global user.email "tu@correo.com"
   ```
3. Comprueba que **no** se subieron `datos/` ni `.env`:
   ```powershell
   git ls-files | Select-String "datos/|\.env$"
   ```
   No debe mostrar nada.

### Paso 3 — Publicar en Render
1. Entra a https://render.com y crea una cuenta con **GitHub**.
2. **New → Web Service** y elige el repositorio `aulalogica`.
3. Configura:
   - **Name:** `aulalogica` (el link será `https://aulalogica.onrender.com` si el nombre está libre).
   - **Region:** Ohio (US East), la misma zona que Neon.
   - **Language/Runtime:** Docker (lo detecta por el `Dockerfile`).
   - **Instance Type:** Free.
   - **Environment Variables:** agrega `DATABASE_URL` y pega la cadena de Neon.
   - (Opcional, en *Advanced*) **Health Check Path:** `/salud`.
4. Pulsa **Create Web Service** y espera a que termine (3 a 5 minutos la primera vez).
5. En **Logs** debe aparecer:
   ```
   AulaLogica esta lista en https://aulalogica.onrender.com/
   Datos guardados en: PostgreSQL en ep-....neon.tech/neondb
   ```
6. Abre el link desde cualquier laptop o celular.

### Paso 4 — Comprobar que guarda los datos
1. Crea una cuenta en la página, lee una lección y responde un ejercicio.
2. En Render pulsa **Manual Deploy → Deploy latest commit** (esto reinicia el servidor).
3. Vuelve a entrar con tu usuario: tu gato, puntos y progreso deben seguir ahí.
4. En Neon, en **Tables**, verás la tabla `usuarios` con una fila por cuenta.

### Cómo actualizarla
Cada vez que cambies algo:
```powershell
git add .
git commit -m "Describe el cambio"
git push
```
Render vuelve a publicarla solo.

### Qué cambia cuando está en internet
- El servidor escucha en `0.0.0.0` y en el puerto que da Render (`PORT`); solo acepta su propio dominio.
- Las cookies llevan `Secure` (solo viajan por https) y se envía `Strict-Transport-Security`.
- Máximo 30 cuentas nuevas por hora desde una misma conexión (un aula entera comparte la misma IP).
- Si Render reinicia o duerme el servidor, las sesiones abiertas se cierran: cada uno vuelve a iniciar sesión
  y **no pierde nada**, porque todo está en la base de datos.
- El latido del gato se guarda como máximo una vez por minuto para no gastar la base de datos.

### Variables de entorno
| Variable | Quién la pone | Para qué |
|---|---|---|
| `PORT` | Render | Puerto del servidor. Si existe, se activa el "modo internet". |
| `RENDER_EXTERNAL_HOSTNAME` | Render | Dominio público permitido (por ejemplo `aulalogica.onrender.com`). |
| `DATABASE_URL` | Tú | Cadena de conexión de Neon. Si no existe, se usan archivos. |
| `AULA_DOMINIO` | Opcional | Otro dominio, si algún día usas uno propio. |

## Cómo funciona

| Parte | Regla |
|---|---|
| Unidades | 14 unidades de Java. La Unidad 1 está abierta; las demás se desbloquean al aprobar el examen anterior. |
| Cada unidad | Materia (3 lecciones), práctica (6 ejercicios) y examen final (5 preguntas). |
| Ejercicios | Opción múltiple (A, B, C, D), completar código y completar la frase. |
| Examen | Se habilita al leer toda la materia y resolver toda la práctica. Se aprueba con **70 %**. |
| Puntos | Lección 10 · ejercicio 10 (la primera vez) · examen aprobado 50 · examen perfecto +25. Cada 150 puntos subes de nivel. |
| Gato | Al registrarte te toca uno de 12 gatos al azar. Puedes ponerle nombre. |
| Barras del gato | Comida, limpieza, cariño y felicidad bajan **solo mientras estás activo** en la página. Si no mueves el mouse ni el teclado por 2 minutos, o cambias de pestaña, se duerme y dejan de bajar. |
| Cuidados | Acariciar, bañar, alimentar (gasta croquetas) y jugar. Cada respuesta correcta lo pone feliz y da 1 croqueta; aprobar un examen da 5. |

## Seguridad

- Contraseñas guardadas con **PBKDF2-SHA256** (120 000 iteraciones y sal aleatoria). Nunca en texto plano.
- La contraseña de la base de datos solo vive en la variable de entorno `DATABASE_URL`, nunca en el código.
- Las consultas a la base de datos usan `PreparedStatement` (evita la inyección SQL).
- Sesión con cookie `HttpOnly` y `SameSite=Strict`; cada acción lleva un token **CSRF**.
- Tras 5 intentos fallidos de inicio de sesión, la cuenta espera 60 segundos.
- Las respuestas correctas **nunca se envían al navegador**: el servidor corrige. Por eso no se puede hacer trampa
  con las herramientas de desarrollador, y una unidad bloqueada responde *403* aunque escribas la dirección.
- En tu PC, el servidor solo acepta conexiones de tu propia computadora.

## Estructura

```
AulaLogicaWeb/
├── src/ec/edu/uta/aulalogica/
│   ├── Main.java            ← arranca el servidor y abre el navegador
│   ├── modelo/              ← Usuario, Unidad, Ejercicio, Mascota, Progreso…
│   ├── Configuracion.java   ← decide si corre en tu PC o en internet (variables de entorno)
│   ├── repositorio/         ← lee la materia; guarda usuarios en archivos o en PostgreSQL
│   │                          (AlmacenArchivos / AlmacenPostgres)
│   ├── servicio/            ← reglas: registro, progreso, logros, gato
│   ├── web/                 ← servidor HTTP, API JSON y sesiones
│   └── pruebas/             ← pruebas automáticas
├── web/                     ← la página: index.html, css/, js/ (gato.js dibuja al gato)
├── contenido/               ← materia y ejercicios (unidad01.txt … unidad14.txt) y gatos.txt
├── lib/                     ← driver JDBC de PostgreSQL (solo se usa en internet)
├── Dockerfile               ← cómo Render compila y ejecuta la página
├── .env.ejemplo             ← modelo para probar la base de datos desde tu PC
└── datos/                   ← se crea solo: cuentas de los usuarios (no lo subas a GitHub)
```

Para cambiar la materia o agregar ejercicios, edita los archivos de `contenido/` siguiendo
`contenido/LEEME-FORMATO.txt` y reinicia el programa.

## Problemas comunes

- **"No se encontraron las carpetas 'contenido' y 'web'"**: abriste en VS Code otra carpeta. Abre exactamente `AulaLogicaWeb`.
- **La página dice "No hay conexión con el servidor"**: el programa está detenido. Vuelve a darle ▶ en VS Code.
- **Quiero empezar de cero**: detén el programa y borra la carpeta `datos`.
- **En Render sale "No se pudo conectar con la base de datos (DATABASE_URL)"**: revisa que pegaste la cadena
  completa de Neon, sin espacios, en la variable `DATABASE_URL`.
- **El link tarda en abrir**: en el plan gratis Render duerme el servidor tras 15 minutos sin visitas.
  Espera un minuto y se abre; los datos no se pierden.
