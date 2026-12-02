package ec.edu.uta.aulalogica.repositorio;

import ec.edu.uta.aulalogica.modelo.Patron;
import ec.edu.uta.aulalogica.modelo.TipoGato;

import java.awt.Color;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * La "base de gatos": todos los tipos de gato que pueden tocarle a un usuario.
 * Se lee de contenido/gatos.txt; si el archivo falta, usa un catálogo interno.
 *
 * Formato de cada línea (separado por |):
 * id | nombre | patrón | color base | color secundario | color extra | color de ojos | descripción
 */
public class CatalogoGatos {

    private final List<TipoGato> tipos;
    private final List<String> avisos;

    private CatalogoGatos(List<TipoGato> tipos, List<String> avisos) {
        this.tipos = List.copyOf(tipos);
        this.avisos = List.copyOf(avisos);
    }

    public static CatalogoGatos cargar(Path archivo) {
        List<TipoGato> tipos = new ArrayList<>();
        List<String> avisos = new ArrayList<>();
        if (Files.exists(archivo)) {
            try {
                List<String> lineas = Files.readAllLines(archivo, StandardCharsets.UTF_8);
                Set<String> ids = new HashSet<>();
                for (int i = 0; i < lineas.size(); i++) {
                    String linea = lineas.get(i).replace("\uFEFF", "").strip();
                    if (linea.isEmpty() || linea.startsWith("#")) {
                        continue;
                    }
                    try {
                        TipoGato t = parsear(linea);
                        if (!ids.add(t.id())) {
                            throw new IllegalArgumentException("el id '" + t.id() + "' está repetido");
                        }
                        tipos.add(t);
                    } catch (RuntimeException e) {
                        avisos.add("gatos.txt, línea " + (i + 1) + ": " + e.getMessage());
                    }
                }
            } catch (IOException e) {
                avisos.add("No se pudo leer gatos.txt: " + e.getMessage());
            }
        }
        if (tipos.isEmpty()) {
            tipos.addAll(porDefecto());
        }
        return new CatalogoGatos(tipos, avisos);
    }

    private static TipoGato parsear(String linea) {
        String[] c = linea.split("\\|");
        if (c.length != 8) {
            throw new IllegalArgumentException("se esperaban 8 campos separados por | y hay " + c.length);
        }
        return new TipoGato(c[0].strip(), c[1].strip(), Patron.desdeTexto(c[2]),
                color(c[3]), color(c[4]), color(c[5]), color(c[6]), c[7].strip());
    }

    private static Color color(String hex) {
        String h = hex.strip();
        if (!h.matches("#[0-9a-fA-F]{6}")) {
            throw new IllegalArgumentException("color inválido '" + h + "' (usa el formato #RRGGBB)");
        }
        return new Color(Integer.parseInt(h.substring(1), 16));
    }

    /** Catálogo de respaldo, igual al de contenido/gatos.txt. */
    public static List<TipoGato> porDefecto() {
        return List.of(
                new TipoGato("mandarina", "Mandarina", Patron.ATIGRADO, new Color(0xF4A259), new Color(0xD9792B),
                        new Color(0xFFFFFF), new Color(0x7BC67E), "Atigrado naranja, glotón y muy curioso."),
                new TipoGato("nube", "Nube", Patron.ATIGRADO, new Color(0xA7ADBD), new Color(0x6B7185),
                        new Color(0xFFFFFF), new Color(0x7FC8F8), "Atigrado gris, tranquilo y observador."),
                new TipoGato("sombra", "Sombra", Patron.LISO, new Color(0x2B2838), new Color(0x3A3650),
                        new Color(0xFFFFFF), new Color(0xF6C945), "Negro elegante con ojos dorados.")
        );
    }

    public List<TipoGato> todos() {
        return tipos;
    }

    public List<String> getAvisos() {
        return avisos;
    }

    /** Busca un tipo por id; si no existe (por ejemplo, se borró del archivo) devuelve el primero. */
    public TipoGato buscar(String id) {
        for (TipoGato t : tipos) {
            if (t.id().equals(id)) {
                return t;
            }
        }
        return tipos.get(0);
    }
}
