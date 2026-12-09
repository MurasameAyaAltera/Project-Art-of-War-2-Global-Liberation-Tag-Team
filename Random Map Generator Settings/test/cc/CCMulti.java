import crk.CCamp;
import javax.microedition.rms.RecordStore;
import java.util.Arrays;

/** Uji multi campaign (layar LIST, progres terpisah per campaign). Jar harus berisi cc/i: [MIRROR WAR (cc/c, 10 misi), DEMO CAMPAIGN (cc/c2, 3 misi)].
 *  Argumen "bad": jar dengan cc/i [MIRROR WAR, GHOST (resource tak ada), DEMO CAMPAIGN]. Jalankan lewat test/cc/multi.sh. */
public class CCMulti {
    static int fails;
    static void chk(String n, boolean ok) { System.out.println((ok ? "LULUS " : "GAGAL ") + n); if (!ok) fails++; }
    static String prog(String s) { byte[] p = RecordStore.peek(s); return p == null ? "-" : (p[0] + "," + p[1] + "," + p[2]); }
    static int OK = 5, BACK = 11, UP = 2, DOWN = 8;
    static byte[] res(String n) throws Exception { try (java.io.InputStream is = CCMulti.class.getResourceAsStream("/" + n)) { return is == null ? null : is.readAllBytes(); } }

