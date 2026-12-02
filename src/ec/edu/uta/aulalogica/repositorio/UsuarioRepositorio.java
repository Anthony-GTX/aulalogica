package ec.edu.uta.aulalogica.repositorio;

import ec.edu.uta.aulalogica.modelo.Mascota;
import ec.edu.uta.aulalogica.modelo.Progreso;
import ec.edu.uta.aulalogica.modelo.Usuario;

import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;

/**
 * Repositorio de usuarios: convierte una cuenta (Usuario, progreso y gato) en texto
 * con formato .properties y la guarda en un {@link AlmacenUsuarios}:
 * archivos en tu PC o una base de datos PostgreSQL cuando está publicada en internet.
 * La contraseña NUNCA se guarda: solo su hash (PBKDF2) y la sal.
 */
public class UsuarioRepositorio {

    private final AlmacenUsuarios almacen;

    /** Guarda en archivos dentro de la carpeta indicada (datos/usuarios). */
    public UsuarioRepositorio(Path carpeta) {
        this(new AlmacenArchivos(carpeta));
    }

    public UsuarioRepositorio(AlmacenUsuarios almacen) {
        this.almacen = almacen;
    }

    public AlmacenUsuarios getAlmacen() {
        return almacen;
    }

    public boolean existeUsuario(String usuario) {
        return buscarPorUsuario(usuario).isPresent();
    }

    public boolean existeCorreo(String correo) {
        return buscarPorCorreo(correo).isPresent();
    }

    public Optional<Usuario> buscarPorUsuario(String usuario) {
        try {
            return almacen.leer(usuario).map(this::leer);
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo leer el usuario " + usuario, e);
        }
    }

    public Optional<Usuario> buscarPorCorreo(String correo) {
        try {
            return almacen.leerPorCorreo(correo).map(this::leer);
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo buscar el correo", e);
        }
    }

    public List<Usuario> listarTodos() {
        List<Usuario> usuarios = new ArrayList<>();
        try {
            for (String texto : almacen.leerTodos()) {
                Usuario u = leer(texto);
                if (u != null) {
                    usuarios.add(u);
                }
            }
        } catch (IOException e) {
            System.err.println("No se pudo listar usuarios: " + e.getMessage());
        }
        return usuarios;
    }

    /** Guarda la cuenta (la crea o la reemplaza). */
    public void guardar(Usuario u) throws IOException {
        StringWriter texto = new StringWriter();
        aPropiedades(u).store(texto, "AulaLogica - datos del usuario (no editar a mano)");
        almacen.guardar(u.getUsuario(), u.getCorreo(), texto.toString());
    }

    // ------------------------------------------------------------------ lectura

    private Usuario leer(String texto) {
        Properties p = new Properties();
        try {
            p.load(new StringReader(texto));
        } catch (IOException | IllegalArgumentException e) {
            System.err.println("No se pudo interpretar una cuenta guardada: " + e.getMessage());
            return null;
        }
        Usuario u = new Usuario();
        u.setUsuario(p.getProperty("usuario"));
        u.setNombre(p.getProperty("nombre", ""));
        u.setCorreo(p.getProperty("correo", ""));
        u.setSal(p.getProperty("sal", ""));
        u.setHash(p.getProperty("hash", ""));
        u.setFechaRegistro(p.getProperty("fechaRegistro", ""));
        u.setUltimoAcceso(p.getProperty("ultimoAcceso", ""));
        if (u.getUsuario() == null) {
            return null;
        }

        Progreso g = new Progreso();
        agregarTextos(g.getLeccionesLeidas(), p.getProperty("progreso.leccionesLeidas", ""));
        agregarTextos(g.getEjerciciosResueltos(), p.getProperty("progreso.ejerciciosResueltos", ""));
        agregarTextos(g.getLogros(), p.getProperty("progreso.logros", ""));
        for (String s : separar(p.getProperty("progreso.unidadesAprobadas", ""))) {
            Integer n = entero(s);
            if (n != null) {
                g.getUnidadesAprobadas().add(n);
            }
        }
        leerMapa(g.getMejorNota(), p.getProperty("progreso.mejorNota", ""));
        leerMapa(g.getIntentosExamen(), p.getProperty("progreso.intentosExamen", ""));
        g.setPuntos(enteroO(p, "progreso.puntos", 0));
        g.setRachaActual(enteroO(p, "progreso.rachaActual", 0));
        g.setMejorRacha(enteroO(p, "progreso.mejorRacha", 0));
        g.setRespuestasCorrectas(enteroO(p, "progreso.correctas", 0));
        g.setRespuestasIncorrectas(enteroO(p, "progreso.incorrectas", 0));
        String actividad = p.getProperty("progreso.actividad", "");
        if (!actividad.isBlank()) {
            g.getActividad().addAll(List.of(actividad.split("\n")));
        }
        u.setProgreso(g);

        String tipo = p.getProperty("gato.tipo");
        if (tipo != null) {
            Mascota m = new Mascota(tipo, p.getProperty("gato.nombre", "Michi"));
            m.setComida(decimalO(p, "gato.comida", 80));
            m.setLimpieza(decimalO(p, "gato.limpieza", 80));
            m.setCarino(decimalO(p, "gato.carino", 80));
            m.setFelicidad(decimalO(p, "gato.felicidad", 80));
            m.setCroquetas(enteroO(p, "gato.croquetas", 3));
            m.setCaricias(enteroO(p, "gato.caricias", 0));
            m.setBanos(enteroO(p, "gato.banos", 0));
            m.setComidas(enteroO(p, "gato.comidas", 0));
            m.setJuegos(enteroO(p, "gato.juegos", 0));
            u.setMascota(m);
        }
        return u;
    }

