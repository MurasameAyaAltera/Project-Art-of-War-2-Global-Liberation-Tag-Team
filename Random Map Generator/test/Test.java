import aowtool.*;
import crk.RGen;
import java.nio.file.*;
import java.util.*;

public class Test {
    public static void main(String[] a) throws Exception {
        String jar = a[0];
        int n = Integer.parseInt(a[1]);
        long base = a.length > 2 ? Long.parseLong(a[2]) : 1;
        byte[][] tpl = new byte[16][];
        for (int i = 1; i <= 15; i++) tpl[i] = Files.readAllBytes(Paths.get(jar, "map" + i));
        Passability pass = new Passability(Files.readAllBytes(Paths.get(jar, "d0")), Files.readAllBytes(Paths.get(jar, "ml")));
        int fallback = 0, bad = 0, maxLen = 0;
        long t0 = System.currentTimeMillis();
        Map<String, Integer> sizes = new TreeMap<String, Integer>();
        int minGapSeen = 999;
        for (int s = 0; s < n; s++) {
            long seed = base + s * 100003L;
            byte[] out = RGen.make(seed, tpl);
            AowMap m;
            try { m = AowMap.parse(out); } catch (RuntimeException e) { System.out.println("seed " + seed + " PARSE FAIL " + e); bad++; continue; }
            boolean stock = false;
            for (int i = 1; i <= 15; i++) if (Arrays.equals(out, tpl[i])) stock = true;
            if (stock) { fallback++; continue; }
            maxLen = Math.max(maxLen, out.length);
            sizes.merge(m.width + "x" + m.height, 1, Integer::sum);
            String err = check(m, pass);
            if (err != null) { System.out.println("seed " + seed + " " + m.width + "x" + m.height + ": " + err); bad++; }
            minGapSeen = Math.min(minGapSeen, gap(m));
        }
        System.out.println("n=" + n + " fallback=" + fallback + " bad=" + bad + " maxLen=" + maxLen + " minGap=" + minGapSeen
                + " ms/map=" + (System.currentTimeMillis() - t0) / Math.max(1, n));
        System.out.println(sizes);
        System.out.println("flipTotal=" + flipTotal + " of enemy " + enemyTotal + " types(0..7)=" + java.util.Arrays.toString(TYPES) + " groups=" + groupsSeen + " powerShort=" + powerShort + " prodWithoutOp20=" + prodNoEvent);
    }

    /** Enemy building = red kind (8..14) without the owner-flip bit, OR a player kind (0..7) WITH the owner-flip bit (enemy-owned player type).
     *  A flipped red building (purple HQ) belongs to the player. */
    static boolean enemy(int[] b) { return (b[0] >= 8) == ((b[3] & AowMap.OWNER_FLIP) == 0); }
    static final int[] USE = {0, 0, 2, 3, 2, 1, 1, 2, 0, 0, 2, 3, 2, 1, 1};
    static final int[] TYPES = new int[8];
    static int flipTotal = 0, enemyTotal = 0, powerShort = 0, groupsSeen = 0, lowCount = 0, bigCount = 0, prodNoEvent = 0;


    static int gap(AowMap m) {
        int best = 999;
        List<int[]> sp = m.spawns();
        for (int[] p : m.buildings) {
            if (enemy(p)) continue;
            int[] f = AowMap.footprint(p[0]);
            for (int[] e : m.buildings) {
                if (!enemy(e)) continue;
                int[] g = AowMap.footprint(e[0]);
                int dx = Math.max(0, Math.max(p[1] - (e[1] + g[0] - 1), e[1] - (p[1] + f[0] - 1)));
                int dy = Math.max(0, Math.max(p[2] - (e[2] + g[1] - 1), e[2] - (p[2] + f[1] - 1)));
                best = Math.min(best, (int) Math.sqrt(dx * dx + dy * dy));
            }
        }
        for (int[] s : sp) for (int[] e : m.buildings) {
            if (!enemy(e)) continue;
            int[] g = AowMap.footprint(e[0]);
            int dx = Math.max(0, Math.max(s[0] - (e[1] + g[0] - 1), e[1] - s[0]));
            int dy = Math.max(0, Math.max(s[1] - (e[2] + g[1] - 1), e[2] - s[1]));
            best = Math.min(best, (int) Math.sqrt(dx * dx + dy * dy));
        }
        List<List<int[]>> paths = MapScript.attackPaths(m.rest);
        for (List<int[]> pl : paths) for (int[] r : pl) for (int[] p : m.buildings) {
            if (enemy(p)) continue;
            int[] f = AowMap.footprint(p[0]);
            int dx = Math.max(0, Math.max(p[1] - r[0], r[0] - (p[1] + f[0] - 1)));
            int dy = Math.max(0, Math.max(p[2] - r[1], r[1] - (p[2] + f[1] - 1)));
            best = Math.min(best, (int) Math.sqrt(dx * dx + dy * dy));
        }
        return best;
    }

