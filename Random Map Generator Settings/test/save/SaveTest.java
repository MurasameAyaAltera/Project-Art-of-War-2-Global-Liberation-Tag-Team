import java.lang.reflect.Field;
import java.lang.reflect.Method;
import javax.microedition.rms.RecordStore;

/** Uji headless Stage 5 (save terpisah per menu): test/save/run.sh <jar>.
 *  Objek e dibuat TANPA konstruktor (Unsafe) lalu field yang dipakai diisi; e.an() / e.ao() hasil patch dijalankan sungguhan
 *  (badannya berhenti di NullPointerException yang ditangkap catch-all bawaan sesudah store dibuka: cukup untuk melihat nama store). */
public class SaveTest {
    static int fail;

    static void ok(boolean c, String m) {
        System.out.println((c ? "LULUS " : "GAGAL ") + m);
        if (!c) fail++;
    }

    static Object call(Class<?> c, Object o, String n, Class<?>[] t, Object... a) throws Exception {
        Method m = c.getDeclaredMethod(n, t);
        m.setAccessible(true);
        return m.invoke(o, a);
    }

    static Object get(Class<?> c, String n) throws Exception {
        Field f = c.getDeclaredField(n);
        f.setAccessible(true);
        return f.get(null);
    }

    static void set(Class<?> c, String n, Object v) throws Exception {
        Field f = c.getDeclaredField(n);
        f.setAccessible(true);
        f.set(null, v);
    }

    static void reset() {
        for (String n : new String[] {"aow211", "aow214", "aow21r", "aow21c1", "aow21c2", "aow2sv"})
            try { RecordStore.deleteRecordStore(n); } catch (Exception x) {}
    }

