package ec.edu.uta.aulalogica.modelo;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/** Todo lo que el usuario ha avanzado: lecciones, ejercicios, exámenes, puntos y logros. */
public class Progreso {

    public static final int MAX_ACTIVIDAD = 25;
    private static final DateTimeFormatter FORMATO = DateTimeFormatter.ofPattern("dd/MM HH:mm");

    private final Set<String> leccionesLeidas = new LinkedHashSet<>();
    private final Set<String> ejerciciosResueltos = new LinkedHashSet<>();
    private final Set<Integer> unidadesAprobadas = new TreeSet<>();
    private final Map<Integer, Integer> mejorNota = new TreeMap<>();
    private final Map<Integer, Integer> intentosExamen = new TreeMap<>();
    private final Set<String> logros = new LinkedHashSet<>();
    private final LinkedList<String> actividad = new LinkedList<>();

    private int puntos;
    private int rachaActual;
    private int mejorRacha;
    private int respuestasCorrectas;
    private int respuestasIncorrectas;

    /** Agrega una línea al historial de actividad (lo más reciente primero). */
    public void registrarActividad(String texto) {
        actividad.addFirst(LocalDateTime.now().format(FORMATO) + "  ·  " + texto);
        while (actividad.size() > MAX_ACTIVIDAD) {
            actividad.removeLast();
        }
    }

    public Set<String> getLeccionesLeidas() {
        return leccionesLeidas;
    }

    public Set<String> getEjerciciosResueltos() {
        return ejerciciosResueltos;
    }

    public Set<Integer> getUnidadesAprobadas() {
        return unidadesAprobadas;
    }

    public Map<Integer, Integer> getMejorNota() {
        return mejorNota;
    }

    public Map<Integer, Integer> getIntentosExamen() {
        return intentosExamen;
    }

    public Set<String> getLogros() {
        return logros;
    }

    public List<String> getActividad() {
        return actividad;
    }

    public int getPuntos() {
        return puntos;
    }

    public void setPuntos(int puntos) {
        this.puntos = Math.max(0, puntos);
    }

    public int getRachaActual() {
        return rachaActual;
    }

    public void setRachaActual(int rachaActual) {
        this.rachaActual = rachaActual;
    }

    public int getMejorRacha() {
        return mejorRacha;
    }

    public void setMejorRacha(int mejorRacha) {
        this.mejorRacha = mejorRacha;
    }

    public int getRespuestasCorrectas() {
        return respuestasCorrectas;
    }

    public void setRespuestasCorrectas(int respuestasCorrectas) {
        this.respuestasCorrectas = respuestasCorrectas;
    }

    public int getRespuestasIncorrectas() {
        return respuestasIncorrectas;
    }

    public void setRespuestasIncorrectas(int respuestasIncorrectas) {
        this.respuestasIncorrectas = respuestasIncorrectas;
    }
}
