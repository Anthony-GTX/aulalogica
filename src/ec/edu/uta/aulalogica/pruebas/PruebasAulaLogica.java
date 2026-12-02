package ec.edu.uta.aulalogica.pruebas;

import ec.edu.uta.aulalogica.modelo.Ejercicio;
import ec.edu.uta.aulalogica.modelo.EjercicioCodigo;
import ec.edu.uta.aulalogica.modelo.EjercicioFrase;
import ec.edu.uta.aulalogica.modelo.EjercicioOpcion;
import ec.edu.uta.aulalogica.modelo.Leccion;
import ec.edu.uta.aulalogica.modelo.Mascota;
import ec.edu.uta.aulalogica.modelo.PlantillaHuecos;
import ec.edu.uta.aulalogica.modelo.Unidad;
import ec.edu.uta.aulalogica.modelo.Usuario;
import ec.edu.uta.aulalogica.repositorio.CatalogoGatos;
import ec.edu.uta.aulalogica.repositorio.ContenidoRepositorio;
import ec.edu.uta.aulalogica.repositorio.Rutas;
import ec.edu.uta.aulalogica.repositorio.AlmacenArchivos;
import ec.edu.uta.aulalogica.repositorio.AlmacenPostgres;
import ec.edu.uta.aulalogica.repositorio.AlmacenUsuarios;
import ec.edu.uta.aulalogica.repositorio.UsuarioRepositorio;
import ec.edu.uta.aulalogica.servicio.AccesoDenegadoException;
import ec.edu.uta.aulalogica.servicio.AuthServicio;
import ec.edu.uta.aulalogica.servicio.BusEventos;
import ec.edu.uta.aulalogica.servicio.GatoServicio;
import ec.edu.uta.aulalogica.servicio.LogrosServicio;
import ec.edu.uta.aulalogica.servicio.ProgresoServicio;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Stream;

/**
 * Pruebas automáticas de la lógica (sin interfaz gráfica).
 * Usan una carpeta temporal, así que NO tocan tus cuentas reales.
 *
 * Ejecutar desde la carpeta del proyecto:
 *   java -cp out ec.edu.uta.aulalogica.pruebas.PruebasAulaLogica
 */
public class PruebasAulaLogica {

    private static int correctas;
    private static int fallidas;

    public static void main(String[] args) throws Exception {
        Path temporal = Files.createTempDirectory("aulalogica-pruebas");
        try {
            probarContenido();
            probarCatalogo();
            probarDireccionBaseDatos();
            probarServicios(new AlmacenArchivos(temporal), "carpeta temporal");
            // Opcional: las mismas pruebas contra PostgreSQL, en una tabla de prueba aparte.
            String bd = System.getenv("AULA_PRUEBA_BD");
            if (bd != null && !bd.isBlank()) {
                try (AlmacenPostgres pg = new AlmacenPostgres(bd, "usuarios_prueba")) {
                    pg.borrarTabla();
                    try (AlmacenPostgres limpio = new AlmacenPostgres(bd, "usuarios_prueba")) {
                        probarServicios(limpio, "PostgreSQL, tabla usuarios_prueba");
                        limpio.borrarTabla();
                    }
                }
            }
        } finally {
            try (Stream<Path> s = Files.walk(temporal)) {
                s.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
            }
        }
        System.out.println();
        System.out.println("Resultado: " + correctas + " pruebas correctas, " + fallidas + " fallidas.");
        System.exit(fallidas == 0 ? 0 : 1);
    }

    private static void verificar(String nombre, boolean condicion) {
        if (condicion) {
            correctas++;
            System.out.println("  OK     " + nombre);
        } else {
            fallidas++;
            System.out.println("  FALLA  " + nombre);
        }
    }

    // ------------------------------------------------------------ contenido

