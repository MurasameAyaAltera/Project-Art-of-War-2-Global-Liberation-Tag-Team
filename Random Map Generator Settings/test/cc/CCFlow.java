// KUNO (Stage 2A): alur lama (DIFFICULTY bawaan game setelah kartu misi). Stage 2B memakai test/cc/unit.sh (CCUnit, mesin keadaan CCamp, lulus 32/32).
// CCFlow butuh runtime stub MIDP lengkap (tools/gen_midp.py + midp/) yang TIDAK ikut zip Stage 2B; perbarui dulu ke alur baru sebelum dipakai ulang.
import javax.microedition.lcdui.*;
import javax.microedition.rms.RecordStore;
import java.lang.reflect.*;
import java.io.*;
import javax.imageio.ImageIO;
import crk.CCamp;

/** Uji alur Custom Campaign: menu 4 item, intro (paging), title card, DIFFICULTY + Back, 3 misi (menang disimulasikan di.25),
 *  CONTINUE / NEW CAMPAIGN, TO BE CONTINUED, byte 371 aow212 (S) tetap, abort ke menu utama. */
public class CCFlow {
    static volatile java.awt.image.BufferedImage last;
    static Canvas cur() { return (Canvas) Display.current; }
    static void key(int k, int wait) throws Exception { cur().press(k); Thread.sleep(40); cur().release(k); Thread.sleep(wait); }
    static e E() { return ((a) cur()).A; }
    static Field rf(String n) throws Exception { Field f = Class.forName("rmn").getDeclaredField(n); f.setAccessible(true); return f; }
    static int md() throws Exception { return (Integer) rf("mode").get(null); }
    static int ns() throws Exception { return (Integer) rf("nsel").get(null); }
    static int fails; static byte[] snap;
    static String diff() { byte[] n = RecordStore.peek("aow212"); StringBuilder sb = new StringBuilder(); for (int i = 0; i < Math.min(n.length, snap.length); i++) if (n[i] != snap[i]) sb.append(i + ":" + snap[i] + "->" + n[i] + " "); return sb + "(len " + snap.length + "/" + n.length + ")"; }
    static void chk(String n, boolean ok) { System.out.println((ok ? "LULUS " : "GAGAL ") + n); if (!ok) fails++; }
    static void shot(String n) throws Exception { Thread.sleep(500); synchronized (Canvas.screen) { ImageIO.write(last, "png", new File(System.getProperty("shots", "shots") + "/" + n + ".png")); } }
    static boolean until(java.util.function.BooleanSupplier c, int ms) throws Exception { long dl = System.currentTimeMillis() + ms; while (!c.getAsBoolean() && System.currentTimeMillis() < dl) Thread.sleep(20); return c.getAsBoolean(); }
    static byte[] res(String n) throws Exception { InputStream is = CCFlow.class.getResourceAsStream("/" + n); if (is == null) return null; ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[4096]; int r; while ((r = is.read(b)) > 0) o.write(b, 0, r); return o.toByteArray(); }
    static boolean same(byte[] a, byte[] b) { return a != null && b != null && java.util.Arrays.equals(a, b); }
    static String prog() { byte[] p = RecordStore.peek("aow2cc"); return p == null ? "-" : (p[0] + "," + p[1] + "," + p[2]); }
    static int b371() { byte[] p = RecordStore.peek("aow212"); return p == null || p.length <= 371 ? -999 : p[371]; }

    /** Posisi byte S di record aow212 pada keadaan sekarang (dicari dengan dua nilai penanda); S dikembalikan. */
    static int sOff() throws Exception {
        e E = E(); int keep = E.S;
        E.S = 90; E.al(); byte[] A = RecordStore.peek("aow212").clone();
        E.S = 33; E.al(); byte[] B = RecordStore.peek("aow212").clone();
        E.S = keep; E.al();
        for (int i = 0; i < Math.min(A.length, B.length); i++) if (A[i] == 90 && B[i] == 33) return i;
        return -1;
    }
    /** Cek: rec (record aow212 yang ditulis saat menang) berisi S asli di posisi S, dan E.S == s0. */
    static void chkS(String n, byte[] rec, int s0) throws Exception {
        int off = sOff(); boolean ok = off >= 0 && rec != null && off < rec.length && rec[off] == s0 && E().S == s0;
        chk(n + " (S di offset " + off + " = " + (off >= 0 && off < rec.length ? rec[off] : -1) + ", asli " + s0 + ")", ok);
    }
    static void toCampaign() throws Exception {   // dari NEW GAME (di=6) ke item CUSTOM CAMPAIGN
        for (int i = 0; i < 8 && ns() != 2; i++) key(-2, 250);
    }
    static void openCamp() throws Exception { toCampaign(); key(-5, 500); }
    /** Dari CARD: OK (mulai misi) -> tunggu gate() mengambil alih (st == RUN). */
    static boolean startMission() throws Exception { key(-5, 300); return until(() -> CCamp.st == CCamp.RUN, 5000); }
    static void win(int fake) throws Exception { E().S = fake; E().di = 25; }

