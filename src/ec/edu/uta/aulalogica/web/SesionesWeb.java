package ec.edu.uta.aulalogica.web;

import ec.edu.uta.aulalogica.modelo.Usuario;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Sesiones de los usuarios conectados.
 * Cada sesión tiene un identificador aleatorio (se guarda en una cookie HttpOnly)
 * y un token CSRF que el navegador debe enviar en cada acción.
 */
public class SesionesWeb {

    /** Una sesión dura 12 horas sin actividad. */
    private static final long DURACION_MS = 12L * 60 * 60 * 1000;

    public static final class SesionWeb {
        private final String id;
        private final String csrf;
        private final Usuario usuario;
        private volatile long ultimoUso = System.currentTimeMillis();

        SesionWeb(String id, String csrf, Usuario usuario) {
            this.id = id;
            this.csrf = csrf;
            this.usuario = usuario;
        }

        public String id() {
            return id;
        }

        public String csrf() {
            return csrf;
        }

        public Usuario usuario() {
            return usuario;
        }
    }

    private final SecureRandom azar = new SecureRandom();
    private final Map<String, SesionWeb> sesiones = new ConcurrentHashMap<>();
    /** Un solo objeto Usuario por cuenta, aunque haya varias pestañas abiertas. */
    private final Map<String, Usuario> conectados = new ConcurrentHashMap<>();

    private String aleatorio() {
        byte[] b = new byte[32];
        azar.nextBytes(b);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    }

    /** Crea una sesión nueva. Si la cuenta ya estaba conectada, reutiliza sus datos en memoria. */
    public SesionWeb crear(Usuario u) {
        Usuario compartido = conectados.computeIfAbsent(u.getUsuario().toLowerCase(), k -> u);
        SesionWeb s = new SesionWeb(aleatorio(), aleatorio(), compartido);
        sesiones.put(s.id, s);
        return s;
    }

    public SesionWeb buscar(String id) {
        if (id == null) {
            return null;
        }
        SesionWeb s = sesiones.get(id);
        if (s == null) {
            return null;
        }
        long ahora = System.currentTimeMillis();
        if (ahora - s.ultimoUso > DURACION_MS) {
            cerrar(id);
            return null;
        }
        s.ultimoUso = ahora;
        return s;
    }

    /** Usuario ya conectado (para que dos pestañas compartan el mismo progreso). */
    public Usuario conectado(String usuario) {
        return conectados.get(usuario.toLowerCase());
    }

    public void cerrar(String id) {
        SesionWeb s = sesiones.remove(id);
        if (s != null) {
            String clave = s.usuario.getUsuario().toLowerCase();
            boolean otra = sesiones.values().stream()
                    .anyMatch(o -> o.usuario.getUsuario().equalsIgnoreCase(clave));
            if (!otra) {
                conectados.remove(clave);
            }
        }
    }
}
