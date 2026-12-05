package crk;

import java.lang.reflect.*;
import java.net.*;
import java.util.*;
import aowtool.AowMap;
import javax.microedition.rms.RecordStore;

public class Stage3Test {
    static int fails;
    static void check(String name, boolean ok) { System.out.println((ok ? "LULUS " : "GAGAL ") + name); if (!ok) fails++; }
    static int[] set(int p, int w, int d, int f, int r, int b, int ra) { return new int[]{p, w, d, f, r, b, ra}; }
    static void menu(int[] s) { System.arraycopy(s, 0, RSet.v, 0, 7); }
    static byte[] store(String n) { return RecordStore.peek(n); }
    static void put(String n, byte[] b) throws Exception { try { RecordStore.deleteRecordStore(n); } catch (Exception e) {} RecordStore.openRecordStore(n, true).addRecord(b, 0, b.length); }
    static byte[] gen(long seed, int[] s, byte[][] tpl) { RSet.snap = s; return RPost.make(seed, tpl); }
    static byte[] newGame() { Maps.cur = 0; Maps.pre(0); return store("aow2100"); }
    static byte[] load() { Maps.cur = 0; Maps.loadMode(); Maps.pre(0); Maps.loadDone(); return store("aow2100"); }

    public static void main(String[] args) throws Exception {
        int[] def = set(1, -1, -1, -1, -1, -1, 1);
        byte[][] tpl = Maps.templates();
        // jar v4 asli di class loader terpisah
        ClassLoader old = new URLClassLoader(new URL[]{new java.io.File("build/midp").toURI().toURL(),
                new java.io.File(args[0]).toURI().toURL()}, ClassLoader.getPlatformClassLoader());
        Method om = old.loadClass("crk.RPost").getMethod("make", long.class, byte[][].class);
        int N = 300, same = 0, fb = 0;
        long[] seeds = new long[N];
        Random sr = new Random(1);
        for (int i = 0; i < N; i++) {
            seeds[i] = sr.nextLong();
            byte[] a = (byte[]) om.invoke(null, seeds[i], tpl), b = gen(seeds[i], def, tpl);
            if (Arrays.equals(a, b)) same++;
            if (Arrays.equals(b, RGen.make(seeds[i], tpl))) fb++;
        }
        check("AUTO+ON identik byte dengan RPost lama: " + same + "/" + N + " (fallback " + fb + ")", same == N);

        // --- simpan / muat lewat crk/Maps yang sudah dipatch
        int[] A = set(0, 30, 5, 70, 15, 12, 0), B = set(1, 0, 30, 10, 2, 40, 1);
        menu(A);
        byte[] m1 = newGame();
        Maps.onSave(7);
        byte[] rec = store("aow2rnd");
        check("aow2rnd = 16 byte", rec.length == 16);
        check("8 byte kedua = RSet.pack() saat seed dibuat", Arrays.equals(Arrays.copyOfRange(rec, 8, 16), RSet.pack()));
        menu(B);
        byte[] m2 = newGame();
        check("game baru memakai setting menu terbaru", !Arrays.equals(m1, m2));
        check("load memakai setting yang tersimpan, bukan menu", Arrays.equals(m1, load()));
        Maps.onSave(7);
        check("simpan ulang sesudah load tidak mengubah record", Arrays.equals(rec, store("aow2rnd")));
        menu(A); byte[] first = newGame(); menu(B); Maps.pre(0);
        check("pre() ulang < 3 detik: seed dan setting tetap", Arrays.equals(first, store("aow2100")));
        Maps.onSave(7);
        check("setting tersimpan tetap milik seed itu", store("aow2rnd")[8 + 1 + RSet.WATER] == 30);
        Maps.onSave(3);
        check("simpan map biasa tidak menyentuh aow2rnd", store("aow2rnd")[8 + 1 + RSet.WATER] == 30);

        int legacyOk = 0;
        for (int i = 0; i < 20; i++) {
            byte[] eight = Arrays.copyOfRange(java.nio.ByteBuffer.allocate(8).putLong(seeds[i]).array(), 0, 8);
            put("aow2rnd", eight); menu(B);
            if (Arrays.equals(load(), (byte[]) om.invoke(null, seeds[i], tpl))) legacyOk++;
        }
        check("save lama 8 byte = peta sama dengan jar v4: " + legacyOk + "/20", legacyOk == 20);
        Maps.onSave(7);
        check("save lama ditulis ulang sebagai AUTO", Arrays.equals(Arrays.copyOfRange(store("aow2rnd"), 8, 16), new byte[]{1, 1, -1, -1, -1, -1, -1, 1}));
        byte[] bad = Arrays.copyOf(rec, 16); bad[8] = 9; put("aow2rnd", bad);
        RSet.readSeed();
        check("setting rusak = bawaan", Arrays.equals(RSet.snap, def));
        put("aow2rnd", new byte[]{1, 2, 3});
        check("record terpotong = seed 0, tidak crash", RSet.readSeed() == 0 && load() != null);

        // --- efek tiap baris
        int M = 100;
        String[] label = {"AUTO", "planned OFF", "water 0", "water 40", "dirt 0", "dirt 40", "forest 0", "forest 80",
                "rock 0", "rock 20", "bld 1", "bld 10", "bld 50", "rally OFF", "semua maks", "semua min", "maks OFF/OFF", "layout MOUNTAIN", "layout FOREST"};
        int[][] cases = {def, set(0,-1,-1,-1,-1,-1,1), set(1,0,-1,-1,-1,-1,1), set(1,40,-1,-1,-1,-1,1), set(1,-1,0,-1,-1,-1,1),
                set(1,-1,40,-1,-1,-1,1), set(1,-1,-1,0,-1,-1,1), set(1,-1,-1,80,-1,-1,1), set(1,-1,-1,-1,0,-1,1),
                set(1,-1,-1,-1,20,-1,1), set(1,-1,-1,-1,-1,1,1), set(1,-1,-1,-1,-1,10,1), set(1,-1,-1,-1,-1,50,1),
                set(1,-1,-1,-1,-1,-1,0), set(1,40,40,80,20,50,1), set(1,0,0,0,0,1,1), set(0,40,40,80,20,50,0), set(2,-1,-1,-1,-1,-1,1), set(3,-1,-1,-1,-1,-1,1)};
        System.out.printf("%-13s %8s %6s %6s %7s %-14s %s%n", "kasus", "fallback", "air", "tanah", "objek", "bld musuh", "rally=dasar");
        for (int c = 0; c < cases.length; c++) {
            int back = 0, ok = 0, keep = 0, lo = 999, hi = 0; double wat = 0, soil = 0, obj = 0, bld = 0;
            Map<String, Integer> why = new TreeMap<>();
            for (int i = 0; i < M; i++) {
                byte[] base = RGen.make(seeds[i], tpl), out = null;
                try { out = RPost.plan(base.clone(), seeds[i], cases[c]); }
                catch (Throwable t) { why.merge(t.getClass().getSimpleName() + ": " + t.getMessage(), 1, Integer::sum); }
                byte[] made = gen(seeds[i], cases[c], tpl);
                if (!Arrays.equals(made, out != null ? out : base)) throw new AssertionError("make != plan/base");
                if (out == null) { back++; continue; }
                AowMap m = AowMap.parse(out), bm = AowMap.parse(base); ok++;
                int w = 0, s = 0;
                for (int t : m.tiles) {
                    if (m.tileset == 0 ? t >= 26 && t <= 33 : t >= 33 && t <= 35) w++;
                    if (m.tileset == 0 ? t >= 19 && t <= 25 : (t >= 26 && t <= 32) || (t >= 18 && t <= 21)) s++;
                }
                wat += 100.0 * w / m.tiles.length; soil += 100.0 * s / m.tiles.length; obj += m.objects.size();
                int n = m.countOwner(1); bld += n; lo = Math.min(lo, n); hi = Math.max(hi, n);
                boolean eq = true;
                for (int g = 0; g < 3; g++) eq &= Arrays.deepEquals(m.attackPath(g).toArray(), bm.attackPath(g).toArray());
                if (eq) keep++;
            }
            int d = Math.max(1, ok);
            System.out.printf("%-13s %5d/%d %5.1f%% %5.1f%% %7.0f %4.1f (%d-%d) %6d/%d%n", label[c], back, M, wat / d, soil / d, obj / d, bld / d, lo, hi, keep, ok);
            for (Map.Entry<String, Integer> e : why.entrySet()) System.out.println("      " + e.getValue() + "x " + e.getKey());
        }

        // --- LAYOUT: menu putar OFF > RIVER > MOUNTAIN > FOREST, record lama 0/1 tetap terbaca
        RSet.v[RSet.LAYOUT] = 0; String seq = "";
        for (int i = 0; i < 5; i++) { seq += RSet.text(RSet.LAYOUT) + ">"; RSet.step(RSet.LAYOUT, 1); }
        check("LAYOUT maju memutar: " + seq, seq.equals("OFF>RIVER>MOUNTAIN>FOREST>OFF>"));
        RSet.v[RSet.LAYOUT] = 0; RSet.step(RSet.LAYOUT, -1);
        check("LAYOUT mundur dari OFF = FOREST", RSet.text(RSet.LAYOUT).equals("FOREST"));
        RSet.step(RSet.LAYOUT, 5); check("tombol 3 (+5) = satu langkah (FOREST>OFF)", RSet.text(RSet.LAYOUT).equals("OFF"));
        RSet.v[RSet.LAYOUT] = 2; RSet.ok(RSet.LAYOUT); check("OK pada LAYOUT = langkah berikut", RSet.text(RSet.LAYOUT).equals("FOREST"));
        for (int l = 0; l < 4; l++) { RSet.v[RSet.LAYOUT] = l; check("deskripsi LAYOUT " + l + " dua baris <= 19 huruf (gaya DESC)", RSet.hint(0).length() <= 19 && RSet.hint(1).length() <= 19 && !RSet.hint(0).equals(RSet.hint(1)) && RSet.hint(0).matches("[A-Za-z0-9: ]+") && RSet.hint(1).matches("[A-Za-z0-9: ]+")); }
        byte[] old7 = {1, 1, -1, -1, -1, -1, -1, 1}, old0 = {1, 0, -1, -1, -1, -1, -1, 1};
        RSet.unpack(old7, 0); check("record lama ON (1) = RIVER", RSet.v[RSet.LAYOUT] == 1);
        RSet.unpack(old0, 0); check("record lama OFF (0) = OFF", RSet.v[RSet.LAYOUT] == 0);
        byte[] bad4 = {1, 4, -1, -1, -1, -1, -1, 1}; RSet.unpack(bad4, 0); check("LAYOUT 4 (rusak) = bawaan RIVER", RSet.v[RSet.LAYOUT] == 1);
        byte[] badA = {1, -1, -1, -1, -1, -1, -1, 1}; RSet.unpack(badA, 0); check("LAYOUT AUTO (-1) tidak sah = bawaan RIVER", RSet.v[RSet.LAYOUT] == 1);
        // tiga layout menghasilkan peta berbeda, semuanya sah (bukan fallback RGen)
        int diff = 0, okAll = 0;
        for (int i = 0; i < 30; i++) {
            byte[] bs = RGen.make(seeds[i], tpl); byte[] r1 = RPost.plan(bs.clone(), seeds[i], set(1,-1,-1,-1,-1,-1,1)),
                r2 = RPost.plan(bs.clone(), seeds[i], set(2,-1,-1,-1,-1,-1,1)), r3 = RPost.plan(bs.clone(), seeds[i], set(3,-1,-1,-1,-1,-1,1));
            if (r1 != null && r2 != null && r3 != null) { okAll++; if (!Arrays.equals(r1, r2) && !Arrays.equals(r2, r3) && !Arrays.equals(r1, r3)) diff++; }
        }
        check("RIVER/MOUNTAIN/FOREST sah dan berbeda satu sama lain: " + diff + "/" + okAll, okAll >= 25 && diff == okAll);

        // --- fallback dipaksa
        byte[] base = RGen.make(seeds[0], tpl);
        Field f = RPost.class.getDeclaredField("pass"), t = RPost.class.getDeclaredField("passTried");
        f.setAccessible(true); t.setAccessible(true);
        Object good = f.get(null);
        f.set(null, null);
        check("tanpa d0/ml: pakai peta RGen", Arrays.equals(gen(seeds[0], def, tpl), base));
        Field uf = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe"); uf.setAccessible(true);
        Object u = uf.get(null);
        f.set(null, u.getClass().getMethod("allocateInstance", Class.class).invoke(u, aowtool.Passability.class));
        boolean threw = false;
        try { RPost.plan(base.clone(), seeds[0], def); } catch (Throwable x) { threw = true; }
        check("plan() melempar error: make() diam-diam pakai peta RGen", threw && Arrays.equals(gen(seeds[0], def, tpl), base));
        f.set(null, good);
        System.out.println(fails == 0 ? "SEMUA LULUS" : fails + " GAGAL");
        System.exit(fails == 0 ? 0 : 1);
    }
}
