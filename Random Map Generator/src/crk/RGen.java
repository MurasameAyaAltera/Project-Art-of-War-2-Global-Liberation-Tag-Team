package crk;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;

/**
 * Random map generator for Art of War 2 - Global Confederation (RANDOM MAP).
 * Builds a complete map file ([u16 length][map bytes]) from a seed: size, tileset, terrain, objects, buildings,
 * unit spawns, AI zones, rally points (attack paths) and walkability bits.
 * The script / attack waves / briefing text are taken from a stock map used as template.
 * CLDC 1.0 safe: integer math only, no generics, no collections.
 */
public final class RGen {

    // ------------------------------------------------------------------ tables
    static final byte[] FP0 = {2,2,2,2,1,2,1,3,2,2,2,3,2,3,1,3,1,3,2,3,2,2,2,2,2,2,2,2,2,3,2,3,2,3,2,3,3,2,3,2,3,2,3,2,3,3,2,3,2,2,2,2,2,2,2,2,2,1,2,1,2,2,3,2,2,1,2,2,3,2,3,2,4,2,3,3,2,2,2,2,2,2,2,1,1,2,2,1,2,1,2,1,2,1,2,1,2,1,2,2,2,2,2,2,2,2,2,2,2,2,2,2,2,2,2,2,2,2,2,2,2,2,3,3,3,3,2,2,2,2,2,2,2,2,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1};
static final byte[] FP1 = {2,2,2,2,1,2,1,3,2,2,2,3,2,3,1,3,1,3,2,3,2,2,2,2,2,2,2,2,2,3,2,3,2,3,2,3,3,2,3,2,3,2,3,2,3,3,2,3,2,2,2,2,2,2,2,2,2,1,2,1,2,2,3,2,2,1,2,2,3,2,3,2,4,2,3,3,2,2,2,2,2,2,2,1,1,2,2,1,2,1,2,1,2,1,2,1,2,1,2,2,2,2,2,2,2,2,2,2,2,2,2,2,2,2,2,2,2,2,2,2,2,2,3,3,3,3,2,2,2,2,2,2,2,2,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1};

    static final int WATER = 0, DARK = 1, LIGHT = 2, SOIL = 3;

    static final int[] TREE3 = {61, 62};
    static final int[] TREE2 = {50, 51, 52, 53, 54, 55, 56, 57, 63, 64, 65, 66};
    static final int[] TREE1 = {67, 68, 69, 70, 71, 72, 73, 74, 77, 78, 79, 81, 82, 83, 84, 85};
    static final int[] ROCKS = {22, 37, 36, 18, 19, 20, 21, 34, 35, 15, 16, 17, 23, 24, 25, 1, 12, 13, 2, 29, 32};
    static final int[] TREES = cat(cat(TREE3, TREE2), cat(TREE2, TREE1));

    /** Building footprints for kinds 0..14. */
    static final int[] BW = {4, 3, 3, 4, 3, 2, 2, 2, 3, 3, 3, 3, 3, 2, 2};
    static final int[] BH = {4, 3, 3, 3, 3, 2, 2, 2, 4, 3, 3, 3, 3, 2, 2};

    /** {kind, weight, max per base (0 = no limit)} */
    static final int[][] ENEMY_MIX = {{8, 3, 1}, {9, 24, 0}, {10, 9, 4}, {11, 12, 6}, {12, 4, 1}, {13, 22, 0}, {14, 26, 0}};

    /**
     * Opsi: basis musuh juga berisi bangunan TIPE PEMAIN (kind 0..7) yang diberi flag musuh (byte grup = 128 + grup).
     * Jumlah bangunan musuh per grup tidak bertambah: bangunan tipe pemain mengambil sebagian dari jatah yang sama.
     * Produksi unit dari Infantry Center / Vehicle Factory (2 / 3) berflag musuh butuh patch h.class "produksi AI"
     * (dipasang tools/Patcher) dan event op 20 grup itu (sudah ada di template peta).
     */
    static final boolean ENEMY_PLAYER_TYPES = true;
    /** {kind tipe pemain 0..7, bobot, maks per basis (0 = tanpa batas)}: 0 CC, 1 Generator, 2 Infantry Center, 3 Vehicle Factory, 4 Tech Research, 5 Battle Bunker, 6 Spy Satellite, 7 Missile Turret. */
    static final int[][] ENEMY_FLIP_MIX = {{1, 5, 0}, {2, 8, 3}, {3, 8, 3}, {5, 8, 0}, {7, 6, 0}, {0, 2, 1}, {4, 3, 1}, {6, 3, 1}};
    /** Listrik yang dipakai bangunan kind 0..7 (tipe pemain) dan 8..14 (merah). */
    static final int[] POWER_USE = {0, 0, 2, 3, 2, 1, 1, 2, 0, 0, 2, 3, 2, 1, 1};
    static final int POWER_PER_PLANT = 6;

    static int[][] enemyMix() {
        if (!ENEMY_PLAYER_TYPES) return ENEMY_MIX;
        int[][] r = new int[ENEMY_MIX.length + ENEMY_FLIP_MIX.length][];
        System.arraycopy(ENEMY_MIX, 0, r, 0, ENEMY_MIX.length);
        System.arraycopy(ENEMY_FLIP_MIX, 0, r, ENEMY_MIX.length, ENEMY_FLIP_MIX.length);
        return r;
    }

    static final int[][] BLOCKED_TILES = {
        {26, 27, 28, 29, 30, 31, 32, 33, 93, 94, 95, 96, 97, 98, 99, 100, 101, 102, 103, 104, 105, 106, 108, 109, 110,
         111, 112, 115, 119, 137, 138, 139, 140, 141, 142, 147, 149, 154, 155, 156, 157, 220, 222, 223, 236, 237, 240,
         242, 243, 244},
        {33, 34, 35, 114, 115, 116, 117, 118, 119, 120, 121, 122, 123, 124, 125, 126, 127, 130, 131, 132, 201, 216, 217,
         218, 229, 232, 233, 234, 235, 236, 237, 238, 240, 241}};
    /** Plain terrain groups the game re-randomises on load: first id of each group, per tileset. */
    static final int[][] GROUPS = {{0, 10, 18, 19, 26, 34}, {0, 10, 18, 26, 33, 36}};

    static int[] cat(int[] a, int[] b) {
        int[] r = new int[a.length + b.length];
        System.arraycopy(a, 0, r, 0, a.length);
        System.arraycopy(b, 0, r, a.length, b.length);
        return r;
    }

    static int[] range(int a, int b) {
        int[] r = new int[b - a + 1];
        for (int i = 0; i < r.length; i++) r[i] = a + i;
        return r;
    }

    static int[] a(int a0) { return new int[]{a0}; }
    static int[] a(int a0, int a1) { return new int[]{a0, a1}; }
    static int[] a(int a0, int a1, int a2) { return new int[]{a0, a1, a2}; }
    static int[] a(int a0, int a1, int a2, int a3) { return new int[]{a0, a1, a2, a3}; }

    /** 16 entry table from the 12 mixed masks in the order 1,2,3,4,5,7,8,10,11,12,13,14. */
    static int[][] edges(int[][] t) {
        int[] masks = {1, 2, 3, 4, 5, 7, 8, 10, 11, 12, 13, 14};
        int[][] out = new int[16][];
        for (int i = 0; i < masks.length; i++) out[masks[i]] = t[i];
        return out;
    }

    static final class Theme {
        int[] light, dark, water, forestFill, rockFill;
        int[][] soil;
        int[][][] soilEdge;
        int[][] darkEdge, coast;
        boolean[] blocked = new boolean[256];
    }

    static final Theme[] THEMES = {theme0(), theme1()};

