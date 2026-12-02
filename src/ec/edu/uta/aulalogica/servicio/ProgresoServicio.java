package ec.edu.uta.aulalogica.servicio;

import ec.edu.uta.aulalogica.modelo.Ejercicio;
import ec.edu.uta.aulalogica.modelo.Leccion;
import ec.edu.uta.aulalogica.modelo.Logro;
import ec.edu.uta.aulalogica.modelo.Progreso;
import ec.edu.uta.aulalogica.modelo.Unidad;
import ec.edu.uta.aulalogica.modelo.Usuario;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Reglas de aprendizaje: desbloqueo de unidades, lecciones leídas,
 * corrección de práctica y examen, puntos, niveles y logros.
 *
 * Toda la corrección ocurre AQUÍ (capa de servicio), nunca en la vista.
 * Si alguien intenta usar una unidad bloqueada, se lanza AccesoDenegadoException.
 */
public class ProgresoServicio {

    public static final int NOTA_MINIMA = 70;
    public static final int PUNTOS_LECCION = 10;
    public static final int PUNTOS_EJERCICIO = 10;
    public static final int PUNTOS_EXAMEN = 50;
    public static final int PUNTOS_PERFECTO = 25;
    public static final int PUNTOS_POR_NIVEL = 150;

    private static final String[] NIVELES = {
            "Novato", "Aprendiz", "Explorador", "Programador", "Desarrollador", "Experto", "Maestro Java"};

    /** Resultado de verificar un ejercicio de práctica. */
    public record ResultadoPractica(boolean correcta, boolean primeraVez, String mensajeGato) {
    }

    /** Resultado de un examen ya corregido. */
    public record ResultadoExamen(Unidad unidad, int correctas, int total, int nota, boolean aprobado,
                                  boolean primeraAprobacion, Unidad desbloqueada, List<Boolean> detalle,
                                  List<List<String>> respuestas) {
    }

    private final List<Unidad> unidades;
    private final GatoServicio gatos;
    private final LogrosServicio logros;
    private final BusEventos bus;

    public ProgresoServicio(List<Unidad> unidades, GatoServicio gatos, LogrosServicio logros, BusEventos bus) {
        this.unidades = List.copyOf(unidades);
        this.gatos = gatos;
        this.logros = logros;
        this.bus = bus;
    }

    public List<Unidad> getUnidades() {
        return unidades;
    }

    public Optional<Unidad> buscarUnidad(int numero) {
        return unidades.stream().filter(u -> u.getNumero() == numero).findFirst();
    }

    private Optional<Unidad> siguiente(Unidad u) {
        int i = unidades.indexOf(u);
        return i >= 0 && i + 1 < unidades.size() ? Optional.of(unidades.get(i + 1)) : Optional.empty();
    }

    // ------------------------------------------------------------- consultas

    /** La primera unidad siempre está abierta; las demás, si se aprobó la anterior. */
    public boolean estaDesbloqueada(Usuario usr, Unidad u) {
        int i = unidades.indexOf(u);
        if (i < 0) {
            return false;
        }
        return i == 0 || estaAprobada(usr, unidades.get(i - 1));
    }

    public boolean estaAprobada(Usuario usr, Unidad u) {
        return usr.getProgreso().getUnidadesAprobadas().contains(u.getNumero());
    }

    public boolean leccionLeida(Usuario usr, Leccion l) {
        return usr.getProgreso().getLeccionesLeidas().contains(l.id());
    }

    public boolean ejercicioResuelto(Usuario usr, Ejercicio e) {
        return usr.getProgreso().getEjerciciosResueltos().contains(e.getId());
    }

    public int leccionesLeidas(Usuario usr, Unidad u) {
        return (int) u.getLecciones().stream().filter(l -> leccionLeida(usr, l)).count();
    }

    public int ejerciciosResueltos(Usuario usr, Unidad u) {
        return (int) u.getPractica().stream().filter(e -> ejercicioResuelto(usr, e)).count();
    }

    public boolean materiaCompleta(Usuario usr, Unidad u) {
        return leccionesLeidas(usr, u) == u.getLecciones().size();
    }

    public boolean practicaCompleta(Usuario usr, Unidad u) {
        return ejerciciosResueltos(usr, u) == u.getPractica().size();
    }

    public boolean puedePresentarExamen(Usuario usr, Unidad u) {
        return estaDesbloqueada(usr, u) && materiaCompleta(usr, u) && practicaCompleta(usr, u);
    }

    public Optional<Integer> mejorNota(Usuario usr, Unidad u) {
        return Optional.ofNullable(usr.getProgreso().getMejorNota().get(u.getNumero()));
    }

    public int intentos(Usuario usr, Unidad u) {
        return usr.getProgreso().getIntentosExamen().getOrDefault(u.getNumero(), 0);
    }

