package ec.edu.uta.aulalogica.web;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.BindException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Servidor web, usando el HttpServer que ya trae el JDK (no hace falta instalar nada).
 * - En tu PC solo escucha en 127.0.0.1: nadie más en la red puede entrar.
 * - Publicado en internet escucha en 0.0.0.0 (Render pone delante el https) y solo acepta su dominio.
 * - /api/... lo atiende ApiControlador (JSON).
 * - Todo lo demás son archivos de la carpeta "web" (HTML, CSS, JavaScript).
 */
public class ServidorWeb {

    private static final Map<String, String> TIPOS = Map.of(
            "html", "text/html; charset=utf-8",
            "css", "text/css; charset=utf-8",
            "js", "text/javascript; charset=utf-8",
            "svg", "image/svg+xml",
            "png", "image/png",
            "json", "application/json; charset=utf-8",
            "txt", "text/plain; charset=utf-8");

    private static final String CSP = "default-src 'self'; img-src 'self' data:; style-src 'self' 'unsafe-inline'; "
            + "script-src 'self'; connect-src 'self'; frame-ancestors 'none'; base-uri 'self'; form-action 'self'";

    private final HttpServer servidor;
    private final ExecutorService hilos;
    private final ApiControlador api;
    private final Path raiz;
    private final int puerto;
    private final boolean enInternet;
    private final String dominio;

    private ServidorWeb(HttpServer servidor, ApiControlador api, Path raiz, boolean enInternet, String dominio) {
        this.servidor = servidor;
        this.api = api;
        this.raiz = raiz.toAbsolutePath().normalize();
        this.puerto = servidor.getAddress().getPort();
        this.enInternet = enInternet;
        this.dominio = dominio;
        this.hilos = Executors.newFixedThreadPool(enInternet ? 16 : 8);
        servidor.createContext("/", this::atender);
        servidor.setExecutor(hilos);
    }