    static Theme theme0() {
        Theme t = new Theme();
        t.light = range(0, 9); t.dark = range(10, 17); t.water = range(26, 33);
        t.soil = new int[][]{range(19, 25)};
        t.darkEdge = edges(new int[][]{a(67), a(68), a(60, 61, 62), a(70), a(54, 55, 56), a(63), a(69), a(52, 53), a(64),
                a(57, 58, 59), a(66), a(65)});
        t.soilEdge = new int[][][]{edges(new int[][]{a(91), a(92), a(79, 80, 81), a(90), a(74, 75, 76), a(85), a(89),
                a(77, 78), a(86), a(82, 83, 84), a(87), a(88)})};
        t.coast = edges(new int[][]{a(108), a(109), a(99, 100, 101), a(107), a(93, 94), a(104), a(106), a(95, 96), a(105),
                a(97, 98), a(103), a(102)});
        t.forestFill = a(236, 237, 240);
        t.rockFill = a(242, 243, 244);
        fillBlocked(t, 0, 26, 34);
        return t;
    }

    static Theme theme1() {
        Theme t = new Theme();
        t.light = range(0, 9); t.dark = range(10, 17); t.water = range(33, 35);
        t.soil = new int[][]{range(26, 32), range(18, 21)};
        t.darkEdge = edges(new int[][]{a(64), a(65), a(57, 58, 59), a(67), a(51, 52, 53), a(60), a(66), a(49, 50), a(61),
                a(54, 55, 56), a(63), a(62)});
        t.soilEdge = new int[][][]{
                edges(new int[][]{a(89), a(90), a(77, 78, 79), a(88), a(71, 72, 73), a(83), a(87), a(74, 75, 76), a(84),
                        a(80, 81, 82), a(85), a(86)}),
                edges(new int[][]{a(112), a(113), a(100, 101, 102), a(111), a(94, 95, 96), a(106), a(110), a(97, 98, 99),
                        a(107), a(103, 104, 105), a(108), a(109)})};
        t.coast = edges(new int[][]{a(130), a(131), a(121, 122, 123), a(129), a(114, 115), a(126), a(128), a(116, 117),
                a(127), a(118, 119, 120), a(125), a(124)});
        t.forestFill = a(238, 239, 240, 242);
        t.rockFill = a(232, 233, 234, 235);
        fillBlocked(t, 1, 33, 36);
        return t;
    }

    static void fillBlocked(Theme t, int idx, int wFrom, int wTo) {
        int[] b = BLOCKED_TILES[idx];
        for (int i = 0; i < b.length; i++) t.blocked[b[i]] = true;
        for (int i = wFrom; i < wTo; i++) t.blocked[i] = true;
    }

    // ------------------------------------------------------------------ state
    long seed;
    int attempt;
    int w, h, ts, vw, vh;
    Theme th;
    byte[] fp;

    // template (stock map used for script, waves and briefing)
    byte[] tpl;
    int ng, nSpawn;
    byte[] wavesRaw, tailRaw;
    int[][] script;
    int tplIndex;

    // terrain / objects
    int[] tiles;
    int[] lv;
    int objN;
    int[] objT, objX, objY;
    boolean[] objCover;

    // buildings {kind, x, y, group}
    int bN;
    int[] bk = new int[128], bx = new int[128], by = new int[128], bg = new int[128];
    boolean[] occ;       // cells covered by buildings

    // layout
    int pcx, pcy;                         // player base centre
    int[] rx0 = new int[4], ry0 = new int[4], rw = new int[4], rh = new int[4];   // rect 0 = player, 1.. = enemy groups
    int[] spx = new int[4], spy = new int[4];
    boolean[] road;
    int accept;                            // minimum straight distance between the two sides
    int[] rallyX = new int[12], rallyY = new int[12], rallyN = new int[3];

    // generation parameters
    int waterPct, dirtPct, forestPct, rockPct;

    // ---- density tuning (preset "padat"; the original mod used 5-20 / 8-22 / 8-20 / 3-8 / 20) ----
    static final int WATER_MIN = 12, WATER_MAX = 30;    // water, % of the map
    static final int DIRT_MIN = 8, DIRT_MAX = 22;       // soil texture only (not an obstacle)
    static final int FOREST_MIN = 22, FOREST_MAX = 38;  // forest, % of free ground
    static final int ROCK_MIN = 8, ROCK_MAX = 16;       // rocks/mountains, % of free ground
    static final int TREE_SCATTER_DIV = 6;              // lone trees: 1 + forestPct / N percent (smaller = more)

    RGen(long seed, int attempt, byte[] tpl, int tplIndex) {
        this.seed = seed;
        this.attempt = attempt;
        this.tpl = tpl;
        this.tplIndex = tplIndex;
    }

    // ------------------------------------------------------------------ random
    int next() {
        seed = seed * 6364136223846793005L + 1442695040888963407L;
        return (int) (seed >>> 33);
    }

    int rnd(int n) {
        if (n <= 1) return 0;
        return (next() & 0x7fffffff) % n;
    }

    int rr(int lo, int hi) { return lo + rnd(hi - lo + 1); }

    static int clamp(int v, int lo, int hi) { return v < lo ? lo : v > hi ? hi : v; }

    static int isqrt(int v) {
        int r = 0;
        while ((r + 1) * (r + 1) <= v) r++;
        return r;
    }

    // ------------------------------------------------------------------ entry point

    /**
     * @param tplFiles stock map files indexed by number 1..15 (null where unavailable); each [u16 len][map bytes]
     * @return a complete map record; never null (falls back to a stock map when nothing could be generated)
     */
    public static byte[] make(long seed, byte[][] tplFiles) {
        int[] eligible = null;
        for (int attempt = 0; attempt < 24; attempt++) {
            long s = seed + attempt * 7919L;
            RGen g = new RGen(s, attempt, null, 0);
            byte[] out = null;
            try {
                out = g.build(tplFiles);
            } catch (RuntimeException e) {
                out = null;
            }
            if (out != null) return out;
        }
        for (int i = 1; i < tplFiles.length; i++) if (tplFiles[i] != null) return tplFiles[i];
        return null;
    }

    /** Number of enemy buildings the player asked for (RPost sets it before make); 0 = AUTO: random size as before. */
    public static int wantBuildings = 0;

    static final int[] TPL_G1 = {1, 2};
    static final int[] TPL_G2 = {3, 4, 5, 6, 7};
    static final int[] TPL_G3 = {8, 9, 10, 11, 14, 15};

