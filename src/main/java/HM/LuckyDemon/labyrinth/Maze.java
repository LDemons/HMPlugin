package HM.LuckyDemon.labyrinth;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Laberinto infinito de The Labyrinth. Cada chunk es una casilla: muro de 5 al oeste y al norte y 11x11 de pasillo.
 * Las casillas se agrupan en regiones de 16x16 con un laberinto perfecto (sin zonas cerradas) cada una, y cada borde
 * entre regiones tiene 2 pasos. El oasis (casillas OASIS_MIN..OASIS_MAX) no tiene muros dentro y solo se sale por el norte, sur,
 * este y oeste. Todo sale de la semilla del mundo: se puede calcular en cualquier momento sin guardar nada.
 */
public final class Maze {

    public static final int WALL = 5;
    public static final int REGION = 16;
    private static final int BORDER_OPENINGS = 2;
    /** Suelo (pasto). Los muros van de aqui a WALL_TOP y encima hay una capa de barreras. */
    public static final int FLOOR_Y = 64;
    public static final int WALL_TOP = FLOOR_Y + 70;
    /** 1 de cada N casillas tiene un portal de vuelta; de los callejones sin salida, 2 de cada 3 tienen barril. */
    private static final int PORTAL_EVERY = 55;
    /** Casillas de oasis a muralla antes del primer portal posible: 10 casillas = más de 150 bloques desde la muralla. */
    private static final int PORTAL_MIN_CELLS = 9;

    /** Casillas del oasis (13x13 chunks: unos 200x200 bloques por dentro). */
    public static final int OASIS_MIN = -6, OASIS_MAX = 6;

    /**
     * Salas gigantes: una región entera (16x16 casillas, unos 250x250 bloques por dentro, como el oasis) sin muros
     * dentro, en 1 de cada 3x3 regiones. Nunca hay dos pegadas, así que el resto del laberinto sigue conectado.
     */
    public static final int ROOM_CELLS = REGION, ROOM_EVERY = 3;

    public enum Room { SEWER, NEST, GARDEN, GRAVEYARD, ABYSS, FORGE }

    private static final Map<Long, boolean[][]> CACHE = new ConcurrentHashMap<>();

    private Maze() {
    }

    public static boolean oasis(int cx, int cz) {
        return cx >= OASIS_MIN && cx <= OASIS_MAX && cz >= OASIS_MIN && cz <= OASIS_MAX;
    }

    /** Hay paso entre la casilla y la del este. */
    public static boolean openEast(long seed, int cx, int cz) {
        return open(seed, cx, cz, true);
    }

    /** Hay paso entre la casilla y la del sur. */
    public static boolean openSouth(long seed, int cx, int cz) {
        return open(seed, cx, cz, false);
    }

    private static boolean open(long seed, int cx, int cz, boolean east) {
        int nx = east ? cx + 1 : cx, nz = east ? cz : cz + 1;
        // Sala: sin muros dentro y solo 2 puertas (oeste y este). Nunca hay dos salas pegadas: si las dos casillas
        // están en una sala, es la misma.
        int[] ra = room(seed, cx, cz), rb = room(seed, nx, nz);
        if (ra != null && rb != null) return true;
        if (ra != null || rb != null) return east && roomDoor(seed, ra != null ? ra : rb, cz, ra == null);
        boolean a = oasis(cx, cz), b = oasis(nx, nz);
        if (a && b) return true;
        if (a || b) return exit(cx, cz, east);
        int rx = Math.floorDiv(cx, REGION), rz = Math.floorDiv(cz, REGION);
        if (Math.floorDiv(nx, REGION) == rx && Math.floorDiv(nz, REGION) == rz) {
            int i = (cx - rx * REGION) * REGION + (cz - rz * REGION);
            return region(seed, rx, rz)[east ? 0 : 1][i];
        }
        // Borde entre regiones: unos pocos pasos al azar, nunca pegados al oasis
        List<Integer> options = new ArrayList<>();
        for (int k = 0; k < REGION; k++) {
            int ax = east ? rx * REGION + REGION - 1 : rx * REGION + k;
            int az = east ? rz * REGION + k : rz * REGION + REGION - 1;
            if (!oasis(ax, az) && !oasis(east ? ax + 1 : ax, east ? az : az + 1)) options.add(k);
        }
        Collections.shuffle(options, new Random(hash(seed, rx, rz, east ? 1 : 2)));
        int k = east ? cz - rz * REGION : cx - rx * REGION;
        int pos = options.indexOf(k);
        return pos >= 0 && pos < BORDER_OPENINGS;
    }

    /** Fila de casillas de la puerta oeste (west) o este de la sala, lejos de las esquinas. */
    private static boolean roomDoor(long seed, int[] room, int cz, boolean west) {
        return cz == room[1] + doorRow(seed, room, west);
    }

