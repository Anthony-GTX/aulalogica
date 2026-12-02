package ec.edu.uta.aulalogica.modelo;

/** Los tipos de ejercicio que existen en la plataforma. */
public enum TipoEjercicio {
    OPCION("Opción múltiple"),
    CODIGO("Completa el código"),
    FRASE("Completa la frase");

    private final String etiqueta;

    TipoEjercicio(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String getEtiqueta() {
        return etiqueta;
    }
}