    private static void probarContenido() {
        System.out.println("== Contenido (carpeta " + Rutas.contenido() + ")");
        ContenidoRepositorio.Carga carga = new ContenidoRepositorio().cargar(Rutas.contenido());
        for (String e : carga.errores()) {
            System.out.println("     error: " + e);
        }
        verificar("los archivos de unidades no tienen errores", carga.errores().isEmpty());
        verificar("hay 14 unidades", carga.unidades().size() == 14);
        Set<String> ids = new HashSet<>();
        boolean idsUnicos = true;
        int ejercicios = 0;
        for (Unidad u : carga.unidades()) {
            verificar(u.etiqueta() + ": tiene lecciones, práctica y examen",
                    !u.getLecciones().isEmpty() && u.getPractica().size() >= 3 && u.getExamen().size() >= 3);
            for (Leccion l : u.getLecciones()) {
                idsUnicos &= ids.add(l.id());
            }
            List<Ejercicio> todos = new ArrayList<>(u.getPractica());
            todos.addAll(u.getExamen());
            for (Ejercicio e : todos) {
                idsUnicos &= ids.add(e.getId());
                ejercicios++;
                if (!e.esCorrecta(correcta(e))) {
                    verificar(e.getId() + ": acepta su respuesta correcta", false);
                }
                if (e.esCorrecta(incorrecta(e))) {
                    verificar(e.getId() + ": rechaza una respuesta incorrecta", false);
                }
            }
        }
        verificar("los ids de lecciones y ejercicios son únicos", idsUnicos);
        verificar("los " + ejercicios + " ejercicios aceptan la respuesta correcta y rechazan una incorrecta", true);
    }

    static List<String> correcta(Ejercicio e) {
        List<String> r = new ArrayList<>();
        switch (e.getTipo()) {
            case OPCION -> r.add(String.valueOf(((EjercicioOpcion) e).getCorrecta()));
            case CODIGO -> {
                PlantillaHuecos p = ((EjercicioCodigo) e).getPlantilla();
                for (int i = 0; i < p.cantidadHuecos(); i++) {
                    r.add(p.aceptadas(i).get(0));
                }
            }
            case FRASE -> {
                PlantillaHuecos p = ((EjercicioFrase) e).getPlantilla();
                for (int i = 0; i < p.cantidadHuecos(); i++) {
                    r.add(p.aceptadas(i).get(0));
                }
            }
        }
        return r;
    }

    static List<String> incorrecta(Ejercicio e) {
        List<String> r = new ArrayList<>(correcta(e));
        switch (e.getTipo()) {
            case OPCION -> {
                EjercicioOpcion o = (EjercicioOpcion) e;
                r.set(0, String.valueOf((o.getCorrecta() + 1) % o.getOpciones().size()));
            }
            case CODIGO -> r.set(0, "zz_incorrecto");
            case FRASE -> {
                EjercicioFrase f = (EjercicioFrase) e;
                String otra = "zz_incorrecto";
                for (String b : f.getBanco()) {
                    boolean aceptada = f.getPlantilla().aceptadas(0).stream().anyMatch(a -> a.equalsIgnoreCase(b));
                    if (!aceptada) {
                        otra = b;
                        break;
                    }
                }
                r.set(0, otra);
            }
        }
        return r;
    }

    // ------------------------------------------------------------- catálogo

    private static void probarCatalogo() {
        System.out.println("== Base de gatos");
        CatalogoGatos c = CatalogoGatos.cargar(Rutas.contenido().resolve("gatos.txt"));
        for (String a : c.getAvisos()) {
            System.out.println("     aviso: " + a);
        }
        verificar("gatos.txt se lee sin errores", c.getAvisos().isEmpty());
        verificar("hay al menos 10 gatos distintos", c.todos().size() >= 10);
    }

    // ------------------------------------------------------------- servicios

