package ec.edu.uta.aulalogica.modelo;

import java.util.List;
import java.util.Optional;

/**
 * Una unidad del temario: objetivos, lecciones (materia), ejercicios de práctica y examen final.
 * Se carga desde un archivo de texto de la carpeta "contenido".
 */
public final class Unidad {

    private final int numero;
    private final String titulo;
    private final String descripcion;
    private final List<String> objetivos;
    private final List<Leccion> lecciones;
    private final List<Ejercicio> practica;
    private final List<Ejercicio> examen;

    public Unidad(int numero, String titulo, String descripcion, List<String> objetivos,
                  List<Leccion> lecciones, List<Ejercicio> practica, List<Ejercicio> examen) {
        this.numero = numero;
        this.titulo = titulo;
        this.descripcion = descripcion == null ? "" : descripcion;
        this.objetivos = List.copyOf(objetivos);
        this.lecciones = List.copyOf(lecciones);
        this.practica = List.copyOf(practica);
        this.examen = List.copyOf(examen);
    }

    public int getNumero() {
        return numero;
    }

    public String getTitulo() {
        return titulo;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public List<String> getObjetivos() {
        return objetivos;
    }

    public List<Leccion> getLecciones() {
        return lecciones;
    }

    public List<Ejercicio> getPractica() {
        return practica;
    }

    public List<Ejercicio> getExamen() {
        return examen;
    }

    public String etiqueta() {
        return "Unidad " + numero;
    }

    public Optional<Leccion> leccion(int indice) {
        return indice >= 0 && indice < lecciones.size() ? Optional.of(lecciones.get(indice)) : Optional.empty();
    }

    @Override
    public String toString() {
        return etiqueta() + " · " + titulo;
    }
}
