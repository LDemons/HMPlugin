package HM.LuckyDemon.labyrinth;

import org.bukkit.Material;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Ageable;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Directional;
import org.bukkit.block.data.Rotatable;
import org.bukkit.block.data.Waterlogged;
import org.bukkit.block.data.type.Candle;
import org.bukkit.block.data.type.Lantern;
import org.bukkit.block.data.type.SeaPickle;
import org.bukkit.block.data.type.Stairs;
import org.bukkit.generator.ChunkGenerator.ChunkData;
import org.bukkit.util.noise.SimplexNoiseGenerator;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;

/**
 * Salas gigantes del laberinto (3x3 casillas sin muros dentro, ver Maze.room). Cada chunk pinta su parte: lo que cruza
 * chunks (canal, puentes, tumbas, plataforma) sale de la posición y de la semilla de la sala, no del azar del chunk.
 * u y v van de 0 a SIZE-1 desde la esquina noroeste del interior.
 */
final class LabyrinthRooms {

    static final int SIZE = Maze.ROOM_CELLS * 16 - Maze.WALL; // 251
    /** Antes de llegar, el suelo de los pasillos se va pareciendo a la sala desde esta distancia. */
    private static final double BLEND = 48;
    private static final int FLOOR = Maze.FLOOR_Y, MID = SIZE / 2;
    private static final BlockFace[] SIDES = { BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST };

    private LabyrinthRooms() {
    }

    /** El bloque (wx, wz) está en el interior de la sala (no en los pasos de entrada). */
    static boolean inside(int[] room, int wx, int wz) {
        return wx >= room[0] * 16 + Maze.WALL && wz >= room[1] * 16 + Maze.WALL;
    }