    byte[] build(byte[][] files) {
        // --- size
        int[] sizes = {40, 50, 60, 70, 80, 90, 100};
        int cap = attempt >= 16 ? 50 : attempt >= 10 ? 70 : 100;
        int idxMax = (cap - 40) / 10;
        if (wantBuildings > 0) {
            // the size follows the number of enemy buildings: 8 or fewer -> 40 x 40, 50 -> 100 x 100 (about 200 cells per building),
            // so a small base is not lost in a huge map and a big one is not squeezed; the shape (wide / tall) is still drawn
            double area0 = 200.0 * Math.max(8, Math.min(50, wantBuildings));
            double[] shape = {0.75, 0.87, 1.0, 1.15, 1.33};
            double w0 = Math.sqrt(area0 * shape[rnd(shape.length)]), h0 = area0 / w0;
            w = Math.max(40, Math.min(cap, (int) (w0 / 10 + 0.5) * 10));
            h = Math.max(40, Math.min(cap, (int) (h0 / 10 + 0.5) * 10));
        } else {
            w = 40 + 10 * rnd(idxMax + 1);
            h = 40 + 10 * rnd(idxMax + 1);
        }
        int area = w * h;
        int maxG = area < 2400 ? 1 : area < 4500 ? 2 : 3;
        // --- template
        int[] pool = new int[16];
        int np = 0;
        for (int i = 0; i < TPL_G1.length; i++) if (files[TPL_G1[i]] != null) pool[np++] = TPL_G1[i];
        if (maxG >= 2) for (int i = 0; i < TPL_G2.length; i++) if (files[TPL_G2[i]] != null) pool[np++] = TPL_G2[i];
        if (maxG >= 3) for (int i = 0; i < TPL_G3.length; i++) if (files[TPL_G3[i]] != null) pool[np++] = TPL_G3[i];
        if (np == 0) return null;
        tplIndex = pool[rnd(np)];
        tpl = files[tplIndex];
        if (!parseTemplate()) return null;

        ts = rnd(2);
        th = THEMES[ts];
        fp = ts == 0 ? FP0 : FP1;
        vw = w + 1;
        vh = h + 1;
        waterPct = rr(WATER_MIN, WATER_MAX);
        dirtPct = rr(DIRT_MIN, DIRT_MAX);
        forestPct = rr(FOREST_MIN, FOREST_MAX);
        rockPct = rr(ROCK_MIN, ROCK_MAX);
        accept = clamp(Math.min(w, h) * 45 / 100, 17, 34);

        occ = new boolean[w * h];
        road = new boolean[w * h];
        tiles = new int[w * h];
        objCover = new boolean[w * h];
        objT = new int[4000];
        objX = new int[4000];
        objY = new int[4000];
        bN = 0;
        objN = 0;

        if (!layout()) return null;
        if (!placeBuildings()) return null;
        if (!placeSpawns()) return null;
        if (!sidesApart(0)) return null;
        makeRoads();
        terrain();
        objects();
        if (!pickRallies()) return null;
        if (!sidesApart(1)) return null;
        if (!connected()) return null;
        byte[] out = encode();
        if (out == null) return null;
        return out;
    }

    // ------------------------------------------------------------------ template
    static int u16(byte[] b, int o) { return ((b[o] & 255) << 8) | (b[o + 1] & 255); }

    boolean parseTemplate() {
        byte[] f = tpl;
        int p = 2;
        int tw = f[p + 1] & 255, thh = f[p + 2] & 255;
        p += 4;
        int nr = u16(f, p);
        p += 2 + 2 * nr;
        int no = u16(f, p);
        p += 2 + 3 * no;
        p += thh * ((tw - 1) / 32 + 1) * 4;
        int nb = f[p] & 255;
        p++;
        int mask = 0;
        for (int i = 0; i < nb; i++) {
            int k = f[p + 4 * i] & 255, g = f[p + 4 * i + 3] & 255;
            if (k >= 8 && k <= 14 && g < 3) mask |= 1 << g;
        }
        p += 4 * nb;
        ng = 0;
        for (int g = 0; g < 3; g++) if ((mask & (1 << g)) != 0) ng = g + 1;
        if (ng == 0) return false;
        for (int i = 0; i < 12; i++) { int c = f[p++] & 255; p += 4 * c; }          // hC (6) + hD (3) + hE (3)
        int ws = p;
        for (int i = 0; i < 3; i++) { int fv = f[p] & 255, c = f[p + 1] & 255; p += 2 + c + fv + 1; }
        wavesRaw = new byte[p - ws];
        System.arraycopy(f, ws, wavesRaw, 0, wavesRaw.length);
        for (int i = 0; i < 3; i++) { int c = f[p++] & 255; p += 2 * c; }            // iJ
        for (int i = 0; i < 3; i++) { int c = f[p++] & 255; p += 4 * c; }            // hH
        int ne = f[p++] & 255;
        script = new int[ne][6];
        nSpawn = 0;
        for (int i = 0; i < ne; i++) {
            for (int k = 0; k < 6; k++) script[i][k] = f[p + 6 * i + k] & 255;
            if (script[i][0] == 27 && script[i][5] >= 3) nSpawn++;
        }
        p += 6 * ne;
        tailRaw = new byte[f.length - p];
        System.arraycopy(f, p, tailRaw, 0, tailRaw.length);
        return nSpawn > 0;
    }

    // ------------------------------------------------------------------ geometry helpers
    boolean in(int x, int y) { return x >= 0 && y >= 0 && x < w && y < h; }

    void mark(boolean[] g, int x, int y, int rw_, int rh_, int margin) {
        for (int yy = y - margin; yy < y + rh_ + margin; yy++)
            for (int xx = x - margin; xx < x + rw_ + margin; xx++)
                if (in(xx, yy)) g[yy * w + xx] = true;
    }

    static int rectDist2(int ax, int ay, int aw, int ah, int bx, int by_, int bw, int bh) {
        int dx = Math.max(0, Math.max(ax - (bx + bw - 1), bx - (ax + aw - 1)));
        int dy = Math.max(0, Math.max(ay - (by_ + bh - 1), by_ - (ay + ah - 1)));
        return dx * dx + dy * dy;
    }

    // ------------------------------------------------------------------ layout
    static final int[][] ANCH = {{0, 0}, {1, 0}, {2, 0}, {0, 1}, {2, 1}, {0, 2}, {1, 2}, {2, 2}};

    int rectX(int fx, int rw_) {
        int span = w - 2 - rw_;
        int x = 1 + fx * span / 2;
        if (fx == 0) x += rnd(4);
        else if (fx == 2) x -= rnd(4);
        else x += rr(-span / 6, span / 6);
        return clamp(x, 1, w - 1 - rw_);
    }

    int rectY(int fy, int rh_) {
        int span = h - 2 - rh_;
        int y = 1 + fy * span / 2;
        if (fy == 0) y += rnd(4);
        else if (fy == 2) y -= rnd(4);
        else y += rr(-span / 6, span / 6);
        return clamp(y, 1, h - 1 - rh_);
    }

    boolean layout() {
        int total = clamp(area() / 110, 12, 46);
        // size of the base rectangles
        rw[0] = Math.min(12, w - 4);
        rh[0] = Math.min(10, h - 4);
        for (int g = 0; g < ng; g++) {
            int n = total / ng + (g < total % ng ? 1 : 0);
            int s = isqrt(n * 17 + 30) + 1;
            rw[g + 1] = Math.min(clamp(s + 2, 12, 30), w - 4);
            rh[g + 1] = Math.min(clamp(s, 10, 26), h - 4);
        }
        // player anchor: corners more often than edge middles
        int pa;
        if (rnd(100) < 65) {
            int[] cor = {0, 2, 5, 7};
            pa = cor[rnd(4)];
        } else {
            int[] mid = {1, 3, 4, 6};
            pa = mid[rnd(4)];
        }
        rx0[0] = rectX(ANCH[pa][0], rw[0]);
        ry0[0] = rectY(ANCH[pa][1], rh[0]);
        pcx = rx0[0] + rw[0] / 2;
        pcy = ry0[0] + rh[0] / 2;
        boolean[] used = new boolean[8];
        used[pa] = true;
        int need = Math.max(0, accept - 4);
        for (int g = 1; g <= ng; g++) {
            int best = -1, bestScore = -1, bx0 = 0, by0 = 0;
            for (int c = 0; c < 8; c++) {
                if (used[c]) continue;
                int x0 = rectX(ANCH[c][0], rw[g]), y0 = rectY(ANCH[c][1], rh[g]);
                int d2 = rectDist2(x0, y0, rw[g], rh[g], rx0[0], ry0[0], rw[0], rh[0]);
                if (d2 < need * need) continue;
                boolean ok = true;
                for (int o = 1; o < g; o++)
                    if (rectDist2(x0, y0, rw[g], rh[g], rx0[o], ry0[o], rw[o], rh[o]) < 9) ok = false;
                if (!ok) continue;
                int score = isqrt(d2) * 3 + rnd(14);
                if (score > bestScore) { bestScore = score; best = c; bx0 = x0; by0 = y0; }
            }
            if (best < 0) return false;
            used[best] = true;
            rx0[g] = bx0;
            ry0[g] = by0;
        }
        return true;
    }

    int area() { return w * h; }

