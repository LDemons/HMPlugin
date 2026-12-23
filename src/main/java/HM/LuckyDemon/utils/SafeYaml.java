package HM.LuckyDemon.utils;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.logging.Logger;

/**
 * Los .yml con datos del HM (config, stats, events). Bukkit carga vacio un archivo danado y el siguiente guardado
 * borraba todo (vidas incluidas). Aqui cada guardado deja una copia .bak y un archivo danado nunca se pisa sin copiarlo.
 */
public final class SafeYaml {

    private static final Logger LOG = Logger.getLogger("HMPlugin");

    private SafeYaml() {
    }

    /** Al arrancar: si esta danado se usa la copia .bak; sin copia buena, excepcion (mejor no arrancar que perder datos). */
    public static YamlConfiguration load(File file) {
        if (!file.exists()) return new YamlConfiguration();
        try {
            return read(file);
        } catch (IOException | InvalidConfigurationException ex) {
            setAside(file, ex);
        }
        File bak = sibling(file, ".bak");
        try {
            YamlConfiguration good = read(bak);
            LOG.severe("Se usa la ultima copia buena: " + bak.getName());
            return good;
        } catch (IOException | InvalidConfigurationException ex) {
            if (file.length() == 0) return new YamlConfiguration(); // vacio y sin copia: no hay nada que perder
            throw new IllegalStateException(file.getName() + " esta danado y no hay copia buena: arreglalo a mano", ex);
        }
    }

    /** Con el server abierto (/hmreload): si esta danado, excepcion y se sigue con lo que hay en memoria. */
    public static YamlConfiguration reload(File file) {
        try {
            return read(file);
        } catch (IOException | InvalidConfigurationException ex) {
            setAside(file, ex);
            throw new IllegalStateException(file.getName() + " no se puede leer: se siguen usando los datos de antes", ex);
        }
    }

    public static void save(FileConfiguration yaml, File file) throws IOException {
        byte[] text = yaml.saveToString().getBytes(StandardCharsets.UTF_8);
        file.getAbsoluteFile().getParentFile().mkdirs();
        // Primero la copia y despues el cambio de golpe: si se corta la luz, siempre queda uno de los dos entero
        write(sibling(file, ".bak").toPath(), text);
        Path tmp = sibling(file, ".tmp").toPath();
        write(tmp, text);
        try {
            Files.move(tmp, file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) { // Windows no deja si otro programa lo tiene abierto
            write(file.toPath(), text);
            Files.deleteIfExists(tmp);
        }
    }

    private static void write(Path path, byte[] text) throws IOException {
        Files.write(path, text, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING,
                StandardOpenOption.WRITE, StandardOpenOption.DSYNC);
    }

    private static YamlConfiguration read(File file) throws IOException, InvalidConfigurationException {
        String text = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
        if (text.isBlank()) throw new InvalidConfigurationException("archivo vacio");
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.loadFromString(text);
        return yaml;
    }

    private static void setAside(File file, Exception why) {
        File copy = sibling(file, ".danado-" + System.currentTimeMillis());
        LOG.severe(file.getName() + " no se puede leer (" + why.getMessage() + "). Queda una copia en " + copy.getName());
        try {
            Files.copy(file.toPath(), copy.toPath(), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) {
            LOG.severe("No se pudo copiar " + file.getName() + ": " + ex.getMessage());
        }
    }

    private static File sibling(File file, String suffix) {
        return new File(file.getAbsoluteFile().getParentFile(), file.getName() + suffix);
    }

    /** Comprobacion (como Maze.main): correr con paper-api en el classpath. */
    public static void main(String[] args) throws Exception {
        File dir = Files.createTempDirectory("safeyaml").toFile();
        File f = new File(dir, "config.yml");
        check(load(f).getKeys(true).isEmpty(), "sin archivo");
        YamlConfiguration y = new YamlConfiguration();
        y.set("player_lives.a", 2);
        y.set("texto", "ñandú");
        save(y, f);
        check(load(f).getInt("player_lives.a") == 2 && "ñandú".equals(load(f).getString("texto")), "guardar y leer");
        for (String bad : new String[]{"game:\n\tday: 3\n", "", "\0\0\0"}) { // tab, vacio y corte de luz
            Files.writeString(f.toPath(), bad);
            check(load(f).getInt("player_lives.a") == 2, "recupera la copia");
            check(fails(() -> reload(f)), "reload avisa");
            check(Files.readString(f.toPath()).equals(bad), "no pisa el danado");
        }
        Files.writeString(f.toPath(), "game:\n\tday: 3\n");
        Files.delete(sibling(f, ".bak").toPath());
        check(fails(() -> load(f)), "sin copia no arranca");
        save(y, f);
        check(load(f).getInt("player_lives.a") == 2 && !sibling(f, ".tmp").exists(), "guardar encima");
        System.out.println("SafeYaml OK");
    }

    private static boolean fails(Runnable r) {
        try {
            r.run();
            return false;
        } catch (IllegalStateException ex) {
            return true;
        }
    }

    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }
}
