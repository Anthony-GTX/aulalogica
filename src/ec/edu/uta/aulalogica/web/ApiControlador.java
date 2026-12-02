package ec.edu.uta.aulalogica.web;

import ec.edu.uta.aulalogica.modelo.Bloque;
import ec.edu.uta.aulalogica.modelo.Ejercicio;
import ec.edu.uta.aulalogica.modelo.EjercicioCodigo;
import ec.edu.uta.aulalogica.modelo.EjercicioFrase;
import ec.edu.uta.aulalogica.modelo.EjercicioOpcion;
import ec.edu.uta.aulalogica.modelo.Leccion;
import ec.edu.uta.aulalogica.modelo.Logro;
import ec.edu.uta.aulalogica.modelo.Mascota;
import ec.edu.uta.aulalogica.modelo.PlantillaHuecos;
import ec.edu.uta.aulalogica.modelo.Progreso;
import ec.edu.uta.aulalogica.modelo.TipoGato;
import ec.edu.uta.aulalogica.modelo.Unidad;
import ec.edu.uta.aulalogica.modelo.Usuario;
import ec.edu.uta.aulalogica.repositorio.CatalogoGatos;
import ec.edu.uta.aulalogica.repositorio.UsuarioRepositorio;
import ec.edu.uta.aulalogica.servicio.AccesoDenegadoException;
import ec.edu.uta.aulalogica.servicio.AuthServicio;
import ec.edu.uta.aulalogica.servicio.BusEventos;
import ec.edu.uta.aulalogica.servicio.GatoServicio;
import ec.edu.uta.aulalogica.servicio.ProgresoServicio;

import java.awt.Color;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Controlador de la API (capa "controller" del MVC).
 * Recibe las peticiones del navegador, llama a los servicios y responde en JSON.
 *
 * Reglas de seguridad que se cumplen aquí:
 * - Las rutas privadas exigen una sesión iniciada (si no, responde 401).
 * - Toda acción (POST) exige el token CSRF de la sesión.
 * - Las respuestas correctas NUNCA se envían antes de responder: la corrección es del servidor.
 * - Una unidad bloqueada se rechaza con 403 aunque se escriba su dirección a mano.
 */
public class ApiControlador {

    public static final String COOKIE = "AULA_SESION";

    /** Respuesta lista para enviar: código HTTP, cuerpo y (opcional) cookie. */
    public record Respuesta(int estado, Object cuerpo, String cookie) {
    }

    private static final Pattern UNIDAD = Pattern.compile("/unidades/(\\d{1,3})");
    private static final Pattern LECCION = Pattern.compile("/unidades/(\\d{1,3})/lecciones/(\\d{1,3})");
    private static final Pattern LEIDA = Pattern.compile("/unidades/(\\d{1,3})/lecciones/(\\d{1,3})/leida");
    private static final Pattern PRACTICA = Pattern.compile("/unidades/(\\d{1,3})/practica");
    private static final Pattern RESPONDER = Pattern.compile("/unidades/(\\d{1,3})/practica/([a-z0-9-]{1,20})");
    private static final Pattern EXAMEN = Pattern.compile("/unidades/(\\d{1,3})/examen");
    private static final Pattern CUIDADO = Pattern.compile("/gato/(acariciar|banar|alimentar|jugar)");

    private final UsuarioRepositorio repositorio;
    private final CatalogoGatos catalogo;
    private final BusEventos bus;
    private final GatoServicio gatos;
    private final ProgresoServicio progreso;
    private final AuthServicio auth;
    private final SesionesWeb sesiones;
    private final List<String> avisos;
    private final Random azar = new Random();
    private final Object candadoRegistro = new Object();
    private final Map<String, Intentos> intentosLogin = new ConcurrentHashMap<>();
    /** Cuentas creadas por cada IP (solo en internet), para frenar registros masivos. */
    private final Map<String, Deque<Long>> registrosPorIp = new ConcurrentHashMap<>();
    /** Última vez que se guardó a cada usuario por un "latido" del gato. */
    private final Map<String, Long> ultimoGuardadoLatido = new ConcurrentHashMap<>();
    private boolean modoInternet;

    /** Máximo de cuentas nuevas por IP y hora en internet (alto, porque un aula entera comparte la misma IP). */
    private static final int MAX_REGISTROS_POR_HORA = 30;
    /** En cada latido se guarda como máximo una vez por minuto (menos escrituras en la base de datos). */
    private static final long GUARDAR_LATIDO_CADA_MS = 60_000;

