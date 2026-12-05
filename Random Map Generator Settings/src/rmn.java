import javax.microedition.lcdui.Canvas;
import javax.microedition.lcdui.Graphics;
import javax.microedition.lcdui.Image;
import crk.RSet;

/** Kotak START / SETTINGS untuk RANDOM MAP, gaya box Advanced SFX. */
final class rmn {
    // LEAVE: START sudah dipilih; kotak MAIN tetap digambar sampai game selesai pindah layar (lihat pt)
    private static final int OFF = 0, MAIN = 1, SET = 2, LEAVE = 3, RH = 14;
    private static final long LEAVE_MS = 3000;   // pengaman bila tombol OK tak pernah sampai ke gate() (longgar: tick HP lambat)
    private static final int BG = 0x1E0830, EDGE = 0x7A3FC4, LINE = 0x4B2488, HI = 0xD9BBFF;
    private static final String[] NAME = {
        "Layout", "Water", "Dirt", "Forest", "Mountain / Rock", "Enemy Buildings"};
    // Penjelasan singkat tiap baris MAP SETTINGS (2 baris, <= 19 huruf, tanpa tanda baca yang mungkin tak ada di font game)
    private static final String[][] DESC = {
        {"", ""},   // baris 0 (Layout): teks mengikuti pilihan, lihat RSet.hint
        {"Luas air di peta", "AUTO: acak sendiri"},
        {"Luas tanah kosong", "AUTO: acak sendiri"},
        {"Kepadatan hutan", "AUTO: acak sendiri"},
        {"Gunung dan batu", "AUTO: acak sendiri"},
        {"Jumlah bangunan", "musuh: 1 sampai 50"}};
    // diubah thread tombol dan thread game, dibaca thread paint -> volatile
    private static volatile int mode, sel, row, top;
    private static volatile boolean go, passed;
    private static volatile long since;
    // Latar panel SELECT MAP (tembus ke peta dunia, garis pemisah bawaan) + sprite sorotan, dari jar (res/). null = pakai gambar solid.
    private static Image IBG, IHL;
    private static boolean resTried;
    private static final int TOP0 = 155, PITCH = 14, HW = 92, HH = 19;   // sorotan item 0: y155; lebar = teks terlebar (SETTINGS 68) + 24

    /** Menggantikan p.a(10, true) di e.G() (thread game): RANDOM MAP (u == 7) ditahan sampai START dipilih.
     *  Tidak memanggil repaint(): tick game yang sama langsung merender lalu p() -> paint (sinkron dengan thread game). */
    static void gate(e p) {
        if (p.u == 7 && !go) {
            mode = MAIN;
            sel = 0;
            return;
        }
        go = false;
        p.a(10, true);
        if (mode == LEAVE) passed = true;   // layar tujuan sudah dipasang; frame game berikutnya adalah frame barunya
    }

    /** Menggantikan sfx.ky di a.keyPressed (thread tombol). true = tombol sudah dipakai.
     *  Sengaja TANPA repaint(): paint di luar tick game berjalan bersamaan dengan render game (bitmap S[1],
     *  antrean teks m.z) dan itulah sumber kedip. Tick game (100 ms) memanggil p() -> paint tiap putaran. */
    public static boolean ky(int k) {
        if (sfx.ky(k)) return true;
        if (mode == OFF || mode == LEAVE) {
            if (k != 5 && k != 10 && k != -1) {   // -1 = tombol tak dikenal game: abaikan
                go = false;
                mode = OFF;
                passed = false;
            }
            return false;
        }
        if (mode == MAIN) {
            if (k == 2 || k == 8) {
                sel ^= 1;
            } else if (k == 11) {
                mode = OFF;
            } else if (k == 5 || k == 10) {
                if (sel == 0) {
                    // teruskan OK ke game: e.G() jalan lagi dan gate() meloloskannya.
                    // Kotak tetap tergambar (LEAVE) agar SELECT MAP polos tidak sempat terlihat.
                    passed = false;
                    since = System.currentTimeMillis();
                    go = true;
                    mode = LEAVE;
                    return false;
                }
                mode = SET;
                row = 0;
                top = 0;
            }
        } else {
            if (k == 2) row = (row + RSet.N - 1) % RSet.N;
            else if (k == 8) row = (row + 1) % RSet.N;
            else if (k == 4) RSet.step(row, -1);
            else if (k == 6) RSet.step(row, 1);
            else if (k == 1) RSet.step(row, -5);
            else if (k == 3) RSet.step(row, 5);
            else if (k == 5 || k == 10) RSet.ok(row);
            else if (k == 11) mode = MAIN;
        }
        return true;
    }