    /** Avance de una unidad entre 0 y 1 (el examen pesa como 3 actividades). */
    public double porcentajeUnidad(Usuario usr, Unidad u) {
        int total = u.getLecciones().size() + u.getPractica().size() + 3;
        int hecho = leccionesLeidas(usr, u) + ejerciciosResueltos(usr, u) + (estaAprobada(usr, u) ? 3 : 0);
        return total == 0 ? 0 : (double) hecho / total;
    }

    public double porcentajeTotal(Usuario usr) {
        int total = 0;
        int hecho = 0;
        for (Unidad u : unidades) {
            total += u.getLecciones().size() + u.getPractica().size() + 3;
            hecho += leccionesLeidas(usr, u) + ejerciciosResueltos(usr, u) + (estaAprobada(usr, u) ? 3 : 0);
        }
        return total == 0 ? 0 : (double) hecho / total;
    }

    public int unidadesAprobadas(Usuario usr) {
        return (int) unidades.stream().filter(u -> estaAprobada(usr, u)).count();
    }

    /** La unidad en la que el estudiante debería seguir. */
    public Unidad unidadActual(Usuario usr) {
        for (Unidad u : unidades) {
            if (estaDesbloqueada(usr, u) && !estaAprobada(usr, u)) {
                return u;
            }
        }
        return unidades.isEmpty() ? null : unidades.get(unidades.size() - 1);
    }

    public int nivel(Usuario usr) {
        return 1 + usr.getProgreso().getPuntos() / PUNTOS_POR_NIVEL;
    }

    public String nombreNivel(int nivel) {
        return NIVELES[Math.max(0, Math.min(nivel, NIVELES.length) - 1)];
    }

    /** Fracción (0..1) recorrida hacia el siguiente nivel. */
    public double avanceNivel(Usuario usr) {
        return (usr.getProgreso().getPuntos() % PUNTOS_POR_NIVEL) / (double) PUNTOS_POR_NIVEL;
    }

    // --------------------------------------------------------------- reglas

    /** Lanza una excepción si la unidad está bloqueada para este usuario. */
    public void exigirDesbloqueada(Usuario usr, Unidad u) {
        if (!estaDesbloqueada(usr, u)) {
            int i = unidades.indexOf(u);
            String anterior = i > 0 ? unidades.get(i - 1).etiqueta() : "anterior";
            throw new AccesoDenegadoException("La " + u.etiqueta() + " está bloqueada. "
                    + "Aprueba el examen de la " + anterior + " para desbloquearla.");
        }
    }

    public boolean marcarLeccionLeida(Usuario usr, Unidad u, Leccion l) {
        exigirDesbloqueada(usr, u);
        if (!u.getLecciones().contains(l)) {
            throw new IllegalArgumentException("La lección no pertenece a esta unidad.");
        }
        if (!usr.getProgreso().getLeccionesLeidas().add(l.id())) {
            return false;
        }
        usr.getProgreso().registrarActividad("Leíste la lección «" + l.titulo() + "»");
        sumarPuntos(usr, PUNTOS_LECCION);
        logros.otorgar(usr, Logro.PRIMERA_LECCION);
        gatos.recompensarLeccion(usr);
        bus.publicar(BusEventos.Tipo.LECCION_LEIDA, "¡Lección completada! +" + PUNTOS_LECCION + " puntos", l);
        return true;
    }

    /** Corrige un ejercicio de práctica y aplica puntos, racha, logros y recompensas del gato. */
    public ResultadoPractica verificarPractica(Usuario usr, Unidad u, Ejercicio e, List<String> respuestas) {
        exigirDesbloqueada(usr, u);
        if (!u.getPractica().contains(e)) {
            throw new IllegalArgumentException("El ejercicio no pertenece a la práctica de esta unidad.");
        }
        Progreso p = usr.getProgreso();
        boolean correcta = e.esCorrecta(respuestas);
        boolean primeraVez = false;
        if (correcta) {
            p.setRachaActual(p.getRachaActual() + 1);
            p.setMejorRacha(Math.max(p.getMejorRacha(), p.getRachaActual()));
            p.setRespuestasCorrectas(p.getRespuestasCorrectas() + 1);
            primeraVez = p.getEjerciciosResueltos().add(e.getId());
            if (primeraVez) {
                sumarPuntos(usr, PUNTOS_EJERCICIO);
            }
            logros.otorgar(usr, Logro.PRIMER_EJERCICIO);
            if (p.getRachaActual() >= 5) {
                logros.otorgar(usr, Logro.RACHA_5);
            }
            if (p.getRachaActual() >= 10) {
                logros.otorgar(usr, Logro.RACHA_10);
            }
        } else {
            p.setRachaActual(0);
            p.setRespuestasIncorrectas(p.getRespuestasIncorrectas() + 1);
        }
        String mensaje = gatos.recompensarRespuesta(usr, correcta);
        bus.publicar(correcta ? BusEventos.Tipo.RESPUESTA_CORRECTA : BusEventos.Tipo.RESPUESTA_INCORRECTA,
                mensaje, e);
        if (correcta && primeraVez && practicaCompleta(usr, u)) {
            p.registrarActividad("Completaste la práctica de la " + u.etiqueta());
            bus.publicar(BusEventos.Tipo.PRACTICA_COMPLETA,
                    "¡Práctica de la " + u.etiqueta() + " completada!", u);
        }
        return new ResultadoPractica(correcta, primeraVez, mensaje);
    }

