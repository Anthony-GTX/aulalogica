package ec.edu.uta.aulalogica.servicio;

import ec.edu.uta.aulalogica.modelo.Usuario;
import ec.edu.uta.aulalogica.repositorio.UsuarioRepositorio;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.io.IOException;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Registro e inicio de sesión.
 * Las contraseñas se protegen con PBKDF2 (HmacSHA256, 120 000 iteraciones y sal aleatoria),
 * que viene incluido en Java: no se guarda nunca la contraseña real.
 */
public class AuthServicio {

    private static final int ITERACIONES = 120_000;
    private static final int LARGO_CLAVE_BITS = 256;
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    /** Nombres que Windows no permite como nombre de archivo. */
    private static final Set<String> RESERVADOS = Set.of("con", "prn", "aux", "nul",
            "com1", "com2", "com3", "com4", "com5", "com6", "com7", "com8", "com9",
            "lpt1", "lpt2", "lpt3", "lpt4", "lpt5", "lpt6", "lpt7", "lpt8", "lpt9");

    /** Resultado de un registro: errores por campo o el usuario creado. */
    public static final class Registro {
        private final Map<String, String> errores = new LinkedHashMap<>();
        private Usuario usuario;

        public boolean exitoso() {
            return errores.isEmpty() && usuario != null;
        }

        public Map<String, String> getErrores() {
            return errores;
        }

        public Usuario getUsuario() {
            return usuario;
        }
    }

    private final UsuarioRepositorio repositorio;
    private final GatoServicio gatos;
    private final SecureRandom aleatorio = new SecureRandom();

    public AuthServicio(UsuarioRepositorio repositorio, GatoServicio gatos) {
        this.repositorio = repositorio;
        this.gatos = gatos;
    }

    public Registro registrar(String nombre, String usuario, String correo, char[] clave, char[] confirmacion) {
        Registro r = new Registro();
        String n = nombre == null ? "" : nombre.strip().replaceAll("\\s+", " ");
        String u = usuario == null ? "" : usuario.strip();
        String c = correo == null ? "" : correo.strip().toLowerCase(Locale.ROOT);
        try {
            if (n.isEmpty()) {
                r.errores.put("nombre", "Escribe tu nombre.");
            } else if (n.length() < 2 || n.length() > 40) {
                r.errores.put("nombre", "El nombre debe tener entre 2 y 40 caracteres.");
            } else if (!n.matches("[\\p{L} .'-]+")) {
                r.errores.put("nombre", "Usa solo letras y espacios.");
            }

            if (u.isEmpty()) {
                r.errores.put("usuario", "Elige un nombre de usuario.");
            } else if (!u.matches("[A-Za-z0-9_]{3,20}")) {
                r.errores.put("usuario", "De 3 a 20 caracteres: letras, números o _ (sin espacios ni tildes).");
            } else if (RESERVADOS.contains(u.toLowerCase(Locale.ROOT))) {
                r.errores.put("usuario", "Ese nombre de usuario no está disponible.");
            } else if (repositorio.existeUsuario(u)) {
                r.errores.put("usuario", "Ese usuario ya está registrado.");
            }

            if (c.isEmpty()) {
                r.errores.put("correo", "Escribe tu correo.");
            } else if (!c.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]{2,}") || c.length() > 80) {
                r.errores.put("correo", "El correo no tiene un formato válido (ejemplo: ana@correo.com).");
            } else if (repositorio.existeCorreo(c)) {
                r.errores.put("correo", "Ese correo ya está registrado.");
            }

            if (clave == null || clave.length < 8) {
                r.errores.put("clave", "La contraseña debe tener al menos 8 caracteres.");
            } else if (!tieneLetraYNumero(clave)) {
                r.errores.put("clave", "Incluye al menos una letra y un número.");
            }
            if (confirmacion == null || !Arrays.equals(clave, confirmacion)) {
                r.errores.put("confirmacion", "Las contraseñas no coinciden.");
            }
            if (!r.errores.isEmpty()) {
                return r;
            }

            byte[] sal = new byte[16];
            aleatorio.nextBytes(sal);
            Usuario nuevo = new Usuario();
            nuevo.setUsuario(u);
            nuevo.setNombre(n);
            nuevo.setCorreo(c);
            nuevo.setSal(Base64.getEncoder().encodeToString(sal));
            nuevo.setHash(generarHash(clave, sal));
            String ahora = LocalDateTime.now().format(FECHA);
            nuevo.setFechaRegistro(ahora);
            nuevo.setUltimoAcceso(ahora);
            nuevo.setMascota(gatos.crearMascotaAleatoria());
            nuevo.getProgreso().registrarActividad("Creaste tu cuenta y conociste a " + nuevo.getMascota().getNombre());
            repositorio.guardar(nuevo);
            r.usuario = nuevo;
        } catch (IOException e) {
            r.errores.put("general", "No se pudo guardar la cuenta: " + e.getMessage());
        } finally {
            limpiar(clave);
            limpiar(confirmacion);
        }
        return r;
    }

    /** Acepta el nombre de usuario o el correo. Devuelve vacío si los datos no coinciden. */
    public Optional<Usuario> iniciarSesion(String identificador, char[] clave) {
        try {
            String id = identificador == null ? "" : identificador.strip();
            if (id.isEmpty() || clave == null || clave.length == 0) {
                return Optional.empty();
            }
            Optional<Usuario> encontrado = id.contains("@")
                    ? repositorio.buscarPorCorreo(id)
                    : (id.matches("[A-Za-z0-9_]{1,40}") ? repositorio.buscarPorUsuario(id) : Optional.empty());
            if (encontrado.isEmpty()) {
                // Calculamos un hash igual, para que tarde lo mismo exista o no el usuario.
                generarHash(clave, new byte[16]);
                return Optional.empty();
            }
            Usuario u = encontrado.get();
            byte[] sal = Base64.getDecoder().decode(u.getSal());
            byte[] esperado = Base64.getDecoder().decode(u.getHash());
            byte[] calculado = Base64.getDecoder().decode(generarHash(clave, sal));
            if (!MessageDigest.isEqual(esperado, calculado)) {
                return Optional.empty();
            }
            u.setUltimoAcceso(LocalDateTime.now().format(FECHA));
            if (u.getMascota() == null) {
                u.setMascota(gatos.crearMascotaAleatoria());
            }
            return Optional.of(u);
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        } finally {
            limpiar(clave);
        }
    }

    static String generarHash(char[] clave, byte[] sal) {
        PBEKeySpec spec = new PBEKeySpec(clave, sal, ITERACIONES, LARGO_CLAVE_BITS);
        try {
            SecretKeyFactory fabrica = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            return Base64.getEncoder().encodeToString(fabrica.generateSecret(spec).getEncoded());
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("PBKDF2 no está disponible en esta JVM", e);
        } finally {
            spec.clearPassword();
        }
    }

    private static boolean tieneLetraYNumero(char[] clave) {
        boolean letra = false;
        boolean numero = false;
        for (char ch : clave) {
            letra |= Character.isLetter(ch);
            numero |= Character.isDigit(ch);
        }
        return letra && numero;
    }

    private static void limpiar(char[] arreglo) {
        if (arreglo != null) {
            Arrays.fill(arreglo, '\0');
        }
    }
}
