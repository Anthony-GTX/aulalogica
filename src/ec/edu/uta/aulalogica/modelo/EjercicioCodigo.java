package ec.edu.uta.aulalogica.modelo;

import java.util.ArrayList;
import java.util.List;

/**
 * Ejercicio de "completa el código": un fragmento de Java con huecos [[...]].
 * La comparación distingue mayúsculas y minúsculas (como Java),
 * pero no le importan los espacios alrededor de símbolos: "i += 1" es igual a "i+=1".
 */
public final class EjercicioCodigo extends Ejercicio {

    private final PlantillaHuecos plantilla;

    public EjercicioCodigo(String id, String enunciado, String codigo, String explicacion, String pista) {
        super(id, enunciado, explicacion, pista);
        this.plantilla = PlantillaHuecos.parsear(codigo);
        if (plantilla.cantidadHuecos() == 0) {
            throw new IllegalArgumentException("El código no tiene ningún hueco [[...]].");
        }
    }

    @Override
    public TipoEjercicio getTipo() {
        return TipoEjercicio.CODIGO;
    }

    public PlantillaHuecos getPlantilla() {
        return plantilla;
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
            String dada = normalizar(respuestas.get(i));
            boolean coincide = false;
            for (String aceptada : plantilla.aceptadas(i)) {
                if (normalizar(aceptada).equals(dada)) {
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

    /** Quita espacios sobrantes: colapsa espacios y elimina los que rodean símbolos. */
    public static String normalizar(String s) {
        if (s == null) {
            return "";
        }
        String t = s.strip().replaceAll("\\s+", " ");
        return t.replaceAll(" ?([^\\w\\s]) ?", "$1");
    }

    @Override
    public String respuestaCorrectaTexto() {
        List<String> partes = new ArrayList<>();
        for (int i = 0; i < plantilla.cantidadHuecos(); i++) {
            partes.add(plantilla.aceptadas(i).get(0));
        }
        return String.join("   ·   ", partes);
    }

    @Override
    public String describirRespuesta(List<String> respuestas) {
        if (respuestas == null || respuestas.isEmpty()) {
            return "(sin responder)";
        }
        List<String> partes = new ArrayList<>();
        for (String r : respuestas) {
            partes.add(textoOVacio(r));
        }
        return String.join("   ·   ", partes);
    }
}
