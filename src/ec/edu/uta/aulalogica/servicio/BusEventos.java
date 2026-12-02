package ec.edu.uta.aulalogica.servicio;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Canal de avisos entre la lógica y la interfaz.
 * Los servicios publican lo que pasó (ej. "respuesta correcta") y la API los envía
 * al navegador para reaccionar (el gato salta, aparece una notificación, etc.).
 */
public class BusEventos {

    public enum Tipo {
        LECCION_LEIDA,
        RESPUESTA_CORRECTA,
        RESPUESTA_INCORRECTA,
        PRACTICA_COMPLETA,
        EXAMEN_APROBADO,
        EXAMEN_REPROBADO,
        UNIDAD_DESBLOQUEADA,
        LOGRO,
        PUNTOS,
        NIVEL
    }

    /** Un aviso: qué pasó, un mensaje para mostrar y un dato opcional. */
    public record Evento(Tipo tipo, String mensaje, Object dato) {
    }

    private final List<Consumer<Evento>> oyentes = new CopyOnWriteArrayList<>();

    /**
     * En la web, cada petición se atiende en su propio hilo. Aquí se guardan los eventos
     * que ocurren durante esa petición para enviarlos al navegador en la respuesta.
     */
    private final ThreadLocal<List<Evento>> capturados = new ThreadLocal<>();

    /** Empieza a guardar los eventos del hilo actual. */
    public void iniciarCaptura() {
        capturados.set(new java.util.ArrayList<>());
    }

    /** Devuelve los eventos guardados en el hilo actual y deja de capturar. */
    public List<Evento> terminarCaptura() {
        List<Evento> lista = capturados.get();
        capturados.remove();
        return lista == null ? List.of() : lista;
    }

    /** Suscribe un oyente. Devuelve una acción para cancelar la suscripción. */
    public Runnable suscribir(Consumer<Evento> oyente) {
        oyentes.add(oyente);
        return () -> oyentes.remove(oyente);
    }

    public void publicar(Tipo tipo, String mensaje, Object dato) {
        Evento e = new Evento(tipo, mensaje, dato);
        List<Evento> lista = capturados.get();
        if (lista != null) {
            lista.add(e);
        }
        for (Consumer<Evento> o : oyentes) {
            o.accept(e);
        }
    }
}
