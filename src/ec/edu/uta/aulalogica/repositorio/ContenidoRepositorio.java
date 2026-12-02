package ec.edu.uta.aulalogica.repositorio;

import ec.edu.uta.aulalogica.modelo.Bloque;
import ec.edu.uta.aulalogica.modelo.Ejercicio;
import ec.edu.uta.aulalogica.modelo.EjercicioCodigo;
import ec.edu.uta.aulalogica.modelo.EjercicioFrase;
import ec.edu.uta.aulalogica.modelo.EjercicioOpcion;
import ec.edu.uta.aulalogica.modelo.Leccion;
import ec.edu.uta.aulalogica.modelo.TipoEjercicio;
import ec.edu.uta.aulalogica.modelo.Unidad;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Lee la materia desde los archivos contenido/unidadNN.txt.
 * Así se puede agregar o corregir materia editando texto, sin tocar Java.
 * El formato está explicado en contenido/LEEME-FORMATO.txt.
 */
public class ContenidoRepositorio {

    /** Resultado de la carga: las unidades válidas y los errores encontrados. */
    public record Carga(List<Unidad> unidades, List<String> errores) {
    }

    private static final Pattern ARCHIVO = Pattern.compile("unidad(\\d+)\\.txt", Pattern.CASE_INSENSITIVE);
    private static final Pattern DIRECTIVA = Pattern.compile(
            "^(UNIDAD|TITULO|DESCRIPCION|OBJETIVO|LECCION|TEXTO|NOTA|CODIGO|PRACTICA|EXAMEN|EJERCICIO"
                    + "|PREGUNTA|A|B|C|D|CORRECTA|FRASE|OPCIONES|EXPLICACION|PISTA):(.*)$");

    public Carga cargar(Path carpeta) {
        List<Unidad> unidades = new ArrayList<>();
        List<String> errores = new ArrayList<>();
        if (!Files.isDirectory(carpeta)) {
            errores.add("No se encontró la carpeta de contenido: " + carpeta);
            return new Carga(unidades, errores);
        }
        List<Path> archivos;
        try (Stream<Path> s = Files.list(carpeta)) {
            archivos = s.filter(p -> ARCHIVO.matcher(p.getFileName().toString()).matches())
                    .sorted(Comparator.comparingInt(ContenidoRepositorio::numeroArchivo))
                    .toList();
        } catch (IOException e) {
            errores.add("No se pudo leer la carpeta de contenido: " + e.getMessage());
            return new Carga(unidades, errores);
        }
        Set<Integer> numeros = new HashSet<>();
        for (Path a : archivos) {
            String nombre = a.getFileName().toString();
            try {
                Unidad u = parsear(Files.readAllLines(a, StandardCharsets.UTF_8), nombre);
                if (!numeros.add(u.getNumero())) {
                    errores.add(nombre + ": el número de unidad " + u.getNumero() + " está repetido.");
                    continue;
                }
                unidades.add(u);
            } catch (ContenidoException e) {
                errores.add(e.getMessage());
            } catch (IOException e) {
                errores.add(nombre + ": no se pudo leer (" + e.getMessage() + ")");
            }
        }
        unidades.sort(Comparator.comparingInt(Unidad::getNumero));
        return new Carga(List.copyOf(unidades), List.copyOf(errores));
    }

    private static int numeroArchivo(Path p) {
        Matcher m = ARCHIVO.matcher(p.getFileName().toString());
        return m.matches() ? Integer.parseInt(m.group(1)) : Integer.MAX_VALUE;
    }

    public Unidad parsear(List<String> lineas, String archivo) throws ContenidoException {
        Lector lector = new Lector(archivo);
        for (int i = 0; i < lineas.size(); i++) {
            lector.linea(lineas.get(i), i + 1);
        }
        return lector.terminar();
    }

    // ======================================================================

    /** Lee el archivo línea por línea y va armando la unidad. */
    private static final class Lector {

        private enum Seccion { INICIO, LECCIONES, PRACTICA, EXAMEN }

        private enum Campo { NINGUNO, DESCRIPCION, BLOQUE, PREGUNTA, EXPLICACION, FRASE, PISTA }

        private final String archivo;
        private int numero = -1;
        private String titulo;
        private final StringBuilder descripcion = new StringBuilder();
        private final List<String> objetivos = new ArrayList<>();
        private final List<LeccionB> lecciones = new ArrayList<>();
        private final List<EjercicioB> practica = new ArrayList<>();
        private final List<EjercicioB> examen = new ArrayList<>();

