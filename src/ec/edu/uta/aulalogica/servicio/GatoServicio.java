package ec.edu.uta.aulalogica.servicio;

import ec.edu.uta.aulalogica.modelo.Logro;
import ec.edu.uta.aulalogica.modelo.Mascota;
import ec.edu.uta.aulalogica.modelo.TipoGato;
import ec.edu.uta.aulalogica.modelo.Usuario;
import ec.edu.uta.aulalogica.repositorio.CatalogoGatos;
import ec.edu.uta.aulalogica.repositorio.UsuarioRepositorio;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.LongSupplier;

/**
 * Toda la lógica del gato: asignación aleatoria, cómo bajan sus indicadores,
 * los cuidados y las recompensas por estudiar.
 */
public class GatoServicio {

    /** Cuánto baja cada indicador por MINUTO de uso activo (con la app abierta). */
    public static final double BAJA_COMIDA = 1.2;
    public static final double BAJA_LIMPIEZA = 0.8;
    public static final double BAJA_CARINO = 1.0;
    public static final double BAJA_FELICIDAD = 0.9;

    public enum Accion { ACARICIAR, BANAR, ALIMENTAR, JUGAR }

    public enum Animo { RADIANTE, FELIZ, NORMAL, TRISTE, MUY_TRISTE }

    /** Resultado de un cuidado: si tuvo efecto y qué dice el gato. */
    public record Resultado(boolean exito, String mensaje, Accion accion) {
    }

    /** Tiempo de espera entre usos de cada cuidado (milisegundos). */
    private static final Map<Accion, Long> ESPERA = Map.of(
            Accion.ACARICIAR, 1_200L,
            Accion.BANAR, 20_000L,
            Accion.ALIMENTAR, 4_000L,
            Accion.JUGAR, 12_000L);

    private final CatalogoGatos catalogo;
    private final UsuarioRepositorio repositorio;
    private final LogrosServicio logros;
    private final Random azar;
    private final LongSupplier reloj;
    /** Último uso de cada cuidado, POR USUARIO (varias personas pueden usar la app a la vez). */
    private final Map<String, Map<Accion, Long>> ultimoUso = new java.util.concurrent.ConcurrentHashMap<>();
    /** Último latido recibido de cada usuario (para calcular el tiempo activo). */
    private final Map<String, Long> ultimoLatido = new java.util.concurrent.ConcurrentHashMap<>();
    /** Máximo de segundos que se descuentan por latido (el navegador envía uno cada 15 s). */
    public static final int MAX_SEGUNDOS_POR_LATIDO = 20;

    public GatoServicio(CatalogoGatos catalogo, UsuarioRepositorio repositorio, LogrosServicio logros) {
        this(catalogo, repositorio, logros, new Random(), System::currentTimeMillis);
    }

    public GatoServicio(CatalogoGatos catalogo, UsuarioRepositorio repositorio, LogrosServicio logros,
                        Random azar, LongSupplier reloj) {
        this.catalogo = catalogo;
        this.repositorio = repositorio;
        this.logros = logros;
        this.azar = azar;
        this.reloj = reloj;
    }

    public CatalogoGatos getCatalogo() {
        return catalogo;
    }

    public TipoGato tipoDe(Mascota m) {
        return catalogo.buscar(m.getTipoId());
    }

    // ------------------------------------------------------------ asignación

    /**
     * Elige un gato al azar entre los MENOS repetidos.
     * Así, mientras haya gatos que nadie tiene, no sale el mismo dos veces.
     */
    public Mascota crearMascotaAleatoria() {
        Map<String, Integer> usos = new HashMap<>();
        for (Usuario u : repositorio.listarTodos()) {
            if (u.getMascota() != null) {
                usos.merge(u.getMascota().getTipoId(), 1, Integer::sum);
            }
        }
        List<TipoGato> tipos = catalogo.todos();
        int minimo = Integer.MAX_VALUE;
        for (TipoGato t : tipos) {
            minimo = Math.min(minimo, usos.getOrDefault(t.id(), 0));
        }
        final int min = minimo;
        List<TipoGato> candidatos = tipos.stream()
                .filter(t -> usos.getOrDefault(t.id(), 0) == min)
                .toList();
        TipoGato elegido = candidatos.get(azar.nextInt(candidatos.size()));
        return new Mascota(elegido.id(), elegido.nombre());
    }

    // ------------------------------------------------------------- desgaste