    // ------------------------------------------------------------------ buildings
    boolean canPlace(int kind, int x, int y, int gx0, int gy0, int gw, int gh) {
        int fw = BW[kind], fh = BH[kind];
        if (x < gx0 || y < gy0 || x + fw > gx0 + gw || y + fh > gy0 + gh) return false;
        for (int yy = y - 1; yy < y + fh + 1; yy++)
            for (int xx = x - 1; xx < x + fw + 1; xx++)
                if (in(xx, yy) && occ[yy * w + xx]) return false;
        return true;
    }

    void addBuilding(int kind, int x, int y, int group) {
        if (bN >= bk.length) return;
        bk[bN] = kind; bx[bN] = x; by[bN] = y; bg[bN] = group;
        bN++;
        mark(occ, x, y, BW[kind], BH[kind], 0);
    }

    /** True when building i belongs to the enemy: a red type (8..14) without the owner flag, or a player type (0..7) with it (group byte bit 7). */
    boolean isEnemy(int i) { return (bk[i] >= 8) == (bg[i] < 128); }

    /** Side-classification type of building i: always >= 8 for the enemy, < 8 for the player (a flipped building counts as the other side). */
    int sk(int i) {
        int t = bk[i];
        if (t >= 8 && t <= 14 && bg[i] >= 128) return t - 8;
        if (t < 8 && bg[i] >= 128) return t + 8;
        return t;
    }

    /** Enemy kind class 8..14 of building i, used for zones: a flipped player type is mapped to its red counterpart (Missile Turret -> 13, Spy Satellite -> 12: not a gun emplacement). */
    int ek(int i) {
        int t = bk[i];
        if (t >= 8) return t;
        if (t == 7) return 13;
        if (t == 6) return 12;
        return t + 8;
    }

    /** Gun emplacement of an enemy group (red Bunker / Tower, flipped Battle Bunker / Missile Turret). */
    boolean isDefence(int i) {
        if (bk[i] >= 8) return bk[i] == 13 || bk[i] == 14;
        return bk[i] == 5 || bk[i] == 7;
    }

    /** Places the purple (player-owned) Headquarters (kind 8, owner flag 0x80) as close to the Command Center as possible. */
    boolean placeHQ() {
        int ci = -1;
        for (int i = 0; i < bN; i++) {
            if (bk[i] == 0 && bg[i] < 128) { ci = i; break; }
        }
        if (ci < 0) return false;
        int cx2 = bx[ci] * 2 + BW[0];     // doubled centre of the Command Center
        int cy2 = by[ci] * 2 + BH[0];
        int hw = BW[8], hh = BH[8];
        int rx = rx0[0], ry = ry0[0], rwid = rw[0], rhei = rh[0];
        int bestX = -1, bestY = -1, best = Integer.MAX_VALUE;
        for (int y = ry; y <= ry + rhei - hh; y++) {
            for (int x = rx; x <= rx + rwid - hw; x++) {
                if (!canPlace(8, x, y, rx, ry, rwid, rhei)) continue;
                int dx = x * 2 + hw - cx2;
                int dy = y * 2 + hh - cy2;
                int score = (dx * dx + dy * dy) * 4 + rnd(24);
                if (score < best) { best = score; bestX = x; bestY = y; }
            }
        }
        if (bestX < 0) return false;
        addBuilding(8, bestX, bestY, 128);
        return true;
    }

    /** Tries to place one building of {@code kind} in the rectangle; mode 0 random, 1 near centre, 2 toward (tx,ty), 3 away. */
    boolean placeOne(int kind, int group, int rect, int mode, int tx, int ty) {
        int gx0 = rx0[rect], gy0 = ry0[rect], gw = rw[rect], gh = rh[rect];
        int tries = mode == 0 ? 60 : 14;
        int bestX = -1, bestY = -1, bestS = Integer.MAX_VALUE;
        int found = 0;
        for (int t = 0; t < 140 && found < (mode == 0 ? 1 : 8); t++) {
            int x, y;
            if (mode == 1) {
                x = gx0 + gw / 2 - BW[kind] / 2 + rr(-gw / 4, gw / 4);
                y = gy0 + gh / 2 - BH[kind] / 2 + rr(-gh / 4, gh / 4);
            } else {
                x = gx0 + rnd(Math.max(1, gw - BW[kind] + 1));
                y = gy0 + rnd(Math.max(1, gh - BH[kind] + 1));
            }
            if (!canPlace(kind, x, y, gx0, gy0, gw, gh)) continue;
            int s;
            if (mode == 2 || mode == 3) {
                int dx = x + BW[kind] / 2 - tx, dy = y + BH[kind] / 2 - ty;
                s = dx * dx + dy * dy;
                if (mode == 3) s = -s;
            } else s = 0;
            found++;
            if (s < bestS) { bestS = s; bestX = x; bestY = y; }
        }
        if (bestX < 0) return false;
        addBuilding(kind, bestX, bestY, group);
        return true;
    }

    /** Adds the power a placed building makes / uses to pw = {made, used}. A Power Plant (9) and a flipped Generator (1) make power. */
    static void tally(int[] pw, int kind, boolean flip) {
        if (kind == 9 || (flip && kind == 1)) pw[0] += POWER_PER_PLANT;
        pw[1] += POWER_USE[kind];
    }

    /**
     * A building of the mix is only allowed when the base keeps enough power. Only used with ENEMY_PLAYER_TYPES: with the option off
     * nothing is limited (as in the original generator). Plants and Generators are always allowed.
     */
    static boolean powerOk(int[] pw, int kind) {
        if (!ENEMY_PLAYER_TYPES || POWER_USE[kind] == 0) return true;
        return pw[1] + POWER_USE[kind] <= pw[0];
    }

    boolean placeBuildings() {
        // player: headquarters + generator(s) (+ infantry centre)
        if (!placeOne(0, 0, 0, 1, 0, 0)) return false;
        if (!placeHQ()) return false;   // purple Headquarters next to the Command Center
        if (!placeOne(1, 0, 0, 0, 0, 0)) return false;
        if (rnd(100) < 50) placeOne(1, 0, 0, 0, 0, 0);
        if (rnd(100) < 40) placeOne(2, 0, 0, 0, 0, 0);
        int total = clamp(area() / 110, 12, 46);
        for (int g = 0; g < ng; g++) {
            int rect = g + 1;
            int n = total / ng + (g < total % ng ? 1 : 0);
            int ecx = rx0[rect] + rw[rect] / 2, ecy = ry0[rect] + rh[rect] / 2;
            int[] have = new int[15];
            int[] pw = new int[2];            // {listrik dibuat, listrik dipakai} oleh basis ini
            int[][] mix = enemyMix();
            int placed = 0;
            // headquarters first, as far from the player as the rectangle allows
            if (!placeOne(8, g, rect, 3, pcx, pcy)) return false;
            have[8]++;
            placed++;
            int[] must = {10, 11, 9, 9, 14, 13};
            for (int i = 0; i < must.length && placed < n; i++) {
                int k = must[i];
                boolean ok = (k == 13 || k == 14) ? placeOne(k, g, rect, 2, pcx, pcy) : placeOne(k, g, rect, 0, 0, 0);
                if (ok) { have[k]++; placed++; tally(pw, k, false); }
            }
            int guard = 0;
            while (placed < n && guard++ < 300) {
                int sum = 0;
                for (int i = 0; i < mix.length; i++) {
                    int[] e = mix[i];
                    if (e[2] > 0 && have[e[0]] >= e[2]) continue;
                    if (!powerOk(pw, e[0])) continue;
                    sum += e[1];
                }
                int pick = rnd(sum), kind = 9;
                for (int i = 0; i < mix.length; i++) {
                    int[] e = mix[i];
                    if (e[2] > 0 && have[e[0]] >= e[2]) continue;
                    if (!powerOk(pw, e[0])) continue;
                    if (pick < e[1]) { kind = e[0]; break; }
                    pick -= e[1];
                }
                boolean flip = kind < 8;
                boolean def = flip ? (kind == 5 || kind == 7) : (kind == 13 || kind == 14);
                int grp = flip ? g + 128 : g;
                boolean ok = def ? placeOne(kind, grp, rect, 2, pcx, pcy) : placeOne(kind, grp, rect, 0, 0, 0);
                if (ok) { have[kind]++; placed++; tally(pw, kind, flip); } else if (guard > 120) break;
            }
            if (placed < Math.max(8, n * 7 / 10)) return false;
        }
        return true;
    }