    /** Corrige el examen final completo. Solo se permite si se cumplen los requisitos. */
    public ResultadoExamen corregirExamen(Usuario usr, Unidad u, List<List<String>> respuestas) {
        exigirDesbloqueada(usr, u);
        if (!materiaCompleta(usr, u) || !practicaCompleta(usr, u)) {
            throw new AccesoDenegadoException("Para presentar el examen primero lee todas las lecciones "
                    + "y resuelve todos los ejercicios de práctica de la " + u.etiqueta() + ".");
        }
        List<Ejercicio> preguntas = u.getExamen();
        if (respuestas == null || respuestas.size() != preguntas.size()) {
            throw new IllegalArgumentException("Faltan respuestas en el examen.");
        }
        List<Boolean> detalle = new ArrayList<>();
        int correctas = 0;
        for (int i = 0; i < preguntas.size(); i++) {
            boolean ok = preguntas.get(i).esCorrecta(respuestas.get(i));
            detalle.add(ok);
            if (ok) {
                correctas++;
            }
        }
        int nota = (int) Math.round(correctas * 100.0 / preguntas.size());
        Progreso p = usr.getProgreso();
        p.getMejorNota().merge(u.getNumero(), nota, Math::max);
        p.getIntentosExamen().merge(u.getNumero(), 1, Integer::sum);
        boolean aprobado = nota >= NOTA_MINIMA;
        boolean primeraAprobacion = false;
        Unidad desbloqueada = null;
        if (aprobado) {
            primeraAprobacion = p.getUnidadesAprobadas().add(u.getNumero());
            if (primeraAprobacion) {
                desbloqueada = siguiente(u).orElse(null);
                p.registrarActividad("Aprobaste el examen de la " + u.etiqueta() + " con " + nota + " %");
                sumarPuntos(usr, PUNTOS_EXAMEN);
            } else {
                p.registrarActividad("Repetiste el examen de la " + u.etiqueta() + " (" + nota + " %)");
            }
            if (nota == 100 && logros.otorgar(usr, Logro.EXAMEN_PERFECTO)) {
                sumarPuntos(usr, PUNTOS_PERFECTO);
            }
            logros.otorgar(usr, Logro.PRIMER_EXAMEN);
            if (unidadesAprobadas(usr) >= 3) {
                logros.otorgar(usr, Logro.TRES_UNIDADES);
            }
            if (unidadesAprobadas(usr) == unidades.size()) {
                logros.otorgar(usr, Logro.MAESTRO_JAVA);
            }
        } else {
            p.registrarActividad("Presentaste el examen de la " + u.etiqueta() + " (" + nota + " %)");
        }
        gatos.recompensarExamen(usr, aprobado);
        ResultadoExamen r = new ResultadoExamen(u, correctas, preguntas.size(), nota, aprobado,
                primeraAprobacion, desbloqueada, List.copyOf(detalle), List.copyOf(respuestas));
        if (aprobado) {
            bus.publicar(BusEventos.Tipo.EXAMEN_APROBADO, "¡Aprobaste el examen con " + nota + " %!", r);
            if (desbloqueada != null) {
                bus.publicar(BusEventos.Tipo.UNIDAD_DESBLOQUEADA,
                        "Desbloqueaste la " + desbloqueada.etiqueta() + ": " + desbloqueada.getTitulo(), desbloqueada);
            }
        } else {
            bus.publicar(BusEventos.Tipo.EXAMEN_REPROBADO,
                    "Obtuviste " + nota + " %. Necesitas " + NOTA_MINIMA + " % para aprobar.", r);
        }
        return r;
    }

    private void sumarPuntos(Usuario usr, int puntos) {
        int antes = nivel(usr);
        usr.getProgreso().setPuntos(usr.getProgreso().getPuntos() + puntos);
        bus.publicar(BusEventos.Tipo.PUNTOS, "+" + puntos + " puntos", puntos);
        int despues = nivel(usr);
        if (despues > antes) {
            bus.publicar(BusEventos.Tipo.NIVEL,
                    "¡Subiste al nivel " + despues + ": " + nombreNivel(despues) + "!", despues);
        }
    }
}
