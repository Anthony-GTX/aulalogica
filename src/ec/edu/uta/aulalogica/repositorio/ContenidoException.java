package ec.edu.uta.aulalogica.repositorio;

/** Error en un archivo de contenido. El mensaje indica archivo y línea. */
public class ContenidoException extends Exception {

    private static final long serialVersionUID = 1L;

    public ContenidoException(String mensaje) {
        super(mensaje);
    }
}