    boolean placeSpawns() {
        int hq = 0;
        for (int i = 0; i < bN; i++) if (bk[i] == 0 && bg[i] < 128) hq = i;
        int cx = bx[hq] + BW[0] / 2, cy = by[hq] + BH[0] / 2;
        int got = 0;
        for (int t = 0; t < 400 && got < nSpawn; t++) {
            int x = cx + rr(-8, 8), y = cy + rr(-8, 8);
            int d2 = (x - cx) * (x - cx) + (y - cy) * (y - cy);
            if (d2 < 16 || d2 > 64) continue;
            if (x < rx0[0] || y < ry0[0] || x >= rx0[0] + rw[0] || y >= ry0[0] + rh[0]) continue;
            boolean ok = true;
            for (int yy = y - 1; yy <= y + 1 && ok; yy++)
                for (int xx = x - 1; xx <= x + 1; xx++)
                    if (!in(xx, yy) || occ[yy * w + xx]) { ok = false; break; }
            for (int k = 0; k < got && ok; k++)
                if (Math.abs(spx[k] - x) + Math.abs(spy[k] - y) < 3) ok = false;
            if (!ok) continue;
            spx[got] = x; spy[got] = y; got++;
        }
        if (got < nSpawn) return false;
        return true;
    }

    /** Checks the distance between everything of the player and everything of the enemy (stage 1: buildings+spawns). */
    boolean sidesApart(int stage) {
        int lim = accept * accept;
        for (int i = 0; i < bN; i++) {
            if (sk(i) >= 8) continue;
            for (int j = 0; j < bN; j++) {
                if (sk(j) < 8) continue;
                if (rectDist2(bx[i], by[i], BW[bk[i]], BH[bk[i]], bx[j], by[j], BW[bk[j]], BH[bk[j]]) < lim) return false;
            }
        }
        for (int s = 0; s < nSpawn; s++) {
            for (int j = 0; j < bN; j++) {
                if (sk(j) < 8) continue;
                if (rectDist2(spx[s], spy[s], 1, 1, bx[j], by[j], BW[bk[j]], BH[bk[j]]) < lim) return false;
            }
            if (stage == 1) {
                for (int g = 0; g < ng; g++)
                    for (int k = 0; k < rallyN[g]; k++) {
                        int dx = rallyX[g * 4 + k] - spx[s], dy = rallyY[g * 4 + k] - spy[s];
                        if (dx * dx + dy * dy < lim) return false;
                    }
            }
        }
        if (stage == 1) {
            for (int i = 0; i < bN; i++) {
                if (sk(i) >= 8) continue;
                for (int g = 0; g < ng; g++)
                    for (int k = 0; k < rallyN[g]; k++) {
                        if (rectDist2(bx[i], by[i], BW[bk[i]], BH[bk[i]], rallyX[g * 4 + k], rallyY[g * 4 + k], 1, 1) < lim)
                            return false;
                    }
            }
        }
        return true;
    }

    // ------------------------------------------------------------------ roads
    void line(boolean[] g, int x0, int y0, int x1, int y1) {
        int dx = Math.abs(x1 - x0), dy = Math.abs(y1 - y0);
        int sx = x0 < x1 ? 1 : -1, sy = y0 < y1 ? 1 : -1;
        int err = dx - dy;
        int guard = 0;
        while (guard++ < 1000) {
            if (in(x0, y0)) g[y0 * w + x0] = true;
            if (x0 == x1 && y0 == y1) break;
            int e2 = 2 * err;
            if (e2 > -dy) { err -= dy; x0 += sx; }
            if (e2 < dx) { err += dx; y0 += sy; }
        }
    }

    void makeRoads() {
        int sx = pcx, sy = pcy;
        for (int g = 0; g < ng; g++) {
            int rect = g + 1;
            int tx = rx0[rect] + rw[rect] / 2, ty = ry0[rect] + rh[rect] / 2;
            int dx = tx - sx, dy = ty - sy;
            int len = isqrt(dx * dx + dy * dy) + 1;
            // perpendicular direction (scaled by len)
            int px = -dy, py = dx;
            int off = rr(-len / 4, len / 4);
            int off1 = rr(-len / 6, len / 6), off2 = rr(-len / 6, len / 6);
            int[] wx = new int[5], wy = new int[5];
            wx[0] = sx; wy[0] = sy;
            wx[4] = tx; wy[4] = ty;
            int[] fr = {25, 50, 75};
            int[] of = {off1, off, off2};
            for (int i = 0; i < 3; i++) {
                wx[i + 1] = sx + dx * fr[i] / 100 + px * of[i] / len;
                wy[i + 1] = sy + dy * fr[i] / 100 + py * of[i] / len;
                wx[i + 1] = clamp(wx[i + 1], 3, w - 4);
                wy[i + 1] = clamp(wy[i + 1], 3, h - 4);
            }
            for (int i = 0; i < 4; i++) line(road, wx[i], wy[i], wx[i + 1], wy[i + 1]);
        }
        // widen to 3 cells
        boolean[] wide = new boolean[w * h];
        for (int i = 0; i < w * h; i++) if (road[i]) mark(wide, i % w, i / w, 1, 1, 1);
        road = wide;
    }

    // ------------------------------------------------------------------ noise
    int[] noise(int gw, int gh, int scaleQ) {
        int[] out = new int[gw * gh];
        int amp = 100;
        for (int oct = 0; oct < 3; oct++) {
            int s = scaleQ >> oct;
            if (s < 24) s = 24;
            int lw = (gw * 16) / s + 4, lh = (gh * 16) / s + 4;
            int[] lat = new int[lw * lh];
            for (int i = 0; i < lat.length; i++) lat[i] = rnd(256);
            int ox = rnd(256), oy = rnd(256);
            for (int y = 0; y < gh; y++) {
                int fy = (y * 16 * 256) / s + oy;
                int iy = fy >> 8, ty = fy & 255;
                ty = (ty * ty * (768 - 2 * ty)) >> 16;
                for (int x = 0; x < gw; x++) {
                    int fx = (x * 16 * 256) / s + ox;
                    int ix = fx >> 8, tx = fx & 255;
                    tx = (tx * tx * (768 - 2 * tx)) >> 16;
                    int o = iy * lw + ix;
                    int top = lat[o] * (256 - tx) + lat[o + 1] * tx;
                    int bot = lat[o + lw] * (256 - tx) + lat[o + lw + 1] * tx;
                    int v = (top * (256 - ty) + bot * ty) >> 16;
                    out[y * gw + x] += amp * v;
                }
            }
            amp = amp * 45 / 100;
        }
        return out;
    }

    int threshold(int[] v, boolean[] sel, int pct) {
        int[] hist = new int[4096];
        int n = 0;
        for (int i = 0; i < v.length; i++) {
            if (sel != null && !sel[i]) continue;
            int b = v[i] >> 4;
            if (b > 4095) b = 4095;
            hist[b]++;
            n++;
        }
        int take = n * clamp(pct, 0, 100) / 100;
        if (take <= 0) return Integer.MAX_VALUE;
        int acc = 0;
        for (int b = 4095; b >= 0; b--) {
            acc += hist[b];
            if (acc >= take) return (b << 4) - 1;
        }
        return -1;
    }