        private Seccion seccion = Seccion.INICIO;
        private Campo campo = Campo.NINGUNO;
        private LeccionB leccion;
        private Bloque.Tipo bloqueTipo;
        private StringBuilder bloqueTexto;
        private EjercicioB ejercicio;

        private boolean esperandoCodigo;
        private boolean enCodigo;
        private boolean codigoDeEjercicio;
        private StringBuilder codigo;
        private int lineaCodigo;
        private int lineaActual;

        Lector(String archivo) {
            this.archivo = archivo;
        }

        void linea(String original, int n) throws ContenidoException {
            lineaActual = n;
            String linea = original.replace("\uFEFF", "").replace("\t", "    ").stripTrailing();

            if (enCodigo) {
                if (linea.strip().equals("```")) {
                    cerrarCodigo();
                } else {
                    codigo.append(linea).append('\n');
                }
                return;
            }
            String recortada = linea.strip();
            if (recortada.startsWith("```")) {
                if (!esperandoCodigo) {
                    error("hay un bloque ``` sin una línea CODIGO: antes.");
                }
                esperandoCodigo = false;
                enCodigo = true;
                codigo = new StringBuilder();
                lineaCodigo = n;
                return;
            }
            if (esperandoCodigo && !recortada.isEmpty()) {
                error("después de CODIGO: debe venir un bloque que empiece con ```");
            }
            if (recortada.startsWith("#")) {
                return; // comentario
            }
            Matcher m = DIRECTIVA.matcher(linea);
            if (m.matches()) {
                directiva(m.group(1), m.group(2).strip());
                return;
            }
            continuar(linea);
        }

        private void continuar(String linea) throws ContenidoException {
            switch (campo) {
                case NINGUNO -> {
                    if (!linea.isBlank()) {
                        error("texto fuera de lugar: «" + corto(linea.strip())
                                + "». ¿Falta una línea como TEXTO: o EXPLICACION:?");
                    }
                }
                case DESCRIPCION -> descripcion.append('\n').append(linea);
                case BLOQUE -> bloqueTexto.append('\n').append(linea);
                case PREGUNTA -> ejercicio.pregunta.append('\n').append(linea);
                case EXPLICACION -> ejercicio.explicacion.append('\n').append(linea);
                case FRASE -> ejercicio.frase.append('\n').append(linea);
                case PISTA -> ejercicio.pista.append('\n').append(linea);
            }
        }

        private void directiva(String clave, String valor) throws ContenidoException {
            switch (clave) {
                case "UNIDAD" -> {
                    try {
                        numero = Integer.parseInt(valor);
                    } catch (NumberFormatException e) {
                        error("UNIDAD: debe ser un número.");
                    }
                    campo = Campo.NINGUNO;
                }
                case "TITULO" -> {
                    titulo = valor;
                    campo = Campo.NINGUNO;
                }
                case "DESCRIPCION" -> {
                    descripcion.setLength(0);
                    descripcion.append(valor);
                    campo = Campo.DESCRIPCION;
                }
                case "OBJETIVO" -> {
                    objetivos.add(valor);
                    campo = Campo.NINGUNO;
                }
                case "LECCION" -> {
                    cerrarTodo();
                    if (seccion == Seccion.PRACTICA || seccion == Seccion.EXAMEN) {
                        error("las lecciones deben ir antes de PRACTICA: y de EXAMEN:.");
                    }
                    seccion = Seccion.LECCIONES;
                    leccion = new LeccionB(valor, lineaActual);
                }
                case "TEXTO", "NOTA" -> {
                    if (leccion == null || ejercicio != null) {
                        error(clave + ": solo se usa dentro de una LECCION:.");
                    }
                    cerrarBloque();
                    bloqueTipo = clave.equals("TEXTO") ? Bloque.Tipo.TEXTO : Bloque.Tipo.NOTA;
                    bloqueTexto = new StringBuilder(valor);
                    campo = Campo.BLOQUE;
                }
                case "CODIGO" -> {
                    cerrarBloque();
                    if (ejercicio != null) {
                        if (ejercicio.tipo != TipoEjercicio.CODIGO) {
                            error("CODIGO: dentro de un ejercicio solo se usa en ejercicios de tipo codigo.");
                        }
                        codigoDeEjercicio = true;
                    } else if (leccion != null) {
                        codigoDeEjercicio = false;
                    } else {
                        error("CODIGO: debe ir dentro de una LECCION: o de un EJERCICIO: codigo.");
                    }
                    esperandoCodigo = true;
                    campo = Campo.NINGUNO;
                }
                case "PRACTICA" -> {
                    cerrarTodo();
                    seccion = Seccion.PRACTICA;
                }
                case "EXAMEN" -> {
                    cerrarTodo();
                    seccion = Seccion.EXAMEN;
                }
                case "EJERCICIO" -> {
                    cerrarTodo();
                    if (seccion != Seccion.PRACTICA && seccion != Seccion.EXAMEN) {
                        error("escribe PRACTICA: o EXAMEN: antes de los ejercicios.");
                    }
                    ejercicio = new EjercicioB(tipo(valor), lineaActual);
                }
                case "PREGUNTA" -> {
                    exigirEjercicio(clave);
                    ejercicio.pregunta.setLength(0);
                    ejercicio.pregunta.append(valor);
                    campo = Campo.PREGUNTA;
                }
                case "A", "B", "C", "D" -> {
                    exigirEjercicio(clave);
                    ejercicio.opciones[clave.charAt(0) - 'A'] = valor;
                    campo = Campo.NINGUNO;
                }
                case "CORRECTA" -> {
                    exigirEjercicio(clave);
                    String v = valor.toUpperCase();
                    if (v.length() != 1 || v.charAt(0) < 'A' || v.charAt(0) > 'D') {
                        error("CORRECTA: debe ser A, B, C o D.");
                    }
                    ejercicio.correcta = v.charAt(0) - 'A';
                    campo = Campo.NINGUNO;
                }
                case "FRASE" -> {
                    exigirEjercicio(clave);
                    ejercicio.frase.setLength(0);
                    ejercicio.frase.append(valor);
                    campo = Campo.FRASE;
                }
                case "OPCIONES" -> {
                    exigirEjercicio(clave);
                    ejercicio.banco.clear();
                    for (String o : valor.split("\\|")) {
                        if (!o.isBlank()) {
                            ejercicio.banco.add(o.strip());
                        }
                    }
                    campo = Campo.NINGUNO;
                }
                case "EXPLICACION" -> {
                    exigirEjercicio(clave);
                    ejercicio.explicacion.setLength(0);
                    ejercicio.explicacion.append(valor);
                    campo = Campo.EXPLICACION;
                }
                case "PISTA" -> {
                    exigirEjercicio(clave);
                    ejercicio.pista.setLength(0);
                    ejercicio.pista.append(valor);
                    campo = Campo.PISTA;
                }
                default -> error("directiva desconocida: " + clave);
            }
        }

