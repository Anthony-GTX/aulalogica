package ec.edu.uta.aulalogica.modelo;

import java.awt.Color;

/**
 * Un tipo de gato del catálogo ("base de gatos").
 * Se lee del archivo contenido/gatos.txt.
 *
 * @param id          identificador único (no cambiarlo después de que haya usuarios)
 * @param nombre      nombre con el que llega el gato (el usuario puede cambiarlo)
 * @param patron      patrón del pelaje
 * @param base        color principal del pelaje
 * @param secundario  color de rayas, manchas, pecho o puntas
 * @param extra       tercer color (solo lo usa el calicó)
 * @param ojos        color de los ojos
 * @param descripcion personalidad del gato
 */
public record TipoGato(String id, String nombre, Patron patron, Color base, Color secundario,
                       Color extra, Color ojos, String descripcion) {
}