    // ---------------------------------------------------------------- escritura

    private Properties aPropiedades(Usuario u) {
        Properties p = new Properties();
        p.setProperty("version", "1");
        p.setProperty("usuario", u.getUsuario());
        p.setProperty("nombre", nulo(u.getNombre()));
        p.setProperty("correo", nulo(u.getCorreo()));
        p.setProperty("clave.algoritmo", "PBKDF2WithHmacSHA256");
        p.setProperty("sal", nulo(u.getSal()));
        p.setProperty("hash", nulo(u.getHash()));
        p.setProperty("fechaRegistro", nulo(u.getFechaRegistro()));
        p.setProperty("ultimoAcceso", nulo(u.getUltimoAcceso()));

        Progreso g = u.getProgreso();
        p.setProperty("progreso.leccionesLeidas", String.join(",", g.getLeccionesLeidas()));
        p.setProperty("progreso.ejerciciosResueltos", String.join(",", g.getEjerciciosResueltos()));
        p.setProperty("progreso.logros", String.join(",", g.getLogros()));
        p.setProperty("progreso.unidadesAprobadas", unir(g.getUnidadesAprobadas()));
        p.setProperty("progreso.mejorNota", unirMapa(g.getMejorNota()));
        p.setProperty("progreso.intentosExamen", unirMapa(g.getIntentosExamen()));
        p.setProperty("progreso.puntos", String.valueOf(g.getPuntos()));
        p.setProperty("progreso.rachaActual", String.valueOf(g.getRachaActual()));
        p.setProperty("progreso.mejorRacha", String.valueOf(g.getMejorRacha()));
        p.setProperty("progreso.correctas", String.valueOf(g.getRespuestasCorrectas()));
        p.setProperty("progreso.incorrectas", String.valueOf(g.getRespuestasIncorrectas()));
        p.setProperty("progreso.actividad", String.join("\n", g.getActividad()));

        Mascota m = u.getMascota();
        if (m != null) {
            p.setProperty("gato.tipo", m.getTipoId());
            p.setProperty("gato.nombre", nulo(m.getNombre()));
            p.setProperty("gato.comida", decimal(m.getComida()));
            p.setProperty("gato.limpieza", decimal(m.getLimpieza()));
            p.setProperty("gato.carino", decimal(m.getCarino()));
            p.setProperty("gato.felicidad", decimal(m.getFelicidad()));
            p.setProperty("gato.croquetas", String.valueOf(m.getCroquetas()));
            p.setProperty("gato.caricias", String.valueOf(m.getCaricias()));
            p.setProperty("gato.banos", String.valueOf(m.getBanos()));
            p.setProperty("gato.comidas", String.valueOf(m.getComidas()));
            p.setProperty("gato.juegos", String.valueOf(m.getJuegos()));
        }
        return p;
    }

    // ------------------------------------------------------------- utilidades

    private static String nulo(String s) {
        return s == null ? "" : s;
    }

    private static String decimal(double d) {
        return String.format(Locale.ROOT, "%.3f", d);
    }

    private static List<String> separar(String texto) {
        List<String> lista = new ArrayList<>();
        for (String s : texto.split(",")) {
            if (!s.isBlank()) {
                lista.add(s.strip());
            }
        }
        return lista;
    }

    private static void agregarTextos(Collection<String> destino, String texto) {
        destino.addAll(separar(texto));
    }

    private static String unir(Collection<Integer> numeros) {
        List<String> partes = new ArrayList<>();
        for (Integer n : numeros) {
            partes.add(String.valueOf(n));
        }
        return String.join(",", partes);
    }

    private static String unirMapa(Map<Integer, Integer> mapa) {
        List<String> partes = new ArrayList<>();
        mapa.forEach((k, v) -> partes.add(k + ":" + v));
        return String.join(",", partes);
    }

    private static void leerMapa(Map<Integer, Integer> destino, String texto) {
        for (String par : separar(texto)) {
            String[] kv = par.split(":");
            if (kv.length == 2) {
                Integer k = entero(kv[0]);
                Integer v = entero(kv[1]);
                if (k != null && v != null) {
                    destino.put(k, v);
                }
            }
        }
    }

    private static Integer entero(String s) {
        try {
            return Integer.parseInt(s.strip());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static int enteroO(Properties p, String clave, int defecto) {
        Integer v = entero(p.getProperty(clave, ""));
        return v == null ? defecto : v;
    }

    private static double decimalO(Properties p, String clave, double defecto) {
        try {
            return Double.parseDouble(p.getProperty(clave, "").strip());
        } catch (NumberFormatException e) {
            return defecto;
        }
    }
}