    // ------------------------------------------------------------------ terrain
    void setCorners(int cell, int level, boolean overwrite) {
        int x = cell % w, y = cell / w;
        int a0 = y * vw + x, a1 = a0 + 1, a2 = a0 + vw, a3 = a2 + 1;
        if (overwrite || lv[a0] < level) lv[a0] = level;
        if (overwrite || lv[a1] < level) lv[a1] = level;
        if (overwrite || lv[a2] < level) lv[a2] = level;
        if (overwrite || lv[a3] < level) lv[a3] = level;
    }

    void forceLand(int cell) {
        for (int dy = -1; dy <= 1; dy++)
            for (int dx = -1; dx <= 1; dx++) {
                int x = cell % w + dx, y = cell / w + dy;
                if (in(x, y)) setCorners(y * w + x, DARK, false);
            }
    }

    boolean hasWater(int cell) {
        int x = cell % w, y = cell / w;
        return lv[y * vw + x] == WATER || lv[y * vw + x + 1] == WATER || lv[(y + 1) * vw + x] == WATER
                || lv[(y + 1) * vw + x + 1] == WATER;
    }

    void smooth() {
        boolean changed = true;
        int guard = 0;
        while (changed && guard++ < 200) {
            changed = false;
            for (int y = 0; y < vh; y++) {
                for (int x = 0; x < vw; x++) {
                    int min = 3;
                    for (int yy = Math.max(0, y - 1); yy <= Math.min(vh - 1, y + 1); yy++)
                        for (int xx = Math.max(0, x - 1); xx <= Math.min(vw - 1, x + 1); xx++)
                            if (lv[yy * vw + xx] < min) min = lv[yy * vw + xx];
                    if (lv[y * vw + x] > min + 1) { lv[y * vw + x] = min + 1; changed = true; }
                }
            }
            if (changed) continue;
            for (int y = 0; y < vh - 1; y++) {
                for (int x = 0; x < vw - 1; x++) {
                    int tl = y * vw + x, tr = tl + 1, bl = tl + vw, br = bl + 1;
                    if (lv[tl] != lv[br] || lv[tr] != lv[bl] || lv[tl] == lv[tr]) continue;
                    int lo = Math.min(lv[tl], lv[tr]);
                    if (lo == WATER) { lv[tl] = DARK; lv[tr] = DARK; lv[bl] = DARK; lv[br] = DARK; }
                    else { lv[tl] = lo; lv[tr] = lo; lv[bl] = lo; lv[br] = lo; }
                    changed = true;
                }
            }
        }
    }

    int pick(int[] a) { return a[rnd(a.length)]; }

    void terrain() {
        lv = new int[vw * vh];
        int[] nd = noise(vw, vh, 7 * 16), ns = noise(vw, vh, 8 * 16), nw = noise(vw, vh, 13 * 16);
        int td = threshold(nd, null, 35), tsh = threshold(ns, null, dirtPct), tw = threshold(nw, null, waterPct);
        for (int i = 0; i < lv.length; i++) {
            lv[i] = LIGHT;
            if (nd[i] > td) lv[i] = DARK;
            else if (ns[i] > tsh) lv[i] = SOIL;
            if (nw[i] > tw) lv[i] = WATER;
        }
        boolean[] flat = new boolean[w * h], dry = new boolean[w * h];
        for (int i = 0; i < bN; i++) mark(flat, bx[i], by[i], BW[bk[i]], BH[bk[i]], 2);
        for (int i = 0; i < nSpawn; i++) mark(flat, spx[i], spy[i], 1, 1, 3);
        for (int r = 0; r <= ng; r++) mark(dry, rx0[r], ry0[r], rw[r], rh[r], 1);
        for (int i = 0; i < w * h; i++) if (road[i]) dry[i] = true;
        for (int i = 0; i < w * h; i++) if (flat[i]) setCorners(i, LIGHT, true);
        for (int i = 0; i < w * h; i++) if (flat[i] || dry[i]) forceLand(i);
        smooth();
        paintTiles();
    }

