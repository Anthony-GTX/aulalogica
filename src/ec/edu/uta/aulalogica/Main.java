package ec.edu.uta.aulalogica;

import ec.edu.uta.aulalogica.modelo.Unidad;
import ec.edu.uta.aulalogica.repositorio.AlmacenArchivos;
import ec.edu.uta.aulalogica.repositorio.AlmacenPostgres;
import ec.edu.uta.aulalogica.repositorio.AlmacenUsuarios;
import ec.edu.uta.aulalogica.repositorio.CatalogoGatos;
import ec.edu.uta.aulalogica.repositorio.ContenidoRepositorio;
import ec.edu.uta.aulalogica.repositorio.Rutas;
import ec.edu.uta.aulalogica.repositorio.UsuarioRepositorio;
import ec.edu.uta.aulalogica.servicio.AuthServicio;
import ec.edu.uta.aulalogica.servicio.BusEventos;
import ec.edu.uta.aulalogica.servicio.GatoServicio;
import ec.edu.uta.aulalogica.servicio.LogrosServicio;
import ec.edu.uta.aulalogica.servicio.ProgresoServicio;
import ec.edu.uta.aulalogica.web.ApiControlador;
import ec.edu.uta.aulalogica.web.ServidorWeb;
import ec.edu.uta.aulalogica.web.SesionesWeb;

import java.awt.Desktop;
import java.net.URI;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Punto de entrada de AulaLógica Web.
 * Arma las capas (repositorios → servicios → controlador) y levanta el servidor.
 * En tu PC abre el navegador en http://localhost:8080.
 * Publicado en internet (Render), lee la configuración de las variables de entorno (ver Configuracion).
 *
 * En VS Code: abre este archivo y pulsa "Run". Para detener el servidor: botón Stop (o Ctrl + C en la terminal).
 */
public class Main {

    public static void main(String[] args) throws Exception {
        if (!Files.isDirectory(Rutas.contenido()) || !Files.isDirectory(Rutas.web())) {
            System.err.println("No se encontraron las carpetas 'contenido' y 'web'.");
            System.err.println("Abre en VS Code la carpeta completa del proyecto (AulaLogicaWeb).");
            System.exit(1);
        }
        Configuracion config = Configuracion.desdeEntorno();

        // Capa de datos: base de datos PostgreSQL si hay DATABASE_URL; si no, archivos.
        AlmacenUsuarios almacen;
        if (config.baseDatos() != null) {
            try {
                almacen = new AlmacenPostgres(config.baseDatos());
            } catch (Exception e) {
                System.err.println("No se pudo conectar con la base de datos (DATABASE_URL): " + e.getMessage());
                System.exit(1);
                return;
            }
        } else {
            if (config.enInternet()) {
                System.err.println("AVISO: no hay DATABASE_URL. Las cuentas se guardan en archivos y se borrarán");
                System.err.println("       cuando el servidor se reinicie.");
            }
            almacen = new AlmacenArchivos(Rutas.datos());
        }
        Runtime.getRuntime().addShutdownHook(new Thread(almacen::close));
        UsuarioRepositorio repositorio = new UsuarioRepositorio(almacen);
        CatalogoGatos catalogo = CatalogoGatos.cargar(Rutas.contenido().resolve("gatos.txt"));
        ContenidoRepositorio.Carga carga = new ContenidoRepositorio().cargar(Rutas.contenido());
        List<Unidad> unidades = carga.unidades();
        List<String> avisos = new ArrayList<>(carga.errores());
        avisos.addAll(catalogo.getAvisos());

        // Capa de servicios (reglas)
        BusEventos bus = new BusEventos();
        LogrosServicio logros = new LogrosServicio(bus);
        GatoServicio gatos = new GatoServicio(catalogo, repositorio, logros);
        ProgresoServicio progreso = new ProgresoServicio(unidades, gatos, logros, bus);
        AuthServicio auth = new AuthServicio(repositorio, gatos);

        // Controlador y servidor
        ApiControlador api = new ApiControlador(repositorio, catalogo, bus, gatos, progreso, auth, new SesionesWeb(), avisos);
        ServidorWeb servidor;
        if (config.enInternet()) {
            api.usarModoInternet();
            servidor = ServidorWeb.iniciarEnInternet(config.puerto(), config.dominio(), api, Rutas.web());
        } else {
            servidor = ServidorWeb.iniciar(config.puerto(), api, Rutas.web());
        }

        System.out.println("==============================================");
        System.out.println("  AulaLogica esta lista en " + servidor.direccion());
        System.out.println("  Unidades cargadas: " + unidades.size() + "   Gatos: " + catalogo.todos().size());
        System.out.println("  Datos guardados en: " + almacen.descripcion());
        if (config.enInternet()) {
            System.out.println("  Modo internet: escuchando en el puerto " + servidor.puerto());
        }
        for (String a : avisos) {
            System.out.println("  AVISO: " + a);
        }
        if (!config.enInternet()) {
            System.out.println("  Para detenerla: boton Stop de VS Code o Ctrl + C");
        }
        System.out.println("==============================================");

        if (!config.enInternet() && !Arrays.asList(args).contains("--sin-navegador")) {
            abrirNavegador(servidor.direccion());
        }
    }

    private static void abrirNavegador(String url) {
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(new URI(url));
                return;
            }
        } catch (Exception ignorado) {
            // Si no se puede abrir solo, el usuario abre la dirección a mano.
        }
        System.out.println("  Abre en tu navegador: " + url);
    }
}
