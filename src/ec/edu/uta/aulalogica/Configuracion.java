package ec.edu.uta.aulalogica;

import java.util.Locale;

/**
 * Cómo se ejecuta AulaLógica, según las variables de entorno.
 *
 * <ul>
 *   <li><b>En tu PC</b> (no hay variable PORT): escucha solo en http://localhost:8080 y guarda en archivos.</li>
 *   <li><b>En internet</b> (Render define PORT): escucha en 0.0.0.0:PORT, usa cookies seguras (https)
 *       y guarda en PostgreSQL si existe DATABASE_URL.</li>
 * </ul>
 *
 * Variables que lee:
 * PORT, DATABASE_URL, AULA_DOMINIO (opcional) y RENDER_EXTERNAL_HOSTNAME (la pone Render).
 * Las contraseñas viven solo en variables de entorno, nunca en el código.
 */
public record Configuracion(boolean enInternet, int puerto, String dominio, String baseDatos) {

    public static Configuracion desdeEntorno() {
        String port = vacioANulo(System.getenv("PORT"));
        boolean enInternet = port != null;
        int puerto = 8080;
        if (port != null) {
            try {
                puerto = Integer.parseInt(port);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("La variable PORT no es un número: " + port);
            }
        }
        String dominio = vacioANulo(System.getenv("AULA_DOMINIO"));
        if (dominio == null) {
            dominio = vacioANulo(System.getenv("RENDER_EXTERNAL_HOSTNAME"));
        }
        if (dominio != null) {
            dominio = dominio.toLowerCase(Locale.ROOT).replaceFirst("^https?://", "").replaceFirst("/.*$", "");
        }
        return new Configuracion(enInternet, puerto, dominio, vacioANulo(System.getenv("DATABASE_URL")));
    }

    /** Nunca muestra DATABASE_URL: contiene la contraseña de la base de datos. */
    @Override
    public String toString() {
        return "Configuracion[enInternet=" + enInternet + ", puerto=" + puerto + ", dominio=" + dominio
                + ", baseDatos=" + (baseDatos == null ? "no" : "sí (oculta)") + "]";
    }

    private static String vacioANulo(String s) {
        return s == null || s.isBlank() ? null : s.strip();
    }
}
