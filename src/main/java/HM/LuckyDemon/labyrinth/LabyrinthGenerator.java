package HM.LuckyDemon.labyrinth;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.TreeType;
import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Directional;
import org.bukkit.block.data.FaceAttachable;
import org.bukkit.block.data.MultipleFacing;
import org.bukkit.block.data.Orientable;
import org.bukkit.block.data.type.Stairs;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.BlockPopulator;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.LimitedRegion;
import org.bukkit.generator.WorldInfo;
import org.bukkit.util.noise.SimplexNoiseGenerator;

import java.util.List;
import java.util.Random;

/**
 * The Labyrinth: muros de piedra de 70 de alto y 5 de ancho (ver Maze) con enredaderas, una capa de barreras encima
 * de todo (no se puede subir ni volar por arriba), suelo de piedra en los pasillos y el oasis de pasto con su lago
 * en el centro.
 */
public class LabyrinthGenerator extends ChunkGenerator {

    private static final int FLOOR = Maze.FLOOR_Y;
    /** Lago del oasis: centro y radio medio (el borde se deforma con ruido para que no sea un círculo). */
    private static final int LAKE_X = -10, LAKE_Z = -10, LAKE_R = 25;
    /** Llegada: al sureste del lago, lejos del agua. */
    public static final double ARRIVAL_X = 30.5, ARRIVAL_Z = 30.5;
    /** Del oasis a la piedra: el pasto se va mezclando 12 bloques hacia dentro y se acaba 24 bloques hacia fuera. */
    private static final double FADE_IN = 12, FADE_OUT = 24;
    /** Alrededor de los portales de salida: pasto entero hasta 4 bloques del centro y nada desde 16. */
    private static final double PORTAL_GREEN = 4, PORTAL_FADE = 16;
    private static final int OASIS_LO = Maze.OASIS_MIN * 16, OASIS_HI = (Maze.OASIS_MAX + 1) * 16 - 1;

    private static final BlockFace[] SIDES = { BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST };

    /** Cuánto se mete el bloque en el lago: > 0 dentro (más = más hondo), un poco por debajo de 0 es la orilla. */
    private static double lake(long seed, int x, int z) {
        double dx = x - LAKE_X, dz = z - LAKE_Z;
        double edge = LAKE_R + SimplexNoiseGenerator.getNoise(x / 20.0 + seed % 1000, z / 20.0) * 9;
        return edge - Math.sqrt(dx * dx + dz * dz);
    }