    /** Inicia el servidor en el primer puerto libre desde el indicado (8080, 8081, ...). */
    public static ServidorWeb iniciar(int puertoInicial, ApiControlador api, Path raiz) throws IOException {
        IOException ultimo = null;
        for (int p = puertoInicial; p < puertoInicial + 10; p++) {
            try {
                HttpServer s = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), p), 0);
                ServidorWeb web = new ServidorWeb(s, api, raiz, false, null);
                s.start();
                return web;
            } catch (BindException e) {
                ultimo = e;
            }
        }
        throw new IOException("No hay puertos libres entre " + puertoInicial + " y " + (puertoInicial + 9), ultimo);
    }

    /**
     * Inicia el servidor para internet: escucha en 0.0.0.0 en el puerto exacto que da la plataforma.
     * @param dominio nombre público (por ejemplo aulalogica.onrender.com); si es null se acepta cualquiera.
     */
    public static ServidorWeb iniciarEnInternet(int puerto, String dominio, ApiControlador api, Path raiz)
            throws IOException {
        HttpServer s = HttpServer.create(new InetSocketAddress("0.0.0.0", puerto), 0);
        ServidorWeb web = new ServidorWeb(s, api, raiz, true, dominio);
        s.start();
        return web;
    }

    public int puerto() {
        return puerto;
    }

    public String direccion() {
        if (enInternet) {
            return dominio != null ? "https://" + dominio + "/" : "http://0.0.0.0:" + puerto + "/";
        }
        return "http://localhost:" + puerto + "/";
    }

    public void detener() {
        servidor.stop(0);
        hilos.shutdownNow();
    }

    // ------------------------------------------------------------- atención

    private void atender(HttpExchange ex) {
        try (ex) {
            Headers h = ex.getResponseHeaders();
            h.set("X-Content-Type-Options", "nosniff");
            h.set("X-Frame-Options", "DENY");
            h.set("Referrer-Policy", "no-referrer");
            h.set("Content-Security-Policy", CSP);
            String ruta = ex.getRequestURI().getPath();
            if (enInternet) {
                // Obliga al navegador a usar siempre https en este dominio.
                h.set("Strict-Transport-Security", "max-age=31536000");
                if (ruta.equals("/salud")) {
                    // Para que la plataforma compruebe que el servidor está vivo.
                    enviar(ex, 200, "text/plain; charset=utf-8", "ok".getBytes(StandardCharsets.UTF_8));
                    return;
                }
            }

            // Protección contra "DNS rebinding": solo se aceptan los nombres permitidos.
            if (!hostValido(ex.getRequestHeaders().getFirst("Host"))) {
                enviar(ex, 403, "text/plain; charset=utf-8", "Acceso no permitido.".getBytes(StandardCharsets.UTF_8));
                return;
            }
            if (ruta.startsWith("/api/")) {
                atenderApi(ex);
            } else {
                atenderArchivo(ex, ruta);
            }
        } catch (Exception e) {
            System.err.println("Error atendiendo " + ex.getRequestURI() + ": " + e);
            try {
                enviar(ex, 500, "application/json; charset=utf-8",
                        Json.escribir(Json.obj("error", "Error interno del servidor.")).getBytes(StandardCharsets.UTF_8));
            } catch (IOException ignorado) {
                // La conexión ya se cerró.
            }
        }
    }

    private boolean hostValido(String host) {
        if (host == null || host.isBlank()) {
            return false;
        }
        if (enInternet) {
            return dominio == null || host.equalsIgnoreCase(dominio) || host.equalsIgnoreCase(dominio + ":443");
        }
        return host.equals("localhost:" + puerto) || host.equals("127.0.0.1:" + puerto);
    }

    /** ¿El encabezado Origin corresponde a esta misma página? */
    private boolean origenValido(String origen, String host) {
        if (origen == null) {
            return true;
        }
        if (enInternet) {
            return origen.equalsIgnoreCase("https://" + host);
        }
        return origen.equals("http://localhost:" + puerto) || origen.equals("http://127.0.0.1:" + puerto);
    }

    /** IP del visitante. En internet llega en X-Forwarded-For porque Render hace de intermediario. */
    private String ipCliente(HttpExchange ex) {
        if (enInternet) {
            String reenviada = ex.getRequestHeaders().getFirst("X-Forwarded-For");
            if (reenviada != null && !reenviada.isBlank()) {
                return reenviada.split(",")[0].strip();
            }
        }
        return ex.getRemoteAddress().getAddress().getHostAddress();
    }

    private void atenderApi(HttpExchange ex) throws IOException {
        ex.getResponseHeaders().set("Cache-Control", "no-store");
        String metodo = ex.getRequestMethod();
        if (!metodo.equals("GET") && !metodo.equals("POST")) {
            enviarJson(ex, new ApiControlador.Respuesta(405, Json.obj("error", "Método no permitido."), null));
            return;
        }
        if (metodo.equals("POST")) {
            // Las acciones solo se aceptan desde esta misma página.
            String origen = ex.getRequestHeaders().getFirst("Origin");
            if (!origenValido(origen, ex.getRequestHeaders().getFirst("Host"))) {
                enviarJson(ex, new ApiControlador.Respuesta(403, Json.obj("error", "Origen no permitido."), null));
                return;
            }
        }
        enviarJson(ex, api.atender(new Peticion(ex, ipCliente(ex))));
    }

    private void enviarJson(HttpExchange ex, ApiControlador.Respuesta r) throws IOException {
        if (r.cookie() != null) {
            ex.getResponseHeaders().add("Set-Cookie", r.cookie());
        }
        enviar(ex, r.estado(), "application/json; charset=utf-8",
                Json.escribir(r.cuerpo()).getBytes(StandardCharsets.UTF_8));
    }

    private void atenderArchivo(HttpExchange ex, String ruta) throws IOException {
        if (!ex.getRequestMethod().equals("GET") && !ex.getRequestMethod().equals("HEAD")) {
            enviar(ex, 405, "text/plain; charset=utf-8", "Método no permitido.".getBytes(StandardCharsets.UTF_8));
            return;
        }
        String limpia = URLDecoder.decode(ruta, StandardCharsets.UTF_8);
        if (limpia.equals("/")) {
            limpia = "/index.html";
        }
        Path archivo = raiz.resolve(limpia.substring(1)).normalize();
        // Impide salir de la carpeta "web" con rutas como /../datos
        if (!archivo.startsWith(raiz) || !Files.isRegularFile(archivo)) {
            enviar(ex, 404, "text/plain; charset=utf-8", "No encontrado.".getBytes(StandardCharsets.UTF_8));
            return;
        }
        String nombre = archivo.getFileName().toString();
        String ext = nombre.contains(".") ? nombre.substring(nombre.lastIndexOf('.') + 1).toLowerCase() : "";
        ex.getResponseHeaders().set("Cache-Control", "no-cache");
        enviar(ex, 200, TIPOS.getOrDefault(ext, "application/octet-stream"), Files.readAllBytes(archivo));
    }

    private static void enviar(HttpExchange ex, int estado, String tipo, byte[] cuerpo) throws IOException {
        ex.getResponseHeaders().set("Content-Type", tipo);
        boolean head = ex.getRequestMethod().equals("HEAD");
        ex.sendResponseHeaders(estado, head ? -1 : cuerpo.length);
        if (!head) {
            try (OutputStream out = ex.getResponseBody()) {
                out.write(cuerpo);
            }
        }
    }
}