    private static void probarDireccionBaseDatos() {
        System.out.println("== Dirección de la base de datos (DATABASE_URL)");
        AlmacenPostgres.Conexion c = AlmacenPostgres.interpretar(
                "postgresql://ana:p%40ss%2Fword@ep-ejemplo-123.us-east-2.aws.neon.tech/neondb?sslmode=require&channel_binding=require");
        verificar("convierte postgresql:// a jdbc:postgresql://",
                c.urlJdbc().equals("jdbc:postgresql://ep-ejemplo-123.us-east-2.aws.neon.tech:5432/neondb"));
        verificar("separa usuario y contraseña (con caracteres especiales)",
                "ana".equals(c.credenciales().getProperty("user")) && "p@ss/word".equals(c.credenciales().getProperty("password")));
        verificar("la contraseña no aparece en la descripción", !c.descripcion().contains("p@ss"));
        verificar("usa SSL en servidores remotos", "require".equals(c.credenciales().getProperty("sslmode")));
        verificar("en localhost no exige SSL", "disable".equals(AlmacenPostgres.interpretar(
                "postgres://yo:x@localhost:5433/aula").credenciales().getProperty("sslmode")));
        boolean rechaza;
        try {
            AlmacenPostgres.interpretar("mysql://x@y/z");
            rechaza = false;
        } catch (IllegalArgumentException e) {
            rechaza = true;
        }
        verificar("rechaza direcciones que no son de PostgreSQL", rechaza);
    }