        private TipoEjercicio tipo(String valor) throws ContenidoException {
            String v = valor.strip().toLowerCase().replace('ó', 'o');
            return switch (v) {
                case "opcion", "multiple", "opcion multiple" -> TipoEjercicio.OPCION;
                case "codigo" -> TipoEjercicio.CODIGO;
                case "frase" -> TipoEjercicio.FRASE;
                default -> {
                    error("tipo de ejercicio desconocido '" + valor + "'. Usa: opcion, codigo o frase.");
                    yield TipoEjercicio.OPCION;
                }
            };
        }

        private void exigirEjercicio(String clave) throws ContenidoException {
            if (ejercicio == null) {
                error(clave + ": debe ir dentro de un EJERCICIO:.");
            }
        }

        private void cerrarCodigo() {
            enCodigo = false;
            String c = codigo.toString().replaceAll("\\s+$", "");
            if (codigoDeEjercicio) {
                ejercicio.codigo = c;
                ejercicio.lineaCodigo = lineaCodigo;
            } else {
                leccion.bloques.add(new Bloque(Bloque.Tipo.CODIGO, c));
            }
            campo = Campo.NINGUNO;
        }

        private void cerrarBloque() {
            if (bloqueTexto != null) {
                String t = limpiar(bloqueTexto);
                if (!t.isEmpty()) {
                    leccion.bloques.add(new Bloque(bloqueTipo, t));
                }
                bloqueTexto = null;
            }
        }

        private void cerrarTodo() {
            cerrarBloque();
            if (leccion != null) {
                lecciones.add(leccion);
                leccion = null;
            }
            if (ejercicio != null) {
                (seccion == Seccion.EXAMEN ? examen : practica).add(ejercicio);
                ejercicio = null;
            }
            campo = Campo.NINGUNO;
        }

