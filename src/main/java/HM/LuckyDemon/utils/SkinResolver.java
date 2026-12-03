package HM.LuckyDemon.utils;

import net.skinsrestorer.api.PropertyUtils;
import net.skinsrestorer.api.SkinsRestorerProvider;

import java.util.UUID;

/**
 * Aisla las clases de SkinsRestorer: solo se carga si el plugin esta presente,
 * asi HMPlugin arranca igual en servidores sin el.
 */
final class SkinResolver {

    private SkinResolver() {
    }

    /** Hash de la textura de la skin que SkinsRestorer tiene asignada al jugador. */
    static String textureHash(UUID uuid, String name, boolean onlineMode) throws Exception {
        return SkinsRestorerProvider.get().getPlayerStorage()
                .getSkinForPlayer(uuid, name, onlineMode)
                .map(PropertyUtils::getSkinTextureHash)
                .orElse(null);
    }
}