    static String check(AowMap m, Passability pass) {
        int w = m.width, h = m.height;
        if (w < 40 || h < 40 || w > 100 || h > 100) return "size";
        if (m.buildings.size() > 255) return "too many buildings";
        int pc = 0, ec = 0;
        int[] perG = new int[3];
        boolean[] occ = new boolean[w * h];
        for (int[] b : m.buildings) {
            int[] f = AowMap.footprint(b[0]);
            if (b[1] + f[0] > w || b[2] + f[1] > h) return "building out of map";
            if (!enemy(b)) pc++; else {
                ec++;
                int g = b[3] & 127;
                if (g > 2) return "group";
                perG[g]++;
                if (b[0] < 8) { if ((b[3] & 128) == 0) return "flip flag"; TYPES[b[0]]++; flipTotal++; }
            }
            for (int y = b[2]; y < b[2] + f[1]; y++) for (int x = b[1]; x < b[1] + f[0]; x++) {
                if (occ[y * w + x]) return "building overlap";
                occ[y * w + x] = true;
            }
        }
        if (pc > 50 || ec > 50) return "per-side limit";
        enemyTotal += ec;
        // power per enemy group: made (Power Plant 9, flipped Generator 1: 6 each) vs used
        for (int g = 0; g < 3; g++) {
            if (perG[g] == 0) continue;
            groupsSeen++;
            int made = 0, used = 0, prod = 0;
            for (int[] b : m.buildings) {
                if (!enemy(b) || (b[3] & 127) != g) continue;
                int k = b[0];
                if (k == 9 || (k == 1 && (b[3] & 128) != 0)) made += 6;
                used += USE[k];
                if (k == 2 || k == 3) prod++;
            }
            if (made == 0) return "group " + g + " has no power plant";
            if (used > made) powerShort++;
            boolean op20 = false;
            for (int[] e : MapScript.events(m.rest)) if (e[0] == 20 && (e[5] & 127) == g) op20 = true;
            if (prod > 0 && !op20) prodNoEvent++;
        }
        // objects in bounds, no overlap, bits match footprint rule
        boolean[] cov = new boolean[w * h];
        for (int[] o : m.objects) {
            int[] f = pass.footprint(m.tileset, o[0]);
            if (o[1] + f[0] > w || o[2] + f[1] > h) return "object out of map";
            for (int y = o[2]; y < o[2] + f[1]; y++) for (int x = o[1]; x < o[1] + f[0]; x++) {
                if (cov[y * w + x]) return "object overlap";
                cov[y * w + x] = true;
                if (occ[y * w + x]) return "object on building";
            }
        }
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            boolean want = cov[y * w + x] || pass.tileBlocked(m.tileset, m.get(x, y));
            if (m.isBlocked(x, y) != want) return "walk bit mismatch at " + x + "," + y;
        }
        // reachability from first spawn over walkable cells (4-neighbour)
        List<int[]> sp = m.spawns();
        if (sp.isEmpty()) return "no spawn";
        for (int[] s : sp) if (m.isBlocked(s[0], s[1]) || occ[s[1] * w + s[0]]) return "spawn blocked";
        boolean[] seen = new boolean[w * h];
        ArrayDeque<Integer> q = new ArrayDeque<Integer>();
        q.add(sp.get(0)[1] * w + sp.get(0)[0]); seen[sp.get(0)[1] * w + sp.get(0)[0]] = true;
        while (!q.isEmpty()) {
            int i = q.poll(); int x = i % w, y = i / w;
            int[][] d = {{1,0},{-1,0},{0,1},{0,-1}};
            for (int[] dd : d) {
                int nx = x + dd[0], ny = y + dd[1];
                if (nx < 0 || ny < 0 || nx >= w || ny >= h) continue;
                int j = ny * w + nx;
                if (seen[j] || m.isBlocked(nx, ny) || occ[j]) continue;
                seen[j] = true; q.add(j);
            }
        }
        int en = 0, ok = 0;
        for (int[] b : m.buildings) {
            int[] f = AowMap.footprint(b[0]);
            boolean r = false;
            for (int y = b[2] - 1; y <= b[2] + f[1]; y++) for (int x = b[1] - 1; x <= b[1] + f[0]; x++)
                if (x >= 0 && y >= 0 && x < w && y < h && seen[y * w + x]) r = true;
            if (enemy(b)) { en++; if (r) ok++; } else if (!r) return "player building unreachable";
        }
        if (ok * 100 < en * 90) return "enemy reach " + ok + "/" + en;
        // zones in bounds
        for (int[] z : MapScript.baseZones(m.rest)) if (z[1] + z[3] > w || z[2] + z[4] > h) return "zone out of map";
        for (List<int[]> pl : MapScript.attackPaths(m.rest)) for (int[] r : pl) if (m.isBlocked(r[0], r[1])) return "rally blocked";
        return null;
    }
}
