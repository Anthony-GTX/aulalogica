package ec.edu.uta.aulalogica.modelo;

/** Patrón de pelaje de un gato. Decide cómo se dibuja. */
public enum Patron {
    LISO("Liso"),
    ATIGRADO("Atigrado"),
    BICOLOR("Bicolor"),
    CALICO("Calicó"),
    PUNTAS("Puntas (siamés)"),
    MANCHAS("Manchado"),
    GALAXIA("Galaxia");

    private final String nombre;

    Patron(String nombre) {
        this.nombre = nombre;
    }

    public String getNombre() {
        return nombre;
    }

    public static Patron desdeTexto(String texto) {
        String t = texto.strip().toUpperCase()
                .replace('Ó', 'O').replace('Í', 'I').replace('Á', 'A');
        return Patron.valueOf(t);
    }
}
