package ec.edu.uta.aulalogica.modelo;

/** Logros que se pueden desbloquear. */
public enum Logro {
    PRIMERA_LECCION("Primera lección", "Leíste tu primera lección."),
    PRIMER_EJERCICIO("¡Primer acierto!", "Resolviste tu primer ejercicio."),
    RACHA_5("Racha de 5", "Acertaste 5 ejercicios seguidos."),
    RACHA_10("Imparable", "Acertaste 10 ejercicios seguidos."),
    PRIMER_EXAMEN("Examen aprobado", "Aprobaste tu primer examen final."),
    EXAMEN_PERFECTO("Perfecto", "Sacaste 100 % en un examen final."),
    TRES_UNIDADES("Constancia", "Aprobaste 3 unidades."),
    MAESTRO_JAVA("Maestro Java", "Aprobaste todas las unidades."),
    AMIGO_FIEL("Amigo fiel", "Acariciaste a tu gato 30 veces."),
    GATO_RADIANTE("Gato radiante", "Tu gato llegó al 100 % de vida.");

    private final String titulo;
    private final String descripcion;

    Logro(String titulo, String descripcion) {
        this.titulo = titulo;
        this.descripcion = descripcion;
    }

    public String getTitulo() {
        return titulo;
    }

    public String getDescripcion() {
        return descripcion;
    }
}
