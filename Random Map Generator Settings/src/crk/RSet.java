package crk;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import javax.microedition.rms.RecordStore;

/** Pengaturan Random Map. Nilai -1 = AUTO (generator memilih sendiri seperti sekarang); LAYOUT tak punya AUTO. Rally/Route selalu ON (tak ada menu). */
public final class RSet {
    public static final int LAYOUT = 0, WATER = 1, DIRT = 2, FOREST = 3, ROCK = 4, BUILD = 5;
    public static final int N = 6, AUTO = -1, VERSION = 1;
    static final int[] MIN = {0, 0, 0, 0, 0, 1};
    static final int[] MAX = {3, 40, 40, 80, 20, 50};
    static final int[] DEF = {1, -1, -1, -1, -1, -1};
    public static final int[] v = new int[N];        // pilihan di menu
    static int[] snap = decode(null, 0);              // setting milik seed yang sedang dipakai

    static { ld(); }

    /** LAYOUT: 0 OFF, 1 RIVER, 2 MOUNTAIN, 3 FOREST (0/1 lama = OFF/ON -> OFF/RIVER, record lama tetap terbaca). */
    static final String[] LAY = {"OFF", "RIVER", "MOUNTAIN", "FOREST"};
    /** Penjelasan 2 baris baris LAYOUT di MAP SETTINGS (rmn.DESC memakainya untuk baris 0); <= 19 huruf, gaya sama dengan baris lain.
     *  Font game: maks 22 karakter per teks, hanya huruf/angka/spasi dan ':'. */
    static final String[][] HINT = {
        {"OFF: acak penuh", "tanpa tata letak"},
        {"RIVER: sungai", "tempat menyeberang"},
        {"MOUNTAIN: gunung", "lembah jalan rapi"},
        {"FOREST: hutan hijau", "jalan sempit pohon"}};

    static boolean hasAuto(int r) { return r != LAYOUT; }

    /** Baris deskripsi (0/1) untuk LAYOUT yang sedang dipilih di menu. */
    public static String hint(int line) { return HINT[v[LAYOUT] & 3][line]; }

    /** Kiri/kanan (d = -1/+1) dan tombol 1/3 (d = -5/+5). */
    public static void step(int r, int d) {
        if (r == LAYOUT) {
            v[r] = (v[r] + (d > 0 ? 1 : 3)) & 3;      // putar: OFF > RIVER > MOUNTAIN > FOREST > OFF
        } else if (v[r] == AUTO) {
            v[r] = d > 0 ? MIN[r] : MAX[r];
        } else if ((d > 0 && v[r] == MAX[r]) || (d < 0 && v[r] == MIN[r])) {
            v[r] = AUTO;
        } else {
            v[r] = Math.max(MIN[r], Math.min(MAX[r], v[r] + d));
        }
        sv();
    }

    /** OK: toggle, atau lompat ke kelipatan 5 berikutnya (AUTO sesudah maksimum). */
    public static void ok(int r) {
        if (r == LAYOUT || v[r] == AUTO || v[r] == MAX[r]) step(r, 1);
        else step(r, 5 - v[r] % 5);
    }

    public static String text(int r) {
        if (r == LAYOUT) return LAY[v[r] & 3];
        if (v[r] == AUTO) return "AUTO";
        String s = String.valueOf(v[r]);
        return r == BUILD ? s : s.concat("%");
    }

    /** [versi, 6 nilai] = 7 byte (record lama 8 byte tetap terbaca: nilai ke-7 = Rally lama, diabaikan). */
    public static byte[] pack() { return encode(v); }

    /** Isi v[] dari data pack() mulai off; data rusak/tidak ada = bawaan. */
    public static void unpack(byte[] b, int off) {
        System.arraycopy(decode(b, off), 0, v, 0, N);
    }

    private static byte[] encode(int[] s) {
        byte[] b = new byte[N + 1];
        b[0] = VERSION;
        for (int i = 0; i < N; i++) b[i + 1] = (byte) s[i];
        return b;
    }

    private static int[] decode(byte[] b, int off) {
        boolean good = b != null && b.length >= off + N + 1 && b[off] == VERSION;
        int[] s = new int[N];
        for (int i = 0; i < N; i++) {
            int x = good ? b[off + 1 + i] : DEF[i];
            boolean valid = (x >= MIN[i] && x <= MAX[i]) || (x == AUTO && hasAuto(i));
            s[i] = valid ? x : DEF[i];
        }
        return s;
    }

    // ---- tiga method di bawah menggantikan panggilan di crk/Maps (lihat tools/patch.py) ----

    /** Seed baru: kunci setting menu saat ini ke seed itu. */
    static long fresh(long time) {
        snap = decode(pack(), 0);
        return Maps.fresh(time);
    }

    /** aow2rnd = seed (8 byte) + setting (8 byte). Record lama 8 byte = bawaan (semua AUTO). */
    static long readSeed() {
        byte[] b = null;
        long seed = 0;
        try {
            RecordStore rs = RecordStore.openRecordStore("aow2rnd", true);
            if (rs.getNumRecords() > 0) b = rs.getRecord(1);
            rs.closeRecordStore();
            if (b != null) seed = new DataInputStream(new ByteArrayInputStream(b)).readLong();
        } catch (Throwable t) {
            System.out.println(t);
        }
        snap = decode(b, 8);
        return seed;
    }

    static void writeSeed(long seed) throws Exception {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(bo);
        out.writeLong(seed);
        out.write(encode(snap));
        byte[] b = bo.toByteArray();
        RecordStore rs = RecordStore.openRecordStore("aow2rnd", true);
        if (rs.getNumRecords() == 0) rs.addRecord(b, 0, b.length);
        else rs.setRecord(1, b, 0, b.length);
        rs.closeRecordStore();
    }

    public static void ld() {
        byte[] b = null;
        try {
            RecordStore rs = RecordStore.openRecordStore("aow2rset", true);
            if (rs.getNumRecords() > 0) b = rs.getRecord(1);
            rs.closeRecordStore();
        } catch (Throwable t) {
            System.out.println(t);
        }
        unpack(b, 0);
    }

    public static void sv() {
        try {
            byte[] b = pack();
            RecordStore rs = RecordStore.openRecordStore("aow2rset", true);
            if (rs.getNumRecords() == 0) rs.addRecord(b, 0, b.length);
            else rs.setRecord(1, b, 0, b.length);
            rs.closeRecordStore();
        } catch (Throwable t) {
            System.out.println(t);
        }
    }
}
