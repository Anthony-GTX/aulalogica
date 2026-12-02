package ec.edu.uta.aulalogica.modelo;

import java.util.ArrayList;
import java.util.List;

/**
 * Texto (o código) con huecos para rellenar.
 * Un hueco se escribe así: [[respuesta]]
 * Si hay varias respuestas válidas se separan con |  ->  [[i++|i += 1]]
 */
public final class PlantillaHuecos {

    /** Una parte de una línea: texto fijo o un hueco (hueco >= 0 indica su número). */
    public record Parte(String texto, int hueco) {
        public boolean esHueco() {
            return hueco >= 0;
        }
    }

    private final List<List<Parte>> lineas;
    private final List<List<String>> respuestas;

    private PlantillaHuecos(List<List<Parte>> lineas, List<List<String>> respuestas) {
        this.lineas = List.copyOf(lineas);
        this.respuestas = List.copyOf(respuestas);
    }

    public static PlantillaHuecos parsear(String texto) {
        List<List<Parte>> lineas = new ArrayList<>();
        List<List<String>> respuestas = new ArrayList<>();
        for (String linea : texto.split("\n", -1)) {
            List<Parte> partes = new ArrayList<>();
            int i = 0;
            while (i < linea.length()) {
                int inicio = linea.indexOf("[[", i);
                if (inicio < 0) {
                    partes.add(new Parte(linea.substring(i), -1));
                    break;
                }
                int fin = linea.indexOf("]]", inicio + 2);
                if (fin < 0) {
                    throw new IllegalArgumentException("Falta cerrar un hueco con ]] en: " + linea.strip());
                }
                if (inicio > i) {
                    partes.add(new Parte(linea.substring(i, inicio), -1));
                }
                List<String> alternativas = new ArrayList<>();
                for (String a : linea.substring(inicio + 2, fin).split("\\|")) {
                    if (!a.isBlank()) {
                        alternativas.add(a.strip());
                    }
                }
                if (alternativas.isEmpty()) {
                    throw new IllegalArgumentException("Hay un hueco vacío [[ ]] en: " + linea.strip());
                }
                partes.add(new Parte(alternativas.get(0), respuestas.size()));
                respuestas.add(List.copyOf(alternativas));
                i = fin + 2;
            }
            lineas.add(List.copyOf(partes));
        }
        return new PlantillaHuecos(lineas, respuestas);
    }

    public List<List<Parte>> getLineas() {
        return lineas;
    }

    public int cantidadHuecos() {
        return respuestas.size();
    }

    /** Respuestas aceptadas para el hueco indicado (la primera es la "oficial"). */
    public List<String> aceptadas(int hueco) {
        return respuestas.get(hueco);
    }

    /** Longitud de la respuesta más larga de un hueco (sirve para dimensionar el campo). */
    public int largoMaximo(int hueco) {
        int max = 1;
        for (String r : respuestas.get(hueco)) {
            max = Math.max(max, r.length());
        }
        return max;
    }
}