    private static final class Intentos {
        int fallos;
        long bloqueadoHasta;
    }

    public ApiControlador(UsuarioRepositorio repositorio, CatalogoGatos catalogo, BusEventos bus, GatoServicio gatos,
                          ProgresoServicio progreso, AuthServicio auth, SesionesWeb sesiones, List<String> avisos) {
        this.repositorio = repositorio;
        this.catalogo = catalogo;
        this.bus = bus;
        this.gatos = gatos;
        this.progreso = progreso;
        this.auth = auth;
        this.sesiones = sesiones;
        this.avisos = List.copyOf(avisos);
    }

    /**
     * Activa el modo internet: cookies con "Secure" (solo viajan por https)
     * y límite de cuentas nuevas por IP.
     */
    public void usarModoInternet() {
        this.modoInternet = true;
    }

    /** Excepción interna para responder 404. */
    private static final class NoEncontrado extends RuntimeException {
        private static final long serialVersionUID = 1L;

        NoEncontrado(String mensaje) {
            super(mensaje);
        }
    }

    // ================================================================ entrada

    public Respuesta atender(Peticion p) {
        String ruta = p.ruta().substring("/api".length());
        boolean post = p.metodo().equals("POST");
        SesionesWeb.SesionWeb s = sesiones.buscar(p.cookie(COOKIE));
        try {
            if (!post && ruta.equals("/sesion")) {
                return ok(sesion(s));
            }
            if (!post && ruta.equals("/gatos")) {
                return ok(Json.obj("gatos", catalogo.todos().stream().map(ApiControlador::tipoJson).toList(),
                        "avisos", avisos));
            }
            if (post && ruta.equals("/login")) {
                return login(p);
            }
            if (post && ruta.equals("/registro")) {
                return registro(p);
            }
            if (s == null) {
                return error(401, "Tu sesión terminó. Inicia sesión otra vez.");
            }
            if (post && !s.csrf().equals(p.cabecera("X-CSRF-Token"))) {
                return error(403, "Petición rechazada por seguridad (token CSRF inválido). Recarga la página.");
            }
            if (post && ruta.equals("/salir")) {
                Usuario u = s.usuario();
                synchronized (u) {
                    guardar(u);
                    gatos.olvidarLatido(u);
                }
                sesiones.cerrar(s.id());
                ultimoGuardadoLatido.remove(u.getUsuario());
                return new Respuesta(200, Json.obj("ok", true), COOKIE + "=; Path=/; HttpOnly; SameSite=Strict; Max-Age=0"
                        + (modoInternet ? "; Secure" : ""));
            }
            Usuario u = s.usuario();
            synchronized (u) {
                bus.iniciarCaptura();
                Object cuerpo;
                List<BusEventos.Evento> eventos;
                try {
                    cuerpo = privado(p, ruta, post, u);
                } finally {
                    eventos = bus.terminarCaptura();
                }
                if (post && debeGuardar(u, ruta)) {
                    guardar(u);
                }
                if (cuerpo instanceof Map<?, ?> m) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> mapa = (Map<String, Object>) m;
                    mapa.put("eventos", eventosJson(eventos));
                    mapa.put("yo", cabecera(u));
                }
                return ok(cuerpo);
            }
        } catch (AccesoDenegadoException e) {
            return error(403, e.getMessage());
        } catch (UncheckedIOException e) {
            System.err.println("Error de datos: " + e.getMessage());
            return error(503, "No se pudo conectar con la base de datos. Intenta de nuevo en unos segundos.");
        } catch (NoEncontrado e) {
            return error(404, e.getMessage());
        } catch (IllegalArgumentException e) {
            return error(400, e.getMessage());
        }
    }

    private Object privado(Peticion p, String ruta, boolean post, Usuario u) {
        Matcher m;
        if (!post) {
            if (ruta.equals("/inicio")) {
                return inicio(u);
            }
            if (ruta.equals("/unidades")) {
                return Json.obj("unidades", progreso.getUnidades().stream().map(un -> unidadResumen(u, un)).toList(),
                        "aprobadas", progreso.unidadesAprobadas(u), "avance", progreso.porcentajeTotal(u));
            }
            if ((m = UNIDAD.matcher(ruta)).matches()) {
                return unidadDetalle(u, unidad(m.group(1)));
            }
            if ((m = LECCION.matcher(ruta)).matches()) {
                return leccion(u, unidad(m.group(1)), Integer.parseInt(m.group(2)));
            }
            if ((m = PRACTICA.matcher(ruta)).matches()) {
                return practica(u, unidad(m.group(1)));
            }
            if ((m = EXAMEN.matcher(ruta)).matches()) {
                return examen(u, unidad(m.group(1)));
            }
            if (ruta.equals("/perfil")) {
                return perfil(u);
            }
            if (ruta.equals("/gato")) {
                return Json.obj("gato", gatoJson(u));
            }
        } else {
            if ((m = LEIDA.matcher(ruta)).matches()) {
                Unidad un = unidad(m.group(1));
                Leccion l = un.leccion(Integer.parseInt(m.group(2)))
                        .orElseThrow(() -> new NoEncontrado("Esa lección no existe."));
                boolean nueva = progreso.marcarLeccionLeida(u, un, l);
                return Json.obj("nueva", nueva, "gato", gatoJson(u));
            }
            if ((m = RESPONDER.matcher(ruta)).matches()) {
                return responder(u, unidad(m.group(1)), m.group(2), p.lista("r"));
            }
            if ((m = EXAMEN.matcher(ruta)).matches()) {
                return entregarExamen(u, unidad(m.group(1)), p);
            }
            if (ruta.equals("/gato/latido")) {
                gatos.latido(u, "true".equals(p.param("activo")));
                return Json.obj("gato", gatoJson(u));
            }
            if (ruta.equals("/gato/nombre")) {
                String nombre = p.param("nombre").strip().replaceAll("\\s+", " ");
                if (nombre.isEmpty() || nombre.length() > 16) {
                    throw new IllegalArgumentException("El nombre debe tener entre 1 y 16 caracteres.");
                }
                u.getMascota().setNombre(nombre);
                u.getProgreso().registrarActividad("Llamaste a tu gato «" + nombre + "»");
                return Json.obj("gato", gatoJson(u));
            }
            if ((m = CUIDADO.matcher(ruta)).matches()) {
                GatoServicio.Resultado r = switch (m.group(1)) {
                    case "acariciar" -> gatos.acariciar(u);
                    case "banar" -> gatos.banar(u);
                    case "alimentar" -> gatos.alimentar(u);
                    default -> gatos.jugar(u);
                };
                return Json.obj("exito", r.exito(), "mensaje", r.mensaje(), "accion", r.accion(), "gato", gatoJson(u));
            }
        }
        throw new NoEncontrado("No existe la ruta " + ruta);
    }

    // ============================================================ sesión

    private Map<String, Object> sesion(SesionesWeb.SesionWeb s) {
        if (s == null) {
            return Json.obj("autenticado", false);
        }
        Usuario u = s.usuario();
        synchronized (u) {
            return Json.obj("autenticado", true, "csrf", s.csrf(), "yo", cabecera(u), "gato", gatoJson(u));
        }
    }

    private Respuesta login(Peticion p) {
        String id = p.param("identificador").strip();
        String clave = p.param("clave");
        String llave = id.toLowerCase(Locale.ROOT);
        Intentos intentos = intentosLogin.computeIfAbsent(llave, k -> new Intentos());
        synchronized (intentos) {
            long ahora = System.currentTimeMillis();
            if (intentos.bloqueadoHasta > ahora) {
                long segundos = (intentos.bloqueadoHasta - ahora + 999) / 1000;
                return error(429, "Demasiados intentos. Espera " + segundos + " segundos e inténtalo de nuevo.");
            }
            Optional<Usuario> encontrado = auth.iniciarSesion(id, clave.toCharArray());
            if (encontrado.isEmpty()) {
                intentos.fallos++;
                if (intentos.fallos >= 5) {
                    intentos.fallos = 0;
                    intentos.bloqueadoHasta = ahora + 60_000;
                }
                return error(401, "Usuario o contraseña incorrectos.");
            }
            intentosLogin.remove(llave);
            Usuario u = encontrado.get();
            boolean yaConectado = sesiones.conectado(u.getUsuario()) != null;
            SesionesWeb.SesionWeb s = sesiones.crear(u);
            if (!yaConectado) {
                gatos.olvidarLatido(s.usuario());
            }
            synchronized (s.usuario()) {
                s.usuario().setUltimoAcceso(u.getUltimoAcceso());
                guardar(s.usuario());
            }
            return new Respuesta(200, sesion(s), cookie(s));
        }
    }

    private Respuesta registro(Peticion p) {
        if (modoInternet && !permitirRegistro(p.ip())) {
            return error(429, "Se crearon demasiadas cuentas desde esta conexión. Intenta en una hora.");
        }
        AuthServicio.Registro r;
        synchronized (candadoRegistro) {
            r = auth.registrar(p.param("nombre"), p.param("usuario"), p.param("correo"),
                    p.param("clave").toCharArray(), p.param("confirmacion").toCharArray());
        }
        if (!r.exitoso()) {
            return new Respuesta(400, Json.obj("error", "Revisa los datos del formulario.", "errores", r.getErrores()), null);
        }
        if (modoInternet) {
            anotarRegistro(p.ip());
        }
        SesionesWeb.SesionWeb s = sesiones.crear(r.getUsuario());
        Map<String, Object> cuerpo = sesion(s);
        cuerpo.put("nuevo", true);
        cuerpo.put("totalGatos", catalogo.todos().size());
        return new Respuesta(200, cuerpo, cookie(s));
    }

    private String cookie(SesionesWeb.SesionWeb s) {
        return COOKIE + "=" + s.id() + "; Path=/; HttpOnly; SameSite=Strict" + (modoInternet ? "; Secure" : "");
    }

    /** ¿Esta IP puede crear otra cuenta? (máximo MAX_REGISTROS_POR_HORA por hora) */
    private boolean permitirRegistro(String ip) {
        Deque<Long> lista = registrosPorIp.computeIfAbsent(ip, k -> new ArrayDeque<>());
        synchronized (lista) {
            long haceUnaHora = System.currentTimeMillis() - 3_600_000;
            while (!lista.isEmpty() && lista.peekFirst() < haceUnaHora) {
                lista.pollFirst();
            }
            return lista.size() < MAX_REGISTROS_POR_HORA;
        }
    }

    private void anotarRegistro(String ip) {
        Deque<Long> lista = registrosPorIp.computeIfAbsent(ip, k -> new ArrayDeque<>());
        synchronized (lista) {
            lista.addLast(System.currentTimeMillis());
        }
    }

    /**
     * Las acciones se guardan siempre. El latido del gato (cada 15 s) se guarda como máximo
     * una vez por minuto: si el servidor se apaga, como mucho se pierde un minuto de barras.
     */
    private boolean debeGuardar(Usuario u, String ruta) {
        if (!ruta.equals("/gato/latido")) {
            return true;
        }
        long ahora = System.currentTimeMillis();
        Long antes = ultimoGuardadoLatido.get(u.getUsuario());
        if (antes != null && ahora - antes < GUARDAR_LATIDO_CADA_MS) {
            return false;
        }
        ultimoGuardadoLatido.put(u.getUsuario(), ahora);
        return true;
    }

    // ============================================================ páginas

    private Map<String, Object> inicio(Usuario u) {
        Unidad actual = progreso.unidadActual(u);
        List<Object> temario = new ArrayList<>();
        for (Unidad un : progreso.getUnidades()) {
            temario.add(Json.obj("numero", un.getNumero(), "titulo", un.getTitulo(), "estado", estado(u, un)));
        }
        return Json.obj(
                "actual", actual == null ? null : Json.obj("numero", actual.getNumero(), "titulo", actual.getTitulo(),
                        "avance", progreso.porcentajeUnidad(u, actual)),
                "todoAprobado", progreso.unidadesAprobadas(u) == progreso.getUnidades().size(),
                "aprobadas", progreso.unidadesAprobadas(u),
                "totalUnidades", progreso.getUnidades().size(),
                "ejercicios", u.getProgreso().getEjerciciosResueltos().size(),
                "puntos", u.getProgreso().getPuntos(),
                "avance", progreso.porcentajeTotal(u),
                "temario", temario);
    }

    private String estado(Usuario u, Unidad un) {
        if (progreso.estaAprobada(u, un)) {
            return "APROBADA";
        }
        if (un == progreso.unidadActual(u)) {
            return "ACTUAL";
        }
        return progreso.estaDesbloqueada(u, un) ? "DISPONIBLE" : "BLOQUEADA";
    }

    private Map<String, Object> unidadResumen(Usuario u, Unidad un) {
        return Json.obj("numero", un.getNumero(), "titulo", un.getTitulo(), "estado", estado(u, un),
                "avance", progreso.porcentajeUnidad(u, un), "mejorNota", progreso.mejorNota(u, un).orElse(null));
    }

    private Unidad unidad(String numero) {
        return progreso.buscarUnidad(Integer.parseInt(numero))
                .orElseThrow(() -> new NoEncontrado("La unidad " + numero + " no existe."));
    }

    private Map<String, Object> unidadDetalle(Usuario u, Unidad un) {
        progreso.exigirDesbloqueada(u, un);
        List<Object> lecciones = new ArrayList<>();
        for (int i = 0; i < un.getLecciones().size(); i++) {
            Leccion l = un.getLecciones().get(i);
            lecciones.add(Json.obj("indice", i, "titulo", l.titulo(), "leida", progreso.leccionLeida(u, l)));
        }
        return Json.obj(
                "numero", un.getNumero(), "titulo", un.getTitulo(), "descripcion", un.getDescripcion(),
                "objetivos", un.getObjetivos(), "avance", progreso.porcentajeUnidad(u, un),
                "aprobada", progreso.estaAprobada(u, un),
                "lecciones", lecciones,
                "practica", Json.obj("total", un.getPractica().size(), "resueltos", progreso.ejerciciosResueltos(u, un)),
                "examen", Json.obj("preguntas", un.getExamen().size(), "puede", progreso.puedePresentarExamen(u, un),
                        "materiaCompleta", progreso.materiaCompleta(u, un),
                        "practicaCompleta", progreso.practicaCompleta(u, un),
                        "mejorNota", progreso.mejorNota(u, un).orElse(null), "intentos", progreso.intentos(u, un),
                        "notaMinima", ProgresoServicio.NOTA_MINIMA));
    }

    private Map<String, Object> leccion(Usuario u, Unidad un, int indice) {
        progreso.exigirDesbloqueada(u, un);
        Leccion l = un.leccion(indice).orElseThrow(() -> new NoEncontrado("Esa lección no existe."));
        List<Object> bloques = new ArrayList<>();
        for (Bloque b : l.bloques()) {
            bloques.add(Json.obj("tipo", b.tipo(), "contenido", b.contenido()));
        }
        return Json.obj("unidad", Json.obj("numero", un.getNumero(), "titulo", un.getTitulo()),
                "indice", indice, "total", un.getLecciones().size(), "titulo", l.titulo(),
                "leida", progreso.leccionLeida(u, l), "bloques", bloques);
    }

    private Map<String, Object> practica(Usuario u, Unidad un) {
        progreso.exigirDesbloqueada(u, un);
        List<Ejercicio> pendientes = new ArrayList<>();
        for (Ejercicio e : un.getPractica()) {
            if (!progreso.ejercicioResuelto(u, e)) {
                pendientes.add(e);
            }
        }
        boolean repaso = pendientes.isEmpty();
        List<Ejercicio> lista = repaso ? un.getPractica() : pendientes;
        return Json.obj("unidad", Json.obj("numero", un.getNumero(), "titulo", un.getTitulo()),
                "repaso", repaso, "ejercicios", lista.stream().map(e -> ejercicioJson(e, true)).toList());
    }

    private Map<String, Object> responder(Usuario u, Unidad un, String id, List<String> respuestas) {
        Ejercicio e = un.getPractica().stream().filter(x -> x.getId().equals(id)).findFirst()
                .orElseThrow(() -> new NoEncontrado("Ese ejercicio no existe."));
        ProgresoServicio.ResultadoPractica r = progreso.verificarPractica(u, un, e, respuestas);
        return Json.obj("correcta", r.correcta(), "primeraVez", r.primeraVez(), "mensajeGato", r.mensajeGato(),
                "respuestaCorrecta", e.respuestaCorrectaTexto(), "explicacion", e.getExplicacion(),
                "practicaCompleta", progreso.practicaCompleta(u, un),
                "puedeExamen", progreso.puedePresentarExamen(u, un), "gato", gatoJson(u));
    }

    private Map<String, Object> examen(Usuario u, Unidad un) {
        progreso.exigirDesbloqueada(u, un);
        if (!progreso.puedePresentarExamen(u, un)) {
            throw new AccesoDenegadoException("Para presentar el examen primero lee todas las lecciones "
                    + "y resuelve todos los ejercicios de práctica.");
        }
        return Json.obj("unidad", Json.obj("numero", un.getNumero(), "titulo", un.getTitulo()),
                "notaMinima", ProgresoServicio.NOTA_MINIMA,
                "preguntas", un.getExamen().stream().map(e -> ejercicioJson(e, false)).toList());
    }

    private Map<String, Object> entregarExamen(Usuario u, Unidad un, Peticion p) {
        List<List<String>> respuestas = new ArrayList<>();
        for (int i = 0; i < un.getExamen().size(); i++) {
            respuestas.add(p.lista("r" + i));
        }
        ProgresoServicio.ResultadoExamen r = progreso.corregirExamen(u, un, respuestas);
        List<Object> revision = new ArrayList<>();
        for (int i = 0; i < r.total(); i++) {
            Ejercicio e = un.getExamen().get(i);
            revision.add(Json.obj("enunciado", e.getEnunciado(), "tipo", e.getTipo(),
                    "tipoNombre", e.getTipo().getEtiqueta(), "correcta", r.detalle().get(i),
                    "tuya", e.describirRespuesta(respuestas.get(i)), "respuestaCorrecta", e.respuestaCorrectaTexto(),
                    "explicacion", e.getExplicacion()));
        }
        Unidad d = r.desbloqueada();
        return Json.obj("unidad", Json.obj("numero", un.getNumero(), "titulo", un.getTitulo()),
                "nota", r.nota(), "correctas", r.correctas(), "total", r.total(), "aprobado", r.aprobado(),
                "primeraAprobacion", r.primeraAprobacion(), "notaMinima", ProgresoServicio.NOTA_MINIMA,
                "desbloqueada", d == null ? null : Json.obj("numero", d.getNumero(), "titulo", d.getTitulo()),
                "revision", revision, "gato", gatoJson(u));
    }

    private Map<String, Object> perfil(Usuario u) {
        Progreso g = u.getProgreso();
        int nivel = progreso.nivel(u);
        List<Object> logros = new ArrayList<>();
        for (Logro l : Logro.values()) {
            logros.add(Json.obj("titulo", l.getTitulo(), "descripcion", l.getDescripcion(),
                    "tiene", g.getLogros().contains(l.name())));
        }
        List<Object> unidades = new ArrayList<>();
        for (Unidad un : progreso.getUnidades()) {
            unidades.add(Json.obj("numero", un.getNumero(), "titulo", un.getTitulo(), "estado", estado(u, un),
                    "lecciones", progreso.leccionesLeidas(u, un) + " / " + un.getLecciones().size(),
                    "practica", progreso.ejerciciosResueltos(u, un) + " / " + un.getPractica().size(),
                    "mejorNota", progreso.mejorNota(u, un).orElse(null)));
        }
        int intentos = g.getRespuestasCorrectas() + g.getRespuestasIncorrectas();
        return Json.obj("nombre", u.getNombre(), "usuario", u.getUsuario(), "correo", u.getCorreo(),
                "iniciales", u.iniciales(), "fechaRegistro", u.getFechaRegistro(),
                "nivel", nivel, "nivelNombre", progreso.nombreNivel(nivel), "puntos", g.getPuntos(),
                "avanceNivel", progreso.avanceNivel(u),
                "faltan", ProgresoServicio.PUNTOS_POR_NIVEL - g.getPuntos() % ProgresoServicio.PUNTOS_POR_NIVEL,
                "mejorRacha", g.getMejorRacha(), "avance", progreso.porcentajeTotal(u),
                "aprobadas", progreso.unidadesAprobadas(u), "totalUnidades", progreso.getUnidades().size(),
                "lecciones", g.getLeccionesLeidas().size(),
                "precision", intentos == 0 ? null : Math.round(g.getRespuestasCorrectas() * 100.0 / intentos),
                "logros", logros, "unidades", unidades, "actividad", g.getActividad(), "gato", gatoJson(u));
    }

    // ============================================================ conversiones

    private Map<String, Object> cabecera(Usuario u) {
        int nivel = progreso.nivel(u);
        return Json.obj("usuario", u.getUsuario(), "nombre", u.getNombre(), "primerNombre", u.primerNombre(),
                "iniciales", u.iniciales(), "puntos", u.getProgreso().getPuntos(), "nivel", nivel,
                "nivelNombre", progreso.nombreNivel(nivel), "racha", u.getProgreso().getRachaActual());
    }

    private Map<String, Object> gatoJson(Usuario u) {
        Mascota m = u.getMascota();
        GatoServicio.Animo a = gatos.animo(m);
        return Json.obj("nombre", m.getNombre(), "tipo", tipoJson(gatos.tipoDe(m)),
                "comida", m.getComida(), "limpieza", m.getLimpieza(), "carino", m.getCarino(),
                "felicidad", m.getFelicidad(), "vida", m.vida(), "croquetas", m.getCroquetas(),
                "animo", a, "animoNombre", gatos.nombreAnimo(a), "mensaje", gatos.mensajeEstado(m),
                "caricias", m.getCaricias(), "banos", m.getBanos(), "comidas", m.getComidas(), "juegos", m.getJuegos());
    }

    private static Map<String, Object> tipoJson(TipoGato t) {
        return Json.obj("id", t.id(), "nombre", t.nombre(), "patron", t.patron(), "patronNombre", t.patron().getNombre(),
                "base", hex(t.base()), "secundario", hex(t.secundario()), "extra", hex(t.extra()),
                "ojos", hex(t.ojos()), "descripcion", t.descripcion());
    }

    private static String hex(Color c) {
        return String.format("#%02X%02X%02X", c.getRed(), c.getGreen(), c.getBlue());
    }

    /** Ejercicio SIN la respuesta correcta: así no se puede ver con las herramientas del navegador. */
    private Map<String, Object> ejercicioJson(Ejercicio e, boolean conPista) {
        Map<String, Object> j = Json.obj("id", e.getId(), "tipo", e.getTipo(), "tipoNombre", e.getTipo().getEtiqueta(),
                "enunciado", e.getEnunciado(), "pista", conPista ? e.getPista() : "");
        switch (e.getTipo()) {
            case OPCION -> {
                List<Object> opciones = new ArrayList<>();
                List<String> textos = ((EjercicioOpcion) e).getOpciones();
                for (int i = 0; i < textos.size(); i++) {
                    opciones.add(Json.obj("indice", i, "texto", textos.get(i)));
                }
                Collections.shuffle(opciones, azar);
                j.put("opciones", opciones);
            }
            case CODIGO -> j.put("lineas", lineas(((EjercicioCodigo) e).getPlantilla()));
            case FRASE -> {
                EjercicioFrase f = (EjercicioFrase) e;
                j.put("lineas", lineas(f.getPlantilla()));
                j.put("banco", f.bancoMezclado(azar));
            }
        }
        return j;
    }

    private static List<Object> lineas(PlantillaHuecos p) {
        List<Object> lineas = new ArrayList<>();
        for (List<PlantillaHuecos.Parte> linea : p.getLineas()) {
            List<Object> partes = new ArrayList<>();
            for (PlantillaHuecos.Parte parte : linea) {
                partes.add(parte.esHueco()
                        ? Json.obj("hueco", parte.hueco(), "largo", p.largoMaximo(parte.hueco()))
                        : Json.obj("texto", parte.texto()));
            }
            lineas.add(partes);
        }
        return lineas;
    }

    private static List<Object> eventosJson(List<BusEventos.Evento> eventos) {
        List<Object> lista = new ArrayList<>();
        for (BusEventos.Evento e : eventos) {
            Map<String, Object> j = Json.obj("tipo", e.tipo(), "mensaje", e.mensaje());
            if (e.dato() instanceof Logro l) {
                j.put("titulo", l.getTitulo());
                j.put("descripcion", l.getDescripcion());
            } else if (e.dato() instanceof Unidad un) {
                j.put("numero", un.getNumero());
            }
            lista.add(j);
        }
        return lista;
    }

    // ============================================================ utilidades

    private void guardar(Usuario u) {
        try {
            repositorio.guardar(u);
        } catch (IOException e) {
            System.err.println("No se pudo guardar a " + u.getUsuario() + ": " + e.getMessage());
        }
    }

    private static Respuesta ok(Object cuerpo) {
        return new Respuesta(200, cuerpo, null);
    }

    private static Respuesta error(int estado, String mensaje) {
        return new Respuesta(estado, Json.obj("error", mensaje), null);
    }
}