    public static void main(String[] a) throws Exception {
        Field uf = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        uf.setAccessible(true);
        sun.misc.Unsafe U = (sun.misc.Unsafe) uf.get(null);
        e E = (e) U.allocateInstance(e.class);
        E.I = new short[100];
        for (int i = 0; i < 100; i++) E.I[i] = -1;
        E.I[0] = 16; E.I[1] = 3; E.I[2] = 5;            // slot 0 RANDOM MAP, slot 1 (u 8), slot 2 (u 9)
        E.ai = new short[140];
        E.ai[82] = 10;
        E.ah = new byte[64];
        E.ah[15] = 10;                                   // judul layar 5 = Custom Game
        Class<?> R = rmn.class;
        Class<?>[] TE = {e.class};

        // 1. nama store
        E.H = 0; E.u = 7;
        ok("1".equals(rmn.svn(E)) && "1".equals(rmn.ldn(E)), "Campaign bawaan (H 0) tetap aow211");
        E.H = 1; E.u = 7;
        ok("r".equals(rmn.svn(E)) && "r".equals(rmn.ldn(E)), "RANDOM MAP -> aow21r");
        E.u = 106;
        ok("c1".equals(rmn.svn(E)) && "c1".equals(rmn.ldn(E)), "CUSTOM CAMPAIGN 1 -> aow21c1");
        reset();
        set(R, "svLoaded", false); set(R, "selU", -1);
        E.u = 9;
        ok("4".equals(rmn.ldn(E)) && RecordStore.peek("aow2sv") == null, "SELECT MAP LOAD -> aow214, u tidak dicatat");
        ok("4".equals(rmn.svn(E)) && RecordStore.peek("aow2sv")[1] == 9, "SELECT MAP SAVE -> aow214, u 9 dicatat di aow2sv");

        // 2. bytecode e.an() / e.ao() hasil patch
        reset();
        set(R, "svLoaded", false); set(R, "selU", -1);
        E.H = 1; E.u = 7;
        call(e.class, E, "an", new Class<?>[0]);
        ok(RecordStore.exists("aow21r") && !RecordStore.exists("aow214"), "e.an() RANDOM MAP membuka aow21r, aow214 tak disentuh");
        E.u = 8;
        call(e.class, E, "an", new Class<?>[0]);
        ok(RecordStore.exists("aow214") && RecordStore.peek("aow2sv")[1] == 8, "e.an() SELECT MAP membuka aow214 dan mencatat u 8");
        E.u = 106;
        call(e.class, E, "an", new Class<?>[0]);
        ok(RecordStore.exists("aow21c1"), "e.an() CUSTOM CAMPAIGN membuka aow21c1");
        E.H = 0; E.u = 7;
        call(e.class, E, "an", new Class<?>[0]);
        ok(RecordStore.exists("aow211"), "e.an() Campaign bawaan membuka aow211");
        reset();
        E.H = 1; E.u = 7;
        RecordStore.poke("aow21r", new byte[] {1});
        call(e.class, E, "ao", new Class<?>[0]);
        ok(!RecordStore.exists("aow214") && RecordStore.count("aow21r") == 1, "e.ao() RANDOM MAP membaca aow21r saja");
        E.u = 106;
        call(e.class, E, "ao", new Class<?>[0]);
        ok(RecordStore.exists("aow21c1") && !RecordStore.exists("aow214"), "e.ao() CUSTOM CAMPAIGN membaca aow21c1 saja");

        // 3. ada / tidak ada save per menu
        reset();
        set(R, "svLoaded", false); set(R, "selU", -1);
        ok((Integer) call(R, null, "selSaved", TE, E) == -1, "SELECT MAP tanpa save: -1");
        ok(!(Boolean) call(R, null, "rndSaved", new Class<?>[0]), "RANDOM MAP tanpa save");
        E.H = 1; E.u = 9;
        rmn.svn(E);
        RecordStore.poke("aow214", new byte[] {1, 2});
        ok((Integer) call(R, null, "selSaved", TE, E) == 9, "SELECT MAP dengan save u 9");
        E.I[2] = -1;
        ok((Integer) call(R, null, "selSaved", TE, E) == -1, "slot peta save sudah tak ada: CONTINUE tidak muncul");
        E.I[2] = 5;
        ok(!(Boolean) call(R, null, "rndSaved", new Class<?>[0]), "save SELECT MAP tidak membuat RANDOM MAP punya save");
        RecordStore.poke("aow21r", new byte[] {1});
        ok((Boolean) call(R, null, "rndSaved", new Class<?>[0]), "RANDOM MAP dengan save");

        // 4. Pause: e.s = save menu yang sedang dimainkan
        Class<?>[] TS = {e.class, int.class, int.class};
        E.H = 1; E.u = 8; E.s = -1;
        call(R, null, "onScreen", TS, E, 1, -1);
        ok(E.s == 9, "Pause di peta SELECT MAP: LOAD = save SELECT MAP (u 9)");
        E.u = 7; E.s = 9;
        call(R, null, "onScreen", TS, E, 22, 1);
        ok(E.s == 7, "konfirmasi LOAD di RANDOM MAP: s 7");
        E.u = 106; E.s = 9;
        call(R, null, "onScreen", TS, E, 1, -1);
        ok(E.s == -1, "Pause CUSTOM CAMPAIGN tanpa save: s -1 (LOAD tidak memuat save menu lain)");
        RecordStore.poke("aow21c1", new byte[] {1});
        call(R, null, "onScreen", TS, E, 1, -1);
        ok(E.s == 106, "Pause CUSTOM CAMPAIGN dengan save: s 106");
        E.H = 0; E.s = 33;
        call(R, null, "onScreen", TS, E, 1, -1);
        ok(E.s == 33, "Campaign bawaan (H 0): s tidak disentuh");

        // 5. layar 5: judul, keluar mengembalikan judul asli
        call(R, null, "title5", new Class<?>[] {e.class, int.class}, E, 40);
        ok(E.ah[15] == 40, "judul layar 5 = id 40 (Random Map)");
        set(R, "cctx", 2);
        call(R, null, "onScreen", TS, E, 6, 5);
        ok(E.ah[15] == 10 && (Integer) get(R, "cctx") == 0, "keluar dari layar 5: judul Custom Game, cctx 0");

        // 6. tombol di layar 5
        Class<?>[] TK = {e.class, int.class};
        E.H = 1; E.bp = 0; E.s = -1;
        set(R, "cctx", 1); set(R, "pendSw", 0);
        boolean r = (Boolean) call(R, null, "contKey", TK, E, 5);
        ok(!r && E.s == 9 && E.H == 1, "CONTINUE SELECT MAP: OK diteruskan ke game dengan s 9");
        set(R, "cctx", 2);
        E.I[0] = -1; set(R, "hid", true); set(R, "orig", (short) 16);
        r = (Boolean) call(R, null, "contKey", TK, E, 10);
        ok(!r && E.s == 7 && E.I[0] == 16, "CONTINUE RANDOM MAP: s 7, slot 0 dipulihkan");
        set(R, "cctx", 2);                              // showCont mengisi cctx lagi tiap layar 5 dibuka (CONTINUE kini melepasnya)
        E.bp = 1;
        r = (Boolean) call(R, null, "contKey", TK, E, 5);
        ok(r && (Integer) get(R, "pendSw") == 9 && (Integer) get(R, "swCtx") == 2, "NEW GAME diantrekan (SW_CNEW)");
        set(R, "pendSw", 0);
        r = (Boolean) call(R, null, "contKey", TK, E, 11);
        ok(r && (Integer) get(R, "pendSw") == 8, "Back diantrekan (SW_CBACK)");
        set(R, "pendSw", 0);
        r = (Boolean) call(R, null, "contKey", TK, E, 2);
        ok(!r, "atas/bawah milik game");

        // 7. menu utama: s -1 + migrasi save lama dari aow214
        reset();
        set(R, "svLoaded", false); set(R, "selU", -1); set(R, "svInit", false);
        RecordStore.poke("aow214", new byte[] {7, 7, 7});
        E.s = 7;
        call(R, null, "mainMenu", TE, E);
        ok(E.s == -1 && RecordStore.count("aow21r") == 1 && RecordStore.peek("aow21r")[0] == 7 && RecordStore.peek("aow2sv")[1] == -1,
            "migrasi: save lama RANDOM MAP disalin ke aow21r, s -1");
        reset();
        set(R, "svLoaded", false); set(R, "selU", -1); set(R, "svInit", false);
        RecordStore.poke("aow214", new byte[] {1});
        E.s = 12;
        call(R, null, "mainMenu", TE, E);
        ok(RecordStore.peek("aow2sv")[1] == 12 && !RecordStore.exists("aow21r"), "migrasi: save lama SELECT MAP u 12 dicatat");
        set(R, "svLoaded", false); set(R, "svInit", false);
        E.s = 7;
        call(R, null, "mainMenu", TE, E);
        ok(RecordStore.peek("aow2sv")[1] == 12 && !RecordStore.exists("aow21r"), "migrasi hanya sekali (aow2sv sudah ada)");

        // 8. CCamp: akhiran per campaign, hapus save
        ok("c1".equals(crk.CCamp.saveSuffix()), "CCamp.saveSuffix default c1");
        Field ci = crk.CCamp.class.getDeclaredField("ci");
        ci.setAccessible(true);
        ci.set(null, 1);
        ok("c2".equals(crk.CCamp.saveSuffix()), "campaign ke-2 -> aow21c2");
        RecordStore.poke("aow21c2", new byte[] {1});
        RecordStore.poke("aow21c1", new byte[] {1});
        call(crk.CCamp.class, null, "dropSave", new Class<?>[0]);
        ok(!RecordStore.exists("aow21c2") && RecordStore.exists("aow21c1"), "dropSave hanya campaign aktif");

        // 9. Stage 6: menang menghapus save SELECT MAP; CONTINUE melepas layar 5 (soft kanan di pertempuran = Pause, bukan CUSTOM GAME)
        Class<?> CC = crk.CCamp.class;
        ci.set(null, 0);
        reset();
        set(R, "svLoaded", false); set(R, "selU", -1); set(R, "svInit", true);
        E.H = 1; E.u = 9; E.s = -1;
        rmn.svn(E);                                         // SAVE di peta u 9: selU = 9
        RecordStore.poke("aow214", new byte[] {1, 2});
        RecordStore.poke("aow21r", new byte[] {1});
        RecordStore.poke("aow21c1", new byte[] {1});
        RecordStore.poke("aow211", new byte[] {1});
        call(R, null, "onWin", TE, E);
        ok(!RecordStore.exists("aow214") && (Integer) get(R, "selU") == -1 && RecordStore.peek("aow2sv")[1] == -1,
            "menang di peta SELECT MAP yang tersimpan: aow214 dihapus, selU -1, aow2sv -1");
        ok((Integer) call(R, null, "selSaved", TE, E) == -1, "sesudah menang: SELECT MAP tanpa save (langsung daftar peta)");
        ok(RecordStore.exists("aow21r") && RecordStore.exists("aow21c1") && RecordStore.exists("aow211"),
            "save RANDOM MAP, CUSTOM CAMPAIGN, CAMPAIGN tidak ikut terhapus");

        reset();
        set(R, "svLoaded", false); set(R, "selU", -1);
        E.H = 1; E.u = 9; rmn.svn(E);
        RecordStore.poke("aow214", new byte[] {1, 2});
        E.u = 10;                                           // menang di peta lain (NEW GAME): save peta u 9 tetap
        call(R, null, "onWin", TE, E);
        ok(RecordStore.exists("aow214") && (Integer) get(R, "selU") == 9, "menang di peta SELECT MAP lain: save peta tersimpan tetap");
        RecordStore.poke("aow21r", new byte[] {1});
        RecordStore.poke("aow21c1", new byte[] {1});
        RecordStore.poke("aow211", new byte[] {1});
        E.u = 7; call(R, null, "onWin", TE, E);
        ok(!RecordStore.exists("aow21r") && RecordStore.exists("aow214") && (Integer) get(R, "selU") == 9,
            "menang di RANDOM MAP: aow21r dihapus, save SELECT MAP tetap");
        E.u = 106; call(R, null, "onWin", TE, E);
        E.H = 0; E.u = 9; call(R, null, "onWin", TE, E);
        E.u = 7; call(R, null, "onWin", TE, E);
        ok(RecordStore.exists("aow214") && (Integer) get(R, "selU") == 9 && RecordStore.exists("aow21c1") && RecordStore.exists("aow211"),
            "menang di CUSTOM CAMPAIGN / CAMPAIGN bawaan: save lain tak disentuh");
        ok(!(Boolean) call(R, null, "rndSaved", new Class<?>[0]), "sesudah menang di RANDOM MAP: tanpa save (START / SETTINGS langsung)");
        E.H = 1; E.u = 9; set(R, "winSeen", false);
        call(R, null, "onWin", TE, E);
        call(R, null, "onWin", TE, E);                      // dua kali: aman (idempoten)
        ok(!RecordStore.exists("aow214"), "onWin idempoten");

        // CONTINUE melepas kepemilikan layar 5 (e.b(-2) tak mengubah di dan langsung memulai pertempuran)
        reset();
        set(R, "svLoaded", false); set(R, "selU", 9);
        E.H = 1; E.bp = 0; E.s = -1; E.di = 5;
        set(R, "cctx", 1); set(R, "pendSw", 0);
        r = (Boolean) call(R, null, "contKey", TK, E, 5);
        ok(!r && (Integer) get(R, "cctx") == 0, "CONTINUE SELECT MAP: cctx dilepas (0)");
        set(R, "cctx", 2); E.I[0] = 16;
        r = (Boolean) call(R, null, "contKey", TK, E, 5);
        ok(!r && (Integer) get(R, "cctx") == 0, "CONTINUE RANDOM MAP: cctx dilepas (0)");

        // rmn.ky: Back (k 11) di pertempuran (di 5 basi, h.eQ 1) milik game; di layar menu (eQ 0) tetap contKey
        a cv = (a) U.allocateInstance(a.class);
        cv.A = E;
        E.h = cv;
        set(R, "CV", cv);
        set(R, "pendSw", 0);
        E.di = 5; E.bp = 0;
        set(R, "cctx", 1);
        cv.eQ = 1;
        boolean kb = rmn.ky(11);
        ok(!kb && (Integer) get(R, "pendSw") == 0, "pertempuran sesudah CONTINUE (di 5, eQ 1): Back diteruskan ke game (Pause), tidak pindah layar");
        set(R, "cctx", 1);
        cv.eQ = 0;
        kb = rmn.ky(11);
        ok(kb && (Integer) get(R, "pendSw") == 8, "layar CONTINUE / NEW GAME (eQ 0): Back = SW_CBACK ke CUSTOM GAME");
        set(R, "pendSw", 0); set(R, "cctx", 0);

        // 10. Stage 7: Custom Campaign sesudah MISSION COMPLETE! -> layar STATISTIK bawaan -> baru kartu / TBC
        Field fin = CC.getDeclaredField("fin");
        fin.setAccessible(true);
        fin.set(null, true);                                // misi terakhir: tujuan = TBC (tanpa data kartu)
        set(R, "pendSw", 0); set(R, "winOk", false); set(R, "bgPending", false); set(R, "cctx", 0);
        CC.getField("st").set(null, crk.CCamp.WON);
        E.di = 25;
        boolean k1 = rmn.ky(5);
        ok(!k1 && (Boolean) get(R, "winOk") && (Integer) CC.getField("st").get(null) == crk.CCamp.WON,
            "popup MISSION COMPLETE!: OK diteruskan ke game (layar statistik), kampanye tetap WON");
        E.di = -1;
        ok(rmn.ky(5), "di -1 (transisi): tombol dimakan");
        E.di = 27;
        ok(rmn.ky(2) && (Integer) CC.getField("st").get(null) == crk.CCamp.WON, "layar statistik: tombol selain OK/Back dimakan");
        boolean k2 = rmn.ky(5);
        ok(k2 && (Integer) CC.getField("st").get(null) == crk.CCamp.TBC && (Boolean) get(R, "bgPending") && !(Boolean) get(R, "winOk"),
            "OK di layar statistik: lanjut (TBC), latar menu dipasang");
        CC.getField("st").set(null, crk.CCamp.WON);
        set(R, "winOk", false); set(R, "bgPending", false);
        E.di = 27;
        ok(rmn.ky(5) && (Integer) CC.getField("st").get(null) == crk.CCamp.WON, "OK di layar statistik tanpa OK popup lebih dulu: dimakan, tidak melompat");
        set(R, "winOk", true);
        ok(rmn.ky(11) && (Integer) CC.getField("st").get(null) == crk.CCamp.TBC, "Back di layar statistik = lanjut juga");
        CC.getField("st").set(null, crk.CCamp.OFF);
        fin.set(null, false);
        set(R, "winOk", false); set(R, "bgPending", false);

        System.out.println(fail == 0 ? "SEMUA LULUS" : fail + " GAGAL");
        System.exit(fail == 0 ? 0 : 1);
    }
}