    @Override
    public void generateNoise(WorldInfo info, Random random, int cx, int cz, ChunkData chunk) {
        long seed = info.getSeed();
        boolean oasis = Maze.oasis(cx, cz);
        boolean portal = !oasis && Maze.portal(seed, cx, cz);
        int[] room = oasis ? null : Maze.room(seed, cx, cz);
        int[] near = oasis ? null : room != null ? room : LabyrinthRooms.nearRoom(seed, cx, cz);
        // Bedrock hondo: el canal y el pozo de las salas bajan hasta 30 bloques sin abrirse al vacío
        chunk.setRegion(0, FLOOR - 32, 0, 16, FLOOR, 16, Material.BEDROCK);
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                int wx = cx * 16 + x, wz = cz * 16 + z;
                chunk.setBlock(x, Maze.WALL_TOP + 1, z, Material.BARRIER);
                if (Maze.isWall(seed, wx, wz)) {
                    wall(seed, random, chunk, x, z, wx, wz);
                    continue;
                }
                if (room != null && LabyrinthRooms.inside(room, wx, wz)) {
                    vine(seed, random, chunk, x, z, wx, wz);
                    continue;
                }
                // Cuánto pasto hay aquí (0 piedra, 1 pasto), con ruido para que el paso no sea en línea recta
                double green = green(seed, wx, wz) + SimplexNoiseGenerator.getNoise(wx / 9.0, wz / 9.0 + seed % 997) * 0.2;
                if (green > 0.66) {
                    if (oasis) oasisFloor(seed, random, chunk, x, z, wx, wz);
                    else grass(random, chunk, x, z);
                } else if (green > 0.4) {
                    mixedFloor(random, chunk, x, z);
                } else if (near != null && random.nextDouble() < LabyrinthRooms.blend(near, wx, wz)
                        + SimplexNoiseGenerator.getNoise(wx / 9.0, wz / 9.0 + seed % 613) * 0.25) {
                    LabyrinthRooms.blendFloor(near, random, chunk, x, z); // la sala se nota antes de llegar
                } else {
                    mazeFloor(random, chunk, x, z);
                }
                vine(seed, random, chunk, x, z, wx, wz);
                if (!oasis) webs(seed, random, chunk, x, z, wx, wz);
            }
        }
        if (oasis) return;
        if (room != null) {
            LabyrinthRooms.generate(seed, room, random, cx, cz, chunk);
            return;
        }
        if (portal) {
            portal(chunk);
            return;
        }
        if (Maze.chest(seed, cx, cz)) camp(random, chunk);
        bridges(seed, random, cx, cz, chunk);
    }

    /**
     * Muro con la cara gastada: en la capa de fuera faltan bloques a manchas y en la segunda alguno más hondo (quedan
     * al menos 3 de grosor). Si el tramo tiene agujero (Maze.holeTop), se abre hasta esa altura.
     */
    private static void wall(long seed, Random random, ChunkData chunk, int x, int z, int wx, int wz) {
        int depth = 0;
        for (BlockFace f : SIDES) {
            if (!Maze.isWall(seed, wx + f.getModX(), wz + f.getModZ())) depth = 1;
            else if (depth == 0 && !Maze.isWall(seed, wx + 2 * f.getModX(), wz + 2 * f.getModZ())) depth = 2;
        }
        int hole = Maze.holeTop(seed, wx, wz);
        // Solo algunos tramos están rotos (manchas grandes), y dentro de ellos los huecos van juntos
        boolean worn = depth > 0 && SimplexNoiseGenerator.getNoise(wx / 40.0, wz / 40.0 + seed % 577) > 0.1;
        // Bajo el suelo también es muro: el canal y las grietas de las salas no dejan ver bedrock
        for (int y = FLOOR - 31; y < FLOOR; y++) chunk.setBlock(x, y, z, wallBlock(random, y));
        for (int y = FLOOR; y <= Maze.WALL_TOP; y++) {
            if (y == FLOOR && hole > 0) {
                chunk.setBlock(x, y, z, random.nextBoolean() ? Material.COBBLESTONE : Material.MOSSY_COBBLESTONE);
                continue;
            }
            if (y <= hole) continue;
            if (worn && y > FLOOR) {
                double n = SimplexNoiseGenerator.getNoise(wx / 6.0, y / 9.0, wz / 6.0 + seed % 991);
                if (n > (depth == 1 ? 0.55 : 0.78)) continue;
            }
            chunk.setBlock(x, y, z, wallBlock(random, y));
        }
    }

    /** Telarañas: por las paredes, arriba junto al techo, en las esquinas y alguna suelta por el suelo. */
    private static void webs(long seed, Random random, ChunkData chunk, int x, int z, int wx, int wz) {
        int walls = 0;
        for (BlockFace f : SIDES) if (Maze.isWall(seed, wx + f.getModX(), wz + f.getModZ())) walls++;
        if (walls > 0 && random.nextInt(30) == 0) { // escombros caídos del muro
            chunk.setBlock(x, FLOOR + 1, z, random.nextInt(3) == 0 ? Material.GRAVEL
                    : random.nextBoolean() ? Material.COBBLESTONE_SLAB : Material.MOSSY_COBBLESTONE);
            return;
        }
        if (walls == 0) {
            if (random.nextInt(250) == 0) chunk.setBlock(x, FLOOR + 1, z, Material.COBWEB);
            return;
        }
        if (random.nextInt(30) == 0) chunk.setBlock(x, FLOOR + 2 + random.nextInt(Maze.WALL_TOP - FLOOR - 2), z, Material.COBWEB);
        if (random.nextInt(10) == 0) chunk.setBlock(x, Maze.WALL_TOP - random.nextInt(4), z, Material.COBWEB);
        if (walls >= 2 && random.nextInt(3) == 0) { // esquina
            chunk.setBlock(x, FLOOR + 1, z, Material.COBWEB);
            if (random.nextBoolean()) chunk.setBlock(x, FLOOR + 2, z, Material.COBWEB);
        }
    }

    private static final Material[] LEAVES = { Material.OAK_LEAVES, Material.JUNGLE_LEAVES, Material.DARK_OAK_LEAVES,
            Material.AZALEA_LEAVES, Material.FLOWERING_AZALEA_LEAVES, Material.MANGROVE_LEAVES };

    /**
     * Puentes de hojas de muralla a muralla, como lianas viejas gigantes: cruzan el pasillo combándose un poco, con
     * enredaderas o lianas con bayas colgando. Solo donde hay muro a los dos lados.
     */
    private static void bridges(long seed, Random random, int cx, int cz, ChunkData chunk) {
        boolean alongX = !Maze.openEast(seed, cx - 1, cz) && !Maze.openEast(seed, cx, cz);
        boolean alongZ = !Maze.openSouth(seed, cx, cz - 1) && !Maze.openSouth(seed, cx, cz);
        for (int n = random.nextInt(3); n > 0; n--) {
            boolean x = alongX && (!alongZ || random.nextBoolean());
            if (!x && !alongZ) return;
            int across = Maze.WALL + random.nextInt(16 - Maze.WALL);
            int baseY = FLOOR + 25 + random.nextInt(Maze.WALL_TOP - FLOOR - 35);
            double sag = 2 + random.nextInt(5);
            org.bukkit.block.data.type.Leaves leaf = (org.bukkit.block.data.type.Leaves) LEAVES[random.nextInt(LEAVES.length)].createBlockData();
            leaf.setPersistent(true); // sin tronco cerca se secarían
            for (int i = Maze.WALL; i < 16; i++) {
                double t = (i - Maze.WALL + 0.5) / (16 - Maze.WALL);
                int y = baseY - (int) Math.round(sag * Math.sin(Math.PI * t));
                int bx = x ? i : across, bz = x ? across : i;
                chunk.setBlock(bx, y, bz, leaf);
                if (random.nextBoolean()) chunk.setBlock(bx, y - 1, bz, leaf);
                int side = across + (random.nextBoolean() ? 1 : -1);
                if (side >= Maze.WALL && side < 16 && random.nextInt(3) == 0) chunk.setBlock(x ? i : side, y, x ? side : i, leaf);
                if (random.nextInt(4) == 0) hang(random, chunk, bx, y - 2, bz);
            }
        }
    }

    /** Lo que cuelga de los puentes: enredadera o liana con bayas que brillan. */
    private static void hang(Random random, ChunkData chunk, int x, int top, int z) {
        int length = 2 + random.nextInt(8);
        if (random.nextInt(3) == 0) {
            for (int y = top; y > top - length; y--) {
                org.bukkit.block.data.type.CaveVinesPlant vine = (org.bukkit.block.data.type.CaveVinesPlant)
                        (y == top - length + 1 ? Material.CAVE_VINES : Material.CAVE_VINES_PLANT).createBlockData();
                vine.setBerries(random.nextInt(3) == 0);
                chunk.setBlock(x, y, z, vine);
            }
            return;
        }
        MultipleFacing vine = (MultipleFacing) Material.VINE.createBlockData();
        vine.setFace(BlockFace.UP, true);
        for (int y = top; y > top - length; y--) chunk.setBlock(x, y, z, vine);
    }

    /** 1 en el oasis y junto a los portales de salida, bajando poco a poco hasta 0 en los pasillos. */
    private static double green(long seed, int x, int z) {
        // Distancia al borde del oasis: positiva dentro, negativa fuera
        double out = Math.max(Math.max(OASIS_LO - x, x - OASIS_HI), Math.max(OASIS_LO - z, z - OASIS_HI));
        double best = Math.clamp((FADE_OUT - out) / (FADE_IN + FADE_OUT), 0, 1);
        if (best >= 1) return 1;
        int cx = x >> 4, cz = z >> 4;
        for (int px = cx - 1; px <= cx + 1; px++) {
            for (int pz = cz - 1; pz <= cz + 1; pz++) {
                if (Maze.oasis(px, pz) || !Maze.portal(seed, px, pz)) continue;
                double r = Math.hypot(x - (px * 16 + 10.5), z - (pz * 16 + 10.5));
                best = Math.max(best, Math.clamp((PORTAL_FADE - r) / (PORTAL_FADE - PORTAL_GREEN), 0, 1));
            }
        }
        return best;
    }

    /** Entre el pasto y la piedra: tierra gruesa, musgo y piedra labrada con musgo. */
    private static void mixedFloor(Random random, ChunkData chunk, int x, int z) {
        int roll = random.nextInt(100);
        Material floor = roll < 35 ? Material.COARSE_DIRT : roll < 70 ? Material.MOSSY_COBBLESTONE : Material.MOSS_BLOCK;
        chunk.setBlock(x, FLOOR, z, floor);
        if (floor != Material.MOSSY_COBBLESTONE && random.nextInt(100) < 10) {
            chunk.setBlock(x, FLOOR + 1, z, Material.SHORT_GRASS);
        }
    }

    private static void oasisFloor(long seed, Random random, ChunkData chunk, int x, int z, int wx, int wz) {
        double lake = lake(seed, wx, wz);
        if (lake > 0) {
            int depth = lake > 12 ? 3 : lake > 4 ? 2 : 1;
            for (int y = FLOOR; y > FLOOR - depth; y--) chunk.setBlock(x, y, z, Material.WATER);
            chunk.setBlock(x, FLOOR - depth, z, random.nextInt(4) == 0 ? Material.GRAVEL : Material.SAND);
            return;
        }
        if (lake > -2) {
            chunk.setBlock(x, FLOOR, z, Material.SAND); // orilla
            return;
        }
        grass(random, chunk, x, z);
    }

    private static void grass(Random random, ChunkData chunk, int x, int z) {
        chunk.setBlock(x, FLOOR, z, Material.GRASS_BLOCK);
        int roll = random.nextInt(100);
        if (roll < 20) chunk.setBlock(x, FLOOR + 1, z, Material.SHORT_GRASS);
        else if (roll < 24) chunk.setBlock(x, FLOOR + 1, z, random.nextBoolean() ? Material.POPPY : Material.DANDELION);
    }

    private static final Material[] FLOOR_STAIRS = { Material.STONE_STAIRS, Material.COBBLESTONE_STAIRS, Material.MOSSY_COBBLESTONE_STAIRS };

    /** Pasillos: piedra, piedra labrada (con y sin musgo), grava y escaleras boca abajo (planas por arriba), con algún botón o placa. */
    private static void mazeFloor(Random random, ChunkData chunk, int x, int z) {
        int roll = random.nextInt(100);
        BlockData floor;
        if (roll < 30) floor = Material.STONE.createBlockData();
        else if (roll < 50) floor = Material.COBBLESTONE.createBlockData();
        else if (roll < 65) floor = Material.MOSSY_COBBLESTONE.createBlockData();
        else if (roll < 75) floor = Material.GRAVEL.createBlockData();
        else {
            Stairs stairs = (Stairs) FLOOR_STAIRS[random.nextInt(FLOOR_STAIRS.length)].createBlockData();
            stairs.setHalf(org.bukkit.block.data.Bisected.Half.TOP);
            stairs.setFacing(SIDES[random.nextInt(4)]);
            floor = stairs;
        }
        chunk.setBlock(x, FLOOR, z, floor);
        int deco = random.nextInt(100);
        if (deco == 0) {
            FaceAttachable button = (FaceAttachable) Material.STONE_BUTTON.createBlockData();
            button.setAttachedFace(FaceAttachable.AttachedFace.FLOOR);
            chunk.setBlock(x, FLOOR + 1, z, button);
        } else if (deco == 1) {
            chunk.setBlock(x, FLOOR + 1, z, Material.STONE_PRESSURE_PLATE);
        }
    }

    /** Muro: sobre todo piedra labrada, con más musgo abajo y más grietas arriba, y otras piedras sueltas. */
    private static Material wallBlock(Random random, int y) {
        int r = random.nextInt(100);
        boolean low = y < FLOOR + 20;
        if (r < 32) return Material.STONE_BRICKS;
        if (r < (low ? 52 : 42)) return Material.MOSSY_STONE_BRICKS;
        if (r < 58) return Material.CRACKED_STONE_BRICKS;
        if (r < 65) return Material.COBBLESTONE;
        if (r < (low ? 76 : 70)) return Material.MOSSY_COBBLESTONE;
        if (r < 81) return Material.STONE;
        if (r < 86) return Material.ANDESITE;
        if (r < 90) return Material.TUFF_BRICKS;
        if (r < 93) return Material.POLISHED_ANDESITE;
        if (r < 96) return Material.TUFF;
        if (r < 98) return Material.CHISELED_STONE_BRICKS;
        return Material.CHISELED_TUFF_BRICKS;
    }

    /** Enredaderas colgando del muro en 1 de cada 4 columnas pegadas a él. */
    private static void vine(long seed, Random random, ChunkData chunk, int x, int z, int wx, int wz) {
        if (random.nextInt(4) != 0) return;
        for (BlockFace f : SIDES) {
            if (!Maze.isWall(seed, wx + f.getModX(), wz + f.getModZ())) continue;
            MultipleFacing vine = (MultipleFacing) Material.VINE.createBlockData();
            vine.setFace(f, true);
            int length = 10 + random.nextInt(40);
            for (int y = Maze.WALL_TOP; y > Maze.WALL_TOP - length; y--) chunk.setBlock(x, y, z, vine);
            return;
        }
    }

    /**
     * Portal de vuelta: marco verde en medio de la casilla con bloques de luz invisibles dentro, y un faro bajo el
     * suelo con vidrio verde encima: su rayo verde sube hasta el cielo (las barreras no lo cortan).
     */
    private static void portal(ChunkData chunk) {
        Orientable froglight = (Orientable) Material.VERDANT_FROGLIGHT.createBlockData();
        for (int y = FLOOR + 1; y <= FLOOR + 6; y++) {
            chunk.setBlock(8, y, 10, froglight);
            chunk.setBlock(12, y, 10, froglight);
        }
        for (int x = 9; x <= 11; x++) {
            chunk.setBlock(x, FLOOR + 6, 10, x == 10 ? Material.GREEN_STAINED_GLASS.createBlockData() : froglight);
            for (int y = FLOOR + 1; y <= FLOOR + 5; y++) chunk.setBlock(x, y, 10, Material.LIGHT);
            for (int z = 9; z <= 11; z++) chunk.setBlock(x, FLOOR - 2, z, Material.EMERALD_BLOCK);
        }
        chunk.setBlock(10, FLOOR - 1, 10, Material.BEACON);
        chunk.setBlock(10, FLOOR, 10, Material.GREEN_STAINED_GLASS);
    }

    /**
     * Campamento abandonado al fondo del callejón: barril (no explota como los cofres) con un farol a cada lado,
     * fogata apagada con troncos de asiento, telarañas en las esquinas, musgo y cosas sueltas que varían.
     */
    private static void camp(Random random, ChunkData chunk) {
        int y = FLOOR + 1;
        Directional barrel = (Directional) Material.BARREL.createBlockData();
        barrel.setFacing(BlockFace.UP);
        chunk.setBlock(10, y, 10, barrel);
        chunk.setBlock(9, y, 10, Material.LANTERN);
        chunk.setBlock(11, y, 10, Material.LANTERN);
        // Fogata apagada a un lado del barril, con 1 o 2 troncos tumbados alrededor
        int fz = random.nextBoolean() ? 13 : 7;
        org.bukkit.block.data.type.Campfire fire = (org.bukkit.block.data.type.Campfire) Material.CAMPFIRE.createBlockData();
        fire.setLit(false);
        chunk.setBlock(10, y, fz, fire);
        Material[] logs = { Material.OAK_LOG, Material.SPRUCE_LOG, Material.DARK_OAK_LOG, Material.STRIPPED_SPRUCE_LOG };
        for (int lx : new int[]{ 8, 12 }) {
            if (random.nextInt(3) == 0) continue;
            Orientable log = (Orientable) logs[random.nextInt(logs.length)].createBlockData();
            log.setAxis(org.bukkit.Axis.Z);
            chunk.setBlock(lx, y, fz, log);
        }
        // Telarañas en las esquinas del callejón
        for (int[] c : new int[][]{ { 5, 5 }, { 15, 5 }, { 5, 15 }, { 15, 15 } }) {
            if (random.nextInt(3) == 0) continue;
            chunk.setBlock(c[0], y, c[1], Material.COBWEB);
            if (random.nextBoolean()) chunk.setBlock(c[0], y + 1, c[1], Material.COBWEB);
        }
        // Cosas sueltas: cada campamento sale distinto
        Material[] props = { Material.SKELETON_SKULL, Material.BONE_BLOCK, Material.CRAFTING_TABLE, Material.COMPOSTER,
                Material.BROWN_CARPET, Material.WHITE_CARPET, Material.COBWEB, Material.FLOWER_POT, Material.IRON_CHAIN };
        for (int n = 3 + random.nextInt(4); n > 0; n--) {
            int px = 6 + random.nextInt(9), pz = 6 + random.nextInt(9);
            if (Math.abs(px - 10) <= 2 && (Math.abs(pz - 10) <= 1 || Math.abs(pz - fz) <= 1)) continue;
            Material m = props[random.nextInt(props.length)];
            if (m == Material.SKELETON_SKULL) {
                org.bukkit.block.data.Rotatable skull = (org.bukkit.block.data.Rotatable) m.createBlockData();
                skull.setRotation(SIDES[random.nextInt(4)]);
                chunk.setBlock(px, y, pz, skull);
            } else {
                chunk.setBlock(px, y, pz, m);
            }
        }
        for (int n = 4 + random.nextInt(5); n > 0; n--) {
            int px = 6 + random.nextInt(9), pz = 6 + random.nextInt(9);
            if (Math.abs(px - 10) > 1 || Math.abs(pz - 10) > 0) chunk.setBlock(px, y, pz, Material.MOSS_CARPET);
        }
    }

    @Override
    public List<BlockPopulator> getDefaultPopulators(World world) {
        return List.of(new BlockPopulator() {
            @Override
            public void populate(WorldInfo info, Random random, int cx, int cz, LimitedRegion region) {
                // Jardín inundado: 1 o 2 árboles de pantano o azalea por chunk, solo sobre tierra
                int[] room = Maze.oasis(cx, cz) ? null : Maze.room(info.getSeed(), cx, cz);
                if (room != null) {
                    if (room[2] != Maze.Room.GARDEN.ordinal()) return;
                    for (int n = 1 + random.nextInt(2); n > 0; n--) {
                        int x = cx * 16 + 3 + random.nextInt(11), z = cz * 16 + 3 + random.nextInt(11);
                        Material soil = region.getType(x, FLOOR, z);
                        if (!LabyrinthRooms.inside(room, x, z) || (soil != Material.MUD && soil != Material.GRASS_BLOCK
                                && soil != Material.MOSS_BLOCK)) continue;
                        TreeType[] trees = { TreeType.MANGROVE, TreeType.TALL_MANGROVE, TreeType.AZALEA, TreeType.JUNGLE_BUSH };
                        region.generateTree(new Location(null, x, FLOOR + 1, z), random, trees[random.nextInt(trees.length)]);
                    }
                    return;
                }
                // Casilla de portal de salida: la mitad lleva un árbol en una esquina, lejos del marco
                if (!Maze.oasis(cx, cz) && Maze.portal(info.getSeed(), cx, cz) && random.nextBoolean()) {
                    region.generateTree(new Location(null, cx * 16 + 6, FLOOR + 1, cz * 16 + 14), random, TreeType.TREE);
                    return;
                }
                // Pocos árboles pero altos: 1 de cada 3 chunks del oasis, lejos de los muros, del lago y de la llegada
                if (!Maze.oasis(cx, cz) || random.nextInt(3) != 0) return;
                int x = cx * 16 + 6 + random.nextInt(7), z = cz * 16 + 6 + random.nextInt(7);
                double ax = x - ARRIVAL_X, az = z - ARRIVAL_Z;
                if (lake(info.getSeed(), x, z) > -5 || ax * ax + az * az < 64) return;
                region.generateTree(new Location(null, x, FLOOR + 1, z), random,
                        random.nextBoolean() ? TreeType.BIG_TREE : TreeType.TALL_BIRCH);
            }
        });
    }

    @Override
    public BiomeProvider getDefaultBiomeProvider(WorldInfo info) {
        return new BiomeProvider() {
            @Override
            public Biome getBiome(WorldInfo worldInfo, int x, int y, int z) {
                return Biome.PLAINS;
            }

            @Override
            public List<Biome> getBiomes(WorldInfo worldInfo) {
                return List.of(Biome.PLAINS);
            }
        };
    }

    @Override
    public Location getFixedSpawnLocation(World world, Random random) {
        return new Location(world, ARRIVAL_X, FLOOR + 1, ARRIVAL_Z);
    }

    @Override
    public boolean isParallelCapable() {
        return true;
    }

    @Override
    public boolean shouldGenerateNoise() {
        return false;
    }

    @Override
    public boolean shouldGenerateSurface() {
        return false;
    }

    @Override
    public boolean shouldGenerateCaves() {
        return false;
    }

    @Override
    public boolean shouldGenerateDecorations() {
        return false;
    }

    @Override
    public boolean shouldGenerateMobs() {
        return false;
    }

    @Override
    public boolean shouldGenerateStructures() {
        return false;
    }
}
