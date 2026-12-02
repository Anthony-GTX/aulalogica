package ec.edu.uta.aulalogica.modelo;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Ejercicio de "completa la frase": una oración con huecos [[...]]
 * y un banco de palabras para elegir (estilo Duolingo).
 */
public final class EjercicioFrase extends Ejercicio {

    private final PlantillaHuecos plantilla;
    private final List<String> banco;

    public EjercicioFrase(String id, String enunciado, String frase, List<String> banco,
                          String explicacion, String pista) {
        super(id, enunciado, explicacion, pista);
        this.plantilla = PlantillaHuecos.parsear(frase);
        if (plantilla.cantidadHuecos() == 0) {
            throw new IllegalArgumentException("La frase no tiene ningún hueco [[...]].");
        }
        Set<String> palabras = new LinkedHashSet<>();
        for (int i = 0; i < plantilla.cantidadHuecos(); i++) {
            palabras.add(plantilla.aceptadas(i).get(0));
        }
        for (String b : banco) {
            if (b != null && !b.isBlank()) {
                palabras.add(b.strip());
            }
        }
        this.banco = List.copyOf(palabras);
    }

    @Override
    public TipoEjercicio getTipo() {
        return TipoEjercicio.FRASE;
    }

    public PlantillaHuecos getPlantilla() {
        return plantilla;
    }

    /** Palabras disponibles (incluye siempre las respuestas correctas). */
    public List<String> getBanco() {
        return banco;
    }

    @Override
    public int cantidadRespuestas() {
        return plantilla.cantidadHuecos();
    }

    @Override
    public boolean esCorrecta(List<String> respuestas) {
        if (respuestas == null || respuestas.size() != plantilla.cantidadHuecos()) {
            return false;
        }
        for (int i = 0; i < respuestas.size(); i++) {
            String dada = respuestas.get(i) == null ? "" : respuestas.get(i).strip();
            boolean coincide = false;
            for (String aceptada : plantilla.aceptadas(i)) {
                if (aceptada.equalsIgnoreCase(dada)) {
                    coincide = true;
                    break;
                }
            }
            if (!coincide) {
                return false;
            }
        }
        return true;
    }

    @Override
    public String respuestaCorrectaTexto() {
        return reconstruir(null);
    }

    @Override
    public String describirRespuesta(List<String> respuestas) {
        return reconstruir(respuestas);
    }

    /** Arma la frase completa con las respuestas dadas (o con las correctas si respuestas es null). */
    private String reconstruir(List<String> respuestas) {
        StringBuilder sb = new StringBuilder();
        for (List<PlantillaHuecos.Parte> linea : plantilla.getLineas()) {
            if (sb.length() > 0) {
                sb.append(' ');
            }
            for (PlantillaHuecos.Parte p : linea) {
                if (!p.esHueco()) {
                    sb.append(p.texto());
                } else if (respuestas == null) {
                    sb.append(p.texto());
                } else {
                    String r = p.hueco() < respuestas.size() ? respuestas.get(p.hueco()) : null;
                    sb.append(r == null || r.isBlank() ? "____" : r.strip());
                }
            }
        }
        return sb.toString().strip();
    }

    /** Copia mezclada del banco de palabras. */
    public List<String> bancoMezclado(java.util.Random azar) {
        List<String> copia = new ArrayList<>(banco);
        java.util.Collections.shuffle(copia, azar);
        return copia;
    }
}
