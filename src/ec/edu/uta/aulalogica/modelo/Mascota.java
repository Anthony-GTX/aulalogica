package ec.edu.uta.aulalogica.modelo;

/**
 * El gato de un usuario y su estado.
 * Los indicadores van de 0 a 100. La "vida" es el promedio de los cuatro.
 */
public class Mascota {

    public static final int MAX_CROQUETAS = 99;

    private String tipoId;
    private String nombre;
    private double comida = 80;
    private double limpieza = 80;
    private double carino = 80;
    private double felicidad = 80;
    private int croquetas = 3;
    private int caricias;
    private int banos;
    private int comidas;
    private int juegos;

    public Mascota(String tipoId, String nombre) {
        this.tipoId = tipoId;
        this.nombre = nombre;
    }

    /** Vida general del gato: promedio de comida, limpieza, cariño y felicidad. */
    public double vida() {
        return (comida + limpieza + carino + felicidad) / 4.0;
    }

    private static double limitar(double v) {
        return Math.max(0, Math.min(100, v));
    }

    public void subirComida(double d) {
        comida = limitar(comida + d);
    }

    public void subirLimpieza(double d) {
        limpieza = limitar(limpieza + d);
    }

    public void subirCarino(double d) {
        carino = limitar(carino + d);
    }

    public void subirFelicidad(double d) {
        felicidad = limitar(felicidad + d);
    }

    public void sumarCroquetas(int n) {
        croquetas = Math.max(0, Math.min(MAX_CROQUETAS, croquetas + n));
    }

    public String getTipoId() {
        return tipoId;
    }

    public void setTipoId(String tipoId) {
        this.tipoId = tipoId;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public double getComida() {
        return comida;
    }

    public void setComida(double comida) {
        this.comida = limitar(comida);
    }

    public double getLimpieza() {
        return limpieza;
    }

    public void setLimpieza(double limpieza) {
        this.limpieza = limitar(limpieza);
    }

    public double getCarino() {
        return carino;
    }

    public void setCarino(double carino) {
        this.carino = limitar(carino);
    }

    public double getFelicidad() {
        return felicidad;
    }

    public void setFelicidad(double felicidad) {
        this.felicidad = limitar(felicidad);
    }

    public int getCroquetas() {
        return croquetas;
    }

    public void setCroquetas(int croquetas) {
        this.croquetas = Math.max(0, Math.min(MAX_CROQUETAS, croquetas));
    }

    public int getCaricias() {
        return caricias;
    }

    public void setCaricias(int caricias) {
        this.caricias = caricias;
    }

    public int getBanos() {
        return banos;
    }

    public void setBanos(int banos) {
        this.banos = banos;
    }

    public int getComidas() {
        return comidas;
    }

    public void setComidas(int comidas) {
        this.comidas = comidas;
    }

    public int getJuegos() {
        return juegos;
    }

    public void setJuegos(int juegos) {
        this.juegos = juegos;
    }
}