        Unidad terminar() throws ContenidoException {
            if (enCodigo) {
                lineaActual = lineaCodigo;
                error("falta cerrar con ``` el bloque de código que empieza aquí.");
            }
            if (esperandoCodigo) {
                error("el archivo termina después de CODIGO: sin el bloque ```.");
            }
            cerrarTodo();
            lineaActual = 1;
            if (numero <= 0) {
                error("falta la línea UNIDAD: con el número de la unidad.");
            }
            if (titulo == null || titulo.isBlank()) {
                error("falta la línea TITULO:.");
            }
            if (lecciones.isEmpty()) {
                error("la unidad no tiene ninguna LECCION:.");
            }
            if (practica.isEmpty()) {
                error("la unidad no tiene ejercicios de PRACTICA:.");
            }
            if (examen.isEmpty()) {
                error("la unidad no tiene preguntas de EXAMEN:.");
            }
            String prefijo = String.format("u%02d", numero);
            List<Leccion> listaLecciones = new ArrayList<>();
            for (int i = 0; i < lecciones.size(); i++) {
                LeccionB l = lecciones.get(i);
                if (l.bloques.isEmpty()) {
                    lineaActual = l.linea;
                    error("la lección «" + l.titulo + "» no tiene contenido.");
                }
                listaLecciones.add(new Leccion(prefijo + "-l" + (i + 1), l.titulo, l.bloques));
            }
            List<Ejercicio> listaPractica = new ArrayList<>();
            for (int i = 0; i < practica.size(); i++) {
                listaPractica.add(construir(practica.get(i), prefijo + "-p" + (i + 1)));
            }
            List<Ejercicio> listaExamen = new ArrayList<>();
            for (int i = 0; i < examen.size(); i++) {
                listaExamen.add(construir(examen.get(i), prefijo + "-e" + (i + 1)));
            }
            return new Unidad(numero, titulo, limpiar(descripcion), objetivos,
                    listaLecciones, listaPractica, listaExamen);
        }

        private Ejercicio construir(EjercicioB b, String id) throws ContenidoException {
            lineaActual = b.linea;
            String pregunta = limpiar(b.pregunta);
            String explicacion = limpiar(b.explicacion);
            String pista = limpiar(b.pista);
            try {
                switch (b.tipo) {
                    case OPCION -> {
                        if (pregunta.isEmpty()) {
                            error("al ejercicio le falta PREGUNTA:.");
                        }
                        List<String> opciones = new ArrayList<>();
                        boolean hueco = false;
                        for (String o : b.opciones) {
                            if (o == null || o.isBlank()) {
                                hueco = true;
                            } else {
                                if (hueco) {
                                    error("las opciones deben ser seguidas (A, B, C, D) sin saltarse letras.");
                                }
                                opciones.add(o);
                            }
                        }
                        if (b.correcta < 0) {
                            error("al ejercicio le falta CORRECTA:.");
                        }
                        return new EjercicioOpcion(id, pregunta, opciones, b.correcta, explicacion, pista);
                    }
                    case CODIGO -> {
                        if (b.codigo == null) {
                            error("al ejercicio de código le falta el bloque CODIGO:.");
                        }
                        String enunciado = pregunta.isEmpty() ? "Completa el código." : pregunta;
                        return new EjercicioCodigo(id, enunciado, b.codigo, explicacion, pista);
                    }
                    default -> {
                        String frase = limpiar(b.frase);
                        if (frase.isEmpty()) {
                            error("al ejercicio le falta FRASE:.");
                        }
                        if (b.banco.isEmpty()) {
                            error("al ejercicio le falta OPCIONES: (las palabras para elegir).");
                        }
                        String enunciado = pregunta.isEmpty() ? "Completa la frase." : pregunta;
                        return new EjercicioFrase(id, enunciado, frase, b.banco, explicacion, pista);
                    }
                }
            } catch (IllegalArgumentException e) {
                error(e.getMessage());
                return null;
            }
        }

        private static String limpiar(StringBuilder sb) {
            return sb.toString().strip();
        }

        private static String corto(String s) {
            return s.length() > 50 ? s.substring(0, 50) + "…" : s;
        }

        private void error(String mensaje) throws ContenidoException {
            throw new ContenidoException(archivo + ", línea " + lineaActual + ": " + mensaje);
        }
    }

    private static final class LeccionB {
        final String titulo;
        final int linea;
        final List<Bloque> bloques = new ArrayList<>();

        LeccionB(String titulo, int linea) {
            this.titulo = titulo;
            this.linea = linea;
        }
    }

    private static final class EjercicioB {
        final TipoEjercicio tipo;
        final int linea;
        final StringBuilder pregunta = new StringBuilder();
        final StringBuilder explicacion = new StringBuilder();
        final StringBuilder pista = new StringBuilder();
        final StringBuilder frase = new StringBuilder();
        final String[] opciones = new String[4];
        final List<String> banco = new ArrayList<>();
        int correcta = -1;
        String codigo;
        int lineaCodigo;

        EjercicioB(TipoEjercicio tipo, int linea) {
            this.tipo = tipo;
            this.linea = linea;
        }
    }
}
