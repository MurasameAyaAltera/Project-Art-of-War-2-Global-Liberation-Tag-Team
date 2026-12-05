import javax.microedition.lcdui.*;
import java.lang.reflect.*;
public class Edge {
    static Canvas cur() { return (Canvas) Display.current; }
    static void key(int k, int wait) throws Exception { cur().press(k); Thread.sleep(40); cur().release(k); Thread.sleep(wait); }
    static Field rf(String n) throws Exception { Field f = Class.forName("rmn").getDeclaredField(n); f.setAccessible(true); return f; }
    static int md() throws Exception { return (Integer) rf("mode").get(null); }
    static int di() { return ((a) cur()).A.di; }
    static int fails;
    static void chk(String n, boolean ok) { System.out.println((ok ? "LULUS " : "GAGAL ") + n); if (!ok) fails++; }
    static void force(int bp) throws Exception {
        e E = ((a) cur()).A;
        rf("mode").set(null, 0); rf("go").set(null, false); rf("passed").set(null, false);
        E.di = 7; E.bp = bp; E.t = 50; E.ah[E.ai[132] + E.C] = 50; E.u = 0; Thread.sleep(500);
    }
    public static void main(String[] x) throws Exception {
        Class<?> c = Class.forName("aow2"); Object m = c.getDeclaredConstructor().newInstance();
        Method sa = c.getDeclaredMethod("startApp"); sa.setAccessible(true); sa.invoke(m);
        Thread.sleep(3000); for (int i = 0; i < 5; i++) key(-5, 700);
        force(7); key(-5, 600); chk("OK di RANDOM MAP membuka kotak (mode=MAIN)", md() == 1 && di() == 7);
        key(35, 500); chk("Back menutup kotak, tetap di SELECT MAP", md() == 0 && di() == 7);
        force(7); key(-5, 600); key(-2, 300); key(-5, 600); chk("SETTINGS membuka MAP SETTINGS (mode=SET)", md() == 2 && di() == 7);
        key(-2, 200); key(-4, 200); key(35, 500); chk("Back dari SETTINGS kembali ke kotak utama", md() == 1);
        key(-1, 300); key(-5, 100); long dl = System.currentTimeMillis() + 3000; while (di() == 7 && System.currentTimeMillis() < dl) Thread.sleep(10);
        Thread.sleep(500); chk("START sesudah SETTINGS lanjut ke layar berikutnya, kotak hilang", di() == 10 && md() == 0);
        force(3); key(-5, 900); chk("peta non-random: tanpa kotak, langsung lanjut", di() == 10 && md() == 0);
        force(7); key(-5, 600); rf("mode").set(null, 3); rf("since").set(null, System.currentTimeMillis() - 4000); rf("go").set(null, false);
        Thread.sleep(400); chk("pengaman timeout: LEAVE macet dilepas", md() == 0);
        force(7); key(-5, 600); key(-5, 20); key(35, 500); chk("tombol lain saat LEAVE membatalkan, tak macet", md() == 0);
        System.out.println(fails == 0 ? "SEMUA LULUS" : fails + " GAGAL"); System.exit(fails);
    }
}
