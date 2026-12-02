package ec.edu.uta.aulalogica.repositorio;

import java.io.IOException;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Properties;

/**
 * Guarda las cuentas en una base de datos PostgreSQL (por ejemplo, Neon).
 * Se usa cuando la página está publicada en internet, porque allí los archivos se borran
 * cada vez que el servidor se reinicia.
 *
 * <p>Usa JDBC (java.sql, que ya viene con Java). Solo necesita el driver de PostgreSQL
 * (lib/postgresql-*.jar) cuando se ejecuta. La dirección de la base de datos llega en la
 * variable de entorno DATABASE_URL: la contraseña nunca se escribe en el código.</p>
 *
 * <p>Tabla: usuarios(usuario PK, correo único, datos, actualizado). La tabla se crea sola.</p>
 */
public class AlmacenPostgres implements AlmacenUsuarios {

    private final String tabla;
    private final String urlJdbc;
    private final Properties credenciales;
    private final String descripcion;
    private Connection conexion;

    /**
     * @param direccion valor de DATABASE_URL, por ejemplo
     *                  postgresql://usuario:clave@servidor/basedatos?sslmode=require
     */
    public AlmacenPostgres(String direccion) throws IOException {
        this(direccion, "usuarios");
    }

    /** @param tabla nombre de la tabla (solo letras minúsculas y _), por ejemplo "usuarios". */
    public AlmacenPostgres(String direccion, String tabla) throws IOException {
        if (!tabla.matches("[a-z_]{1,40}")) {
            throw new IllegalArgumentException("Nombre de tabla no válido: " + tabla);
        }
        this.tabla = tabla;
        try {
            Class.forName("org.postgresql.Driver");
        } catch (ClassNotFoundException e) {
            throw new IOException("Falta el driver de PostgreSQL (lib/postgresql-*.jar) en el classpath.", e);
        }
        Conexion c = interpretar(direccion);
        this.urlJdbc = c.urlJdbc();
        this.credenciales = c.credenciales();
        this.descripcion = c.descripcion();
        ejecutar(con -> {
            try (Statement st = con.createStatement()) {
                st.execute("CREATE TABLE IF NOT EXISTS " + tabla + " ("
                        + " usuario     VARCHAR(40)  PRIMARY KEY,"
                        + " correo      VARCHAR(120) NOT NULL,"
                        + " datos       TEXT         NOT NULL,"
                        + " actualizado TIMESTAMPTZ  NOT NULL DEFAULT now())");
                st.execute("CREATE UNIQUE INDEX IF NOT EXISTS " + tabla + "_correo_unico ON " + tabla + " (lower(correo))");
            }
            return null;
        });
    }

    // ------------------------------------------------------------ dirección

    /** Datos para conectarse, ya separados (la contraseña va aparte, no en la URL). */
    public record Conexion(String urlJdbc, Properties credenciales, String descripcion) {
    }

    /** Convierte postgresql://usuario:clave@host:puerto/bd?sslmode=require al formato de JDBC. */
    public static Conexion interpretar(String direccion) {
        if (direccion == null || direccion.isBlank()) {
            throw new IllegalArgumentException("DATABASE_URL está vacía.");
        }
        String d = direccion.strip();
        if (d.startsWith("jdbc:")) {
            d = d.substring(5);
        }
        if (!d.startsWith("postgresql://") && !d.startsWith("postgres://")) {
            throw new IllegalArgumentException("DATABASE_URL debe empezar con postgresql://");
        }
        URI uri = URI.create(d.replaceFirst("^postgres(ql)?://", "http://"));
        String host = uri.getHost();
        if (host == null) {
            throw new IllegalArgumentException("DATABASE_URL no tiene servidor (host).");
        }
        int puerto = uri.getPort() > 0 ? uri.getPort() : 5432;
        String bd = uri.getPath() == null || uri.getPath().length() <= 1 ? "postgres" : uri.getPath().substring(1);

        Properties props = new Properties();
        String info = uri.getRawUserInfo();
        if (info != null) {
            int dos = info.indexOf(':');
            props.setProperty("user", decodificar(dos < 0 ? info : info.substring(0, dos)));
            if (dos >= 0) {
                props.setProperty("password", decodificar(info.substring(dos + 1)));
            }
        }
        boolean local = host.equals("localhost") || host.equals("127.0.0.1");
        String ssl = local ? "disable" : "require";
        if (uri.getRawQuery() != null) {
            for (String par : uri.getRawQuery().split("&")) {
                String[] kv = par.split("=", 2);
                if (kv.length == 2 && kv[0].equals("sslmode")) {
                    ssl = decodificar(kv[1]);
                }
            }
        }
        props.setProperty("sslmode", ssl);
        props.setProperty("ApplicationName", "AulaLogica");
        props.setProperty("connectTimeout", "15");
        props.setProperty("socketTimeout", "30");
        // Sin sentencias preparadas en el servidor: así también funciona con conexiones "pooled".
        props.setProperty("prepareThreshold", "0");
        String url = "jdbc:postgresql://" + host + ":" + puerto + "/" + bd;
        return new Conexion(url, props, "PostgreSQL en " + host + "/" + bd);
    }

