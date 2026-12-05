import javax.microedition.lcdui.*;
import java.lang.reflect.*;
import java.util.*;

public class Measure {
    static final class F { long t; int di; boolean ov, sync; }
    static final List<F> fr = Collections.synchronizedList(new ArrayList<>());
    static volatile boolean lastSync;
    static Canvas cur() { return (Canvas) Display.current; }
    static void key(int k, int hold, int wait) throws Exception { cur().press(k); Thread.sleep(hold); cur().release(k); Thread.sleep(wait); }
    static Field rf(String n) throws Exception { Field f = Class.forName("rmn").getDeclaredField(n); f.setAccessible(true); return f; }
    static int di() { return ((a) cur()).A.di; }
    static void force() throws Exception {
        a x = (a) cur(); e E = x.A;
        rf("mode").set(null, 0); rf("go").set(null, false); try { rf("passed").set(null, false); } catch (NoSuchFieldException ex) {}
        E.di = 7; E.bp = 7; E.t = 50; E.ah[E.ai[132] + E.C] = 50; E.u = 0;
        Thread.sleep(500);
    }
    public static void main(String[] args) throws Exception {
        Class<?> c = Class.forName("aow2"); Object m = c.getDeclaredConstructor().newInstance();
        Method sa = c.getDeclaredMethod("startApp"); sa.setAccessible(true); sa.invoke(m);
        Thread.sleep(3000);
        for (int i = 0; i < 5; i++) key(-5, 40, 700);
        Canvas.pre = cv -> lastSync = ((a) cv).fH;
        Canvas.probe = img -> { F f = new F(); f.t = System.nanoTime(); f.di = di(); f.ov = (img.getRGB(24, 115) & 0xffffff) == 0x1E0830 || (img.getRGB(60, 101) & 0xffffff) == 0x33004F; f.sync = lastSync; fr.add(f); };
        Random rnd = new Random(7);

        // ---- Skenario 1: START dari kotak RANDOM MAP
        int trials = 15, naked = 0, nakedTrials = 0, frames1 = 0;
        for (int tr = 0; tr < trials; tr++) {
            force();
            key(-5, 40, 700);                     // buka kotak RANDOM MAP
            Thread.sleep(rnd.nextInt(100));       // fase acak terhadap tick game
            int from; long t0; synchronized (fr) { from = fr.size(); } t0 = System.nanoTime();
            key(-5, 40, 0);                       // START
            long dl = System.currentTimeMillis() + 2500;
            while (di() == 7 && System.currentTimeMillis() < dl) Thread.sleep(5);
            Thread.sleep(700);
            int n = 0, k = 0;
            synchronized (fr) { for (int i = from; i < fr.size(); i++) { F f = fr.get(i); frames1++; if (f.di == 7 && !f.ov) n++; } }
            if (n > 0) nakedTrials++;
            naked += n;
            System.out.println("  S1 trial " + tr + ": di akhir=" + di() + " frame SELECT MAP tanpa kotak=" + n);
        }
        System.out.println("S1 RINGKAS: percobaan=" + trials + " percobaan berkedip=" + nakedTrials + " total frame polos=" + naked + " frame diamati=" + frames1);

        // ---- Skenario 2: menekan tombol di MAP SETTINGS
        force(); key(-5, 40, 700); key(-2, 40, 500); key(-5, 40, 700);   // MAIN -> SETTINGS -> SET
        int[] ks = {-2, -1, -4, -3, -5, -2, -2, -1};
        int from; synchronized (fr) { from = fr.size(); }
        long end = System.currentTimeMillis() + 8000; int presses = 0;
        while (System.currentTimeMillis() < end) { key(ks[rnd.nextInt(ks.length)], 3 + rnd.nextInt(10), 3 + rnd.nextInt(25)); presses++; }
        Thread.sleep(500);
        int total = 0, noov = 0, unsync = 0;
        synchronized (fr) { for (int i = from; i < fr.size(); i++) { F f = fr.get(i); total++; if (!f.ov) noov++; if (!f.sync) unsync++; } }
        System.out.println("S2 RINGKAS: tombol=" + presses + " frame=" + total + " frame tanpa kotak=" + noov + " paint di luar tick game (fH=false)=" + unsync);
        System.exit(0);
    }
}
