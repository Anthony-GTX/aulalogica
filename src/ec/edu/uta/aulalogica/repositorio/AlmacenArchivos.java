package ec.edu.uta.aulalogica.repositorio;

import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Properties;
import java.util.stream.Stream;

/**
 * Guarda cada cuenta en datos/usuarios/&lt;usuario&gt;.properties.
 * Es lo que se usa cuando ejecutas AulaLógica en tu propia computadora.
 */
public class AlmacenArchivos implements AlmacenUsuarios {

    private static final String EXTENSION = ".properties";
    private final Path carpeta;

    public AlmacenArchivos(Path carpeta) {
        this.carpeta = carpeta;
        try {
            Files.createDirectories(carpeta);
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo crear la carpeta " + carpeta, e);
        }
    }

    private Path archivo(String usuario) {
        return carpeta.resolve(usuario.toLowerCase(Locale.ROOT) + EXTENSION);
    }

    @Override
    public Optional<String> leer(String usuario) throws IOException {
        Path a = archivo(usuario);
        if (!Files.isRegularFile(a)) {
            return Optional.empty();
        }
        return Optional.of(Files.readString(a, StandardCharsets.UTF_8));
    }

    @Override
    public Optional<String> leerPorCorreo(String correo) throws IOException {
        String buscado = correo.strip();
        for (String texto : leerTodos()) {
            Properties p = new Properties();
            p.load(new StringReader(texto));
            if (p.getProperty("correo", "").equalsIgnoreCase(buscado)) {
                return Optional.of(texto);
            }
        }
        return Optional.empty();
    }

    @Override
    public List<String> leerTodos() throws IOException {
        List<String> textos = new ArrayList<>();
        try (Stream<Path> archivos = Files.list(carpeta)) {
            for (Path p : (Iterable<Path>) archivos::iterator) {
                if (p.getFileName().toString().endsWith(EXTENSION)) {
                    try {
                        textos.add(Files.readString(p, StandardCharsets.UTF_8));
                    } catch (IOException e) {
                        System.err.println("No se pudo leer " + p.getFileName() + ": " + e.getMessage());
                    }
                }
            }
        }
        return textos;
    }

    /** Escribe primero un archivo temporal y luego lo reemplaza: así nunca queda un archivo a medias. */
    @Override
    public synchronized void guardar(String usuario, String correo, String texto) throws IOException {
        Path destino = archivo(usuario);
        Path temporal = carpeta.resolve(usuario.toLowerCase(Locale.ROOT) + ".tmp");
        Files.writeString(temporal, texto, StandardCharsets.UTF_8);
        try {
            Files.move(temporal, destino, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(temporal, destino, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    @Override
    public String descripcion() {
        return "archivos en " + carpeta;
    }
}
