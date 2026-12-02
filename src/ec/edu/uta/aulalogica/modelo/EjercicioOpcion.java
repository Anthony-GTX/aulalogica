package ec.edu.uta.aulalogica.modelo;

import java.util.List;

/**
 * Ejercicio de opción múltiple (A, B, C, D) o verdadero/falso (A, B).
 * La respuesta del usuario es el índice de la opción elegida, como texto ("0", "1", ...).
 */
public final class EjercicioOpcion extends Ejercicio {

    private final List<String> opciones;
    private final int correcta;

    public EjercicioOpcion(String id, String enunciado, List<String> opciones, int correcta,
                           String explicacion, String pista) {
        super(id, enunciado, explicacion, pista);
        if (opciones.size() < 2 || opciones.size() > 4) {
            throw new IllegalArgumentException("Un ejercicio de opción múltiple necesita entre 2 y 4 opciones.");
        }
        if (correcta < 0 || correcta >= opciones.size()) {
            throw new IllegalArgumentException("La opción marcada como CORRECTA no existe.");
        }
        this.opciones = List.copyOf(opciones);
        this.correcta = correcta;
    }

    @Override
    public TipoEjercicio getTipo() {
        return TipoEjercicio.OPCION;
    }

    public List<String> getOpciones() {
        return opciones;
    }

    public int getCorrecta() {
        return correcta;
    }

    @Override
    public int cantidadRespuestas() {
        return 1;
    }

    @Override
    public boolean esCorrecta(List<String> respuestas) {
        int elegida = indice(respuestas);
        return elegida == correcta;
    }

    @Override
    public String respuestaCorrectaTexto() {
        return opciones.get(correcta);
    }

    @Override
    public String describirRespuesta(List<String> respuestas) {
        int elegida = indice(respuestas);
        return elegida < 0 ? "(sin responder)" : opciones.get(elegida);
    }

    private int indice(List<String> respuestas) {
        if (respuestas == null || respuestas.size() != 1 || respuestas.get(0) == null) {
            return -1;
        }
        try {
            int i = Integer.parseInt(respuestas.get(0).strip());
            return i >= 0 && i < opciones.size() ? i : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