    /** Baja los indicadores según los segundos de uso ACTIVO. Nunca se llama con la app cerrada. */
    public void desgastar(Mascota m, double segundos) {
        double minutos = segundos / 60.0;
        m.subirComida(-BAJA_COMIDA * minutos);
        m.subirLimpieza(-BAJA_LIMPIEZA * minutos);
        m.subirCarino(-BAJA_CARINO * minutos);
        m.subirFelicidad(-BAJA_FELICIDAD * minutos);
    }

    /**
     * El navegador envía un "latido" cada 15 segundos mientras la página está abierta.
     * Solo se descuenta el tiempo real desde el latido anterior (con un máximo), y solo si
     * el estudiante estaba activo. Con la página cerrada no llegan latidos: el gato no se cansa.
     */
    public void latido(Usuario u, boolean activo) {
        long ahora = reloj.getAsLong();
        Long anterior = ultimoLatido.put(u.getUsuario(), ahora);
        if (anterior == null || !activo) {
            return;
        }
        double segundos = Math.min(MAX_SEGUNDOS_POR_LATIDO, Math.max(0, (ahora - anterior) / 1000.0));
        desgastar(u.getMascota(), segundos);
    }

    /** Al iniciar o cerrar sesión se olvida el último latido (no cuenta el tiempo fuera). */
    public void olvidarLatido(Usuario u) {
        ultimoLatido.remove(u.getUsuario());
    }

    // -------------------------------------------------------------- cuidados

    private Map<Accion, Long> usos(Usuario u) {
        return ultimoUso.computeIfAbsent(u.getUsuario(), k -> new EnumMap<>(Accion.class));
    }

    private boolean enEspera(Usuario u, Accion a) {
        Long ultimo = usos(u).get(a);
        return ultimo != null && reloj.getAsLong() - ultimo < ESPERA.get(a);
    }

    private void marcar(Usuario u, Accion a) {
        usos(u).put(a, reloj.getAsLong());
    }

    /** Segundos que faltan para poder repetir una acción (0 si ya se puede). */
    public int segundosRestantes(Usuario u, Accion a) {
        Long ultimo = usos(u).get(a);
        if (ultimo == null) {
            return 0;
        }
        long resta = ESPERA.get(a) - (reloj.getAsLong() - ultimo);
        return resta <= 0 ? 0 : (int) Math.ceil(resta / 1000.0);
    }

    public Resultado acariciar(Usuario u) {
        Mascota m = u.getMascota();
        if (enEspera(u, Accion.ACARICIAR)) {
            return new Resultado(false, "Prrr... ¡con calma, que me derrito!", Accion.ACARICIAR);
        }
        marcar(u, Accion.ACARICIAR);
        m.subirCarino(10);
        m.subirFelicidad(2);
        m.setCaricias(m.getCaricias() + 1);
        if (m.getCaricias() >= 30) {
            logros.otorgar(u, Logro.AMIGO_FIEL);
        }
        revisarRadiante(u);
        String msg = m.getCarino() >= 99
                ? "¡Me siento súper querido! Prrrrr."
                : elegir("¡Prrrr! Me encanta.", "*ronronea feliz*", "¡Más, más! Prrr...",
                "Eres mi persona favorita.");
        return new Resultado(true, msg, Accion.ACARICIAR);
    }

    public Resultado banar(Usuario u) {
        Mascota m = u.getMascota();
        if (m.getLimpieza() >= 90) {
            return new Resultado(false, "¡Ya estoy limpiecito! Báñame más tarde.", Accion.BANAR);
        }
        if (enEspera(u, Accion.BANAR)) {
            return new Resultado(false, "Todavía estoy mojado... espera un poquito.", Accion.BANAR);
        }
        marcar(u, Accion.BANAR);
        m.subirLimpieza(45);
        m.subirFelicidad(3);
        m.setBanos(m.getBanos() + 1);
        u.getProgreso().registrarActividad("Bañaste a " + m.getNombre());
        revisarRadiante(u);
        return new Resultado(true, "¡Splash! Qué fresquito y limpio estoy.", Accion.BANAR);
    }

    public Resultado alimentar(Usuario u) {
        Mascota m = u.getMascota();
        if (m.getComida() >= 92) {
            return new Resultado(false, "No tengo hambre ahora, ¡gracias!", Accion.ALIMENTAR);
        }
        if (m.getCroquetas() <= 0) {
            return new Resultado(false, "No quedan croquetas. Resuelve ejercicios para ganar más.",
                    Accion.ALIMENTAR);
        }
        if (enEspera(u, Accion.ALIMENTAR)) {
            return new Resultado(false, "Ñam... todavía estoy masticando.", Accion.ALIMENTAR);
        }
        marcar(u, Accion.ALIMENTAR);
        m.sumarCroquetas(-1);
        m.subirComida(30);
        m.subirFelicidad(2);
        m.setComidas(m.getComidas() + 1);
        revisarRadiante(u);
        return new Resultado(true, "¡Ñam ñam! Gracias por la croqueta.", Accion.ALIMENTAR);
    }

