import javax.microedition.lcdui.Canvas;
import javax.microedition.lcdui.Font;
import javax.microedition.lcdui.Graphics;
import javax.microedition.rms.RecordStore;

/**
 * ADVANCED SFX - volume tembakan per unit / bangunan (OFF, MIN, MED, MAX) + penyimpanan RMS.
 * Dipanggil dari: a.<clinit> (ld), a.paint (pt), a.keyPressed (ky), k.a (vol),
 *                 e.a(B)V (op, sv).
 */
public class sfx {
    static final int N = 19;
    static boolean open;
    static int sel;
    static int top;
    static Canvas cv;
    static int[] lv = new int[N];

    static final String[] NAME = {
        "Infantry", "Grenadier", "Sniper", "Coyote", "Ironclad",
        "Rhino", "Porcupine", "Assault Ranger", "Heavy Assault", "Flamethrower",
        "TM-40 Fortress", "T-21 Hammer", "T-22 Zeus", "Missile Launcher",
        "Barracks / Lab", "HQ / Bunker", "Tower", "Battle Bunker", "Missile Turret"
    };
    static final String[] LVL = { "OFF", "MIN", "MED", "MAX" };
    static final int[] COL = { 0xFF6B6B, 0xFFC857, 0xA6E86B, 0x6BE3FF };

    // ID senjata (argumen k.a) -> nomor baris menu; -1 = tanpa pengaturan
    static final byte[] SL = {
        0, 7, 2, 2, 3, 4, 10, 6, 17, 16,   // 0..9
        9, 11, 5, 12, 5, 1, 8, 12, 13, 18,  // 10..19
        6, 13, -1, 15, 14                   // 20..24
    };

    /** muat pengaturan (default: semua MAX) */
    public static void ld() {
        int i;
        for (i = 0; i < N; i++) lv[i] = 3;
        k.l = 3;
        RecordStore rs = null;
        try {
            rs = RecordStore.openRecordStore("aow2sfx", true);
            if (rs.getNumRecords() > 0) {
                byte[] b = rs.getRecord(1);
                if (b != null && b.length >= 2 + N && b[0] == 1) {
                    k.l = b[1] & 3;
                    for (i = 0; i < N; i++) lv[i] = b[2 + i] & 3;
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
    }

    /** simpan pengaturan (SFX utama + semua unit/bangunan) */
    public static void sv() {
        RecordStore rs = null;
        try {
            byte[] b = new byte[2 + N];
            b[0] = 1;
            b[1] = (byte) (k.l & 3);
            for (int i = 0; i < N; i++) b[2 + i] = (byte) lv[i];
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

    /** buka layar ADVANCED SFX */
    public static void op() {
        sel = 0;
        top = 0;
        open = true;
    }

    private static void ch(int d) {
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

    /** gambar layar */
    public static void pt(Graphics g, Canvas c) {
        if (!open) return;
        cv = c;
        int w = c.getWidth();
        int h = c.getHeight();
        Font f = Font.getFont(Font.FACE_PROPORTIONAL, Font.STYLE_PLAIN, Font.SIZE_SMALL);
        Font fb = Font.getFont(Font.FACE_PROPORTIONAL, Font.STYLE_BOLD, Font.SIZE_MEDIUM);
        int fh = f.getHeight();
        int rh = fh + 4;
        int th = fb.getHeight() + 10;
        int hh = fh + 8;
        int vis = (h - th - hh - 6) / rh;
        if (vis < 1) vis = 1;
        if (vis > N) vis = N;
        if (sel < top) top = sel;
        if (sel >= top + vis) top = sel - vis + 1;
        if (top > N - vis) top = N - vis;
        if (top < 0) top = 0;

        g.setClip(0, 0, w, h);
        g.setColor(0x140826);
        g.fillRect(0, 0, w, h);
        g.setColor(0x7A3FC4);
        g.drawRect(1, 1, w - 3, h - 3);
        g.drawRect(3, 3, w - 7, h - 7);

        g.setFont(fb);
        g.setColor(0xE9D5FF);
        g.drawString("ADVANCED SFX", w / 2, 8, Graphics.TOP | Graphics.HCENTER);
        g.setColor(0x7A3FC4);
        g.fillRect(8, th - 2, w - 16, 1);

        g.setFont(f);
        int y = th + 2;
        for (int i = 0; i < vis; i++) {
            int n = top + i;
            if (n == sel) {
                g.setColor(0x4B2488);
                g.fillRect(8, y - 1, w - 16, rh - 1);
                g.setColor(0xD9B8FF);
                g.drawRect(8, y - 1, w - 17, rh - 2);
            }
            g.setColor(0xFFFFFF);
            g.drawString(NAME[n], 14, y + 1, Graphics.TOP | Graphics.LEFT);
            g.setColor(COL[lv[n]]);
            g.drawString(LVL[lv[n]], w - 14, y + 1, Graphics.TOP | Graphics.RIGHT);
            y += rh;
        }
        if (top > 0) {
            g.setColor(0xD9B8FF);
            g.fillTriangle(w / 2 - 4, th + 1, w / 2 + 4, th + 1, w / 2, th - 3);
        }
        if (top + vis < N) {
            g.setColor(0xD9B8FF);
            g.fillTriangle(w / 2 - 4, y, w / 2 + 4, y, w / 2, y + 4);
        }
        g.setColor(0x7A3FC4);
        g.fillRect(8, h - hh - 1, w - 16, 1);
        g.setColor(0xBFA3E8);
        g.drawString("L/R/OK: change   Back: exit", w / 2, h - hh + 3, Graphics.TOP | Graphics.HCENTER);
    }
}