    private static void probarServicios(AlmacenUsuarios almacen, String donde) throws Exception {
        System.out.println("== Registro, sesión, progreso y gato (" + donde + ")");
        UsuarioRepositorio repo = new UsuarioRepositorio(almacen);
        CatalogoGatos catalogo = CatalogoGatos.cargar(Rutas.contenido().resolve("gatos.txt"));
        List<Unidad> unidades = new ContenidoRepositorio().cargar(Rutas.contenido()).unidades();
        BusEventos bus = new BusEventos();
        List<BusEventos.Tipo> eventos = new ArrayList<>();
        bus.suscribir(e -> eventos.add(e.tipo()));
        LogrosServicio logros = new LogrosServicio(bus);
        AtomicLong reloj = new AtomicLong(1_000_000);
        GatoServicio gatos = new GatoServicio(catalogo, repo, logros, new Random(7), reloj::get);
        ProgresoServicio progreso = new ProgresoServicio(unidades, gatos, logros, bus);
        AuthServicio auth = new AuthServicio(repo, gatos);

        // --- registro
        AuthServicio.Registro r = auth.registrar("Ana Pérez", "ana_perez", "Ana@Correo.com",
                "clave1234".toCharArray(), "clave1234".toCharArray());
        verificar("registro válido", r.exitoso());
        Usuario ana = r.getUsuario();
        verificar("al registrarse recibe un gato", ana.getMascota() != null);
        verificar("usuario repetido se rechaza", auth.registrar("Otra", "ANA_PEREZ", "otra@correo.com",
                "clave1234".toCharArray(), "clave1234".toCharArray()).getErrores().containsKey("usuario"));
        verificar("correo repetido se rechaza (sin importar mayúsculas)", auth.registrar("Otra", "otra",
                "ana@correo.com", "clave1234".toCharArray(), "clave1234".toCharArray()).getErrores().containsKey("correo"));
        verificar("contraseña corta se rechaza", auth.registrar("Beto", "beto", "beto@correo.com",
                "a1".toCharArray(), "a1".toCharArray()).getErrores().containsKey("clave"));
        verificar("contraseña sin números se rechaza", auth.registrar("Beto", "beto", "beto@correo.com",
                "soloLetras".toCharArray(), "soloLetras".toCharArray()).getErrores().containsKey("clave"));
        verificar("confirmación distinta se rechaza", auth.registrar("Beto", "beto", "beto@correo.com",
                "clave1234".toCharArray(), "clave9999".toCharArray()).getErrores().containsKey("confirmacion"));
        verificar("correo inválido se rechaza", auth.registrar("Beto", "beto", "beto-correo",
                "clave1234".toCharArray(), "clave1234".toCharArray()).getErrores().containsKey("correo"));
        verificar("nombre reservado de Windows se rechaza", auth.registrar("Beto", "con", "c@correo.com",
                "clave1234".toCharArray(), "clave1234".toCharArray()).getErrores().containsKey("usuario"));

        String guardado = almacen.leer("ana_perez").orElse("");
        verificar("la cuenta queda guardada", guardado.contains("usuario=ana_perez"));
        verificar("la contraseña NO se guarda en texto plano", !guardado.contains("clave1234"));

        // --- inicio de sesión
        verificar("login con usuario y clave correctos", auth.iniciarSesion("ana_perez", "clave1234".toCharArray()).isPresent());
        verificar("login con correo (otras mayúsculas)", auth.iniciarSesion("ANA@correo.com", "clave1234".toCharArray()).isPresent());
        verificar("login con clave incorrecta falla", auth.iniciarSesion("ana_perez", "otraClave1".toCharArray()).isEmpty());
        verificar("login con usuario inexistente falla", auth.iniciarSesion("nadie", "clave1234".toCharArray()).isEmpty());

        // --- dos usuarios no se mezclan
        Usuario luis = auth.registrar("Luis Mora", "luis", "luis@correo.com",
                "luis2024x".toCharArray(), "luis2024x".toCharArray()).getUsuario();
        Unidad u1 = unidades.get(0);
        Unidad u2 = unidades.get(1);
        progreso.marcarLeccionLeida(ana, u1, u1.getLecciones().get(0));
        repo.guardar(ana);
        Usuario luisDisco = repo.buscarPorUsuario("luis").orElseThrow();
        verificar("el progreso de Ana no aparece en Luis", luisDisco.getProgreso().getLeccionesLeidas().isEmpty());
        verificar("Ana tiene 10 puntos por su lección", ana.getProgreso().getPuntos() == ProgresoServicio.PUNTOS_LECCION);

        // --- desbloqueo validado en el servicio
        verificar("la Unidad 1 está desbloqueada", progreso.estaDesbloqueada(ana, u1));
        verificar("la Unidad 2 empieza bloqueada", !progreso.estaDesbloqueada(ana, u2));
        boolean rechazada = false;
        try {
            progreso.verificarPractica(ana, u2, u2.getPractica().get(0), correcta(u2.getPractica().get(0)));
        } catch (AccesoDenegadoException e) {
            rechazada = true;
        }
        verificar("practicar en una unidad bloqueada lanza AccesoDenegadoException", rechazada);
        rechazada = false;
        try {
            progreso.corregirExamen(ana, u1, respuestasExamen(u1, 0));
        } catch (AccesoDenegadoException e) {
            rechazada = true;
        }
        verificar("no se puede presentar el examen sin completar materia y práctica", rechazada);

        for (Leccion l : u1.getLecciones()) {
            progreso.marcarLeccionLeida(ana, u1, l);
        }
        int croquetasAntes = ana.getMascota().getCroquetas();
        Ejercicio primero = u1.getPractica().get(0);
        ProgresoServicio.ResultadoPractica mal = progreso.verificarPractica(ana, u1, primero, incorrecta(primero));
        verificar("una respuesta incorrecta no cuenta como resuelta", !mal.correcta()
                && !progreso.ejercicioResuelto(ana, primero));
        for (Ejercicio e : u1.getPractica()) {
            progreso.verificarPractica(ana, u1, e, correcta(e));
        }
        verificar("la práctica queda completa", progreso.practicaCompleta(ana, u1));
        verificar("cada acierto da una croqueta al gato",
                ana.getMascota().getCroquetas() == croquetasAntes + u1.getPractica().size());
        verificar("se ganó el logro de racha de 5", ana.getProgreso().getLogros().contains("RACHA_5"));

        ProgresoServicio.ResultadoExamen bajo = progreso.corregirExamen(ana, u1, respuestasExamen(u1, 2));
        verificar("examen con 2 errores de 5 = 60 % y NO aprueba", bajo.nota() == 60 && !bajo.aprobado());
        verificar("la Unidad 2 sigue bloqueada", !progreso.estaDesbloqueada(ana, u2));
        ProgresoServicio.ResultadoExamen alto = progreso.corregirExamen(ana, u1, respuestasExamen(u1, 0));
        verificar("examen perfecto = 100 % y aprueba", alto.nota() == 100 && alto.aprobado());
        verificar("aprobar desbloquea la Unidad 2", progreso.estaDesbloqueada(ana, u2) && alto.desbloqueada() == u2);
        verificar("se publicó el evento EXAMEN_APROBADO", eventos.contains(BusEventos.Tipo.EXAMEN_APROBADO));
        verificar("se guarda la mejor nota (100) y 2 intentos",
                progreso.mejorNota(ana, u1).orElse(0) == 100 && progreso.intentos(ana, u1) == 2);

        repo.guardar(ana);
        Usuario anaDisco = repo.buscarPorUsuario("ana_perez").orElseThrow();
        verificar("el progreso se conserva al volver a leer del disco",
                anaDisco.getProgreso().getUnidadesAprobadas().contains(1)
                        && anaDisco.getMascota().getTipoId().equals(ana.getMascota().getTipoId()));
        verificar("Luis sigue con la Unidad 2 bloqueada", !progreso.estaDesbloqueada(luisDisco, u2));

        // --- gato
        Set<String> tipos = new HashSet<>();
        for (Usuario u : repo.listarTodos()) {
            tipos.add(u.getMascota().getTipoId());
        }
        for (int i = 0; tipos.size() < catalogo.todos().size() && i < 40; i++) {
            Optional<Usuario> nuevo = Optional.ofNullable(auth.registrar("Prueba Gato", "gato" + i,
                    "gato" + i + "@correo.com", "clave1234".toCharArray(), "clave1234".toCharArray()).getUsuario());
            nuevo.ifPresent(u -> tipos.add(u.getMascota().getTipoId()));
            if (tipos.size() < i + 3) {
                break;
            }
        }
        verificar("los primeros usuarios reciben gatos distintos (sin repetir)", tipos.size() == catalogo.todos().size());

        Mascota m = luis.getMascota();
        double comidaAntes = m.getComida();
        gatos.desgastar(m, 60);
        verificar("en 1 minuto activo la comida baja " + GatoServicio.BAJA_COMIDA,
                Math.abs((comidaAntes - m.getComida()) - GatoServicio.BAJA_COMIDA) < 1e-9);
        double carinoAntes = m.getCarino();
        verificar("acariciar funciona", gatos.acariciar(luis).exito() && m.getCarino() > carinoAntes);
        verificar("acariciar de inmediato otra vez debe esperar", !gatos.acariciar(luis).exito());
        reloj.addAndGet(2_000);
        verificar("después de la espera se puede acariciar", gatos.acariciar(luis).exito());
        m.setCroquetas(0);
        m.setComida(10);
        verificar("sin croquetas no se puede alimentar", !gatos.alimentar(luis).exito());
        m.setLimpieza(95);
        verificar("si está limpio no se baña", !gatos.banar(luis).exito());
        m.setLimpieza(20);
        verificar("si está sucio se baña y sube la limpieza", gatos.banar(luis).exito() && m.getLimpieza() == 65);

        // --- corrección flexible
        verificar("en código, los espacios alrededor de símbolos no importan",
                EjercicioCodigo.normalizar("i += 1").equals(EjercicioCodigo.normalizar("i+=1")));
        verificar("en código, las mayúsculas sí importan",
                !EjercicioCodigo.normalizar("System").equals(EjercicioCodigo.normalizar("system")));
    }

    /** Respuestas del examen con cierta cantidad de errores al inicio. */
    private static List<List<String>> respuestasExamen(Unidad u, int errores) {
        List<List<String>> r = new ArrayList<>();
        for (int i = 0; i < u.getExamen().size(); i++) {
            Ejercicio e = u.getExamen().get(i);
            r.add(i < errores ? incorrecta(e) : correcta(e));
        }
        return r;
    }
}