    /** Menggantikan sfx.pt di a.paint. */
    public static void pt(Graphics g, Canvas c) {
        sfx.pt(g, c);
        int md = mode;                  // satu salinan: nilai tak berubah di tengah menggambar
        if (md == OFF) return;
        a m = (a) c;
        if (md == LEAVE) {
            // lepas kotak hanya pada frame hasil render game sesudah gate() lolos (p() menandai fH = true)
            if ((passed && m.fH) || System.currentTimeMillis() - since > LEAVE_MS) {
                mode = OFF;
                passed = false;
                return;
            }
        }
        int sl = sel, rw = row;
        boolean set = md == SET;
        int w = c.getWidth(), h = c.getHeight();
        int rows = Math.max(1, Math.min(RSet.N, (h - 86) / RH));   // 26 px ekstra untuk penjelasan
        int pw = Math.min(w - 40, 200);
        int pb = Math.max(136, rows * RH + 41), ph = pb + 26;   // pb: bagian daftar + OK; ph: ditambah 2 baris penjelasan
        if (ph > h) { ph = h; pb = ph - 26; }
        int x = (w - pw) / 2, y = (h - ph) / 2;

        if (!set) {
            // Panel SELECT MAP bawaan: koordinat layar tetap (bitmap game selalu di (-15,-10)), tengah x = 120.
            panel(g, sl);
            g.setClip(0, 0, w, h);
            txt(m, g, 120, 106, 1, "RANDOM MAP");    // judul, teks-atas y106 (garis pemisah y121-123 ikut latar)
            txt(m, g, 120, TOP0 + 6, 1, "START");
            txt(m, g, 120, TOP0 + PITCH + 6, 1, "SETTINGS");
            return;
        }

        g.setClip(0, 0, w, h);
        g.setColor(BG);
        g.fillRect(x, y, pw, ph);
        g.setColor(EDGE);
        g.drawRect(x, y, pw - 1, ph - 1);
        g.setColor(LINE);
        g.drawRect(x + 2, y + 2, pw - 5, ph - 5);
        g.fillRect(x + 8, y + 18, pw - 16, 1);

        int tp = top;
        if (rw < tp) tp = rw;
        if (rw >= tp + rows) tp = rw - rows + 1;
        if (tp > RSet.N - rows) tp = RSet.N - rows;
        top = tp;
        txt(m, g, w / 2, y + 7, 1, "MAP SETTINGS");
        g.setClip(0, 0, w, h);
        g.setColor(LINE);
        g.fillRect(x + 8, y + pb - 19, pw - 16, 1);
        int gap = Math.max(0, (pb - 40 - rows * RH) / 2);   // daftar di tengah antara garis judul (y+18) dan garis OK (y+pb-19)
        for (int i = 0; i < rows; i++) {
            int r = tp + i, iy = y + 21 + gap + i * RH;
            if (r == rw) bar(g, w, h, x + 6, iy, pw - 12);
            txt(m, g, x + 12, iy + 3, 0, NAME[r]);
            txt(m, g, x + pw - 12, iy + 3, 2, RSet.text(r));
        }
        g.setClip(0, 0, w, h);
        g.setColor(HI);
        if (tp > 0) g.fillTriangle(x + pw - 14, y + 12, x + pw - 8, y + 12, x + pw - 11, y + 8);
        if (tp + rows < RSet.N)
            g.fillTriangle(x + pw - 14, y + pb - 13, x + pw - 8, y + pb - 13, x + pw - 11, y + pb - 9);
        txt(m, g, w / 2, y + pb - 14, 1, "OK: CHANGE");
        g.setClip(0, 0, w, h);
        g.setColor(LINE);
        g.fillRect(x + 8, y + pb - 3, pw - 16, 1);
        String[] ds = rw == RSet.LAYOUT ? new String[] {RSet.hint(0), RSet.hint(1)} : DESC[rw];
        txt(m, g, w / 2, y + pb + 2, 1, ds[0]);
        txt(m, g, w / 2, y + pb + 12, 1, ds[1]);
    }

