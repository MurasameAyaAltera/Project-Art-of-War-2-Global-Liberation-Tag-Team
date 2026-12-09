import crk.CCamp;
import javax.microedition.rms.RecordStore;
import java.util.*;

/** Uji skenario save/continue Custom Campaign (tanpa game). */
public class CCSave {
    static int bad = 0;
    static void chk(String n, boolean ok) { System.out.println((ok ? "OK   " : "GAGAL ") + n); if (!ok) bad++; }
    static final int OK = 5;
    static void fakeSave(int k) { RecordStore.poke("aow21c" + k, new byte[] {1, 2, 3}); }
    static boolean saved(int k) { return RecordStore.count("aow21c" + k) > 0; }

    public static void main(String[] a) throws Exception {
        for (int k = 1; k <= 2; k++) {   // dua campaign: LIST -> pilih k
            System.out.println("== campaign " + k);
            RecordStore.deleteRecordStore("aow21c" + k);
            RecordStore.deleteRecordStore(k == 1 ? "aow2cc" : "aow2cc" + k);
            CCamp.reset(); CCamp.open();
            chk("buka (LIST)", CCamp.st == CCamp.LIST);
            while (CCamp.csel != k - 1) CCamp.key(8);
            CCamp.key(OK);
            chk("tanpa progres & tanpa save: DIFFICULTY", CCamp.st == CCamp.DIFF);
            CCamp.pick(1); CCamp.key(OK); CCamp.key(OK);   // intro -> kartu -> start misi 1
            CCamp.running();
            chk("misi 1 berjalan, cur=0", CCamp.st == CCamp.RUN && CCamp.cur == 0);
            fakeSave(k);                                    // pemain SAVE di misi 1, lalu keluar game
            CCamp.reset(); CCamp.open();
            while (CCamp.csel != k - 1) CCamp.key(8);
            CCamp.key(OK);
            chk("save di misi 1 (cur=0): muncul ASK (CONTINUE/NEW)", CCamp.st == CCamp.ASK);
            int r = CCamp.key(OK);   // sel 0 = CONTINUE
            chk("CONTINUE -> R_START + pendLoad (muat save, bukan kartu)", r == CCamp.R_START && CCamp.pend && CCamp.takeLoad() && CCamp.st == CCamp.ASK);
            chk("peta misi 1 dipasang ulang", RecordStore.peek("aow2199") != null);
            CCamp.running();
            CCamp.win();                                    // misi 1 selesai
            chk("menang misi 1: save dihapus", !saved(k) && CCamp.cur == 1);
            CCamp.reset(); CCamp.open();
            while (CCamp.csel != k - 1) CCamp.key(8);
            CCamp.key(OK);
            chk("keluar & masuk lagi: ASK, misi 2 OF n", CCamp.st == CCamp.ASK && CCamp.cur == 1);
            r = CCamp.key(OK);
            chk("misi 2 tanpa save: CONTINUE -> kartu MISSION 2 (dari awal)", CCamp.st == CCamp.CARD && r == CCamp.R_EAT && !CCamp.pend && !CCamp.takeLoad());
            CCamp.key(11);
            chk("Back di kartu (dari CONTINUE): kembali ke ASK", CCamp.st == CCamp.ASK && CCamp.sel == 0);
            CCamp.key(OK);
            chk("CONTINUE lagi: kartu MISSION 2", CCamp.st == CCamp.CARD);
            CCamp.key(OK); CCamp.running();
            chk("Restart: kartu quick", CCamp.restartCard() && CCamp.st == CCamp.CARD);
            r = CCamp.key(11);
            chk("Back di kartu Restart = OK: R_START langsung", r == CCamp.R_START && CCamp.pend);
            CCamp.running();
            CCamp.win(); CCamp.key(OK);
            chk("kartu misi berikutnya setelah menang", CCamp.st == CCamp.CARD);
            r = CCamp.key(11);
            chk("Back di kartu setelah menang = OK: R_START langsung", r == CCamp.R_START && CCamp.pend);
            CCamp.running();
            RecordStore.deleteRecordStore("aow21c" + k); RecordStore.deleteRecordStore(k == 1 ? "aow2cc" : "aow2cc" + k);
            CCamp.reset(); CCamp.open(); while (CCamp.csel != k - 1) CCamp.key(8); CCamp.key(OK); CCamp.pick(1); CCamp.key(OK); CCamp.key(OK); CCamp.running(); CCamp.win(); CCamp.reset(); CCamp.open(); while (CCamp.csel != k - 1) CCamp.key(8); CCamp.key(OK);
            CCamp.reset(); CCamp.open();
            while (CCamp.csel != k - 1) CCamp.key(8);
            CCamp.key(OK);
            r = CCamp.key(OK); CCamp.key(OK);               // kartu -> OK start misi 2
            CCamp.running();
            fakeSave(k);                                    // save di misi 2
            CCamp.reset(); CCamp.open();
            while (CCamp.csel != k - 1) CCamp.key(8);
            CCamp.key(OK);
            r = CCamp.key(OK);
            chk("save di misi 2: CONTINUE memuat save misi 2", r == CCamp.R_START && CCamp.takeLoad() && CCamp.cur == 1);
            CCamp.running();
            CCamp.reset(); CCamp.open();
            while (CCamp.csel != k - 1) CCamp.key(8);
            CCamp.key(OK);
            CCamp.key(8);                                   // pilih NEW CAMPAIGN
            r = CCamp.key(OK);
            chk("NEW CAMPAIGN: progres & save dihapus -> DIFFICULTY", CCamp.st == CCamp.DIFF && CCamp.cur == 0 && !saved(k));
            CCamp.reset();
        }
        System.out.println(bad == 0 ? "SEMUA LULUS" : bad + " GAGAL");
        System.exit(bad == 0 ? 0 : 1);
    }
}
