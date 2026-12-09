package crk;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.InputStream;
import java.util.Vector;
import javax.microedition.rms.RecordStore;

/**
 * Custom Campaign: data, progres, teks, dan mesin keadaan layar. Tidak menyentuh kelas game (e / a),
 * jadi cukup kelas publik di paket crk; rmn (paket default) yang memasang hasilnya ke game.
 * Hanya API CLDC 1.1 (Vector, StringBuffer, DataInputStream).
 *
 * Resource di jar:
 *   cc/i    : (opsional, multi campaign) u8 ver(1), u8 C(1..8), C x (UTF nama campaign, UTF resource meta mis. "cc/c", "cc/c2").
 *             Tanpa cc/i = satu campaign (cc/c) dan layar daftar dilewati, persis seperti sebelumnya.
 *   cc/c    : (meta campaign pertama; campaign ke-k memakai nama resource dari cc/i) u8 ver(1), u8 N(<=20), UTF intro, N x (UTF judul, UTF briefing, UTF resource peta mis. "cc/m1")
 *   cc/mK   : [short len][byte peta] (len <= 19900), format sama dengan map1..31
 * RMS:
 *   aow2cc  : (campaign 1; campaign ke-k: aow2cc<k>, mis. aow2cc2) [u8 1][u8 curIdx][u8 maxUnlocked][u8 diff]   (tamat: curIdx = 0, maxUnlocked = N; diff = kesulitan 0..4, byte ke-4 opsional)
 *   aow2199 : rec 1 = isi cc/mK (slot peta 99, u = 106), ditulis stage() tepat sebelum misi dimulai
 */
public final class CCamp {
    // layar / keadaan
    public static final int OFF = 0, MSG = 1, ASK = 2, INTRO = 3, CARD = 4, RUN = 5, WON = 6, TBC = 7, DIFF = 8, LIST = 9;
    // hasil key()
    public static final int R_PASS = 0, R_EAT = 1, R_START = 2, R_EXIT = 3;
    public static final int MAXC = 20;      // maksimum misi per campaign
    public static final int MAXCAMP = 8;    // maksimum campaign pada layar daftar
    public static final int LV = 5;         // baris daftar campaign yang terlihat sekaligus
    public static final int W = 15;         // maksimum huruf per baris: lebar isi panel bawaan 149 px (15 huruf ~ 133 px)
    public static final int PAGE = 6;       // baris per halaman (INTRO); CARD = PAGE - judul - 1 (isi panel bawaan: 90 px tinggi, 14 px per baris)
    private static final String PROG = "aow2cc", MAPSTORE = "aow2199";

    public static volatile int st;                 // keadaan layar (OFF = tidak aktif)
    public static volatile boolean pend;           // pend: START diminta, menunggu gate()
    private static boolean quick;                  // kartu MISSION dari Restart / sesudah misi menang: Back = OK (tutup teks, langsung main)
    private static boolean fromAsk;                // kartu MISSION dibuka dari CONTINUE (ASK): Back kembali ke ASK
    public static volatile boolean pendLoad;       // dengan pend: CONTINUE memuat SAVE pertempuran (bukan memulai misi dari awal)
    public static volatile int diff = 1;           // tingkat kesulitan terpilih (0..4, urutan DN); dipakai rmn.ccGo untuk mengisi E.w
    public static final String[] DN = {"EASY", "NORMAL", "HARD", "ULTIMATE", "IMPOSSIBLE"};
    public static int n, cur, max, last, sel, top;
    public static int nc, csel, ctop;                // jumlah campaign, kursor daftar, baris pertama daftar yang terlihat
    private static int ci = -1;                      // campaign aktif (indeks 0..nc-1)
    private static String[] cn = new String[0], cm = new String[0];   // nama (sudah bersih) + resource meta tiap campaign
    private static boolean idxLoaded;
    public static boolean fin;                     // misi terakhir baru saja menang
    public static String msg = "";
    public static String[] lines = new String[0];  // isi yang digulir (intro / briefing), sudah bersih dan terbungkus
    public static String[] head = new String[0];   // judul misi (maks 2 baris)
    private static int loadedIdx = -1;
    private static String intro;
    private static String[] tt, bb, mm;

