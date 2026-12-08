import java.io.InputStream;
import javax.microedition.lcdui.Canvas;
import javax.microedition.lcdui.Graphics;
import javax.microedition.rms.RecordStore;

/**
 * ADVANCED SFX (rekonstruksi dari sfx.class di AoW_2_GL_Tag_Team.jar).
 *
 * Baris menu 0..18 = volume tembakan per unit/bangunan, 19 = Destroy, 20 = Unit Death,
 * 21 = SFX Player (jumlah Player per suara, 1..4; dibaca k.a lewat pc()).
 * Indeks 22 (= N) = pilihan BGM (tidak ditampilkan di daftar; dipakai lewat mu()).
 * Dipanggil dari: a.<clinit> (ld), a.paint (pt), a.keyPressed (ky), k.a (vol), e.a(B)V (op, sv).
 */
public class sfx {
    static final int N = 22;
    static boolean open;
    static int sel;
    static int top;
    static Canvas cv;
    static int[] lv = new int[N + 1];

    static final String[] NAME = {
        "Infantry", "Grenadier", "Sniper", "Coyote", "Ironclad",
        "Rhino", "Porcupine", "Assault Ranger", "Heavy Assault", "Flamethrower",
        "TM-40 Fortress", "T-21 Hammer", "T-22 Zeus", "Missile Launcher",
        "Barracks / Lab", "HQ / Bunker", "Tower", "Battle Bunker", "Missile Turret",
        "Destroy", "Unit Death", "SFX Player", "Music"
    };
    static final String[] LVL = { "OFF", "MIN", "MED", "MAX" };
    static final int[] COL = { 0xFF6B6B, 0xFFC857, 0xA6E86B, 0x6BE3FF };

    // ID senjata (argumen k.a) -> nomor baris menu; -1 = tanpa pengaturan
    static final byte[] SL = {
        0, 7, 2, 2, 3, 4, 10, 6, 17, 16,      // 0..9
        9, 11, 5, 12, 5, 1, 8, 12, 13, 18,    // 10..19
        6, 13, -1, 15, 14,                    // 20..24
        19, 19, 19, 19, 19, 19, 19,           // 25..31  (Destroy)
        19, 20, 19                            // 32 Destroy, 33 Unit Death, 34 Destroy
    };

    static int nb = 1;   // jumlah file BGM (/s0, /s1, ...)

    /** muat pengaturan (default: semua MAX) */
    public static void ld() {
        nb = cnt();
        int i;
        for (i = 0; i < N + 1; i++) lv[i] = 3;
        k.l = 3;
        lv[21] = 4;
        RecordStore rs = null;
        try {
            rs = RecordStore.openRecordStore("aow2sfx", true);
            if (rs.getNumRecords() > 0) {
                byte[] b = rs.getRecord(1);
                if (b != null && b.length >= 21 && b[0] == 1) {
                    k.l = b[1] & 3;
                    if (b.length >= 22) {
                        lv[N] = b[21] & 15;                 // BGM
                        lv[19] = 3 - ((b[21] >> 4) & 3);    // Destroy (disimpan terbalik: 0 = MAX)
                        lv[20] = 3 - ((b[21] >> 6) & 3);    // Unit Death
                    }
                    if (b.length >= 23 && b[22] >= 1 && b[22] <= 4) lv[21] = b[22];   // SFX Player
                    a.aj = (byte) lv[N];
                    for (i = 0; i < 19; i++) lv[i] = b[2 + i] & 3;
                }
            }
        } catch (Throwable t) {
        }
        if (rs != null) {
            try {
                rs.closeRecordStore();
            } catch (Throwable t) {
            }
        }
        if (lv[N] >= nb) lv[N] = 0;
        a.aj = (byte) lv[N];
    }

    /** simpan pengaturan */
    public static void sv() {
        RecordStore rs = null;
        try {
            byte[] b = new byte[23];
            b[0] = 1;
            b[1] = (byte) (k.l & 3);
            for (int i = 0; i < 19; i++) b[2 + i] = (byte) lv[i];
            b[21] = (byte) ((lv[N] & 15) | ((3 - lv[19]) << 4) | ((3 - lv[20]) << 6));
            b[22] = (byte) lv[21];
            rs = RecordStore.openRecordStore("aow2sfx", true);
            if (rs.getNumRecords() > 0) rs.setRecord(1, b, 0, b.length);
            else rs.addRecord(b, 0, b.length);
        } catch (Throwable t) {
        }
        if (rs != null) {
            try {
                rs.closeRecordStore();
            } catch (Throwable t) {
            }
        }
    }

    /** volume akhir (0..100) untuk senjata w */
    public static int vol(int v, int w) {
        if (w < 0 || w >= SL.length) return v;
        int s = SL[w];
        if (s < 0) return v;
        return v * lv[s] / 3;
    }

    /** jumlah Player per suara (1..4); dipanggil k.a sebagai pengganti angka 4 */
    public static int pc() {
        int p = lv[21];
        if (p < 1) return 1;
        if (p > 4) return 4;
        return p;
    }

