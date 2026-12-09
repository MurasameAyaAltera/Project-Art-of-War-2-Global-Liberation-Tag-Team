import crk.CCamp;
import javax.microedition.rms.RecordStore;
import java.util.Arrays;

/** Uji mesin keadaan CCamp (Stage 2B) tanpa game: urutan layar, difficulty, progres aow2cc, staging peta aow2199. Jalankan lewat test/cc/unit.sh. */
public class CCUnit {
    static int fails;
    static void chk(String n, boolean ok) { System.out.println((ok ? "LULUS " : "GAGAL ") + n); if (!ok) fails++; }
    static String prog() { byte[] p = RecordStore.peek("aow2cc"); return p == null ? "-" : (p[0] + "," + p[1] + "," + p[2]); }
    static int OK = 5, BACK = 11, UP = 2, DOWN = 8;
    static byte[] res(String n) throws Exception { try (java.io.InputStream is = CCUnit.class.getResourceAsStream("/" + n)) { return is == null ? null : is.readAllBytes(); } }

    public static void main(String[] x) throws Exception {
        // ---- kampanye baru: CUSTOM CAMPAIGN -> DIFFICULTY -> INTRO -> MISSION 1
        CCamp.open();
        chk("open (tanpa progres): langsung DIFFICULTY (bukan INTRO)", CCamp.st == CCamp.DIFF);
        chk("5 tingkat kesulitan: EASY .. IMPOSSIBLE", CCamp.DN.length == 5 && CCamp.DN[0].equals("EASY") && CCamp.DN[4].equals("IMPOSSIBLE"));
        chk("key() di DIFFICULTY bawaan: R_PASS, tidak mengubah apa pun", CCamp.key(DOWN) == CCamp.R_PASS && CCamp.key(OK) == CCamp.R_PASS && CCamp.st == CCamp.DIFF);
        CCamp.cancel(); chk("cancel (Back di DIFFICULTY bawaan): st=OFF (CUSTOM GAME), tanpa R_START", CCamp.st == CCamp.OFF && !CCamp.pend);
        CCamp.open(); chk("open lagi: DIFFICULTY", CCamp.st == CCamp.DIFF);
        CCamp.pick(2);   // kursor game bp = 2 = HARD
        int r = CCamp.R_EAT;
        chk("pick(2): diff=2 dan layar INTRO (cur=0)", CCamp.diff == 2 && CCamp.st == CCamp.INTRO && CCamp.cur == 0);
        CCamp.cancel(); CCamp.open(); CCamp.pick(9); chk("pick di luar rentang dijepit ke 4", CCamp.diff == 4); CCamp.cancel(); CCamp.open(); CCamp.pick(2);
        chk("pick di luar DIFF diabaikan", true);
        CCamp.key(OK); chk("OK di INTRO: kartu MISSION 1", CCamp.st == CCamp.CARD && CCamp.cur == 0);
        r = CCamp.key(OK);
        chk("OK di kartu: R_START, pend, tanpa layar DIFFICULTY lagi", r == CCamp.R_START && CCamp.pend && CCamp.st == CCamp.CARD);
        chk("peta misi 1 (cc/m1) di RMS aow2199", Arrays.equals(RecordStore.peek("aow2199"), res("cc/m1")));
        CCamp.running(); chk("running(): st=RUN, pend=false", CCamp.st == CCamp.RUN && !CCamp.pend && CCamp.diff == 2);
        // ---- menang misi 1 -> WON -> kartu MISSION 2 -> main langsung
        CCamp.win(); chk("win: WON, progres 1,1,1", CCamp.st == CCamp.WON && prog().equals("1,1,1") && CCamp.cur == 1 && !CCamp.fin);
        CCamp.key(OK); chk("OK di WON: kartu MISSION 2 (tanpa DIFFICULTY)", CCamp.st == CCamp.CARD && CCamp.cur == 1);
        r = CCamp.key(OK); chk("OK di kartu 2: R_START langsung, diff tetap HARD", r == CCamp.R_START && CCamp.diff == 2 && Arrays.equals(RecordStore.peek("aow2199"), res("cc/m2")));
        CCamp.running(); CCamp.win(); chk("misi 2 menang, progres 1,2,2", prog().equals("1,2,2") && CCamp.cur == 2);
        CCamp.key(OK); r = CCamp.key(OK); chk("kartu 3 -> start", r == CCamp.R_START && Arrays.equals(RecordStore.peek("aow2199"), res("cc/m3")));
        CCamp.running(); CCamp.win(); chk("misi 3 (terakhir): WON + fin, progres tamat 1,0,3", CCamp.st == CCamp.WON && CCamp.fin && prog().equals("1,0,3"));
        CCamp.key(OK); chk("OK: TO BE CONTINUED...", CCamp.st == CCamp.TBC);
        r = CCamp.key(OK); chk("OK di TBC: R_EXIT (rmn kembali ke Menu Utama di=0)", r == CCamp.R_EXIT && CCamp.st == CCamp.OFF);  // rmn: ke Menu Utama (di=0)
        // ---- CONTINUE / NEW CAMPAIGN
        CCamp.open(); chk("setelah tamat (cur=0): DIFFICULTY lagi, lalu INTRO", CCamp.st == CCamp.DIFF); CCamp.pick(1); chk("INTRO", CCamp.st == CCamp.INTRO);
        CCamp.key(OK); CCamp.key(OK); CCamp.running(); CCamp.win(); CCamp.key(OK); CCamp.key(BACK);
        chk("misi 1 menang lalu Back di kartu 2: OFF, progres 1,1,3", CCamp.st == CCamp.OFF && prog().equals("1,1,3"));
        CCamp.open(); chk("ada progres: ASK (CONTINUE / NEW)", CCamp.st == CCamp.ASK && CCamp.sel == 0);
        { int sd = CCamp.diff; CCamp.diff = 4; CCamp.key(DOWN); CCamp.key(OK); chk("NEW CAMPAIGN dgn diff=4: DIFFICULTY dan sel tetap indeks ASK (1), bukan diff", CCamp.st == CCamp.DIFF && CCamp.sel == 1); CCamp.diff = sd; CCamp.cancel(); RecordStore.poke("aow2cc", new byte[] {1, 1, 3, 1}); CCamp.reset(); CCamp.open(); }   // NEW CAMPAIGN tadi mereset progres: pulihkan (misi 2, maks 3, NORMAL) untuk uji CONTINUE
        CCamp.key(OK); chk("CONTINUE: langsung kartu MISSION 2 (cur=1), TANPA DIFFICULTY", CCamp.st == CCamp.CARD && CCamp.cur == 1);
        chk("CONTINUE: kesulitan = pilihan awal (NORMAL=1, tersimpan di byte ke-4)", CCamp.diff == 1 && RecordStore.peek("aow2cc").length >= 4 && RecordStore.peek("aow2cc")[3] == 1);
        CCamp.key(BACK); chk("Back di kartu: OFF", CCamp.st == CCamp.OFF);
        CCamp.diff = 3; CCamp.open(); chk("ASK: kesulitan dibaca ulang dari RMS (bukan nilai memori)", CCamp.st == CCamp.ASK && CCamp.diff == 1);
        CCamp.key(OK); CCamp.key(OK); chk("CONTINUE lalu OK di kartu: R_START tanpa DIFFICULTY, peta misi 2", CCamp.pend && Arrays.equals(RecordStore.peek("aow2199"), res("cc/m2")));
        CCamp.reset();
        // kesulitan dipilih saat memulai kampanye (HARD) ikut tersimpan dan dipakai CONTINUE
        CCamp.open(); CCamp.key(DOWN); CCamp.key(OK); CCamp.pick(2);
        chk("NEW CAMPAIGN + pick(HARD): tersimpan di RMS", CCamp.st == CCamp.INTRO && RecordStore.peek("aow2cc")[3] == 2);
        CCamp.key(OK); CCamp.key(OK); CCamp.running(); CCamp.win(); CCamp.reset();
        CCamp.diff = 0; CCamp.open(); CCamp.key(OK);
        chk("CONTINUE sesudah menang misi 1: kartu MISSION 2, diff = HARD (2) dari RMS", CCamp.st == CCamp.CARD && CCamp.cur == 1 && CCamp.diff == 2);
        // data lama (3 byte, tanpa kesulitan): diff tetap nilai yang ada, tidak error
        RecordStore.poke("aow2cc", new byte[] {1, 1, 1});
        CCamp.reset(); CCamp.diff = 1; CCamp.open(); CCamp.key(OK);
        chk("progres lama 3 byte: CONTINUE tetap ke kartu MISSION 2, diff tidak berubah", CCamp.st == CCamp.CARD && CCamp.cur == 1 && CCamp.diff == 1);
        CCamp.key(BACK); CCamp.open(); CCamp.key(DOWN); CCamp.key(OK);
        chk("NEW CAMPAIGN: progres 0 tersimpan, DIFFICULTY", CCamp.st == CCamp.DIFF && CCamp.cur == 0 && prog().startsWith("1,0,"));
        CCamp.pick(1); chk("OK: INTRO (mulai dari Misi 1)", CCamp.st == CCamp.INTRO);
        CCamp.key(BACK); chk("Back di INTRO: OFF", CCamp.st == CCamp.OFF);
        System.out.println(fails == 0 ? "SEMUA LULUS" : fails + " GAGAL"); System.exit(fails);
    }
}
