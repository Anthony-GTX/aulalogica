package ec.edu.uta.aulalogica.servicio;

import ec.edu.uta.aulalogica.modelo.Logro;
import ec.edu.uta.aulalogica.modelo.Usuario;

/** Otorga logros (una sola vez cada uno) y avisa a la interfaz. */
public class LogrosServicio {

    private final BusEventos bus;

    public LogrosServicio(BusEventos bus) {
        this.bus = bus;
    }

    /** Devuelve true si el logro es nuevo. */
    public boolean otorgar(Usuario u, Logro logro) {
        if (u.getProgreso().getLogros().add(logro.name())) {
            u.getProgreso().registrarActividad("Logro desbloqueado: " + logro.getTitulo());
            bus.publicar(BusEventos.Tipo.LOGRO, logro.getTitulo(), logro);
            return true;
        }
        return false;
    }

    public boolean tiene(Usuario u, Logro logro) {
        return u.getProgreso().getLogros().contains(logro.name());
    }
}
