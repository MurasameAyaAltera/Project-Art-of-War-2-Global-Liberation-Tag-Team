import java.lang.reflect.*;
import javax.microedition.rms.RecordStore;

/** Uji Record (Stage 9): Units Lost (unit + bangunan pemain), Total Score (SCORE tiap kemenangan), rekaman lama 24 byte tetap terbaca. */
public class RecTest {
    static int fail;
    static void ok(boolean c, String m) { System.out.println((c ? "LULUS " : "GAGAL ") + m); if (!c) fail++; }
    static Class<?> R;
    static Object call(String n, Class<?>[] t, Object... a) throws Exception { Method m = R.getDeclaredMethod(n, t); m.setAccessible(true); return m.invoke(null, a); }
    static long fld(String n) throws Exception { Field f = R.getDeclaredField(n); f.setAccessible(true); return f.getLong(null); }
    static void setF(String n, Object v) throws Exception { Field f = R.getDeclaredField(n); f.setAccessible(true); f.set(null, v); }
    static byte[] rec(long... v) { byte[] b = new byte[8 * v.length]; for (int i = 0; i < v.length; i++) for (int k = 0; k < 8; k++) b[i * 8 + k] = (byte) (v[i] >> (56 - 8 * k)); return b; }
    static long rd(byte[] b, int o) { long v = 0; for (int i = 0; i < 8; i++) v = (v << 8) | (b[o + i] & 255); return v; }

    public static void main(String[] x) throws Exception {
        R = Class.forName("rmn");
        Field uf = sun.misc.Unsafe.class.getDeclaredField("theUnsafe"); uf.setAccessible(true);
        sun.misc.Unsafe U = (sun.misc.Unsafe) uf.get(null);
        e E = (e) U.allocateInstance(e.class);
        a cv = (a) U.allocateInstance(a.class);
        h H = (h) U.allocateInstance(h.class);
        E.h = cv; H.a = cv;
        cv.fg = 0;
        cv.eM = new short[2][12];
        RecordStore.poke("aow2rec", rec(5, 2, 1000));                       // rekaman lama: 24 byte
        call("recLoad", new Class<?>[0]);
        ok(fld("kills") == 5 && fld("blds") == 2 && fld("playMs") == 1000 && fld("lost") == 0 && fld("score") == 0, "rekaman lama 24 byte terbaca, lost/score = 0");
        Class<?>[] th = {h.class, int.class};
        call("ku", th, H, 1);       // unit regu 0 = pemain mati -> lost
        call("ku", th, H, 50);      // regu 0 juga
        call("ku", th, H, 51);      // regu 1 = musuh mati -> kills
        call("kb", th, H, 3);       // bangunan pemain hancur -> lost
        call("kb", th, H, 60);      // bangunan musuh -> blds
        ok(fld("kills") == 6 && fld("blds") == 3 && fld("lost") == 3, "kills 6, blds 3, lost 3 (2 unit + 1 bangunan pemain)");
        Class<?>[] te = {e.class};
        cv.eM[0][9] = 0;
        call("recWin", te, E);
        ok(fld("score") == 0, "SCORE 0: total tidak berubah");
        cv.eM[0][9] = 786;
        call("recWin", te, E);
        cv.eM[0][9] = 100;
        call("recWin", te, E);
        ok(fld("score") == 886, "dua kemenangan (786 + 100): total skor 886");
        byte[] b = RecordStore.peek("aow2rec");
        ok(b != null && b.length == 40 && rd(b, 0) == 6 && rd(b, 8) == 3 && rd(b, 16) == 1000 && rd(b, 24) == 3 && rd(b, 32) == 886, "RMS aow2rec 40 byte: 6, 3, 1000, 3, 886");
        setF("recLoaded", false);
        for (String n : new String[]{"kills", "blds", "playMs", "lost", "score"}) setF(n, 0L);
        call("recLoad", new Class<?>[0]);
        ok(fld("kills") == 6 && fld("lost") == 3 && fld("score") == 886, "muat ulang dari RMS: nilai sama");
        cv.eM[0][9] = 50; cv.fg = 1; cv.eM[1][9] = 77;
        call("recWin", te, E);
        ok(fld("score") == 963, "memakai skor regu pemain (fg = 1): 886 + 77");
        System.out.println(fail == 0 ? "SEMUA LULUS" : "ADA GAGAL");
        System.exit(fail);
    }
}
