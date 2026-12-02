package ec.edu.uta.aulalogica.modelo;

import java.util.List;

/**
 * Clase base de todos los ejercicios.
 * Cada tipo de ejercicio sabe verificar sus propias respuestas (esCorrecta).
 * La vista solo recoge lo que el usuario escribió o eligió; la corrección
 * siempre la hace el servicio llamando a este método.
 */
public abstract class Ejercicio {

    private final String id;
    private final String enunciado;
    private final String explicacion;
    private final String pista;

    protected Ejercicio(String id, String enunciado, String explicacion, String pista) {
        this.id = id;
        this.enunciado = enunciado == null ? "" : enunciado;
        this.explicacion = explicacion == null ? "" : explicacion;
        this.pista = pista == null ? "" : pista;
    }

    public abstract TipoEjercicio getTipo();

    /** Cuántas respuestas espera (1 para opción múltiple, 1 por hueco en los demás). */
    public abstract int cantidadRespuestas();

    public abstract boolean esCorrecta(List<String> respuestas);

    /** La respuesta correcta, en texto legible, para mostrarla en la retroalimentación. */
    public abstract String respuestaCorrectaTexto();

    /** Lo que respondió el usuario, en texto legible. */
    public abstract String describirRespuesta(List<String> respuestas);

    public String getId() {
        return id;
    }

    public String getEnunciado() {
        return enunciado;
    }

    public String getExplicacion() {
        return explicacion;
    }

    public String getPista() {
        return pista;
    }

    protected static String textoOVacio(String s) {
        return s == null || s.isBlank() ? "(vacío)" : s.strip();
    }
}
