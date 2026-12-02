package ec.edu.uta.aulalogica.web;

import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.io.InputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Datos de una petición HTTP ya leídos: método, ruta, parámetros y cookies. */
public final class Peticion {

    /** Tamaño máximo del cuerpo aceptado (64 KB): suficiente para cualquier formulario. */
    private static final int MAX_CUERPO = 64 * 1024;

    private final HttpExchange intercambio;
    private final String ip;
    private final String metodo;
    private final String ruta;
    private final Map<String, List<String>> parametros = new HashMap<>();
    private final Map<String, String> cookies = new HashMap<>();

    public Peticion(HttpExchange intercambio, String ip) throws IOException {
        this.intercambio = intercambio;
        this.ip = ip;
        this.metodo = intercambio.getRequestMethod().toUpperCase();
        this.ruta = intercambio.getRequestURI().getPath();
        leerParametros(intercambio.getRequestURI().getRawQuery());
        if (metodo.equals("POST")) {
            String tipo = intercambio.getRequestHeaders().getFirst("Content-Type");
            if (tipo != null && tipo.startsWith("application/x-www-form-urlencoded")) {
                leerParametros(leerCuerpo(intercambio.getRequestBody()));
            }
        }
        String cabecera = intercambio.getRequestHeaders().getFirst("Cookie");
        if (cabecera != null) {
            for (String par : cabecera.split(";")) {
                int igual = par.indexOf('=');
                if (igual > 0) {
                    cookies.put(par.substring(0, igual).strip(), par.substring(igual + 1).strip());
                }
            }
        }
    }

    private static String leerCuerpo(InputStream in) throws IOException {
        byte[] datos = in.readNBytes(MAX_CUERPO + 1);
        if (datos.length > MAX_CUERPO) {
            throw new IOException("La petición es demasiado grande.");
        }
        return new String(datos, StandardCharsets.UTF_8);
    }

    private void leerParametros(String texto) {
        if (texto == null || texto.isEmpty()) {
            return;
        }
        for (String par : texto.split("&")) {
            if (par.isEmpty()) {
                continue;
            }
            int igual = par.indexOf('=');
            String clave = decodificar(igual < 0 ? par : par.substring(0, igual));
            String valor = igual < 0 ? "" : decodificar(par.substring(igual + 1));
            parametros.computeIfAbsent(clave, k -> new ArrayList<>()).add(valor);
        }
    }

    private static String decodificar(String s) {
        try {
            return URLDecoder.decode(s, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            return "";
        }
    }

    public String metodo() {
        return metodo;
    }

    public String ruta() {
        return ruta;
    }

    public String param(String nombre) {
        List<String> v = parametros.get(nombre);
        return v == null || v.isEmpty() ? "" : v.get(0);
    }

    public List<String> lista(String nombre) {
        return parametros.getOrDefault(nombre, List.of());
    }

    public String cookie(String nombre) {
        return cookies.get(nombre);
    }

    public String cabecera(String nombre) {
        return intercambio.getRequestHeaders().getFirst(nombre);
    }

    public HttpExchange intercambio() {
        return intercambio;
    }

    /** IP de quien hizo la petición. */
    public String ip() {
        return ip;
    }
}