    void paintTiles() {
        int[] kind = new int[vw * vh];
        for (int i = 0; i < kind.length; i++) kind[i] = -1;
        int[] q = new int[vw * vh];
        for (int s = 0; s < lv.length; s++) {
            if (lv[s] != SOIL || kind[s] >= 0) continue;
            int k = rnd(th.soil.length);
            int head = 0, tail = 0;
            q[tail++] = s;
            kind[s] = k;
            while (head < tail) {
                int i = q[head++];
                for (int dy = -1; dy <= 1; dy++)
                    for (int dx = -1; dx <= 1; dx++) {
                        int x = i % vw + dx, y = i / vw + dy;
                        if (x < 0 || y < 0 || x >= vw || y >= vh) continue;
                        int j = y * vw + x;
                        if (lv[j] == SOIL && kind[j] < 0) { kind[j] = k; q[tail++] = j; }
                    }
            }
        }
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int tl = y * vw + x;
                int c0 = tl, c1 = tl + 1, c2 = tl + vw, c3 = tl + vw + 1;
                int[] c = {c0, c1, c2, c3};
                int lo = 3, hi = 0, soil = 0;
                for (int i = 0; i < 4; i++) {
                    if (lv[c[i]] < lo) lo = lv[c[i]];
                    if (lv[c[i]] > hi) hi = lv[c[i]];
                    if (lv[c[i]] == SOIL) soil = kind[c[i]];
                }
                int id;
                if (lo == hi) {
                    id = pick(lo == WATER ? th.water : lo == DARK ? th.dark : lo == LIGHT ? th.light : th.soil[soil]);
                } else {
                    int other = lo == WATER ? WATER : lo == DARK ? DARK : SOIL;
                    int mask = 0;
                    for (int i = 0; i < 4; i++) if (lv[c[i]] == other) mask |= 1 << i;
                    int[][] table = lo == WATER ? th.coast : lo == DARK ? th.darkEdge : th.soilEdge[soil];
                    int[] opt = table[mask];
                    id = opt != null ? pick(opt) : pick(th.dark);
                }
                tiles[y * w + x] = id;
            }
        }
    }

    // ------------------------------------------------------------------ objects
    int[] fpOf(int type) {
        int i = type * 2;
        if (i + 1 >= fp.length) return new int[]{1, 1};
        return new int[]{Math.max(1, fp[i]), Math.max(1, fp[i + 1])};
    }

    void addObject(int type, int x, int y) {
        if (objN >= objT.length) {
            int n = objT.length * 2;
            int[] t = new int[n], xs = new int[n], ys = new int[n];
            System.arraycopy(objT, 0, t, 0, objN);
            System.arraycopy(objX, 0, xs, 0, objN);
            System.arraycopy(objY, 0, ys, 0, objN);
            objT = t; objX = xs; objY = ys;
        }
        objT[objN] = type; objX[objN] = x; objY[objN] = y;
        objN++;
        int[] f = fpOf(type);
        for (int yy = y; yy < y + f[1]; yy++)
            for (int xx = x; xx < x + f[0]; xx++) if (in(xx, yy)) objCover[yy * w + xx] = true;
    }

    boolean tileBlocked(int i) { return th.blocked[tiles[i] & 255]; }

    boolean[] fill(boolean[] mask, boolean[] used, int[] types) {
        boolean[] done = new boolean[w * h];
        int[] fits = new int[types.length];
        for (int minArea = 6; minArea >= 1; minArea = minArea == 6 ? 4 : minArea == 4 ? 2 : minArea == 2 ? 1 : 0) {
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    if (!mask[y * w + x] || used[y * w + x]) continue;
                    int nf = 0;
                    for (int ti = 0; ti < types.length; ti++) {
                        int[] f = fpOf(types[ti]);
                        if (f[0] * f[1] < minArea || x + f[0] > w || y + f[1] > h) continue;
                        boolean ok = true;
                        for (int yy = y; ok && yy < y + f[1]; yy++)
                            for (int xx = x; ok && xx < x + f[0]; xx++)
                                ok = mask[yy * w + xx] && !used[yy * w + xx];
                        if (ok) fits[nf++] = types[ti];
                    }
                    if (nf == 0) continue;
                    int t = fits[rnd(nf)];
                    int[] f = fpOf(t);
                    addObject(t, x, y);
                    mark(used, x, y, f[0], f[1], 0);
                    mark(done, x, y, f[0], f[1], 0);
                }
            }
        }
        return done;
    }

    void ground(boolean[] covered, int[] ids) {
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                boolean inner = true;
                for (int dy = -1; inner && dy <= 1; dy++)
                    for (int dx = -1; inner && dx <= 1; dx++)
                        inner = !in(x + dx, y + dy) || covered[(y + dy) * w + x + dx];
                if (inner) tiles[y * w + x] = pick(ids);
            }
        }
    }

    void objects() {
        boolean[] keep = new boolean[w * h];
        for (int r = 0; r <= ng; r++) mark(keep, rx0[r], ry0[r], rw[r], rh[r], 1);
        for (int i = 0; i < w * h; i++) if (road[i]) keep[i] = true;
        for (int i = 0; i < nSpawn; i++) mark(keep, spx[i], spy[i], 1, 1, 3);
        boolean[] free = new boolean[w * h];
        int[] nf = noise(w, h, 7 * 16), nr = noise(w, h, 9 * 16);
        for (int i = 0; i < w * h; i++) free[i] = !tileBlocked(i) && !keep[i];
        boolean[] rock = new boolean[w * h], wood = new boolean[w * h];
        int tr = threshold(nr, free, rockPct), tf = threshold(nf, free, forestPct);
        for (int i = 0; i < w * h; i++) {
            if (!free[i]) continue;
            if (nr[i] > tr) rock[i] = true;
            else if (nf[i] > tf) wood[i] = true;
        }
        boolean[] used = new boolean[w * h];
        boolean[] rockUsed = fill(rock, used, ROCKS);
        boolean[] woodUsed = fill(wood, used, TREES);
        for (int i = 0; i < w * h; i++) {
            if (free[i] && !used[i] && rnd(100) < 1 + forestPct / TREE_SCATTER_DIV) {
                addObject(pick(TREE1), i % w, i / w);
                used[i] = true;
            }
        }
        ground(rockUsed, th.rockFill);
        ground(woodUsed, th.forestFill);
    }

    // ------------------------------------------------------------------ walkability
    boolean[] blockedGrid(boolean withBuildings) {
        boolean[] b = new boolean[w * h];
        for (int i = 0; i < w * h; i++) b[i] = tileBlocked(i) || objCover[i];
        if (withBuildings) for (int i = 0; i < w * h; i++) if (occ[i]) b[i] = true;
        return b;
    }

    boolean pickRallies() {
        boolean[] blk = blockedGrid(true);
        for (int g = 0; g < ng; g++) {
            int rect = g + 1;
            int ecx = rx0[rect] + rw[rect] / 2, ecy = ry0[rect] + rh[rect] / 2;
            int dx = pcx - ecx, dy = pcy - ecy;
            int len = isqrt(dx * dx + dy * dy) + 1;
            int half = Math.max(rw[rect], rh[rect]) / 2;
            rallyN[g] = 0;
            int want = (rw[rect] * rh[rect] > 300) ? 2 : 1;
            for (int k = 0; k < want; k++) {
                int dist = Math.max(3, half - 3 - k * 3);
                int px = ecx + dx * dist / len + (k == 0 ? 0 : (-dy * 4 / len)), py = ecy + dy * dist / len + (k == 0 ? 0 : (dx * 4 / len));
                int fx = -1, fy = -1;
                for (int r = 0; r < 7 && fx < 0; r++)
                    for (int yy = py - r; yy <= py + r && fx < 0; yy++)
                        for (int xx = px - r; xx <= px + r; xx++) {
                            if (!in(xx, yy) || blk[yy * w + xx]) continue;
                            if (xx < rx0[rect] || yy < ry0[rect] || xx >= rx0[rect] + rw[rect] || yy >= ry0[rect] + rh[rect]) continue;
                            fx = xx; fy = yy; break;
                        }
                if (fx < 0) continue;
                rallyX[g * 4 + rallyN[g]] = fx;
                rallyY[g * 4 + rallyN[g]] = fy;
                rallyN[g]++;
            }
            if (rallyN[g] == 0) return false;
        }
        return true;
    }

    /** All player and enemy buildings can be reached on foot from the player's first unit spawn. */
    boolean connected() {
        boolean[] blk = blockedGrid(true);
        boolean[] seen = new boolean[w * h];
        int[] q = new int[w * h];
        int head = 0, tail = 0;
        int s = spy[0] * w + spx[0];
        if (blk[s]) return false;
        q[tail++] = s;
        seen[s] = true;
        while (head < tail) {
            int i = q[head++];
            int x = i % w, y = i / w;
            if (x > 0 && !seen[i - 1] && !blk[i - 1]) { seen[i - 1] = true; q[tail++] = i - 1; }
            if (x < w - 1 && !seen[i + 1] && !blk[i + 1]) { seen[i + 1] = true; q[tail++] = i + 1; }
            if (y > 0 && !seen[i - w] && !blk[i - w]) { seen[i - w] = true; q[tail++] = i - w; }
            if (y < h - 1 && !seen[i + w] && !blk[i + w]) { seen[i + w] = true; q[tail++] = i + w; }
        }
        int enemies = 0, reached = 0;
        for (int i = 0; i < bN; i++) {
            boolean ok = false;
            int fw = BW[bk[i]], fh = BH[bk[i]];
            for (int yy = by[i] - 1; yy <= by[i] + fh && !ok; yy++)
                for (int xx = bx[i] - 1; xx <= bx[i] + fw; xx++)
                    if (in(xx, yy) && seen[yy * w + xx]) { ok = true; break; }
            if (sk(i) >= 8) { enemies++; if (ok) reached++; }
            else if (!ok) return false;
        }
        for (int g = 0; g < ng; g++)
            for (int k = 0; k < rallyN[g]; k++)
                if (!seen[rallyY[g * 4 + k] * w + rallyX[g * 4 + k]]) return false;
        return reached * 100 >= enemies * 92;
    }

    // ------------------------------------------------------------------ zones
    void bbox(int group, int kindFrom, int kindTo, int[] out) {
        int x0 = 9999, y0 = 9999, x1 = -1, y1 = -1;
        for (int i = 0; i < bN; i++) {
            if (!isEnemy(i) || (bg[i] & 127) != group || ek(i) < kindFrom || ek(i) > kindTo) continue;
            x0 = Math.min(x0, bx[i]); y0 = Math.min(y0, by[i]);
            x1 = Math.max(x1, bx[i] + BW[bk[i]]); y1 = Math.max(y1, by[i] + BH[bk[i]]);
        }
        out[0] = x0; out[1] = y0; out[2] = x1 - x0; out[3] = y1 - y0;
        if (x1 < 0) { out[0] = 0; out[1] = 0; out[2] = 0; out[3] = 0; }
    }

    void wr(DataOutputStream d, int x, int y, int ww, int hh) throws java.io.IOException {
        x = clamp(x, 0, w - 1);
        y = clamp(y, 0, h - 1);
        ww = clamp(ww, 1, w - x);
        hh = clamp(hh, 1, h - y);
        d.writeByte(x); d.writeByte(y); d.writeByte(ww); d.writeByte(hh);
    }

    byte[] restBytes() throws java.io.IOException {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        DataOutputStream d = new DataOutputStream(bo);
        int[] bb = new int[4];
        // hC: base zone per group, then defence zones per group
        for (int g = 0; g < 3; g++) {
            if (g < ng) {
                bbox(g, 8, 12, bb);
                if (bb[2] == 0) bbox(g, 8, 14, bb);
                d.writeByte(1);
                wr(d, bb[0], bb[1], bb[2], bb[3]);
            } else d.writeByte(0);
        }
        for (int g = 0; g < 3; g++) {
            if (g >= ng) { d.writeByte(0); continue; }
            int n = 0;
            int[] ix = new int[64];
            for (int i = 0; i < bN; i++) if (isEnemy(i) && (bg[i] & 127) == g && isDefence(i)) ix[n++] = i;
            if (n == 0) { d.writeByte(0); continue; }
            if (n < 3) {
                int x0 = 999, y0 = 999, x1 = -1, y1 = -1;
                for (int i = 0; i < n; i++) {
                    x0 = Math.min(x0, bx[ix[i]]); y0 = Math.min(y0, by[ix[i]]);
                    x1 = Math.max(x1, bx[ix[i]] + BW[bk[ix[i]]]); y1 = Math.max(y1, by[ix[i]] + BH[bk[ix[i]]]);
                }
                d.writeByte(1);
                wr(d, x0, y0, x1 - x0, y1 - y0);
            } else {
                int rect = g + 1;
                boolean byX = rw[rect] >= rh[rect];
                int mid = byX ? rx0[rect] + rw[rect] / 2 : ry0[rect] + rh[rect] / 2;
                d.writeByte(2);
                for (int half = 0; half < 2; half++) {
                    int x0 = 999, y0 = 999, x1 = -1, y1 = -1, c = 0;
                    for (int i = 0; i < n; i++) {
                        int b = ix[i];
                        int v = byX ? bx[b] : by[b];
                        if ((v < mid ? 0 : 1) != half) continue;
                        c++;
                        x0 = Math.min(x0, bx[b]); y0 = Math.min(y0, by[b]);
                        x1 = Math.max(x1, bx[b] + BW[bk[b]]); y1 = Math.max(y1, by[b] + BH[bk[b]]);
                    }
                    if (c == 0) { x0 = bx[ix[0]]; y0 = by[ix[0]]; x1 = x0 + 2; y1 = y0 + 2; }
                    wr(d, x0, y0, x1 - x0, y1 - y0);
                }
            }
        }
        // hD: staging area in front of each base (towards the player)
        for (int g = 0; g < 3; g++) {
            if (g >= ng) { d.writeByte(0); continue; }
            int rect = g + 1;
            int ecx = rx0[rect] + rw[rect] / 2, ecy = ry0[rect] + rh[rect] / 2;
            int dx = pcx - ecx, dy = pcy - ecy;
            int len = isqrt(dx * dx + dy * dy) + 1;
            int dist = Math.max(rw[rect], rh[rect]) / 2 + 5;
            int cx = ecx + dx * dist / len, cy = ecy + dy * dist / len;
            int zw = Math.max(8, w / 6), zh = Math.max(8, h / 6);
            d.writeByte(1);
            wr(d, clamp(cx - zw / 2, 0, w - zw), clamp(cy - zh / 2, 0, h - zh), zw, zh);
        }
        // hE: wall zones, none
        d.writeByte(0); d.writeByte(0); d.writeByte(0);
        // attack waves, as in the template
        d.write(wavesRaw, 0, wavesRaw.length);
        // iJ: rally points (attack paths)
        for (int g = 0; g < 3; g++) {
            int n = g < ng ? rallyN[g] : 0;
            d.writeByte(n);
            for (int k = 0; k < n; k++) { d.writeByte(rallyX[g * 4 + k]); d.writeByte(rallyY[g * 4 + k]); }
        }
        // hH: territory of each base
        for (int g = 0; g < 3; g++) {
            if (g >= ng) { d.writeByte(0); continue; }
            bbox(g, 8, 14, bb);
            d.writeByte(1);
            wr(d, bb[0] - 2, bb[1] - 2, bb[2] + 4, bb[3] + 4);
        }
        // script: as the template, player unit spawns moved to the new start position
        d.writeByte(script.length);
        int si = 0;
        for (int i = 0; i < script.length; i++) {
            int[] e = script[i];
            int x = e[1], y = e[2];
            if (e[0] == 27 && e[5] >= 3) {
                x = spx[Math.min(si, nSpawn - 1)];
                y = spy[Math.min(si, nSpawn - 1)];
                si++;
            }
            d.writeByte(e[0]); d.writeByte(x); d.writeByte(y); d.writeByte(e[3]); d.writeByte(e[4]); d.writeByte(e[5]);
        }
        d.write(tailRaw, 0, tailRaw.length);
        d.flush();
        return bo.toByteArray();
    }

    // ------------------------------------------------------------------ encoding
    int normTile(int t) {
        int[] g = GROUPS[ts];
        for (int i = 0; i < 5; i++) if (t >= g[i] && t < g[i + 1]) return g[i];
        return t;
    }

    byte[] encode() {
        try {
            // sort objects row-major by anchor cell
            int[] at = new int[w * h];
            for (int i = 0; i < at.length; i++) at[i] = -1;
            for (int i = 0; i < objN; i++) at[objY[i] * w + objX[i]] = i;
            // fill tiles share one id per kind so that the runs stay long
            int forestId = th.forestFill[rnd(th.forestFill.length)], rockId = th.rockFill[rnd(th.rockFill.length)];
            boolean uniform = attempt >= 6;
            ByteArrayOutputStream body = new ByteArrayOutputStream();
            DataOutputStream d = new DataOutputStream(body);
            d.writeByte(255);
            d.writeByte(w);
            d.writeByte(h);
            d.writeByte(ts);
            ByteArrayOutputStream runs = new ByteArrayOutputStream();
            int nruns = 0;
            int[] tt = new int[w * h];
            for (int i = 0; i < tt.length; i++) {
                int t = tiles[i];
                if (uniform) {
                    for (int k = 0; k < th.forestFill.length; k++) if (t == th.forestFill[k]) t = forestId;
                    for (int k = 0; k < th.rockFill.length; k++) if (t == th.rockFill[k]) t = rockId;
                }
                tt[i] = normTile(t);
            }
            int used = tt.length;
            while (used > 0 && tt[used - 1] == 0) used--;
            for (int i = 0; i < used; ) {
                int t = tt[i], c = 1;
                while (i + c < used && tt[i + c] == t && c < 255) c++;
                runs.write(c);
                runs.write(t);
                nruns++;
                i += c;
            }
            d.writeShort(nruns);
            byte[] r = runs.toByteArray();
            d.write(r, 0, r.length);
            d.writeShort(objN);
            for (int i = 0; i < at.length; i++) {
                if (at[i] < 0) continue;
                d.writeByte(objT[at[i]]); d.writeByte(objX[at[i]]); d.writeByte(objY[at[i]]);
            }
            // walkability bits: 1 = blocked
            int words = (w - 1) / 32 + 1;
            for (int y = 0; y < h; y++) {
                for (int wi = 0; wi < words; wi++) {
                    int word = 0;
                    for (int x = wi * 32; x < wi * 32 + 32; x++) {
                        boolean b = x < w && (tileBlocked(y * w + x) || objCover[y * w + x]);
                        if (b) word |= 1 << (wi * 32 + 31 - x);
                    }
                    d.writeInt(word);
                }
            }
            d.writeByte(bN);
            for (int i = 0; i < bN; i++) {
                d.writeByte(bk[i]); d.writeByte(bx[i]); d.writeByte(by[i]); d.writeByte(bg[i]);
            }
            byte[] rest = restBytes();
            d.write(rest, 0, rest.length);
            d.flush();
            byte[] b = body.toByteArray();
            if (b.length > 19800) return null;
            byte[] out = new byte[b.length + 2];
            out[0] = (byte) (b.length >> 8);
            out[1] = (byte) b.length;
            System.arraycopy(b, 0, out, 2, b.length);
            return out;
        } catch (java.io.IOException e) {
            return null;
        }
    }
}