    private static void load() {
        if (resTried) return;
        resTried = true;
        try {
            Image b = Image.createImage("/rmbg.png"), h = Image.createImage("/rmhl.png");
            IHL = h;
            IBG = b;
        } catch (Throwable t) {
            IBG = null;
            IHL = null;
        }
    }

    /** Menimpa isi panel SELECT MAP bawaan (daftar peta) dengan latar aslinya (tembus ke peta dunia) lalu menggambar sorotan.
     *  Bentuk yang ditimpa: persegi x56..184,y100..220 + pita x46..194,y108..213 + panah y216..222; bingkai tak disentuh. */
    private static void panel(Graphics g, int sl) {
        load();
        Image bg = IBG, hl = IHL;
        if (bg != null && hl != null) {
            g.setClip(56, 100, 129, 121);
            g.drawImage(bg, 46, 100, 20);
            g.setClip(46, 108, 149, 106);
            g.drawImage(bg, 46, 100, 20);
            g.setClip(108, 216, 9, 7);
            g.drawImage(bg, 46, 100, 20);
            int top = TOP0 + PITCH * sl, x = 120 - HW / 2, mid = HW - 26;
            g.setClip(x, top, 13, HH);
            g.drawImage(hl, x, top, 20);
            for (int i = 0; i < mid; i++) {
                g.setClip(x + 13 + i, top, 1, HH);
                g.drawImage(hl, x + i, top, 20);
            }
            g.setClip(x + HW - 13, top, 13, HH);
            g.drawImage(hl, x + HW - 27, top, 20);
            g.setClip(0, 0, 240, 320);
            return;
        }
        // cadangan bila res/ hilang: warna solid garis-pindai
        g.setClip(0, 0, 240, 320);
        for (int y = 100; y <= 222; y++) {
            g.setColor((y & 1) == 0 ? 0x2D0043 : 0x35004F);
            if (y >= 216) g.fillRect(108, y, 9, 1);
            else if (y >= 108 && y <= 213) g.fillRect(46, y, 149, 1);
            else if (y <= 220) g.fillRect(56, y, 129, 1);
        }
        g.setColor(EDGE);
        g.fillRect(78, 121, 92, 3);
        hilite(g, 74, TOP0 + PITCH * sl, HW, HH);
    }

    /** Sorotan bersiku (sudut dipotong) untuk item yang dipilih. */
    private static void hilite(Graphics g, int x, int y, int bw, int bh) {
        g.setColor(LINE);
        g.fillRect(x, y, bw, bh);
        g.setColor(HI);
        g.fillRect(x + 2, y, bw - 4, 1);
        g.fillRect(x + 2, y + bh - 1, bw - 4, 1);
        g.fillRect(x, y + 2, 1, bh - 4);
        g.fillRect(x + bw - 1, y + 2, 1, bh - 4);
        g.fillRect(x + 1, y + 1, 1, 1);
        g.fillRect(x + bw - 2, y + 1, 1, 1);
        g.fillRect(x + 1, y + bh - 2, 1, 1);
        g.fillRect(x + bw - 2, y + bh - 2, 1, 1);
    }

    private static void bar(Graphics g, int w, int h, int x, int y, int bw) {
        g.setClip(0, 0, w, h);
        g.setColor(LINE);
        g.fillRect(x, y, bw, RH - 1);
        g.setColor(HI);
        g.drawRect(x, y, bw - 1, RH - 2);
    }

    /** Font game; sama dengan sfx.txt (private). align: 0 kiri, 1 tengah, 2 kanan. */
    private static void txt(a m, Graphics g, int x, int y, int align, String s) {
        int dx = 15 + m.A.eP, dy = 10 + m.A.eQ;
        g.translate(-dx, -dy);
        m.z.a(x, y, align, s, -1);
        m.z.a(g);
        g.translate(dx, dy);
    }
}