    public Resultado jugar(Usuario u) {
        Mascota m = u.getMascota();
        if (enEspera(u, Accion.JUGAR)) {
            return new Resultado(false, "Uf, estoy cansado. Juguemos en un ratito.", Accion.JUGAR);
        }
        marcar(u, Accion.JUGAR);
        m.subirFelicidad(15);
        m.subirCarino(4);
        m.setJuegos(m.getJuegos() + 1);
        revisarRadiante(u);
        return new Resultado(true, elegir("¡Atrapé el ovillo! ¡Otra vez!", "¡Qué divertido!",
                "¡Soy el mejor cazador de ovillos!"), Accion.JUGAR);
    }

    // ------------------------------------------------------- estudiar = cuidar

    /** Responder bien pone feliz al gato y da una croqueta. Fallar no castiga. */
    public String recompensarRespuesta(Usuario u, boolean correcta) {
        Mascota m = u.getMascota();
        if (correcta) {
            m.subirFelicidad(6);
            m.sumarCroquetas(1);
            revisarRadiante(u);
            return elegir("¡Bien hecho! Ganaste 1 croqueta.", "¡Correcto! +1 croqueta para mí.",
                    "¡Eres genial! Me ganaste una croqueta.");
        }
        return elegir("¡Casi! Lee la explicación, tú puedes.", "No pasa nada, así se aprende.",
                "¡Ánimo! La próxima sale.");
    }

    public void recompensarLeccion(Usuario u) {
        u.getMascota().subirFelicidad(3);
        revisarRadiante(u);
    }

    public void recompensarExamen(Usuario u, boolean aprobado) {
        if (aprobado) {
            Mascota m = u.getMascota();
            m.subirFelicidad(25);
            m.subirCarino(10);
            m.sumarCroquetas(5);
            revisarRadiante(u);
        }
    }

    private void revisarRadiante(Usuario u) {
        if (u.getMascota().vida() >= 99.5) {
            logros.otorgar(u, Logro.GATO_RADIANTE);
        }
    }

    // ------------------------------------------------------------- estado

    public Animo animo(Mascota m) {
        double v = m.vida();
        if (v >= 85) {
            return Animo.RADIANTE;
        } else if (v >= 65) {
            return Animo.FELIZ;
        } else if (v >= 40) {
            return Animo.NORMAL;
        } else if (v >= 20) {
            return Animo.TRISTE;
        }
        return Animo.MUY_TRISTE;
    }

    public String nombreAnimo(Animo a) {
        return switch (a) {
            case RADIANTE -> "Radiante";
            case FELIZ -> "Feliz";
            case NORMAL -> "Tranquilo";
            case TRISTE -> "Triste";
            case MUY_TRISTE -> "Muy triste";
        };
    }

    /** Lo que el gato "dice" según cómo se siente. */
    public String mensajeEstado(Mascota m) {
        if (m.vida() < 20) {
            return "Me siento muy solito... ¿me cuidas un poquito?";
        }
        double minimo = Math.min(Math.min(m.getComida(), m.getLimpieza()), Math.min(m.getCarino(), m.getFelicidad()));
        if (minimo < 35) {
            if (minimo == m.getComida()) {
                return m.getCroquetas() > 0 ? "Tengo hambre... ¿me das una croqueta?"
                        : "Tengo hambre. ¡Resuelve ejercicios para ganar croquetas!";
            } else if (minimo == m.getLimpieza()) {
                return "Estoy un poco sucio. ¿Me bañas?";
            } else if (minimo == m.getCarino()) {
                return "¿Me das cariñito? Haz clic sobre mí.";
            }
            return "Estoy aburrido. ¡Resolvamos ejercicios juntos!";
        }
        return switch (animo(m)) {
            case RADIANTE -> "¡Me siento increíble! Sigamos aprendiendo.";
            case FELIZ -> "¡Estoy feliz de estudiar contigo!";
            default -> "Aquí estoy, acompañándote.";
        };
    }

    private String elegir(String... opciones) {
        return opciones[azar.nextInt(opciones.length)];
    }
}
