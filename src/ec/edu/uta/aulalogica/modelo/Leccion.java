package ec.edu.uta.aulalogica.modelo;

import java.util.List;

/**
 * Una lección de teoría.
 * El id (por ejemplo "u01-l2") es estable y se usa para guardar el progreso del usuario.
 */
public record Leccion(String id, String titulo, List<Bloque> bloques) {

    public Leccion {
        bloques = List.copyOf(bloques);
    }
}