    private static String decodificar(String s) {
        return URLDecoder.decode(s, StandardCharsets.UTF_8);
    }

    // ------------------------------------------------------------ conexión

    private interface Trabajo<T> {
        T hacer(Connection con) throws SQLException;
    }

    /**
     * Ejecuta una operación con la conexión abierta. Si la base de datos cerró la conexión
     * (Neon se "duerme" tras unos minutos sin uso), se reconecta y lo intenta una vez más.
     */
    private synchronized <T> T ejecutar(Trabajo<T> trabajo) throws IOException {
        SQLException primero = null;
        for (int intento = 0; intento < 2; intento++) {
            try {
                if (conexion == null || conexion.isClosed() || !conexion.isValid(5)) {
                    cerrarSilencioso();
                    conexion = DriverManager.getConnection(urlJdbc, credenciales);
                }
                return trabajo.hacer(conexion);
            } catch (SQLException e) {
                if (primero == null) {
                    primero = e;
                }
                cerrarSilencioso();
            }
        }
        throw new IOException("Error con la base de datos: " + primero.getMessage(), primero);
    }

    private void cerrarSilencioso() {
        if (conexion != null) {
            try {
                conexion.close();
            } catch (SQLException ignorado) {
                // Ya estaba cerrada.
            }
            conexion = null;
        }
    }

    // ------------------------------------------------------------ operaciones

    @Override
    public Optional<String> leer(String usuario) throws IOException {
        return ejecutar(con -> unoSolo(con, "SELECT datos FROM " + tabla + " WHERE usuario = ?",
                usuario.toLowerCase(Locale.ROOT)));
    }

    @Override
    public Optional<String> leerPorCorreo(String correo) throws IOException {
        return ejecutar(con -> unoSolo(con, "SELECT datos FROM " + tabla + " WHERE lower(correo) = lower(?)", correo.strip()));
    }

    private static Optional<String> unoSolo(Connection con, String sql, String valor) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, valor);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(rs.getString(1)) : Optional.empty();
            }
        }
    }

    @Override
    public List<String> leerTodos() throws IOException {
        return ejecutar(con -> {
            List<String> textos = new ArrayList<>();
            try (Statement st = con.createStatement(); ResultSet rs = st.executeQuery("SELECT datos FROM " + tabla)) {
                while (rs.next()) {
                    textos.add(rs.getString(1));
                }
            }
            return textos;
        });
    }

    @Override
    public void guardar(String usuario, String correo, String texto) throws IOException {
        ejecutar(con -> {
            try (PreparedStatement ps = con.prepareStatement("INSERT INTO " + tabla
                    + " (usuario, correo, datos, actualizado) VALUES (?, ?, ?, now())"
                    + " ON CONFLICT (usuario) DO UPDATE"
                    + " SET correo = EXCLUDED.correo, datos = EXCLUDED.datos, actualizado = now()")) {
                ps.setString(1, usuario.toLowerCase(Locale.ROOT));
                ps.setString(2, correo == null ? "" : correo.strip());
                ps.setString(3, texto);
                ps.executeUpdate();
            }
            return null;
        });
    }

    /** Borra la tabla completa. Solo lo usan las pruebas automáticas, con su tabla aparte. */
    public void borrarTabla() throws IOException {
        if (tabla.equals("usuarios")) {
            throw new IllegalStateException("Por seguridad no se borra la tabla real de usuarios.");
        }
        ejecutar(con -> {
            try (Statement st = con.createStatement()) {
                st.execute("DROP TABLE IF EXISTS " + tabla);
            }
            return null;
        });
    }

    @Override
    public String descripcion() {
        return descripcion;
    }

    @Override
    public synchronized void close() {
        cerrarSilencioso();
    }
}
