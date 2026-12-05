package crk;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.Random;
import aowtool.AowMap;
import aowtool.Passability;
import aowtool.RandomGen;

/** Pengganti crk/RPost: peta dasar RGen, lalu dirombak RandomGen sesuai setting milik seed (RSet.snap). */
public final class RPost {
    /** Buffer peta di game (a.fe) hanya 20000 byte; e.e() memotong diam-diam bila lebih besar sehingga skrip, zona, dan briefing
     *  hilang dan game macet di layar Extra Mission. Sisakan sedikit ruang. */
    static final int MAX_BYTES = 19900;
    /** Tingkat dekorasi (air, tanah, hutan, batu) per percobaan, persen dari nilai pilihan: 100, 45, lalu 0. */
    private static final int[] DECOR = {100, 45, 0};
    private static Passability pass;
    private static boolean passTried;

    private RPost() {}

    /** Dipanggil crk/Maps. Kalau perombakan gagal, diam-diam pakai peta RGen. */
    public static byte[] make(long seed, byte[][] tpl) {
        byte[] base = RGen.make(seed, tpl);
        if (base == null) return null;
        for (int i = 0; i < tpl.length; i++) {
            if (tpl[i] == base) return base;        // RGen menyerah: peta bawaan, jangan diubah
        }
        try {
            for (int i = 0; i < DECOR.length; i++) {
                byte[] out = plan(base, seed, RSet.snap, DECOR[i]);
                if (out == null) break;                      // gagal struktural: mengurangi dekorasi tidak menolong
                if (out.length <= MAX_BYTES) return out;     // muat di buffer game
            }
        } catch (Throwable t) {
            // sengaja diam: jatuh ke peta RGen
        }
        return base;                                          // peta RGen selalu muat
    }

    static byte[] plan(byte[] base, long seed, int[] set) throws Exception {
        return plan(base, seed, set, 100);
    }

    static byte[] plan(byte[] base, long seed, int[] set, int decor) throws Exception {
        Passability p = pass();
        if (p == null) return null;
        AowMap m = AowMap.parse(base);
        if (!m.structured) return null;

        // Keempat angka selalu diundi (urutan tetap), jadi AUTO = hasil lama walau baris lain diubah.
        Random r = new Random(seed * 31 + 17);
        int water = 12 + r.nextInt(13);     // 12-24
        int dirt = 10 + r.nextInt(11);      // 10-20
        int forest = 45 + r.nextInt(31);    // 45-75
        int rock = 8 + r.nextInt(7);        // 8-14

        RandomGen.Options o = new RandomGen.Options();
        o.seed = seed ^ 0x5DEECE66DL;
        o.terrain = o.objects = o.buildings = true;
        int ly = set[RSet.LAYOUT];            // 0 OFF (acak penuh), 1 RIVER, 2 MOUNTAIN, 3 FOREST
        o.designed = ly != 0;
        o.layout = ly == 3 ? RandomGen.Options.FOREST : ly == 2 ? RandomGen.Options.MOUNTAIN : RandomGen.Options.RIVER;
        o.paths = true;                       // rally point + route selalu diacak (tak ada menu)
        o.water = pick(set[RSet.WATER], water) * decor / 100;
        o.dirt = pick(set[RSet.DIRT], dirt) * decor / 100;
        o.forest = pick(set[RSet.FOREST], forest) * decor / 100;
        o.rock = pick(set[RSet.ROCK], rock) * decor / 100;
        o.replaceObjects = true;
        o.side = 1;
        o.enemyPlayerTypes = RGen.ENEMY_PLAYER_TYPES;   // bangunan musuh tipe pemain (flag 0x80); satu konstanta dengan RGen
        o.replaceBuildings = true;
        o.buildingCount = pick(set[RSet.BUILD], m.countOwner(1));

        RandomGen.generate(m, p, o);
        m.syncPassability(p);
        byte[] out = m.toBytes();
        AowMap c = AowMap.parse(out);
        return c.structured && c.width == m.width && c.height == m.height ? out : null;
    }

    private static int pick(int chosen, int auto) {
        return chosen == RSet.AUTO ? auto : chosen;
    }

    static synchronized Passability pass() {
        if (!passTried) {
            passTried = true;
            try {
                byte[] d0 = read("/d0"), ml = read("/ml");
                if (d0 != null && ml != null) pass = new Passability(d0, ml);
            } catch (Throwable t) {
                pass = null;
            }
        }
        return pass;
    }

    private static byte[] read(String path) throws Exception {
        InputStream in = RPost.class.getResourceAsStream(path);
        if (in == null) return null;
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = in.read(buf, 0, buf.length)) > 0) bo.write(buf, 0, n);
        in.close();
        return bo.toByteArray();
    }
}