    /** Fila de casillas (desde el norte de la sala) de su puerta oeste o este. */
    static int doorRow(long seed, int[] room, boolean west) {
        long h = hash(seed, room[0], room[1], 5);
        return 3 + Math.floorMod(west ? h >>> 16 : h >>> 20, REGION - 6);
    }

    /** Las 4 salidas del oasis, en el medio de cada lado. */
    private static boolean exit(int cx, int cz, boolean east) {
        return east ? cz == 0 && (cx == OASIS_MIN - 1 || cx == OASIS_MAX)
                : cx == 0 && (cz == OASIS_MIN - 1 || cz == OASIS_MAX);
    }

    /** Laberinto perfecto de una región (recorrido en profundidad). [0] = paso al este, [1] = paso al sur. */
    private static boolean[][] region(long seed, int rx, int rz) {
        long id = ((long) rx << 32) ^ (rz & 0xffffffffL);
        boolean[][] cached = CACHE.get(id);
        if (cached != null) return cached;
        int n = REGION * REGION;
        boolean[] east = new boolean[n], south = new boolean[n], seen = new boolean[n];
        for (int i = 0; i < n; i++) seen[i] = oasis(rx * REGION + i / REGION, rz * REGION + i % REGION);
        Random r = new Random(hash(seed, rx, rz, 0));
        Deque<Integer> stack = new ArrayDeque<>();
        int start = 0;
        while (seen[start]) start++; // el oasis solo ocupa una esquina: siempre queda alguna libre
        seen[start] = true;
        stack.push(start);
        int[] next = new int[4];
        while (!stack.isEmpty()) {
            int c = stack.peek(), lx = c / REGION, lz = c % REGION, count = 0;
            if (lx > 0 && !seen[c - REGION]) next[count++] = c - REGION;
            if (lx < REGION - 1 && !seen[c + REGION]) next[count++] = c + REGION;
            if (lz > 0 && !seen[c - 1]) next[count++] = c - 1;
            if (lz < REGION - 1 && !seen[c + 1]) next[count++] = c + 1;
            if (count == 0) {
                stack.pop();
                continue;
            }
            int to = next[r.nextInt(count)];
            if (to == c + REGION) east[c] = true;
            else if (to == c - REGION) east[to] = true;
            else if (to == c + 1) south[c] = true;
            else south[to] = true;
            seen[to] = true;
            stack.push(to);
        }
        boolean[][] result = { east, south };
        if (CACHE.size() > 4096) CACHE.clear();
        CACHE.put(id, result);
        return result;
    }

    /** El bloque (x, z) es muro (de FLOOR_Y a WALL_TOP). */
    public static boolean isWall(long seed, int x, int z) {
        int cx = x >> 4, cz = z >> 4, lx = x & 15, lz = z & 15;
        if (lx >= WALL && lz >= WALL) return false;
        if (lx < WALL && lz < WALL) {
            int[] room = room(seed, cx, cz);
            if (room != null && Arrays.equals(room, room(seed, cx - 1, cz - 1))) return false;
            return !(oasis(cx, cz) && oasis(cx - 1, cz) && oasis(cx, cz - 1) && oasis(cx - 1, cz - 1));
        }
        return lx < WALL ? !openEast(seed, cx - 1, cz) : !openSouth(seed, cx, cz - 1);
    }

    /** 1 de cada N tramos de muro cerrado entre dos pasillos tiene un agujero para pasar. */
    private static final int HOLE_EVERY = 30;

    /**
     * Agujero raro en un tramo de muro cerrado: hasta qué altura está abierto el bloque (x, z) del muro (el suelo,
     * FLOOR_Y, queda), o -1. De 3 a 5 de ancho, 2 a 4 de alto y con el borde irregular.
     */
    public static int holeTop(long seed, int x, int z) {
        int cx = x >> 4, cz = z >> 4, lx = x & 15, lz = z & 15;
        if ((lx < WALL) == (lz < WALL)) return -1; // pilar o pasillo
        boolean west = lx < WALL;
        int ax = west ? cx - 1 : cx, az = west ? cz : cz - 1;
        if (oasis(cx, cz) || oasis(ax, az) || room(seed, cx, cz) != null || room(seed, ax, az) != null
                || (west ? openEast(seed, ax, az) : openSouth(seed, ax, az))) return -1;
        long h = hash(seed, cx, cz, west ? 10 : 11);
        if (Math.floorMod(h, HOLE_EVERY) != 0) return -1;
        int off = Math.abs((west ? lz : lx) - (WALL + 3 + Math.floorMod(h >>> 8, 5)));
        long j = hash(seed, x, z, 12);
        int half = 1 + (int) (j & 1);
        if (off > half) return -1;
        return FLOOR_Y + 3 + (int) ((j >>> 1) & 1) - (off == half ? 1 : 0);
    }