    public static void main(String[] a) throws Exception {
        if (a.length > 0 && a[0].equals("bad")) { bad(); return; }
        CCamp.open();
        chk("open: layar LIST, 2 campaign, kursor 0", CCamp.st == CCamp.LIST && CCamp.nc == 2 && CCamp.csel == 0 && CCamp.multi());
        chk("nama campaign dari cc/i", CCamp.name(0).equals("MIRROR WAR") && CCamp.name(1).equals("DEMO CAMPAIGN"));
        int r = CCamp.key(DOWN); chk("bawah: kursor 1, R_EAT", CCamp.csel == 1 && r == CCamp.R_EAT);
        CCamp.key(DOWN); chk("bawah dari terakhir: kembali ke 0 (putar)", CCamp.csel == 0);
        CCamp.key(UP); chk("atas dari pertama: ke terakhir (1)", CCamp.csel == 1);
        CCamp.key(BACK); chk("Back di LIST: OFF (kembali ke CUSTOM GAME)", CCamp.st == CCamp.OFF);

        // ---- campaign 2 (DEMO), tanpa progres: DIFFICULTY -> INTRO -> kartu -> start, peta cc/m2_1
        CCamp.open(); chk("open lagi: LIST, kursor ingat pilihan terakhir (1)", CCamp.st == CCamp.LIST && CCamp.csel == 1);
        CCamp.key(OK); chk("OK campaign 2 tanpa progres: DIFFICULTY, judul = DEMO CAMPAIGN", CCamp.st == CCamp.DIFF && CCamp.title().equals("DEMO CAMPAIGN") && CCamp.n == 3);
        CCamp.cancel(); CCamp.relist(); chk("cancel DIFFICULTY + relist: kembali ke LIST", CCamp.st == CCamp.LIST && CCamp.csel == 1);
        CCamp.key(OK); CCamp.pick(2); chk("pick(2): INTRO campaign 2, diff HARD", CCamp.st == CCamp.INTRO && CCamp.diff == 2 && prog("aow2cc2").startsWith("1,0,"));
        CCamp.key(OK); r = CCamp.key(OK);
        chk("kartu MISSION 1 -> R_START, peta cc/m2_1 di aow2199", r == CCamp.R_START && Arrays.equals(RecordStore.peek("aow2199"), res("cc/m2_1")));
        CCamp.running(); CCamp.win();
        chk("menang misi 1: progres campaign 2 = 1,1,1; progres campaign 1 (aow2cc) TIDAK tersentuh", prog("aow2cc2").equals("1,1,1") && prog("aow2cc").equals("-"));
        CCamp.key(OK); CCamp.reset();

        // ---- campaign 1 (MIRROR WAR) punya progres sendiri
        CCamp.open(); CCamp.key(UP); chk("kursor ke campaign 1", CCamp.csel == 0);
        CCamp.key(OK); chk("campaign 1 tanpa progres: DIFFICULTY (progres campaign 2 tidak bocor), n = 10", CCamp.st == CCamp.DIFF && CCamp.n == 10 && CCamp.cur == 0 && CCamp.title().equals("MIRROR WAR"));
        CCamp.pick(1); CCamp.key(OK); r = CCamp.key(OK);
        chk("mulai campaign 1: peta cc/m1", r == CCamp.R_START && Arrays.equals(RecordStore.peek("aow2199"), res("cc/m1")));
        CCamp.running(); CCamp.win();
        chk("progres campaign 1 di aow2cc = 1,1,1; campaign 2 tetap 1,1,1", prog("aow2cc").equals("1,1,1") && prog("aow2cc2").equals("1,1,1"));
        CCamp.key(OK); CCamp.key(OK); CCamp.running(); CCamp.win(); CCamp.reset();
        chk("campaign 1 maju ke misi 3 (1,2,2); campaign 2 tetap", prog("aow2cc").equals("1,2,2") && prog("aow2cc2").equals("1,1,1"));

        // ---- ASK per campaign + Back kembali ke LIST
        CCamp.open(); chk("LIST kursor di campaign 1 (terakhir dimainkan)", CCamp.st == CCamp.LIST && CCamp.csel == 0);
        CCamp.key(DOWN); CCamp.key(OK);
        chk("campaign 2 punya progres: ASK, MISSION 2 OF 3", CCamp.st == CCamp.ASK && CCamp.cur == 1 && CCamp.n == 3 && CCamp.sel == 0);
        CCamp.key(BACK); chk("Back di ASK: kembali ke LIST (bukan keluar)", CCamp.st == CCamp.LIST && CCamp.csel == 1);
        CCamp.key(OK); CCamp.key(OK); chk("CONTINUE campaign 2: kartu MISSION 2, tanpa DIFFICULTY, diff HARD", CCamp.st == CCamp.CARD && CCamp.cur == 1 && CCamp.diff == 2);
        CCamp.key(OK); chk("start misi 2: peta cc/m2_2", Arrays.equals(RecordStore.peek("aow2199"), res("cc/m2_2")));
        CCamp.running(); CCamp.win(); CCamp.key(OK); CCamp.key(OK); CCamp.running(); CCamp.win();
        chk("misi terakhir campaign 2: WON + fin, tamat 1,0,3; campaign 1 tetap 1,2,2", CCamp.st == CCamp.WON && CCamp.fin && prog("aow2cc2").equals("1,0,3") && prog("aow2cc").equals("1,2,2"));
        CCamp.key(OK); r = CCamp.key(OK); chk("TBC -> R_EXIT (Menu Utama)", r == CCamp.R_EXIT && CCamp.st == CCamp.OFF);

        // ---- campaign 1 ASK -> NEW CAMPAIGN -> DIFFICULTY; Back di INTRO/kartu (kembali ke daftar lewat relist)
        CCamp.open(); CCamp.key(UP); CCamp.key(OK); chk("campaign 1: ASK (MISSION 3 OF 10)", CCamp.st == CCamp.ASK && CCamp.cur == 2 && CCamp.n == 10);
        CCamp.key(DOWN); CCamp.key(OK); chk("NEW CAMPAIGN campaign 1: progres 1,0,x dan DIFFICULTY; campaign 2 tak berubah", CCamp.st == CCamp.DIFF && prog("aow2cc").startsWith("1,0,") && prog("aow2cc2").equals("1,0,3"));
        CCamp.pick(1); CCamp.key(BACK); CCamp.relist(); chk("Back di INTRO lalu relist: LIST", CCamp.st == CCamp.LIST);

        // ---- 8 campaign: gulir daftar (jendela 5 baris)
        System.out.println(fails == 0 ? "SEMUA LULUS" : fails + " GAGAL"); System.exit(fails);
    }

    static void bad() throws Exception {
        CCamp.open();
        chk("cc/i dengan resource hilang: campaign GHOST dibuang, tersisa 2", CCamp.nc == 2 && CCamp.name(0).equals("MIRROR WAR") && CCamp.name(1).equals("DEMO CAMPAIGN") && CCamp.st == CCamp.LIST);
        System.out.println(fails == 0 ? "SEMUA LULUS" : fails + " GAGAL"); System.exit(fails);
    }
}