    /** Sala a menos de BLEND bloques del chunk (o en él), o null. */
    static int[] nearRoom(long seed, int cx, int cz) {
        int rx = Math.floorDiv(cx, Maze.REGION), rz = Math.floorDiv(cz, Maze.REGION);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                int[] room = Maze.room(seed, (rx + dx) * Maze.REGION, (rz + dz) * Maze.REGION);
                if (room != null && outside(room, cx * 16 + 8, cz * 16 + 8) < BLEND + 12) return room;
            }
        }
        return null;
    }

    /** Distancia del bloque al interior de la sala (negativa dentro). */
    private static double outside(int[] room, int wx, int wz) {
        int x0 = room[0] * 16 + Maze.WALL, z0 = room[1] * 16 + Maze.WALL, x1 = x0 + SIZE - 1, z1 = z0 + SIZE - 1;
        return Math.max(Math.max(x0 - wx, wx - x1), Math.max(z0 - wz, wz - z1));
    }

    /** Cuánto se parece el pasillo a la sala: 1 pegado a ella, 0 a BLEND bloques o más. */
    static double blend(int[] room, int wx, int wz) {
        return Math.clamp((BLEND - outside(room, wx, wz)) / BLEND, 0, 1);
    }

    /** Suelo de pasillo con el estilo de la sala, para la mezcla de antes de llegar. */
    static void blendFloor(int[] room, Random r, ChunkData c, int x, int z) {
        int d = r.nextInt(100);
        switch (Maze.Room.values()[room[2]]) {
            case SEWER -> {
                c.setBlock(x, FLOOR, z, sewerBrick(r));
                if (d < 5) c.setBlock(x, FLOOR + 1, z, Material.MOSS_CARPET);
            }
            case NEST -> {
                c.setBlock(x, FLOOR, z, pick(r, Material.STONE, Material.COBBLESTONE, Material.COARSE_DIRT, Material.GRAVEL));
                if (d < 8) c.setBlock(x, FLOOR + 1, z, Material.COBWEB);
                else if (d < 9) c.setBlock(x, FLOOR + 1, z, Material.BONE_BLOCK);
            }
            case GARDEN -> {
                Material f = pick(r, Material.GRASS_BLOCK, Material.MOSS_BLOCK, Material.MOSS_BLOCK, Material.MUD, Material.ROOTED_DIRT);
                c.setBlock(x, FLOOR, z, f);
                if (f != Material.MUD && f != Material.ROOTED_DIRT && d < 18) c.setBlock(x, FLOOR + 1, z, d < 12 ? Material.SHORT_GRASS : Material.FERN);
            }
            case GRAVEYARD -> {
                Material f = pick(r, Material.COARSE_DIRT, Material.PODZOL, Material.SOUL_SOIL, Material.GRAVEL);
                c.setBlock(x, FLOOR, z, f);
                if (d < 2 && (f == Material.COARSE_DIRT || f == Material.PODZOL)) c.setBlock(x, FLOOR + 1, z, Material.DEAD_BUSH);
                else if (d == 2) skull(r, c, x, FLOOR + 1, z, Material.SKELETON_SKULL);
            }
            case ABYSS -> {
                c.setBlock(x, FLOOR, z, pick(r, Material.STONE, Material.ANDESITE, Material.TUFF, Material.COBBLESTONE, Material.GRAVEL));
                if (d < 1) c.setBlock(x, FLOOR + 1, z, Material.COBBLESTONE_SLAB);
            }
            case FORGE -> {
                Material f = d < 5 ? Material.MAGMA_BLOCK
                        : pick(r, Material.NETHERRACK, Material.BLACKSTONE, Material.BASALT, Material.SMOOTH_BASALT);
                c.setBlock(x, FLOOR, z, f);
                if (f == Material.NETHERRACK && r.nextInt(100) == 0) c.setBlock(x, FLOOR + 1, z, Material.FIRE);
            }
        }
    }

    static void generate(long seed, int[] room, Random random, int cx, int cz, ChunkData chunk) {
        Maze.Room type = Maze.Room.values()[room[2]];
        long rs = Maze.hash(seed, room[0], room[1], 6);
        int ou = room[0] * 16 + Maze.WALL, ov = room[1] * 16 + Maze.WALL;
        Set<Long> pillars = type == Maze.Room.SEWER ? sewerPillars(rs) : null;
        int[] bridge = type == Maze.Room.ABYSS ? abyssBridge(seed, room) : null;
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                int wx = cx * 16 + x, wz = cz * 16 + z, u = wx - ou, v = wz - ov;
                if (u < 0 || v < 0 || Maze.isWall(seed, wx, wz)) continue;
                switch (type) {
                    case SEWER -> sewer(rs, random, chunk, x, z, u, v, pillars);
                    case NEST -> nest(random, chunk, x, z, u, v);
                    case GARDEN -> garden(rs, random, chunk, x, z, wx, wz);
                    case GRAVEYARD -> graveyard(rs, random, chunk, x, z, u, v);
                    case ABYSS -> abyss(rs, random, chunk, x, z, u, v, bridge);
                    case FORGE -> forge(rs, random, chunk, x, z, u, v, wx, wz);
                }
                tall(type, rs, random, chunk, x, z, u, v, bridge);
            }
        }
    }

    // ========== ALTURA ==========

    /**
     * Telarañas gigantes de lana en lo alto del nido (2 de cada 3 celdas de 40x40): 8 radios y anillos cada 4 bloques,
     * combadas hacia el centro, con hilos rotos y alguno colgando.
     */
    private static void woolWeb(long rs, Random r, ChunkData c, int x, int z, int u, int v) {
        int gu = u / 40, gv = v / 40;
        long h = Maze.hash(rs, gu, gv, 16);
        if (Math.floorMod(h, 3) == 0) return;
        double dx = u - (gu * 40 + 14 + Math.floorMod(h >>> 4, 12)), dz = v - (gv * 40 + 14 + Math.floorMod(h >>> 12, 12));
        double d = Math.hypot(dx, dz);
        if (d > 14) return;
        double step = Math.PI / 4, angle = Math.atan2(dz, dx) + Math.floorMod(h >>> 20, 45) * Math.PI / 180;
        boolean spoke = Math.abs(Math.sin(angle - Math.round(angle / step) * step)) * d < 0.6;
        boolean ring = d > 2 && Math.abs(d - Math.round(d / 4.0) * 4) < 0.5;
        if (!spoke && !ring || r.nextInt(8) == 0) return;
        int y = FLOOR + 30 + Math.floorMod(h >>> 28, 8) - (int) ((14 - d) / 6);
        if (!air(c, x, y, z)) return;
        c.setBlock(x, y, z, Material.WHITE_WOOL);
        if (r.nextInt(25) == 0) { // hilo colgando
            for (int down = y - 1; down > y - 3 - r.nextInt(6); down--) if (air(c, x, down, z)) c.setBlock(x, down, z, Material.COBWEB);
        }
    }

    private static boolean air(ChunkData c, int x, int y, int z) {
        return c.getType(x, y, z) == Material.AIR;
    }

    /** Telaraña en el aire entre FLOOR + from y FLOOR + to. */
    private static void floatingWeb(Random r, ChunkData c, int x, int z, int from, int to) {
        int y = FLOOR + from + r.nextInt(Math.max(1, to - from));
        if (air(c, x, y, z)) c.setBlock(x, y, z, Material.COBWEB);
    }

    /**
     * Lo alto de cada sala, encima de lo que ya pintó su columna: torres en la alcantarilla, agujas y techo de
     * telarañas en el nido con un montículo de huesos en el centro, árboles gigantes en el jardín, la torre y obeliscos
     * en el cementerio y agujas de roca que salen de la lava en el abismo (la fragua tiene los suyos en forge).
     */
    private static void tall(Maze.Room type, long rs, Random r, ChunkData c, int x, int z, int u, int v, int[] bridge) {
        switch (type) {
            case SEWER -> {
                // Torres cuadradas de ladrillo, solo en los pasillos (no tapan los canales ni el parkour)
                if (Math.abs(u - MID) <= 1 && v == MID) { // barril con un farol a cada lado
                    if (u == MID) barrel(c, x, FLOOR + 1, z);
                    else c.setBlock(x, FLOOR + 1, z, Material.LANTERN);
                    return;
                }
                int[] p = pillar(rs, u, v, 2, 2, 25, 26, 12);
                if (p == null) return;
                int band = p[0] / SEWER_EVERY, w = p[0] % SEWER_EVERY;
                if (sewerBand(band) && (w < 4 || w > 13)) return;
                int ring = Math.max(Math.abs(u - p[0]), Math.abs(v - p[1]));
                if (ring > p[2]) return;
                int top = FLOOR + p[3];
                for (int y = FLOOR + 1; y <= top; y++) {
                    c.setBlock(x, y, z, (y - FLOOR) % 7 == 0 ? Material.CHISELED_STONE_BRICKS : sewerBrick(r));
                }
                if (ring == p[2] && (u + v) % 2 == 0) c.setBlock(x, top + 1, z, sewerBrick(r)); // almenas
                if (ring == p[2] && r.nextInt(6) == 0) { // musgo y lianas por la cara
                    c.setBlock(x, top - r.nextInt(p[3] / 2), z, Material.MOSSY_STONE_BRICKS);
                }
            }
            case NEST -> {
                // Montículo de huesos y huevos en el centro con el barril arriba
                double d = Math.hypot(u - MID, v - MID);
                if (d <= 7) {
                    int top = FLOOR + (int) (Math.sqrt(49 - d * d) * 0.7);
                    for (int y = FLOOR + 1; y <= top; y++) c.setBlock(x, y, z, r.nextInt(3) == 0 ? Material.WHITE_WOOL : Material.BONE_BLOCK);
                    if (d < 0.5) barrel(c, x, top + 1, z);
                    return;
                }
                woolWeb(rs, r, c, x, z, u, v);
                int[] p = pillar(rs, u, v, 2, 3, 18, 28, 14);
                if (p == null) {
                    if (r.nextInt(7) == 0) floatingWeb(r, c, x, z, 20, 27); // techo de telarañas
                    return;
                }
                double centre = Math.hypot(u - p[0], v - p[1]);
                if (p[4] == 0) { // huevo gigante: más ancho abajo, de lana con manchas
                    double rr = p[2] + 1.5;
                    if (centre <= rr) {
                        double k = Math.sqrt(1 - centre * centre / (rr * rr)), cy = FLOOR + rr * 1.1;
                        int top = (int) (cy + 1.7 * rr * k), bottom = Math.max(FLOOR + 1, (int) (cy - 1.1 * rr * k));
                        for (int y = bottom; y <= top; y++) {
                            c.setBlock(x, y, z, r.nextInt(6) == 0 ? Material.LIGHT_GRAY_WOOL : Material.WHITE_WOOL);
                        }
                        return;
                    }
                } else {
                    double dist = inPillar(rs, p, u, v);
                    if (dist >= 0) { // aguja de piedra
                        int top = FLOOR + p[3] - (int) (dist * 1.2);
                        for (int y = FLOOR + 1; y <= top; y++) {
                            c.setBlock(x, y, z, pick(r, Material.STONE, Material.COBBLESTONE, Material.MOSSY_COBBLESTONE, Material.ANDESITE));
                        }
                        return;
                    }
                    if (centre <= p[2] + 2 && r.nextBoolean()) { // capullo de lana envolviendo la base
                        for (int y = FLOOR + 1; y <= FLOOR + p[3] / 2 - r.nextInt(4); y++) c.setBlock(x, y, z, Material.WHITE_WOOL);
                        return;
                    }
                }
                if (centre <= p[2] + 4 && r.nextInt(3) == 0) {
                    for (int n = 2 + r.nextInt(3); n > 0; n--) floatingWeb(r, c, x, z, 2, p[3]);
                }
                if (r.nextInt(7) == 0) floatingWeb(r, c, x, z, 20, 27); // techo de telarañas
            }
            case GARDEN -> {
                // Árboles gigantes: tronco grueso con raíces y una copa enorme con lianas
                if (Math.max(Math.abs(u - MID), Math.abs(v - MID)) <= 1) { // barril sobre musgo, sin agua
                    c.setBlock(x, FLOOR, z, Material.MOSS_BLOCK);
                    c.setBlock(x, FLOOR + 1, z, u == MID && v == MID ? Material.AIR : Material.MOSS_CARPET);
                    if (u == MID && v == MID) barrel(c, x, FLOOR + 1, z);
                    return;
                }
                int[] p = pillar(rs, u, v, 2, 2, 28, 21, 12);
                if (p == null) return;
                Material[][] kinds = { { Material.DARK_OAK_LOG, Material.DARK_OAK_LEAVES },
                        { Material.MANGROVE_LOG, Material.MANGROVE_LEAVES }, { Material.JUNGLE_LOG, Material.JUNGLE_LEAVES } };
                Material[] kind = kinds[Math.floorMod(p[0] + p[1], kinds.length)];
                double dist = Math.hypot(u - p[0], v - p[1]);
                int crown = FLOOR + p[3];
                if (inPillar(rs, p, u, v) >= 0) {
                    for (int y = FLOOR; y <= crown + 1; y++) c.setBlock(x, y, z, kind[0]);
                    return;
                }
                if (dist <= p[2] + 1.6 && r.nextBoolean()) { // raíces
                    for (int y = FLOOR; y <= FLOOR + 1 + r.nextInt(3); y++) c.setBlock(x, y, z, kind[0]);
                }
                double radius = 8 + p[2];
                if (dist > radius) return;
                org.bukkit.block.data.type.Leaves leaf = (org.bukkit.block.data.type.Leaves) kind[1].createBlockData();
                leaf.setPersistent(true);
                int bottom = Integer.MAX_VALUE;
                for (int y = crown - 3; y <= crown + 4; y++) {
                    double e = dist * dist / (radius * radius) + (y - crown) * (y - crown) / 16.0;
                    if (e <= 1 - r.nextDouble() * 0.15 && air(c, x, y, z)) {
                        c.setBlock(x, y, z, leaf);
                        bottom = Math.min(bottom, y);
                    }
                }
                if (bottom != Integer.MAX_VALUE && r.nextInt(5) == 0) hang(r, c, x, bottom - 1, z);
            }
            case GRAVEYARD -> {
                int du = u - MID, dv = v - MID;
                double d = Math.hypot(du, dv);
                if (d <= TOWER_R + 5) {
                    tower(rs, r, c, x, z, du, dv, d);
                    return;
                }
                // Obeliscos
                int[] p = pillar(rs, u, v, 1, 2, 10, 15, 14);
                if (p == null || Math.max(Math.abs(u - p[0]), Math.abs(v - p[1])) > p[2]) return;
                int top = FLOOR + p[3];
                for (int y = FLOOR + 1; y < top; y++) c.setBlock(x, y, z, r.nextInt(4) == 0 ? Material.STONE_BRICKS : Material.POLISHED_ANDESITE);
                c.setBlock(x, top, z, Material.CHISELED_STONE_BRICKS);
                if (u == p[0] && v == p[1]) c.setBlock(x, top + 1, z, Material.SOUL_LANTERN);
            }
            case ABYSS -> {
                if (u == MID && v == MID) { // barril en la isla del centro
                    barrel(c, x, FLOOR + 1, z);
                    return;
                }
                // Agujas de roca que salen de la lava, lejos del puente
                int[] p = pillar(rs, u, v, 2, 4, 15, 31, 12);
                double dist = p == null ? -1 : inPillar(rs, p, u, v);
                if (dist < 0 || Math.abs(p[1] - bridge[p[0]]) <= 2 * p[2] + 4) return;
                int top = FLOOR + p[3] - (int) dist;
                for (int y = FLOOR - 29; y <= top; y++) c.setBlock(x, y, z, rock(r, y));
            }
            case FORGE -> {
            }
        }
    }

    /** Lo que cuelga de las copas: enredadera o liana con bayas que brillan. */
    private static void hang(Random r, ChunkData c, int x, int top, int z) {
        int length = 3 + r.nextInt(10);
        if (r.nextInt(3) == 0) {
            for (int y = top; y > top - length && y > FLOOR + 1; y--) {
                org.bukkit.block.data.type.CaveVinesPlant vine = (org.bukkit.block.data.type.CaveVinesPlant)
                        (y == top - length + 1 ? Material.CAVE_VINES : Material.CAVE_VINES_PLANT).createBlockData();
                vine.setBerries(r.nextInt(3) == 0);
                if (air(c, x, y, z)) c.setBlock(x, y, z, vine);
            }
            return;
        }
        org.bukkit.block.data.MultipleFacing vine = (org.bukkit.block.data.MultipleFacing) Material.VINE.createBlockData();
        vine.setFace(BlockFace.UP, true);
        for (int y = top; y > top - length && y > FLOOR + 1; y--) if (air(c, x, y, z)) c.setBlock(x, y, z, vine);
    }

    private static long key(int u, int v) {
        return ((long) u << 32) ^ (v & 0xffffffffL);
    }

    private static Material pick(Random r, Material... options) {
        return options[r.nextInt(options.length)];
    }

    private static double noise(long rs, double a, double b) {
        return SimplexNoiseGenerator.getNoise(a + rs % 1000, b);
    }

    private static void barrel(ChunkData c, int x, int y, int z) {
        Directional barrel = (Directional) Material.BARREL.createBlockData();
        barrel.setFacing(BlockFace.UP);
        c.setBlock(x, y, z, barrel);
    }

    private static void skull(Random r, ChunkData c, int x, int y, int z, Material type) {
        Rotatable skull = (Rotatable) type.createBlockData();
        skull.setRotation(SIDES[r.nextInt(4)]);
        c.setBlock(x, y, z, skull);
    }

    // ========== ALCANTARILLA ==========

    private static Material sewerBrick(Random r) {
        int n = r.nextInt(100);
        return n < 40 ? Material.STONE_BRICKS : n < 70 ? Material.MOSSY_STONE_BRICKS : n < 88 ? Material.CRACKED_STONE_BRICKS
                : Material.MOSSY_COBBLESTONE;
    }

    /** Un canal norte-sur cada SEWER_EVERY bloques, de SEWER_LO a SEWER_HI dentro de su franja (unos 27 de ancho). */
    private static final int SEWER_EVERY = 60, SEWER_LO = 18, SEWER_HI = 44;

    /** El canal de la franja existe (el último deja pasillo hasta la puerta este). */
    private static boolean sewerBand(int band) {
        return band * SEWER_EVERY + SEWER_HI < SIZE - 10;
    }

    /** Tres caminos de pilares por canal, de orilla a orilla, con saltos de 2 o 3 bloques. */
    private static Set<Long> sewerPillars(long rs) {
        Set<Long> s = new HashSet<>();
        for (int band = 0; sewerBand(band); band++) {
            Random r = new Random(rs + band);
            int u0 = band * SEWER_EVERY;
            for (int k = 0; k < 3; k++) {
                int u = u0 + SEWER_LO + 1 + r.nextInt(2), v = 6 + r.nextInt(SIZE - 12);
                while (true) {
                    s.add(key(u, v));
                    if (r.nextInt(3) == 0) s.add(key(u, v + 1));
                    if (u >= u0 + SEWER_HI - 2) break;
                    u += 3 + r.nextInt(2);
                    v = Math.clamp(v + r.nextInt(3) - 1, 2, SIZE - 3);
                }
            }
        }
        return s;
    }

    /**
     * Alcantarilla: canales de agua 10 bloques por debajo del suelo que cruzan la sala de norte a sur (entre las dos
     * puertas, oeste y este, hay que cruzarlos todos), con orillas rotas, escombros y lianas. Se cruzan saltando por
     * pilares; si caes, hay escaleras de mano para subir.
     */
    private static void sewer(long rs, Random r, ChunkData c, int x, int z, int u, int v, Set<Long> pillars) {
        int band = u / SEWER_EVERY, u0 = band * SEWER_EVERY;
        // Orillas que no son rectas: se comen o se salen 1 bloque según la fila
        int lo = u0 + SEWER_LO + (int) Math.round(noise(rs, v / 5.0, band * 3));
        int hi = u0 + SEWER_HI + (int) Math.round(noise(rs, v / 5.0, band * 3 + 1));
        if (!sewerBand(band)) hi = lo - 1;
        boolean pillar = pillars.contains(key(u, v));
        if (!pillar && (u < lo || u > hi)) {
            for (int y = FLOOR - 14; y <= FLOOR; y++) c.setBlock(x, y, z, sewerBrick(r));
            int d = r.nextInt(100);
            if (d < 8) c.setBlock(x, FLOOR + 1, z, Material.MOSS_CARPET);
            else if (d < 10) c.setBlock(x, FLOOR + 1, z, Material.COBWEB);
            else if (d < 12) c.setBlock(x, FLOOR + 1, z, pick(r, Material.COBBLESTONE_SLAB, Material.MOSSY_COBBLESTONE, Material.GRAVEL));
            else if (d == 12) c.setBlock(x, FLOOR + 1, z, Material.LANTERN);
            return;
        }
        c.setBlock(x, FLOOR - 14, z, sewerBrick(r));
        c.setBlock(x, FLOOR - 13, z, r.nextBoolean() ? Material.MUD : Material.GRAVEL);
        for (int y = FLOOR - 12; y <= FLOOR - 10; y++) c.setBlock(x, y, z, Material.WATER);
        for (int y = FLOOR - 9; y <= FLOOR; y++) c.setBlock(x, y, z, Material.AIR);
        if (pillar) {
            int top = FLOOR + (r.nextInt(5) == 0 ? (r.nextBoolean() ? 1 : -1) : 0); // alguno más alto o más bajo
            for (int y = FLOOR - 12; y <= top; y++) c.setBlock(x, y, z, sewerBrick(r));
            if (r.nextInt(4) == 0) c.setBlock(x, top + 1, z, Material.MOSS_CARPET);
            return;
        }
        if ((u == lo || u == hi) && v % 10 == 5) {
            BlockData ladder = Material.LADDER.createBlockData();
            ((Directional) ladder).setFacing(u == lo ? BlockFace.EAST : BlockFace.WEST);
            for (int y = FLOOR - 12; y <= FLOOR; y++) {
                BlockData step = ladder.clone();
                ((Waterlogged) step).setWaterlogged(y <= FLOOR - 10);
                c.setBlock(x, y, z, step);
            }
            return;
        }
        if ((u == lo || u == hi) && r.nextInt(3) == 0) { // lianas colgando por la orilla
            org.bukkit.block.data.MultipleFacing vine = (org.bukkit.block.data.MultipleFacing) Material.VINE.createBlockData();
            vine.setFace(u == lo ? BlockFace.WEST : BlockFace.EAST, true);
            for (int y = FLOOR; y > FLOOR - 2 - r.nextInt(6); y--) c.setBlock(x, y, z, vine);
            return;
        }
        int d = r.nextInt(100);
        if (d < 4) c.setBlock(x, FLOOR - 9, z, Material.LILY_PAD);
        else if (d < 6) { // escombro que asoma del agua
            for (int y = FLOOR - 12; y <= FLOOR - 9 + r.nextInt(2); y++) c.setBlock(x, y, z, sewerBrick(r));
        }
    }

    // ========== NIDO DE ARAÑAS ==========

    /** Telarañas por todas partes, huevos (lana), huesos y cráneos; en el centro, el barril sobre un montón de huesos. */
    private static void nest(Random r, ChunkData c, int x, int z, int u, int v) {
        int n = r.nextInt(100);
        c.setBlock(x, FLOOR, z, n < 35 ? Material.STONE : n < 60 ? Material.COBBLESTONE : n < 80 ? Material.COARSE_DIRT : Material.GRAVEL);
        int du = u - MID, dv = v - MID, ring = Math.max(Math.abs(du), Math.abs(dv));
        if (ring <= 1) {
            c.setBlock(x, FLOOR, z, Material.BONE_BLOCK);
            if (du == 0 && dv == 0) barrel(c, x, FLOOR + 1, z);
            else if (r.nextBoolean()) c.setBlock(x, FLOOR + 1, z, Material.BONE_BLOCK);
            return;
        }
        if (ring == 2 || ring == 3 && r.nextBoolean()) {
            c.setBlock(x, FLOOR + 1, z, Material.COBWEB);
            if (r.nextBoolean()) c.setBlock(x, FLOOR + 2, z, Material.COBWEB);
            return;
        }
        int d = r.nextInt(100);
        if (d < 16) {
            c.setBlock(x, FLOOR + 1, z, Material.COBWEB);
            if (r.nextInt(3) == 0) c.setBlock(x, FLOOR + 2, z, Material.COBWEB);
        } else if (d < 19) {
            c.setBlock(x, FLOOR + 1, z, Material.WHITE_WOOL); // huevos
            if (r.nextBoolean()) c.setBlock(x, FLOOR + 2, z, Material.WHITE_WOOL);
        } else if (d < 21) {
            c.setBlock(x, FLOOR + 1, z, Material.BONE_BLOCK);
        } else if (d < 22) {
            skull(r, c, x, FLOOR + 1, z, Material.SKELETON_SKULL);
        }
        if (r.nextInt(8) == 0) c.setBlock(x, FLOOR + 3 + r.nextInt(35), z, Material.COBWEB);
    }

    // ========== JARDÍN INUNDADO ==========

    /** Selva húmeda: charcos de agua con nenúfares y pepinos de mar que brillan, raíces de mangle, arbustos y bayas. */
    private static void garden(long rs, Random r, ChunkData c, int x, int z, int wx, int wz) {
        if (noise(rs, wx / 8.0, wz / 8.0) > 0.2) {
            // Fondo del charco: se ve a través del agua (debajo hay bedrock)
            c.setBlock(x, FLOOR - 1, z, pick(r, Material.MUD, Material.MUD, Material.CLAY, Material.DIRT, Material.GRAVEL));
            int d = r.nextInt(100);
            if (d < 8) {
                SeaPickle pickle = (SeaPickle) Material.SEA_PICKLE.createBlockData();
                pickle.setPickles(1 + r.nextInt(4));
                pickle.setWaterlogged(true);
                c.setBlock(x, FLOOR, z, pickle);
                return;
            }
            c.setBlock(x, FLOOR, z, Material.WATER);
            if (d < 22) c.setBlock(x, FLOOR + 1, z, Material.LILY_PAD);
            return;
        }
        int n = r.nextInt(100);
        Material floor = n < 40 ? Material.GRASS_BLOCK : n < 65 ? Material.MOSS_BLOCK : n < 85 ? Material.MUD : Material.ROOTED_DIRT;
        c.setBlock(x, FLOOR, z, floor);
        int d = r.nextInt(100);
        if (floor == Material.MUD) {
            if (d < 15) {
                c.setBlock(x, FLOOR + 1, z, Material.MANGROVE_ROOTS);
                if (r.nextBoolean()) c.setBlock(x, FLOOR + 2, z, Material.MANGROVE_ROOTS);
            }
            return;
        }
        if (floor == Material.ROOTED_DIRT) return;
        if (d < 25) c.setBlock(x, FLOOR + 1, z, Material.SHORT_GRASS);
        else if (d < 33) c.setBlock(x, FLOOR + 1, z, Material.FERN);
        else if (d < 36) c.setBlock(x, FLOOR + 1, z, Material.AZALEA);
        else if (d < 38) c.setBlock(x, FLOOR + 1, z, Material.FLOWERING_AZALEA);
        else if (d < 41) {
            Ageable bush = (Ageable) Material.SWEET_BERRY_BUSH.createBlockData();
            bush.setAge(bush.getMaximumAge());
            c.setBlock(x, FLOOR + 1, z, bush);
        } else if (d < 42) c.setBlock(x, FLOOR + 1, z, r.nextBoolean() ? Material.MELON : Material.PUMPKIN);
        else if (d < 48) c.setBlock(x, FLOOR + 1, z, Material.MOSS_CARPET);
        else if (d < 50) c.setBlock(x, FLOOR + 1, z, pick(r, Material.BLUE_ORCHID, Material.LILY_OF_THE_VALLEY, Material.ALLIUM));
    }

    // ========== CEMENTERIO ==========

    private static final Material[] HEADSTONES = { Material.STONE_BRICK_WALL, Material.MOSSY_STONE_BRICK_WALL,
            Material.COBBLESTONE_WALL, Material.MOSSY_COBBLESTONE_WALL, Material.ANDESITE_WALL };

    /**
     * Tumbas en filas torcidas (cada una corrida 0-2 bloques, algunas sin lápida o sin tumba), velas, cráneos, linternas
     * de almas y arbustos secos. En el centro, la torre con el barril arriba (ver tower).
     */
    private static void graveyard(long rs, Random r, ChunkData c, int x, int z, int u, int v) {
        int n = r.nextInt(100);
        Material floor = n < 30 ? Material.COARSE_DIRT : n < 55 ? Material.PODZOL : n < 80 ? Material.SOUL_SOIL : Material.GRAVEL;
        c.setBlock(x, FLOOR, z, floor);
        int gu = u - 3, gv = v - 3;
        if (gu >= 0 && gv >= 0 && u <= SIZE - 4 && v <= SIZE - 4) {
            int gi = gu / 6, gj = gv / 7;
            long g = Maze.hash(rs, gi, gj, 7);
            int offU = Math.floorMod(g, 3), offV = Math.floorMod(g >>> 4, 3);
            int part = gv % 7 - offV;
            if (gu % 6 == offU && part >= 0 && part <= 3 && Math.floorMod(g >>> 8, 6) != 0) {
                if (part == 0) {
                    if (Math.floorMod(g >>> 12, 5) != 0) { // algunas lápidas se cayeron
                        c.setBlock(x, FLOOR + 1, z, HEADSTONES[Math.floorMod(g >>> 16, HEADSTONES.length)]);
                        if (Math.floorMod(g >>> 20, 3) == 0) {
                            Candle candle = (Candle) Material.CANDLE.createBlockData();
                            candle.setCandles(1 + Math.floorMod(g >>> 24, 3));
                            c.setBlock(x, FLOOR + 2, z, candle);
                        }
                    } else {
                        c.setBlock(x, FLOOR + 1, z, Material.COBBLESTONE_SLAB); // lápida rota
                    }
                    return;
                }
                c.setBlock(x, FLOOR, z, part == 2 ? Material.ROOTED_DIRT : Material.COARSE_DIRT);
                if (part == 3 && Math.floorMod(g >>> 28, 3) == 0) {
                    c.setBlock(x, FLOOR + 1, z, Material.DEAD_BUSH);
                }
                return;
            }
        }
        int d = r.nextInt(200);
        if (d < 6 && (floor == Material.COARSE_DIRT || floor == Material.PODZOL)) c.setBlock(x, FLOOR + 1, z, Material.DEAD_BUSH);
        else if (d < 8) skull(r, c, x, FLOOR + 1, z, Material.SKELETON_SKULL);
        else if (d < 10) c.setBlock(x, FLOOR + 1, z, Material.BONE_BLOCK);
        else if (d < 12) c.setBlock(x, FLOOR + 1, z, Material.SOUL_LANTERN);
        else if (d < 13 && floor == Material.SOUL_SOIL) c.setBlock(x, FLOOR + 1, z, Material.SOUL_FIRE);
        else if (d < 16) c.setBlock(x, FLOOR + 1, z, Material.COBWEB);
    }

    /** Torre del cementerio: radio, vueltas de la escalera y lo que sube cada vuelta. */
    private static final int TOWER_R = 6, TOWER_TURNS = 4, TOWER_PITCH = 14, TOWER_TOP = FLOOR + TOWER_TURNS * TOWER_PITCH;

    private static Material towerBrick(Random r) {
        int n = r.nextInt(100);
        return n < 45 ? Material.STONE_BRICKS : n < 70 ? Material.MOSSY_STONE_BRICKS : n < 88 ? Material.CRACKED_STONE_BRICKS
                : Material.DEEPSLATE_BRICKS;
    }

    /**
     * Torre maciza en el centro del cementerio con una escalera de caracol por fuera (3 de ancho, sin baranda: los
     * blazes y breezes te disparan mientras subes) que sube medio bloque por paso. En la última vuelta y media la
     * escalera está rota (huecos de 2 y bordes caídos: parkour). Arriba, almenas, linternas de almas y el barril.
     */
    private static void tower(long rs, Random r, ChunkData c, int x, int z, int du, int dv, double d) {
        for (int y = FLOOR + 1; y <= FLOOR + 3; y++) c.setBlock(x, y, z, Material.AIR); // sin tumbas alrededor
        c.setBlock(x, FLOOR, z, pick(r, Material.STONE_BRICKS, Material.MOSSY_STONE_BRICKS, Material.POLISHED_ANDESITE, Material.GRAVEL));
        if (d <= TOWER_R) {
            for (int y = FLOOR + 1; y <= TOWER_TOP; y++) {
                c.setBlock(x, y, z, (y - FLOOR) % 9 == 0 ? Material.POLISHED_DEEPSLATE : towerBrick(r));
            }
            // Spawners de phantoms en la cara de la torre, uno por vuelta y cada vez en otro lado (Nacho). Se
            // configuran al cargar el chunk (LabyrinthManager.onPortalChunkLoad): ChunkData no guarda el mob
            int[][] sides = { { TOWER_R, 0 }, { 0, TOWER_R }, { -TOWER_R, 0 }, { 0, -TOWER_R } };
            for (int i = 0; i < TOWER_TURNS; i++) {
                if (du == sides[i][0] && dv == sides[i][1]) c.setBlock(x, FLOOR + 10 + i * TOWER_PITCH, z, Material.SPAWNER);
            }
            if (du == 0 && dv == 0) {
                barrel(c, x, TOWER_TOP + 1, z);
            } else if (Math.abs(du) == 3 && Math.abs(dv) == 3) {
                c.setBlock(x, TOWER_TOP + 1, z, Material.SOUL_LANTERN);
            } else if (d > TOWER_R - 1 && (du + dv) % 2 == 0 && !(du > 0 && Math.abs(dv) <= 2)) {
                c.setBlock(x, TOWER_TOP + 1, z, towerBrick(r)); // almenas, menos donde llega la escalera (este)
            }
            return;
        }
        if (d > TOWER_R + 3) return;
        double a = Math.atan2(dv, du);
        if (a < 0) a += 2 * Math.PI;
        for (int k = 0; k < TOWER_TURNS; k++) {
            double t = a / (2 * Math.PI) + k; // 0 abajo (este) a TOWER_TURNS arriba (este otra vez)
            if (t > TOWER_TURNS - 1.5 && t < TOWER_TURNS - 0.08) {
                double along = t * 2 * Math.PI * (TOWER_R + 1.5);
                boolean gap = along % 6 < 2 && Math.floorMod(Maze.hash(rs, (int) (along / 6), 1, 17), 3) != 0;
                boolean crumbled = d > TOWER_R + 2.2 && Math.floorMod(Maze.hash(rs, du * 64 + dv, k, 18), 3) == 0;
                if (gap || crumbled) continue;
            }
            int s = (int) Math.round(2 * t * TOWER_PITCH); // en medios bloques
            if (s % 2 == 0) {
                c.setBlock(x, FLOOR + s / 2, z, towerBrick(r));
            } else {
                c.setBlock(x, FLOOR + (s + 1) / 2, z, r.nextInt(3) == 0 ? Material.MOSSY_STONE_BRICK_SLAB : Material.STONE_BRICK_SLAB);
            }
        }
    }

    // ========== EL ABISMO ==========

    private static Material rock(Random r, int y) {
        if (y < FLOOR - 25 && r.nextInt(5) == 0) return Material.MAGMA_BLOCK;
        if (y < FLOOR - 14) return r.nextInt(4) == 0 ? Material.COBBLED_DEEPSLATE : Material.DEEPSLATE;
        int n = r.nextInt(100);
        return n < 55 ? Material.STONE : n < 75 ? Material.ANDESITE : n < 90 ? Material.TUFF : Material.COBBLESTONE;
    }

    /**
     * Fila (v) del puente del abismo en cada u: de la puerta oeste a la isla del centro y de ahí a la puerta este,
     * serpenteando (nunca sube o baja más de 1 por bloque, así el puente de 1 de ancho no se corta en diagonal).
     */
    private static int[] abyssBridge(long seed, int[] room) {
        int west = Maze.doorRow(seed, room, true) * 16 + 5, east = Maze.doorRow(seed, room, false) * 16 + 5;
        int[] b = new int[SIZE];
        for (int u = 0; u < SIZE; u++) {
            double line = u <= MID ? west + (MID - west) * u / (double) MID
                    : MID + (east - MID) * (u - MID) / (double) (SIZE - 1 - MID);
            b[u] = (int) Math.round(line + 5 * Math.sin(2 * Math.PI * u / MID));
        }
        return b;
    }

    /**
     * Un vacío de lava: toda la sala es un pozo de 30 bloques con lava al fondo, salvo una orilla en cada puerta y una
     * isla en el centro con el barril. Se cruza por un puente de madera de 1 de ancho que serpentea y está partido
     * (huecos de 1 y 2 bloques); por debajo cuelgan cadenas con faroles y de la lava salen columnas rotas y agujas.
     */
    private static void abyss(long rs, Random r, ChunkData c, int x, int z, int u, int v, int[] bridge) {
        double jag = noise(rs, u / 7.0, v / 7.0) * 3;
        if (u < 8 + jag || u > SIZE - 9 - jag || Math.hypot(u - MID, v - MID) < 7 + jag) { // orillas e isla
            for (int y = FLOOR - 31; y < FLOOR; y++) c.setBlock(x, y, z, rock(r, y));
            c.setBlock(x, FLOOR, z, pick(r, Material.STONE, Material.STONE, Material.COBBLESTONE, Material.ANDESITE,
                    Material.TUFF, Material.GRAVEL));
            if (r.nextInt(60) == 0) c.setBlock(x, FLOOR + 1, z, Material.COBWEB);
            else if (r.nextInt(80) == 0) c.setBlock(x, FLOOR + 1, z, Material.COBBLESTONE_SLAB);
            return;
        }
        c.setBlock(x, FLOOR - 30, z, Material.LAVA);
        for (int y = FLOOR - 29; y <= FLOOR; y++) c.setBlock(x, y, z, Material.AIR);
        if (v == bridge[u] || u > 0 && v == bridge[u - 1]) {
            int at = u % 9, kind = Math.floorMod(Maze.hash(rs, u / 9, 0, 13), 3);
            if (kind == 0 && (at == 4 || at == 5) || kind == 1 && at == 4) return; // tramo partido
            c.setBlock(x, FLOOR, z, pick(r, Material.SPRUCE_PLANKS, Material.SPRUCE_PLANKS, Material.DARK_OAK_PLANKS, Material.OAK_PLANKS));
            if (r.nextInt(4) == 0) {
                int length = 3 + r.nextInt(8);
                for (int y = FLOOR - 1; y > FLOOR - length; y--) c.setBlock(x, y, z, Material.IRON_CHAIN);
                if (r.nextInt(3) == 0) {
                    Lantern lantern = (Lantern) Material.LANTERN.createBlockData();
                    lantern.setHanging(true);
                    c.setBlock(x, FLOOR - length, z, lantern);
                }
            }
            return;
        }
        if (r.nextInt(120) == 0) { // columna rota que sale de la lava
            int top = FLOOR - 4 - r.nextInt(18);
            for (int y = FLOOR - 30; y <= top; y++) c.setBlock(x, y, z, rock(r, y));
        }
    }

    // ========== FRAGUA DE LOS BLAZES ==========

    /** Templo escalonado del centro: 5 pisos de 3 de ancho y 3 de alto; arriba (anillo <= 4) a FLOOR + 15. */
    private static final int TEMPLE = 16;
    /** Pilares de basalto: uno (o ninguno) por cada celda de PILLAR_GRID x PILLAR_GRID. */
    private static final int PILLAR_GRID = 30;

    private static Material pillarBlock(Random r) {
        int n = r.nextInt(100);
        return n < 55 ? Material.BASALT : n < 75 ? Material.POLISHED_BASALT : n < 88 ? Material.BLACKSTONE
                : n < 94 ? Material.SMOOTH_BASALT : Material.MAGMA_BLOCK;
    }

    /**
     * Estructura alta de la celda de (u, v) (una o ninguna por celda de PILLAR_GRID x PILLAR_GRID, el centro siempre a
     * 10-19 del borde de la celda): { centro u, centro v, radio, alto, 1 en 1 de cada 3 }, o null. Nunca junto a las
     * puertas ni a menos de keepOut del centro de la sala.
     */
    private static int[] pillar(long rs, int u, int v, int minR, int rangeR, int minH, int rangeH, int keepOut) {
        int gu = u / PILLAR_GRID, gv = v / PILLAR_GRID;
        long h = Maze.hash(rs, gu, gv, 14);
        if (Math.floorMod(h, 5) == 0) return null;
        int pu = gu * PILLAR_GRID + 10 + Math.floorMod(h >>> 4, PILLAR_GRID - 20);
        int pv = gv * PILLAR_GRID + 10 + Math.floorMod(h >>> 12, PILLAR_GRID - 20);
        if (pu < 22 || pu > SIZE - 23 || Math.max(Math.abs(pu - MID), Math.abs(pv - MID)) < keepOut) return null;
        return new int[]{ pu, pv, minR + Math.floorMod(h >>> 20, rangeR), minH + Math.floorMod(h >>> 28, rangeH),
                Math.floorMod(h >>> 40, 3) == 0 ? 1 : 0 };
    }

    /** Distancia de (u, v) al centro del pilar, o -1 si queda fuera de su borde (irregular). */
    private static double inPillar(long rs, int[] p, int u, int v) {
        double dist = Math.hypot(u - p[0], v - p[1]);
        return dist <= p[2] + 0.5 - Math.floorMod(Maze.hash(rs, u, v, 15), 8) / 10.0 ? dist : -1;
    }

    /**
     * Zona quemada: netherrack, piedra negra, basalto y magma, charcos de lava, fuego y pilares de basalto gigantes
     * (algunos con una cascada de lava). En el centro, un templo escalonado de piedra negra rodeado de un foso de lava,
     * con una escalera al oeste y el barril arriba entre cuatro braseros de fuego de almas.
     */
    private static void forge(long rs, Random r, ChunkData c, int x, int z, int u, int v, int wx, int wz) {
        int du = u - MID, dv = v - MID, ring = Math.max(Math.abs(du), Math.abs(dv));
        // Escalera al oeste: sube 1 por bloque desde fuera del foso hasta lo alto del templo
        if (Math.abs(dv) <= 1 && du >= -(TEMPLE + 3) && du <= -5) {
            int h = du + TEMPLE + 4; // 1 a 15
            for (int y = FLOOR; y < FLOOR + h; y++) c.setBlock(x, y, z, Material.POLISHED_BLACKSTONE_BRICKS);
            if (h == 15) {
                c.setBlock(x, FLOOR + h, z, Material.POLISHED_BLACKSTONE);
            } else {
                Stairs stairs = (Stairs) Material.POLISHED_BLACKSTONE_BRICK_STAIRS.createBlockData();
                stairs.setFacing(BlockFace.EAST);
                c.setBlock(x, FLOOR + h, z, stairs);
            }
            return;
        }
        if (ring <= TEMPLE) {
            int top = FLOOR + 3 * (ring <= 4 ? 5 : (TEMPLE - ring) / 3 + 1);
            // Borde de cada piso gastado: a veces falta el bloque de arriba
            if (ring > 4 && (TEMPLE - ring) % 3 == 0 && Math.floorMod(Maze.hash(rs, u, v, 9), 4) == 0) top--;
            for (int y = FLOOR; y < top; y++) {
                int n = r.nextInt(100);
                c.setBlock(x, y, z, n < 70 ? Material.POLISHED_BLACKSTONE_BRICKS : n < 88 ? Material.CRACKED_POLISHED_BLACKSTONE_BRICKS
                        : n < 96 ? Material.BLACKSTONE : Material.GILDED_BLACKSTONE);
            }
            c.setBlock(x, top, z, ring <= 4 ? Material.POLISHED_BLACKSTONE : Material.CHISELED_POLISHED_BLACKSTONE);
            if (du == 0 && dv == 0) {
                barrel(c, x, top + 1, z);
            } else if (Math.abs(du) == 3 && Math.abs(dv) == 3) { // braseros
                for (int y = top + 1; y <= top + 4; y++) c.setBlock(x, y, z, Material.POLISHED_BLACKSTONE_BRICK_WALL);
                c.setBlock(x, top + 5, z, Material.SOUL_SOIL);
                c.setBlock(x, top + 6, z, Material.SOUL_FIRE);
            } else if (ring == 4 && !(du == -4 && Math.abs(dv) <= 1)) {
                c.setBlock(x, top + 1, z, Material.NETHER_BRICK_FENCE); // baranda, menos donde llega la escalera
            } else if (ring > 4 && (TEMPLE - ring) % 3 == 2 && r.nextInt(12) == 0) {
                c.setBlock(x, top + 1, z, r.nextBoolean() ? Material.SOUL_LANTERN : Material.LANTERN);
            }
            return;
        }
        if (ring <= TEMPLE + 2) { // foso de lava (la escalera pasa por encima)
            c.setBlock(x, FLOOR, z, Material.LAVA);
            return;
        }
        int[] p = pillar(rs, u, v, 3, 4, 20, 36, TEMPLE + 14);
        if (p != null) {
            double dist = Math.hypot(u - p[0], v - p[1]);
            boolean fallSide = p[4] == 1 && v == p[1];
            if (inPillar(rs, p, u, v) >= 0 || fallSide && u == p[0] + p[2]) { // la cima cae hacia fuera
                int top = FLOOR + p[3] - (int) (dist * 1.5);
                for (int y = FLOOR; y <= top; y++) c.setBlock(x, y, z, pillarBlock(r));
                return;
            }
            if (fallSide && u == p[0] + p[2] + 1) { // cascada de lava pegada al pilar, a un charco
                int top = FLOOR + p[3] - (int) (p[2] * 1.5);
                c.setBlock(x, top, z, Material.LAVA);
                org.bukkit.block.data.Levelled falling = (org.bukkit.block.data.Levelled) Material.LAVA.createBlockData();
                falling.setLevel(8);
                for (int y = top - 1; y > FLOOR; y--) c.setBlock(x, y, z, falling);
                c.setBlock(x, FLOOR, z, Material.LAVA);
                return;
            }
        }
        if (ring > TEMPLE + 6 && noise(rs, wx / 6.0, wz / 6.0) > 0.45) {
            c.setBlock(x, FLOOR, z, Material.LAVA);
            return;
        }
        int n = r.nextInt(100);
        Material floor = n < 30 ? Material.NETHERRACK : n < 52 ? Material.BLACKSTONE : n < 65 ? Material.BASALT
                : n < 75 ? Material.MAGMA_BLOCK : n < 87 ? Material.SMOOTH_BASALT : Material.CRACKED_POLISHED_BLACKSTONE_BRICKS;
        c.setBlock(x, FLOOR, z, floor);
        int d = r.nextInt(200);
        if (floor == Material.NETHERRACK && ring > TEMPLE + 6 && d < 8) c.setBlock(x, FLOOR + 1, z, Material.FIRE);
        else if (d < 10) {
            for (int y = FLOOR + 1; y <= FLOOR + 2 + r.nextInt(5); y++) c.setBlock(x, y, z, Material.BASALT);
        } else if (d < 11) skull(r, c, x, FLOOR + 1, z, Material.WITHER_SKELETON_SKULL);
        else if (d < 13) c.setBlock(x, FLOOR + 1, z, Material.POLISHED_BLACKSTONE_SLAB);
    }
}