    /** Lados abiertos de la casilla: oeste, este, norte, sur. */
    private static int openSides(long seed, int cx, int cz) {
        int n = 0;
        if (openEast(seed, cx - 1, cz)) n++;
        if (openEast(seed, cx, cz)) n++;
        if (openSouth(seed, cx, cz - 1)) n++;
        if (openSouth(seed, cx, cz)) n++;
        return n;
    }

    /** Casilla con portal de vuelta a casa (nunca en el oasis, pegada a él ni en una sala). */
    public static boolean portal(long seed, int cx, int cz) {
        return Math.max(Math.abs(cx), Math.abs(cz)) > OASIS_MAX + PORTAL_MIN_CELLS
                && Math.floorMod(hash(seed, cx, cz, 3), PORTAL_EVERY) == 0 && room(seed, cx, cz) == null;
    }

    /**
     * Sala gigante de la casilla: { casilla x de su esquina noroeste, casilla z, Room.ordinal() }, o null. Nunca cerca
     * del oasis.
     */
    public static int[] room(long seed, int cx, int cz) {
        int rx = Math.floorDiv(cx, REGION), rz = Math.floorDiv(cz, REGION);
        // La región (0, 0) tiene parte del oasis
        if (Math.floorMod(rx, ROOM_EVERY) != 0 || Math.floorMod(rz, ROOM_EVERY) != 0 || rx == 0 && rz == 0) return null;
        return new int[]{ rx * REGION, rz * REGION, Math.floorMod(hash(seed, rx, rz, 5) >>> 40, Room.values().length) };
    }

    /** Callejón sin salida con cofre. */
    public static boolean chest(long seed, int cx, int cz) {
        return !oasis(cx, cz) && !portal(seed, cx, cz) && Math.floorMod(hash(seed, cx, cz, 4), 3) != 0
                && openSides(seed, cx, cz) == 1;
    }

    static long hash(long seed, long a, long b, long c) {
        long h = seed ^ a * 0x9E3779B97F4A7C15L ^ b * 0xC2B2AE3D27D4EB4FL ^ c * 0x165667B19E3779F9L;
        h ^= h >>> 33;
        h *= 0xff51afd7ed558ccdL;
        h ^= h >>> 33;
        h *= 0xc4ceb9fe1a85ec53L;
        h ^= h >>> 33;
        return h;
    }

    /** Comprobación rápida: desde el oasis se llega a todas las casillas de alrededor. Uso: java Maze.java */
    public static void main(String[] args) {
        long seed = 12345;
        int r = 80;
        boolean[][] seen = new boolean[2 * r + 1][2 * r + 1];
        Deque<int[]> q = new ArrayDeque<>();
        q.add(new int[]{ 0, 0 });
        seen[r][r] = true;
        while (!q.isEmpty()) {
            int[] c = q.poll();
            int[][] moves = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };
            for (int[] m : moves) {
                int nx = c[0] + m[0], nz = c[1] + m[1];
                if (Math.abs(nx) > r || Math.abs(nz) > r || seen[nx + r][nz + r]) continue;
                boolean ok = m[0] == 1 ? openEast(seed, c[0], c[1]) : m[0] == -1 ? openEast(seed, nx, nz)
                        : m[1] == 1 ? openSouth(seed, c[0], c[1]) : openSouth(seed, nx, nz);
                if (ok) {
                    seen[nx + r][nz + r] = true;
                    q.add(new int[]{ nx, nz });
                }
            }
        }
        int missing = 0;
        for (boolean[] row : seen) for (boolean s : row) if (!s) missing++;
        // Las casillas del borde del cuadrado pueden salir solo por fuera de él: se mira el centro
        int inner = 0;
        for (int x = -r + 17; x <= r - 17; x++) for (int z = -r + 17; z <= r - 17; z++) if (!seen[x + r][z + r]) inner++;
        if (inner != 0) throw new AssertionError(inner + " casillas sin llegar");
        int rooms = 0;
        for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) if (room(seed, x, z) != null) rooms++;
        if (rooms == 0) throw new AssertionError("ninguna sala");
        for (int[] o : new int[][]{ { 3 * REGION, 0 }, { 0, -3 * REGION }, { -3 * REGION, 3 * REGION } }) {
            int doors = 0;
            for (int k = 0; k < REGION; k++) {
                if (openEast(seed, o[0] - 1, o[1] + k)) doors++;
                if (openEast(seed, o[0] + REGION - 1, o[1] + k)) doors++;
                if (openSouth(seed, o[0] + k, o[1] - 1)) doors++;
                if (openSouth(seed, o[0] + k, o[1] + REGION - 1)) doors++;
            }
            if (doors != 2) throw new AssertionError("sala con " + doors + " puertas");
        }
        System.out.println("OK: todo conectado (sin llegar en el borde: " + missing + ", casillas de sala: " + rooms + ")");
    }
}
