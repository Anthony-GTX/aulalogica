package ec.edu.uta.aulalogica.repositorio;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/**
 * Encuentra la carpeta del proyecto (la que contiene "contenido").
 * Funciona tanto si ejecutas desde VS Code como desde la terminal.
 * (También contiene la carpeta "web" con la página.)
 */
public final class Rutas {

    private static Path base;

    private Rutas() {
    }

    public static synchronized Path base() {
        if (base == null) {
            base = localizarBase();
        }
        return base;
    }

    private static Path localizarBase() {
        List<Path> candidatos = new ArrayList<>();
        Path actual = Paths.get("").toAbsolutePath();
        for (Path p = actual; p != null && candidatos.size() < 4; p = p.getParent()) {
            candidatos.add(p);
        }
        try {
            Path codigo = Paths.get(Rutas.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            Path p = Files.isDirectory(codigo) ? codigo : codigo.getParent();
            for (int i = 0; i < 4 && p != null; i++, p = p.getParent()) {
                candidatos.add(p);
            }
        } catch (Exception ignorado) {
            // Si no se puede saber dónde está el código, seguimos con la carpeta actual.
        }
        for (Path c : candidatos) {
            if (Files.isDirectory(c.resolve("contenido"))) {
                return c;
            }
        }
        return actual;
    }

    /** Carpeta con la página web (HTML, CSS y JavaScript). */
    public static Path web() {
        return base().resolve("web");
    }

    public static Path contenido() {
        return base().resolve("contenido");
    }

    /** Carpeta donde se guardan las cuentas (se crea si no existe). */
    public static Path datos() {
        Path d = base().resolve("datos").resolve("usuarios");
        try {
            Files.createDirectories(d);
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo crear la carpeta de datos: " + d, e);
        }
        return d;
    }
}