    /** buka layar ADVANCED SFX */
    public static void op() {
        sel = 0;
        top = 0;
        open = true;
    }

    private static void ch(int d) {
        if (sel == N) {
            lv[N] = (lv[N] + d + nb) % nb;
            a.aj = (byte) lv[N];
            if (cv instanceof a) {
                ((a) cv).x();
                ((a) cv).w();
            }
            sv();
            return;
        }
        if (sel == 21) {
            lv[21] = (lv[21] - 1 + d + 4) % 4 + 1;     // 1..4
            sv();
            return;
        }
        lv[sel] = (lv[sel] + d + 4) & 3;
        sv();
    }

    /** tombol (kode internal game: 2/8 atas-bawah, 4/6 kiri-kanan, 5 OK, 10 softkey kiri, 11 softkey kanan) */
    public static boolean ky(int c) {
        if (!open) return false;
        if (c == 2) sel = (sel + N - 1) % N;
        else if (c == 8) sel = (sel + 1) % N;
        else if (c == 4) ch(-1);
        else if (c == 6 || c == 5 || c == 10) ch(1);
        else if (c == 11) open = false;
        if (cv != null) cv.repaint();
        return true;
    }

    /** gambar layar (memakai font bitmap game lewat antrean teks d) */
    public static void pt(Graphics g, Canvas c) {
        if (!open) return;
        a ga = (a) c;
        int w = c.getWidth();
        int h = c.getHeight();
        int rh = 14;
        int vis = (h - 124) / rh;
        if (vis > N) vis = N;
        if (vis < 1) vis = 1;
        int bw = w - 40;
        if (bw > 200) bw = 200;
        int bx = (w - bw) / 2;
        int bh = vis * rh + 41;
        int by = (h - bh) / 2 + 15;
        if (by + bh > h) by = h - bh;
        if (by < 0) by = 0;
        if (sel < top) top = sel;
        if (sel >= top + vis) top = sel - vis + 1;
        if (top > N - vis) top = N - vis;
        if (top < 0) top = 0;

        g.setClip(0, 0, w, h);
        g.setColor(0x1E0B30);
        g.fillRect(bx, by, bw, bh);
        g.setColor(0x7A3FC4);
        g.drawRect(bx, by, bw - 1, bh - 1);
        g.setColor(0x4B2488);
        g.drawRect(bx + 2, by + 2, bw - 5, bh - 5);
        g.fillRect(bx + 8, by + 18, bw - 16, 1);
        g.fillRect(bx + 8, by + bh - 20, bw - 16, 1);
        txt(ga, g, w / 2, by + 7, 1, "ADVANCED SFX");
        int y = by + 21;
        for (int i = 0; i < vis; i++) {
            int n = top + i;
            if (n == sel) {
                g.setClip(0, 0, w, h);
                g.setColor(0x4B2488);
                g.fillRect(bx + 6, y, bw - 12, rh - 1);
                g.setColor(0xD9B8FF);
                g.drawRect(bx + 6, y, bw - 13, rh - 2);
            }
            txt(ga, g, bx + 12, y + 3, 0, NAME[n]);
            txt(ga, g, bx + bw - 12, y + 3, 2, lvText(n, lv[n]));
            y += rh;
        }
        g.setClip(0, 0, w, h);
        g.setColor(0xD9B8FF);
        if (top > 0)
            g.fillTriangle(bx + bw - 14, by + 12, bx + bw - 8, by + 12, bx + bw - 11, by + 8);
        if (top + vis < N)
            g.fillTriangle(bx + bw - 14, by + bh - 13, bx + bw - 8, by + bh - 13, bx + bw - 11, by + bh - 9);
        txt(ga, g, w / 2, by + bh - 14, 1, "OK: CHANGE");
    }

    /** teks dengan font game: align 0 kiri, 1 tengah, 2 kanan. Antrean teks d langsung di-flush ke g. */
    private static void txt(a ga, Graphics g, int x, int y, int align, String s) {
        int ox = 15 + ga.A.eP;
        int oy = 10 + ga.A.eQ;
        g.translate(-ox, -oy);
        ga.z.a(x, y, align, s, -1);
        ga.z.a(g);
        g.translate(ox, oy);
    }

    public static String lvText(int n, int v) {
        if (n == N) return new StringBuffer().append("BGM").append(v + 1).toString();
        if (n == 21) return new StringBuffer().append(v).toString();
        return LVL[v];
    }

    /** ganti BGM berikutnya */
    public static void mu() {
        sel = N;
        ch(1);
        sel = 0;
    }

    /** hitung file musik /s0, /s1, ... (min 1) */
    static int cnt() {
        int i = 0;
        try {
            while (i < 10) {
                InputStream is = new sfx().getClass().getResourceAsStream(new StringBuffer().append("/s").append(i).toString());
                if (is == null) break;
                is.close();
                i++;
            }
        } catch (Throwable t) {
        }
        if (i < 1) return 1;
        return i;
    }
}
