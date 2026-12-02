package ec.edu.uta.aulalogica.servicio;

/**
 * Se lanza cuando se intenta usar algo que todavía está bloqueado
 * (por ejemplo, una unidad sin aprobar la anterior). Así la regla se cumple
 * en la capa de servicio aunque alguien se salte la interfaz.
 */
public class AccesoDenegadoException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public AccesoDenegadoException(String mensaje) {
        super(mensaje);
    }
}
