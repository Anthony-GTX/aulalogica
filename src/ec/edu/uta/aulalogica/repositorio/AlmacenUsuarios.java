package ec.edu.uta.aulalogica.repositorio;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

/**
 * Lugar donde se guardan las cuentas. Cada cuenta es un texto (formato .properties)
 * que arma {@link UsuarioRepositorio}. Hay dos formas de guardarlo:
 * <ul>
 *   <li>{@link AlmacenArchivos}: un archivo por usuario en la carpeta datos/usuarios (para usarlo en tu PC).</li>
 *   <li>{@link AlmacenPostgres}: una tabla en una base de datos PostgreSQL (para publicarlo en internet).</li>
 * </ul>
 */
public interface AlmacenUsuarios extends AutoCloseable {

    /** Texto guardado de la cuenta, buscando por nombre de usuario (sin importar mayúsculas). */
    Optional<String> leer(String usuario) throws IOException;

    /** Texto guardado de la cuenta, buscando por correo (sin importar mayúsculas). */
    Optional<String> leerPorCorreo(String correo) throws IOException;

    /** Textos de todas las cuentas. */
    List<String> leerTodos() throws IOException;

    /** Crea o reemplaza la cuenta. */
    void guardar(String usuario, String correo, String texto) throws IOException;

    /** Descripción corta para mostrar al arrancar (sin contraseñas). */
    String descripcion();

    @Override
    default void close() {
        // Por defecto no hay nada que cerrar.
    }
}
