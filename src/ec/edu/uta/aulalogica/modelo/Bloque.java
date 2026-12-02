package ec.edu.uta.aulalogica.modelo;

/**
 * Un bloque de contenido dentro de una lección: un párrafo de texto,
 * un ejemplo de código o una nota destacada.
 */
public record Bloque(Tipo tipo, String contenido) {

    public enum Tipo { TEXTO, CODIGO, NOTA }
}