    // ------------------------------------------------------------------ data
    /** Satu baris nama campaign untuk daftar / judul: huruf besar, karakter font game, maksimum W huruf. */
    private static String cleanName(String s, int k) {
        String t = san(s).replace('\n', ' ');
        StringBuffer b = new StringBuffer();
        boolean sp = true;
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            if (c == ' ') {
                if (!sp) b.append(' ');
                sp = true;
            } else {
                b.append(c);
                sp = false;
            }
        }
        t = b.toString();
        if (t.length() > W) t = t.substring(0, W);
        while (t.length() > 0 && t.charAt(t.length() - 1) == ' ') t = t.substring(0, t.length() - 1);
        return t.length() == 0 ? "CAMPAIGN " + (k + 1) : t;
    }

    private static boolean has(String res) {
        InputStream is = null;
        try {
            is = CCamp.class.getResourceAsStream("/" + res);
            return is != null;
        } catch (Throwable x) {
            return false;
        } finally {
            try {
                if (is != null) is.close();
            } catch (Throwable x) {
            }
        }
    }

    /** Baca daftar campaign (cc/i). Tanpa cc/i: satu campaign "cc/c". Campaign yang resource metanya tidak ada dibuang dari daftar. */
    private static void loadIndex() {
        if (idxLoaded) return;
        idxLoaded = true;
        nc = 0;
        cn = new String[0];
        cm = new String[0];
        InputStream is = null;
        try {
            is = CCamp.class.getResourceAsStream("/cc/i");
            if (is == null) {
                cn = new String[] {"CUSTOM CAMPAIGN"};
                cm = new String[] {"cc/c"};
                nc = 1;
                return;
            }
            DataInputStream in = new DataInputStream(is);
            if (in.readUnsignedByte() != 1) return;
            int c = in.readUnsignedByte();
            if (c > MAXCAMP) c = MAXCAMP;
            String[] a = new String[c], b = new String[c];
            int k = 0;
            try {
                for (int i = 0; i < c; i++) {
                    String nm = in.readUTF(), rs = in.readUTF();
                    if (rs.startsWith("/")) rs = rs.substring(1);
                    if (!has(rs)) continue;
                    a[k] = cleanName(nm, k);
                    b[k] = rs;
                    k++;
                }
            } catch (Throwable x) {
                // cc/i terpotong: pakai campaign yang utuh saja
            }
            cn = new String[k];
            cm = new String[k];
            for (int i = 0; i < k; i++) {
                cn[i] = a[i];
                cm[i] = b[i];
            }
            nc = k;
        } catch (Throwable x) {
            nc = 0;
        } finally {
            try {
                if (is != null) is.close();
            } catch (Throwable x) {
            }
        }
    }

    /** Muat data campaign ke-idx (meta cc/c, cc/c2, ...). Dipakai ulang bila idx sama dengan yang terakhir dimuat. */
    private static boolean load(int idx) {
        if (idx < 0 || idx >= nc) return false;
        if (loadedIdx == idx) return n > 0;
        loadedIdx = idx;
        n = 0;
        InputStream is = null;
        try {
            is = CCamp.class.getResourceAsStream("/" + cm[idx]);
            if (is == null) return false;
            DataInputStream in = new DataInputStream(is);
            if (in.readUnsignedByte() != 1) return false;
            int c = in.readUnsignedByte();
            if (c > MAXC) c = MAXC;
            String it = in.readUTF();
            String[] t = new String[c], b = new String[c], m = new String[c];
            int k = 0;
            try {
                for (; k < c; k++) {
                    t[k] = in.readUTF();
                    b[k] = in.readUTF();
                    m[k] = in.readUTF();
                }
            } catch (Throwable x) {
                // berkas terpotong: pakai misi yang utuh saja
            }
            if (k == 0) return false;
            intro = it;
            tt = t;
            bb = b;
            mm = m;
            n = k;
            return true;
        } catch (Throwable x) {
            n = 0;
            return false;
        } finally {
            try {
                if (is != null) is.close();
            } catch (Throwable x) {
            }
        }
    }

    /** Nama store progres campaign aktif: campaign 1 = aow2cc (progres lama tetap terbaca), campaign ke-k = aow2cc<k>. */
    private static String progName() {
        return ci <= 0 ? PROG : PROG + (ci + 1);
    }

    /** Stage 5: akhiran nama store SAVE pertempuran campaign aktif. e.an()/e.ao() membuat "aow21" + akhiran (lewat rmn.svn/ldn):
     *  campaign ke-k = aow21c<k> (k mulai 1). Terpisah dari Campaign bawaan (aow211), SELECT MAP (aow214) dan RANDOM MAP (aow21r). */
    public static String saveSuffix() {
        return "c" + (ci < 0 ? 1 : ci + 1);
    }

    /** Hapus SAVE pertempuran campaign aktif (misinya sudah selesai / kampanye diulang): save lama tak boleh dimuat ke misi lain. */
    private static void dropSave() {
        try {
            RecordStore.deleteRecordStore("aow21" + saveSuffix());
        } catch (Throwable x) {
        }
    }

    /** true bila campaign aktif punya SAVE pertempuran (store aow21c<k> ada dan berisi record). */
    public static boolean hasSave() {
        RecordStore rs = null;
        try {
            rs = RecordStore.openRecordStore("aow21" + saveSuffix(), false);
            return rs.getNumRecords() > 0;
        } catch (Throwable x) {
            return false;
        } finally {
            try {
                if (rs != null) rs.closeRecordStore();
            } catch (Throwable x) {
            }
        }
    }

    /** Dipanggil rmn.ccGo: true bila START ini adalah CONTINUE dari SAVE (bendera dibersihkan). */
    public static boolean takeLoad() {
        boolean b = pendLoad;
        pendLoad = false;
        return b;
    }

    /** Judul layar kampanye: nama campaign bila ada beberapa, selain itu CUSTOM CAMPAIGN. */
    public static String title() {
        return nc > 1 && ci >= 0 && ci < nc ? cn[ci] : "CUSTOM CAMPAIGN";
    }

    /** Nama campaign ke-k untuk layar daftar. */
    public static String name(int k) {
        return k >= 0 && k < nc ? cn[k] : "";
    }

    /** true bila ada lebih dari satu campaign (layar daftar dipakai). */
    public static boolean multi() {
        return nc > 1;
    }

    private static void readProg() {
        cur = 0;
        max = 0;
        RecordStore rs = null;
        try {
            rs = RecordStore.openRecordStore(progName(), true);
            if (rs.getNumRecords() > 0) {
                byte[] b = rs.getRecord(1);
                if (b != null && b.length >= 3 && b[0] == 1) {
                    cur = b[1] & 0xFF;
                    max = b[2] & 0xFF;
                    if (b.length >= 4 && (b[3] & 0xFF) < DN.length) diff = b[3] & 0xFF;   // kesulitan yang dipilih saat kampanye dimulai
                }
            }
        } catch (Throwable x) {
        } finally {
            try {
                if (rs != null) rs.closeRecordStore();
            } catch (Throwable x) {
            }
        }
        if (cur >= n) cur = 0;
        if (max > n) max = n;
    }

    private static void writeProg() {
        RecordStore rs = null;
        try {
            byte[] b = {1, (byte) cur, (byte) max, (byte) diff};
            rs = RecordStore.openRecordStore(progName(), true);
            if (rs.getNumRecords() == 0) rs.addRecord(b, 0, b.length);
            else rs.setRecord(1, b, 0, b.length);
        } catch (Throwable x) {
        } finally {
            try {
                if (rs != null) rs.closeRecordStore();
            } catch (Throwable x) {
            }
        }
    }

    /** Menyalin peta misi idx dari jar ke RMS aow2199 (rec 1) supaya e.e(99) (u = 106) memuatnya. */
    private static boolean stage(int idx) {
        InputStream is = null;
        RecordStore rs = null;
        try {
            is = CCamp.class.getResourceAsStream("/" + mm[idx]);
            if (is == null) return false;
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[1024];
            int r;
            while ((r = is.read(buf)) != -1) {
                bo.write(buf, 0, r);
                if (bo.size() > 20000) return false;
            }
            byte[] d = bo.toByteArray();
            if (d.length < 4) return false;
            int len = ((d[0] & 0xFF) << 8) | (d[1] & 0xFF);
            if (len > 19900 || len + 2 > d.length) return false;
            rs = RecordStore.openRecordStore(MAPSTORE, true);
            if (rs.getNumRecords() == 0) rs.addRecord(d, 0, d.length);
            else rs.setRecord(1, d, 0, d.length);
            return true;
        } catch (Throwable x) {
            return false;
        } finally {
            try {
                if (rs != null) rs.closeRecordStore();
            } catch (Throwable x) {
            }
            try {
                if (is != null) is.close();
            } catch (Throwable x) {
            }
        }
    }

    // ------------------------------------------------------------------ teks
    /** Huruf besar; hanya A-Z 0-9 spasi dan .,!?:-'/() yang lolos, sisanya jadi spasi. '&' dan baris baru = pecah baris. */
    public static String san(String s) {
        if (s == null) return "";
        s = s.toUpperCase();
        StringBuffer b = new StringBuffer(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '&' || c == '\n') b.append('\n');
            else if ((c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') || c == ' ' || ".,!?:-'/()".indexOf(c) >= 0) b.append(c);
            else b.append(' ');
        }
        return b.toString();
    }

    /** Bungkus kata ke baris <= w huruf (kata lebih panjang dipotong). Baris kosong antar paragraf dipertahankan. */
    public static String[] wrap(String s, int w) {
        Vector v = new Vector();
        int p = 0, len = s.length();
        while (p <= len) {
            int q = s.indexOf('\n', p);
            if (q < 0) q = len;
            para(s.substring(p, q), w, v);
            p = q + 1;
        }
        while (v.size() > 0 && ((String) v.lastElement()).length() == 0) v.removeElementAt(v.size() - 1);
        String[] r = new String[v.size()];
        v.copyInto(r);
        return r;
    }

    private static void para(String s, int w, Vector v) {
        StringBuffer ln = new StringBuffer();
        int i = 0, len = s.length();
        boolean any = false;
        while (i < len) {
            while (i < len && s.charAt(i) == ' ') i++;
            if (i >= len) break;
            int j = i;
            while (j < len && s.charAt(j) != ' ') j++;
            String wd = s.substring(i, j);
            i = j;
            any = true;
            while (wd.length() > w) {
                if (ln.length() > 0) {
                    v.addElement(ln.toString());
                    ln.setLength(0);
                }
                v.addElement(wd.substring(0, w));
                wd = wd.substring(w);
            }
            if (ln.length() == 0) ln.append(wd);
            else if (ln.length() + 1 + wd.length() <= w) ln.append(' ').append(wd);
            else {
                v.addElement(ln.toString());
                ln.setLength(0);
                ln.append(wd);
            }
        }
        if (ln.length() > 0) v.addElement(ln.toString());
        else if (!any) v.addElement("");
    }

    // ------------------------------------------------------------------ alur
    /** Dipanggil saat CUSTOM CAMPAIGN dipilih di menu CUSTOM GAME. Satu campaign: langsung ke alurnya; beberapa: layar daftar (LIST). */
    public static void open() {
        pend = false;
        pendLoad = false;
        fromAsk = false;
        fin = false;
        sel = 0;
        top = 0;
        loadIndex();
        if (nc <= 0) {
            msg = "NO CUSTOM CAMPAIGN";
            st = MSG;
            return;
        }
        if (nc > 1) {
            if (csel < 0 || csel >= nc) csel = 0;
            fixTop();
            st = LIST;
            return;
        }
        choose(0);
    }

    /** Pilih campaign k (OK di LIST, atau satu-satunya campaign): muat data + progres, lalu CONTINUE/NEW (ASK) atau DIFFICULTY. */
    private static void choose(int k) {
        fromAsk = false;
        ci = k;
        csel = k;
        sel = 0;
        top = 0;
        fin = false;
        if (!load(k)) {
            msg = "NO CUSTOM CAMPAIGN";
            st = MSG;
            return;
        }
        readProg();
        if (cur > 0 || hasSave()) st = ASK;     // ada progres ATAU save pertempuran (mis. save di Misi 1): tawarkan CONTINUE / NEW CAMPAIGN
        else difficulty();
    }

    /** Kembali ke layar daftar (dipanggil rmn sesudah layar CUSTOM GAME bawaan terpasang kembali). */
    public static void relist() {
        pend = false;
        pendLoad = false;
        sel = 0;
        top = 0;
        st = nc > 1 ? LIST : OFF;
    }

    private static void fixTop() {
        if (csel < ctop) ctop = csel;
        if (csel >= ctop + LV) ctop = csel - LV + 1;
        if (ctop > nc - LV) ctop = nc - LV;
        if (ctop < 0) ctop = 0;
    }

    /** Layar DIFFICULTY BAWAAN game (urutan alur: CUSTOM CAMPAIGN -> [CONTINUE/NEW] -> DIFFICULTY -> INTRO / MISSION). rmn memasang layarnya (di = 10). */
    private static void difficulty() {
        top = 0;                           // sel TIDAK diubah: kotak ASK pada frame pindah masih memakainya sebagai indeks item (0/1); kursor DIFFICULTY = bp game
        st = DIFF;
    }

    /** OK di layar DIFFICULTY bawaan: d = kursor game (0..4, urutan DN). Lanjut ke Intro (Misi 1) atau kartu MISSION. */
    public static void pick(int d) {
        if (st != DIFF) return;
        if (d < 0) d = 0;
        if (d >= DN.length) d = DN.length - 1;
        diff = d;
        writeProg();                       // CONTINUE nanti memakai kesulitan ini tanpa layar DIFFICULTY lagi
        if (cur == 0) intro();
        else card();
    }

    /** Back di layar DIFFICULTY bawaan: batalkan kampanye (rmn mengembalikan ke CUSTOM GAME). */
    public static void cancel() {
        st = OFF;
        pend = false;
        pendLoad = false;
    }

    private static void intro() {
        lines = wrap(san(intro), W);
        top = 0;
        st = INTRO;
    }

    private static void card() {
        quick = false;
        fillCard();
        top = 0;
        st = CARD;
    }

    /** Isi judul + briefing misi cur (tanpa mengganti layar); dipakai card() dan CONTINUE dari save (nama misi untuk e.J[99]). */
    private static void fillCard() {
        String[] h = wrap(san(tt[cur]), W);
        if (h.length == 0) h = new String[] {""};
        if (h.length > 2) {
            String[] c = {h[0], h[1]};
            h = c;
        }
        head = h;
        lines = wrap(san(bb[cur]), W);
    }

    /** Restart misi (Pause > Restart > OK): game menuju layar misi bawaan (di = 9) yang selalu berjudul "Extra Mission" untuk u = 106.
     *  Ganti dengan kartu MISSION misi yang sedang berjalan (sama seperti sebelum misi pertama kali dimulai); OK di kartu memulai ulang misi.
     *  true = kartu dipasang (st = CARD). */
    public static boolean restartCard() {
        if (st != RUN || tt == null || bb == null || cur < 0 || cur >= tt.length || cur >= bb.length) return false;
        card();
        quick = true;     // Back di kartu Restart = OK: langsung mulai ulang misi
        return true;
    }

    /** Baris yang terlihat sekaligus di INTRO / CARD. */
    public static int rows() {
        return rowsFor(st);
    }

    /** Sama seperti rows() untuk layar s (frame pindah: st sudah OFF tetapi kotak layar asal masih digambar). */
    public static int rowsFor(int s) {
        return s == CARD ? PAGE - head.length - 1 : PAGE;
    }

    /** Tombol dalam layar kampanye (kode seperti rmn.ky: 2 atas, 8 bawah, 5/10 OK, 11 Back). */
    public static int key(int k) {
        boolean ok = k == 5 || k == 10, back = k == 11;
        switch (st) {
            case MSG:
                if (ok || back) st = nc > 1 ? LIST : OFF;
                return R_EAT;
            case LIST:
                if (k == 2 || k == 8) {
                    csel = (csel + (k == 8 ? 1 : nc - 1)) % nc;
                    fixTop();
                } else if (back) st = OFF;
                else if (ok) choose(csel);
                return R_EAT;
            case ASK:
                if (pend) return R_EAT;
                if (k == 2 || k == 8) sel ^= 1;
                else if (back) st = nc > 1 ? LIST : OFF;
                else if (ok) {
                    if (sel != 0) {      // NEW CAMPAIGN: progres kembali ke Misi 1 (Intro akan tampil sesudah DIFFICULTY)
                        cur = 0;
                        writeProg();
                        dropSave();
                        difficulty();
                    } else if (hasSave() && stage(cur)) {
                        // CONTINUE dengan SAVE: muat save pertempuran misi ini (peta misi cur dipasang ulang dulu supaya sesuai save),
                        // tanpa kartu MISSION. rmn.ccGo memuat peta lalu save (urutan LOAD bawaan game).
                        fillCard();
                        pendLoad = true;
                        pend = true;
                        return R_START;
                    } else {
                        card();          // CONTINUE tanpa save: kartu MISSION (cur + 1) lalu misi dari awal; DIFFICULTY hanya sekali di awal kampanye
                        fromAsk = true;  // Back di kartu ini kembali ke layar CONTINUE / NEW CAMPAIGN
                    }
                }
                return R_EAT;
            case DIFF:
                return R_PASS;     // layar DIFFICULTY bawaan game (di = 10): tombol ditangani rmn.ky, yang memanggil pick() / cancel()
            case INTRO:
            case CARD:
                if (pend) return R_EAT;
                if (k == 2 || k == 8) {
                    int mx = lines.length - rows();
                    if (mx < 0) mx = 0;
                    top += k == 8 ? 3 : -3;
                    if (top > mx) top = mx;
                    if (top < 0) top = 0;
                } else if (back && !(st == CARD && quick)) {
                    if (st == CARD && fromAsk) {     // kembali ke layar CONTINUE / NEW CAMPAIGN (judul campaign)
                        fromAsk = false;
                        sel = 0;
                        st = ASK;
                    } else st = OFF;
                } else if (ok || back) {       // back hanya sampai sini bila kartu quick: sama dengan OK
                    fromAsk = false;
                    if (st == INTRO) card();
                    else {
                        if (!stage(cur)) {
                            msg = "MAP LOAD ERROR";
                            st = MSG;
                            return R_EAT;
                        }
                        pend = true;       // st tetap CARD sampai gate() mengambil alih (layar bawah tak sempat terlihat)
                        return R_START;
                    }
                }
                return R_EAT;
            case WON:
                if (ok) {
                    if (fin) st = TBC;
                    else {
                        fromAsk = false;
                        card();
                        quick = true;   // Back di kartu misi berikutnya = OK: langsung lanjut main
                    }       // Misi berikutnya: kartu, lalu OK langsung main (kesulitan sama)
                }
                return R_EAT;
            case TBC:
                if (ok || back) {
                    st = OFF;
                    return R_EXIT;
                }
                return R_EAT;
            default:
                return R_PASS;
        }
    }

    /** Misi aktif menang: naikkan progres, simpan. st = WON: popup MISSION COMPLETE! bawaan game tampil sendiri; OK (rmn.ky) -> kartu / TBC. */
    public static void win() {
        last = cur;
        cur++;
        if (cur >= n) {
            fin = true;
            cur = 0;
            max = n;
        } else {
            fin = false;
            if (cur > max) max = cur;
        }
        writeProg();
        dropSave();          // save pertempuran milik misi yang baru menang; peta aow2199 berikutnya misi lain
        st = WON;
    }

    /** gate() sudah mengambil alih: misi berjalan. */
    public static void running() {
        pend = false;
        st = RUN;
    }

    public static void reset() {
        st = OFF;
        pend = false;
        pendLoad = false;
    }
}