    public static void main(String[] x) throws Exception {
        Thread wd = new Thread(() -> { try { Thread.sleep(200000); } catch (Exception ex) {} System.out.println("WATCHDOG: uji macet"); System.exit(99); }); wd.setDaemon(true); wd.start();
        boolean none = x.length > 0 && x[0].equals("none");
        Class<?> c = Class.forName("aow2"); Object m = c.getDeclaredConstructor().newInstance();
        Method sa = c.getDeclaredMethod("startApp"); sa.setAccessible(true); sa.invoke(m);
        Canvas.probe = img -> { java.awt.image.BufferedImage cc = new java.awt.image.BufferedImage(240, 320, 2); cc.getGraphics().drawImage(img, 0, 0, null); last = cc; };
        Thread.sleep(6000); for (int i = 0; i < 5; i++) key(-5, 1200);
        e E = E();
        for (int i = 0; i < 100; i++) E.I[i] = -1;
        E.I[0] = 16; E.J[0] = "RANDOM MAP"; E.I[1] = 1; E.J[1] = "FORD"; E.I[2] = 2; E.J[2] = "ENCIRCLED";
        while (E.bp != 1) key(-2, 300); key(-5, 1200);
        chk("Custom Game membuka NEW GAME (di=6), kursor awal 0", E.di == 6 && ns() == 0);
        // ---- menu 4 item
        key(-2, 300); key(-2, 300); chk("Bawah x2: kursor CUSTOM CAMPAIGN (2)", ns() == 2 && E.bp == 0 && E.di == 6);
        shot("c0_menu_campaign");
        key(-2, 300); chk("Bawah: RECORD (3)", ns() == 3); shot("c0_menu_record");
        key(-2, 300); chk("Bawah: melingkar ke 0 (4 item)", ns() == 0);
        key(-1, 300); chk("Atas dari 0: RECORD (3)", ns() == 3);
        key(-5, 700); chk("OK di RECORD: layar RECORD (mode 4)", md() == 4); key(-5, 500); chk("OK menutup RECORD", md() == 0 && E.di == 6);
        key(-1, 300); chk("Atas: kembali ke CUSTOM CAMPAIGN (2)", ns() == 2);
        key(-1, 300); chk("Atas: RANDOM MAP (1) dan slot Random tersembunyi", ns() == 1 && E.I[0] == -1);
        key(-5, 600); chk("RANDOM MAP: kotak START/SETTINGS (mode MAIN)", md() == 1); key(35, 500); chk("Back: NEW GAME", md() == 0 && E.di == 6);
        key(-2, 300);
        int s0 = E.S, h0 = E.H, ss0 = E.s;
        E.al(); int b0 = b371();
        int off0 = sOff(); System.out.println("  offset byte S di record aow212 (menu) = " + off0);
        chk("offset S di menu = 371 (sesuai spesifikasi)", off0 == 371);
        System.out.println("  S awal=" + s0 + " H=" + h0 + " s=" + ss0 + " aow212[371]=" + b0 + " (panjang rec " + (RecordStore.peek("aow212") == null ? -1 : RecordStore.peek("aow212").length) + ")");
        chk("aow212 ada dan byte 371 terbaca", b0 != -999);

        if (none) {
            openCamp();
            chk("Tanpa cc/c: layar NO CUSTOM CAMPAIGN (st=MSG)", CCamp.st == CCamp.MSG && CCamp.msg.equals("NO CUSTOM CAMPAIGN"));
            shot("n0_no_campaign");
            key(-5, 500); chk("OK: kembali ke CUSTOM GAME (di=6, st=OFF)", CCamp.st == CCamp.OFF && E.di == 6 && md() == 0 && ns() == 2);
            System.out.println(fails == 0 ? "SEMUA LULUS" : fails + " GAGAL"); System.exit(fails);
        }

        // ---- intro, paging
        chk("belum ada progres (aow2cc kosong)", prog().equals("-"));
        key(-5, 500);
        chk("OK di CUSTOM CAMPAIGN: layar INTRO", CCamp.st == CCamp.INTRO && md() == 0 && E.di == 6);
        boolean ok20 = true, clean = true;
        for (String l : CCamp.lines) { if (l.length() > 20) ok20 = false; if (!l.equals(CCamp.san(l)) || l.indexOf('&') >= 0 || !l.equals(l.toUpperCase())) clean = false; }
        System.out.println("  intro " + CCamp.lines.length + " baris, halaman " + CCamp.rows() + " baris");
        chk("intro > 1 halaman, semua baris <= 20 huruf", CCamp.lines.length > CCamp.rows() && ok20);
        chk("intro bersih: huruf besar, tanpa karakter terlarang ('&' jadi pecah baris)", clean);
        shot("c1_intro");
        key(-2, 300); chk("Bawah: gulir intro 3 baris", CCamp.top == 3);
        shot("c1_intro_scroll");
        for (int i = 0; i < 20; i++) key(-2, 60);
        chk("Gulir bawah dibatasi (tidak melewati akhir)", CCamp.top == CCamp.lines.length - CCamp.rows());
        shot("c1_intro_end");
        for (int i = 0; i < 20; i++) key(-1, 60);
        chk("Gulir atas kembali ke 0", CCamp.top == 0);
        // ---- title card
        key(-5, 500);
        chk("OK: Title Card MISSION 1", CCamp.st == CCamp.CARD && CCamp.cur == 0 && CCamp.head.length >= 1 && CCamp.head[0].equals("FIRST CONTACT"));
        shot("c2_card1");
        key(35, 500); chk("Back di Title Card: kembali ke CUSTOM GAME", CCamp.st == CCamp.OFF && E.di == 6 && ns() == 2);
        shot("c2_back_menu");
        openCamp(); key(-5, 500);
        chk("buka lagi: INTRO lalu CARD 1", CCamp.st == CCamp.CARD && CCamp.cur == 0);
        // ---- Misi 1 -> layar DIFFICULTY
        chk("OK di Title Card: gate() memulai misi (st=RUN)", startMission());
        Thread.sleep(600);
        chk("Misi 1: layar DIFFICULTY (di=10, u=106, H=1, s=106)", E.di == 10 && E.u == 106 && E.H == 1 && E.s == 106);
        chk("peta misi 1 (cc/m1) tertulis ke RMS aow2199", same(RecordStore.peek("aow2199"), res("cc/m1")));
        shot("c3_difficulty");
        key(35, 800);
        chk("Back di DIFFICULTY misi: kembali bersih ke CUSTOM GAME (di=6, st=OFF, mode OFF, kursor 2)", E.di == 6 && CCamp.st == CCamp.OFF && md() == 0 && ns() == 2);
        chk("H, s, S dipulihkan", E.H == h0 && E.s == ss0 && E.S == s0);
        shot("c3_back_to_menu");
        // ---- kampanye penuh
        openCamp(); chk("INTRO lagi (progres 0)", CCamp.st == CCamp.INTRO); key(-5, 400); chk("CARD 1", CCamp.st == CCamp.CARD && CCamp.cur == 0);
        chk("start misi 1", startMission()); Thread.sleep(600); chk("DIFFICULTY lagi (di=10)", E.di == 10 && E.u == 106);
        win(77);                      // meniru game: menang (di=25) dan S berubah
        chk("Menang misi 1: MISSION COMPLETE (st=WON)", until(() -> CCamp.st == CCamp.WON, 3000));
        Thread.sleep(300); chkS("Misi 1 menang: S dipulihkan, record aow212 aman", RecordStore.peek("aow212").clone(), s0);
        chk("progres tersimpan [1,1,1] dan cur=1", prog().equals("1,1,1") && CCamp.cur == 1);
        shot("c4_won1");
        key(-5, 500); chk("OK: Title Card MISSION 2", CCamp.st == CCamp.CARD && CCamp.cur == 1 && CCamp.head[0].equals("CRATER RUN"));
        shot("c4_card2");
        chk("OK: Misi 2 dimulai (st=RUN)", startMission()); Thread.sleep(800);
        chk("peta misi 2 (cc/m2) tertulis ke RMS aow2199", same(RecordStore.peek("aow2199"), res("cc/m2")));
        chk("Misi 2: layar DIFFICULTY (di=10, u=106, H=1, s=106)", E.di == 10 && E.u == 106 && E.H == 1 && E.s == 106);
        shot("c5_mission2");
        win(88);
        chk("Menang misi 2: st=WON", until(() -> CCamp.st == CCamp.WON, 3000));
        Thread.sleep(300); chkS("Misi 2 menang: S dipulihkan, record aow212 aman", RecordStore.peek("aow212").clone(), s0); chk("progres [1,2,2]", prog().equals("1,2,2"));
        key(-5, 500); chk("Title Card MISSION 3", CCamp.st == CCamp.CARD && CCamp.cur == 2);
        shot("c5_card3");
        chk("Misi 3 mulai", startMission()); Thread.sleep(800); chk("Misi 3: DIFFICULTY (di=10)", E.di == 10 && E.u == 106);
        chk("peta misi 3 (cc/m3) tertulis ke RMS aow2199", same(RecordStore.peek("aow2199"), res("cc/m3")));
        win(99);
        chk("Menang misi 3 (terakhir): st=WON, fin", until(() -> CCamp.st == CCamp.WON, 3000) && CCamp.fin);
        Thread.sleep(300); chkS("Misi 3 menang: S dipulihkan, record aow212 aman", RecordStore.peek("aow212").clone(), s0); chk("progres tamat [1,0,3]", prog().equals("1,0,3"));
        shot("c6_won3");
        key(-5, 500); chk("OK: layar TO BE CONTINUED... (st=TBC)", CCamp.st == CCamp.TBC);
        shot("c6_tbc");
        key(-5, 600);
        chk("OK: kembali ke CUSTOM GAME (di=6, st=OFF, kursor 2)", CCamp.st == CCamp.OFF && E.di == 6 && md() == 0 && ns() == 2);
        E.al(); Thread.sleep(100);
        chk("H, s, S kembali; byte 371 aow212 sama dengan awal (keadaan menu sama)", E.H == h0 && E.s == ss0 && E.S == s0 && b371() == b0);
        shot("c6_menu");
        // ---- CONTINUE / NEW CAMPAIGN
        openCamp(); chk("setelah tamat: progres 0, INTRO", CCamp.st == CCamp.INTRO && CCamp.cur == 0);
        key(-5, 400); chk("start misi 1", startMission()); Thread.sleep(600); win(55);
        chk("menang misi 1", until(() -> CCamp.st == CCamp.WON, 3000)); key(-5, 400);
        chk("Title Card MISSION 2 lalu Back ke menu (progres 1 tersimpan)", CCamp.st == CCamp.CARD && CCamp.cur == 1); key(35, 400);
        chk("kembali ke CUSTOM GAME dan progres [1,1,3]", CCamp.st == CCamp.OFF && E.di == 6 && prog().equals("1,1,3") && E.S == s0 && E.H == h0);
        openCamp(); chk("ada progres: layar CONTINUE / NEW CAMPAIGN (st=ASK, kursor CONTINUE)", CCamp.st == CCamp.ASK && CCamp.sel == 0);
        shot("c7_ask");
        key(-2, 300); chk("Bawah: NEW CAMPAIGN", CCamp.sel == 1); key(-1, 300); chk("Atas: CONTINUE", CCamp.sel == 0);
        key(-5, 400); chk("CONTINUE: Title Card MISSION 2", CCamp.st == CCamp.CARD && CCamp.cur == 1);
        key(35, 400); openCamp(); key(-2, 300); key(-5, 400);
        chk("NEW CAMPAIGN: INTRO, progres kembali ke 0", CCamp.st == CCamp.INTRO && CCamp.cur == 0 && prog().startsWith("1,0,"));
        shot("c7_new_intro");
        key(35, 400); chk("Back di INTRO: CUSTOM GAME", CCamp.st == CCamp.OFF && E.di == 6);
        // ---- abort: keluar ke menu utama saat misi berjalan
        openCamp(); key(-5, 400); chk("start misi 1 (abort)", startMission()); Thread.sleep(600);
        E.S = 123; E.di = 0;
        chk("Keluar ke menu utama (di=0): st=OFF, H dan s dipulihkan, S dipulihkan", until(() -> CCamp.st == CCamp.OFF, 3000) && E.H == h0 && E.s == ss0 && E.S == s0);
        System.out.println(fails == 0 ? "SEMUA LULUS" : fails + " GAGAL"); System.exit(fails);
    }
}
