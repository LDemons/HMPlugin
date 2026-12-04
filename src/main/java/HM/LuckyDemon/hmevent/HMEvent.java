package HM.LuckyDemon.hmevent;

/**
 * Evento de dificultad: un cambio corto que sale por sorteo (EventManager). Todo su estado sale de los segundos
 * que lleva activo, asi se puede retomar tras reiniciar el server sin volver a llamar a start.
 */
public abstract class HMEvent {

    public static final int EASY = 0, MEDIUM = 1, HARD = 2;

    final String id, name, description;
    final int tier, minDay, maxDay;
    final int seconds; // 0 = sin fin fijo (acaba cuando done() da true)

    protected HMEvent(String id, String name, String description, int tier, int minDay, int maxDay, int seconds) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.tier = tier;
        this.minDay = minDay;
        this.maxDay = maxDay;
        this.seconds = seconds;
    }

    /** Cada segundo, con los segundos que lleva (empieza en 1). */
    protected void second(int elapsed) {
    }

    /** false: no sale en el sorteo (in extrema res antes de matar al dragon). /hm evento <id> lo lanza igual. */
    protected boolean available() {
        return true;
    }

    /** Jugador del evento (su cabeza en la tragamonedas); null = "?". */
    protected String owner() {
        return null;
    }

    /** Cada tick. */
    protected void tick() {
    }

    /** Para los eventos sin duracion fija. */
    protected boolean done() {
        return false;
    }

    /** Al acabar por tiempo o por done() (no con /hm evento parar): castigos y finales. Va antes de end(). */
    protected void finish() {
    }

    protected void end() {
    }

    /** Descripcion del recordatorio de arriba a la izquierda (puede cambiar, como en las segundas partes). */
    protected String description(int elapsed) {
        return description;
    }

    /** Lo que queda de la barra de jefe (1 a 0). */
    protected float progress(int elapsed) {
        return 1f - elapsed / (float) seconds;
    }

    /** false: sin barra roja de tiempo arriba (eventos muy cortos, como Levitacion). */
    protected boolean bar() {
        return true;
    }

    /** Texto de la barra de jefe. */
    protected String label(int elapsed) {
        return seconds > 0 ? name + " <white>" + time(seconds - elapsed) : name;
    }

    static String time(int s) {
        return Math.max(0, s) / 60 + ":" + String.format("%02d", Math.max(0, s) % 60);
    }
}
