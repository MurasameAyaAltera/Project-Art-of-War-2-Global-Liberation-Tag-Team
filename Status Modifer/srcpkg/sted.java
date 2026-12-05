import javax.microedition.lcdui.Canvas;
import javax.microedition.lcdui.Graphics;
import javax.microedition.rms.RecordStore;

// STATUS MODIFER (PLAYER / ENEMY: DAMAGE, ARMOR, SPEED, COOLDOWN). COOLDOWN = speed of unit TRAINING + BUILDING construction + RESEARCH (one value).
// CLDC 1.0-safe (no StringBuilder, no generics).
public class sted {
    static boolean open;
    static int sel = 1;
    static int top;
    // STATUS: 0..3 = PLAYER damage, armor, speed, cooldown ; 4..7 = ENEMY damage, armor, speed, cooldown
    static byte[] v = new byte[8];
    static final int[] MAX = {127, 127, 9, 9, 127, 127, 9, 9};
    static final String[] SN = {"DAMAGE", "ARMOR", "SPEED", "COOLDOWN"};
    // row types: -1/-2 header, -3 separator, 0..7 stat index, 8 reset PLAYER, 9 reset ENEMY
    static final int[] RT = {-1, 0, 1, 2, 3, 8, -3, -2, 4, 5, 6, 7, 9};
    static final int NR = 13;

    public static void ld() {
        for (int i = 0; i < 8; i++) v[i] = 0;
        RecordStore rs = null;
        try {
            rs = RecordStore.openRecordStore("aow2sted", true);
            if (rs.getNumRecords() > 0) lv(rs.getRecord(1));
        } catch (Throwable t) {
        }
        try {
            if (rs != null) rs.closeRecordStore();
        } catch (Throwable t) {
        }
    }

    // record -> v[]. Old 6-byte record (no COOLDOWN): P dmg,arm,spd ; E dmg,arm,spd -> v[0..2], v[4..6]
    static void lv(byte[] r) {
        for (int i = 0; i < 8; i++) v[i] = 0;
        if (r == null) return;
        if (r.length >= 8) {
            for (int i = 0; i < 8; i++) v[i] = cl(r[i], MAX[i]);
        } else if (r.length >= 6) {
            for (int i = 0; i < 3; i++) {
                v[i] = cl(r[i], MAX[i]);
                v[4 + i] = cl(r[3 + i], MAX[4 + i]);
            }
        }
    }

    static byte cl(int n, int mx) {
        if (n < 0) n = 0;
        if (n > mx) n = mx;
        return (byte) n;
    }

    static void sv() {
        RecordStore rs = null;
        try {
            int n = 8;
            byte[] b = new byte[n];
            for (int i = 0; i < n; i++) b[i] = v[i];
            rs = RecordStore.openRecordStore("aow2sted", true);
            if (rs.getNumRecords() > 0) rs.setRecord(1, b, 0, n);
            else rs.addRecord(b, 0, n);
        } catch (Throwable t) {
        }
        try {
            if (rs != null) rs.closeRecordStore();
        } catch (Throwable t) {
        }
    }

    public static void op() {
        ld();
        sel = 1;
        top = 0;
        open = true;
    }

    static int hs() {
        try {
            return ((a) sfx.cv).fg;
        } catch (Throwable t) {
            return 0;
        }
    }

    static int mv(int d) {
        int s = sel;
        for (int i = 0; i < NR; i++) {
            s = (s + d + NR) % NR;
            if (RT[s] >= 0) return s;
        }
        return sel;
    }

    static void ch(int d) {
        int t = RT[sel];
        if (t < 0 || t >= 8) return;
        v[t] = cl(v[t] + d, MAX[t]);
        sv();
    }

    static void reset(int side) {
        for (int i = side * 4; i < side * 4 + 4; i++) v[i] = 0;
        sv();
    }

    public static boolean ky(int k) {
        if (!open) return false;
        if (k == 2) sel = mv(-1);
        else if (k == 8) sel = mv(1);
        else if (k == 4) ch(-1);
        else if (k == 6) ch(1);
        else if (k == 1) ch(-10);
        else if (k == 3) ch(10);
        else if (k == 5 || k == 10) {
            int t = RT[sel];
            if (t >= 8) reset(t == 8 ? 0 : 1);
            else ch(1);
        } else if (k == 11) {
            open = false;
            sv();
        }
        if (sfx.cv != null) sfx.cv.repaint();
        return true;
    }

    // ---- gameplay hooks ----

    static int f(int r, int a) {
        int x = r * (10 - a) / 10;
        int y = r - a;
        int m = x < y ? x : y;
        return m > 1 ? m : 1;
    }

    // tgt: >0 unit slot, <0 building id, >100 map object. Returns adjusted damage.
    public static int adj(byte[][] Q, byte[][] R, byte[] F, byte[] eN, int tgt, int type, int dmg) {
        try {
            if (tgt == 0 || tgt > 100 || tgt < -100) return dmg;
            int side;
            int arm;
            if (tgt > 0) {
                side = (tgt - 1) / 50;
                arm = Q[2][F[2323 + tgt]];
            } else {
                side = (-tgt - 1) / 50;
                arm = eN[side];
            }
            boolean tPlayer = (side == hs());
            int dn = tPlayer ? v[4] : v[0];
            int an = tPlayer ? v[1] : v[5];
            if (dn == 0 && an == 0) return dmg;
            int r0 = (type >= 0 && type < R[0].length) ? R[0][type] : dmg;
            int nd = dmg + f(r0 + dn, arm + an) - f(r0, arm);
            if (nd < 1) nd = 1;
            if (nd > 127) nd = 127;
            return nd;
        } catch (Throwable t) {
            return dmg;
        }
    }

    // Q[0] = frames per tile (bigger = slower; table index 2..9, 0 would crash). Speed N lowers it, floor 2.
    public static int sp(int base, int slot) {
        try {
            if (slot < 1 || slot > 100 || base <= 2) return base;
            int n = ((slot - 1) / 50 == hs()) ? v[2] : v[6];
            if (n <= 0) return base;
            int r = base - n;
            if (r < 2) r = 2;
            return r < base ? r : base;
        } catch (Throwable t) {
            return base;
        }
    }

    // ---- COOLDOWN hooks (training / building / research): N extra progress steps per tick => speed x(N+1).
    // id of a building / production queue: 1..50 = side 0, 51..100 = side 1; PLAYER = a.fg ----

    static int cn(int id) {
        if (id < 1 || id > 100) return 0;
        return v[((id - 1) / 50 == hs() ? 0 : 4) + 3];
    }

    // unit training (h.p): F[6565+id] = progress, dur = duration
    public static void tp(byte[] F, int id, int dur) {
        try {
            int n = cn(id);
            if (n <= 0) return;
            int p = F[6565 + id];
            if (p < 0 || p >= dur) return;
            p += n;
            if (p > dur) p = dur;
            if (p > 127) p = 127;
            F[6565 + id] = (byte) p;
        } catch (Throwable t) {
        }
    }

    // research (h.n, lab): F[6565+id] = progress, F[6767+id] = duration
    public static void tr(byte[] F, int id) {
        try {
            int n = cn(id);
            if (n <= 0) return;
            int dur = F[6767 + id];
            int p = F[6565 + id];
            if (dur <= 0 || p < 0 || p >= dur) return;
            p += n;
            if (p > dur) p = dur;
            F[6565 + id] = (byte) p;
        } catch (Throwable t) {
        }
    }

    // building construction (h.o): F[5454+id] = hp grows to max hp = r[s[59]+type]
    public static void tb(byte[] F, int id, byte[] r, short[] s) {
        try {
            int n = cn(id);
            if (n <= 0) return;
            int mx = r[s[59] + F[5656 + id]] & 255;
            int hp = F[5454 + id] & 255;
            if (hp >= mx) return;
            hp += n;
            if (hp > mx) hp = mx;
            F[5454 + id] = (byte) hp;
        } catch (Throwable t) {
        }
    }

    // ---- production panel (e.d cases 7..9): show totals with the PLAYER bonus ----

    // damage shown in the unit info panel: base + PLAYER damage bonus (vs. armor 0), cap 127
    public static int pd(int b) {
        int n = b + v[0];
        return n > 127 ? 127 : n;
    }

    // armor shown in the unit info panel: base + PLAYER armor bonus, cap 127
    public static int pa(int b) {
        int n = b + v[1];
        return n > 127 ? 127 : n;
    }

    // panel speed = 10 - ps(frames): returns frames - SPEED bonus with NO floor, so the panel shows base + N.
    // (the real movement still uses sp(), floor 2 frames per tile)
    public static int ps(int base) {
        try {
            return base - v[2];
        } catch (Throwable t) {
            return base;
        }
    }

    // ---- UI (same look as Advanced SFX) ----

    static void txt(a ap, Graphics g, int x, int y, int al, String s) {
        int tx = 15 + ap.A.eP;
        int ty = 10 + ap.A.eQ;
        g.translate(-tx, -ty);
        ap.z.a(x, y, al, s, -1);
        ap.z.a(g);
        g.translate(tx, ty);
    }

    static String num(int n) {
        return new StringBuffer().append(n).toString();
    }

    // row pixel height: separator is a thin spacer so the gaps around every line are equal
    static int rh(int r) {
        return RT[r] == -3 ? 3 : 14;
    }

    static int span(int a, int b) {
        int n = 0;
        for (int i = a; i <= b; i++) n += rh(i);
        return n;
    }

    public static void pt(Graphics g, Canvas c) {
        if (!open) return;
        a ap = (a) c;
        int w = c.getWidth();
        int h = c.getHeight();
        int tot = span(0, NR - 1);
        int avail = h - 124;
        if (avail > tot) avail = tot;
        if (avail < 14) avail = 14;
        int bw = w - 40;
        if (bw > 200) bw = 200;
        int bx = (w - bw) / 2;
        int bh = avail + 41;
        int by = (h - bh) / 2 + 15;
        if (by + bh > h) by = h - bh;
        if (by < 0) by = 0;
        if (sel < top) top = sel;
        while (top < sel && span(top, sel) > avail) top++;
        while (top > 0 && span(top - 1, NR - 1) <= avail) top--;
        if (top < 0) top = 0;
        g.setClip(0, 0, w, h);
        g.setColor(1968176);
        g.fillRect(bx, by, bw, bh);
        g.setColor(8011716);
        g.drawRect(bx, by, bw - 1, bh - 1);
        g.setColor(4924552);
        g.drawRect(bx + 2, by + 2, bw - 5, bh - 5);
        g.fillRect(bx + 8, by + 18, bw - 16, 1);
        g.fillRect(bx + 8, by + bh - 20, bw - 16, 1);
        txt(ap, g, w / 2, by + 7, 1, "STATUS MODIFER");
        int y = by + 21;
        int end = by + 21 + avail;
        int r = top;
        for (; r < NR; r++) {
            int t = RT[r];
            if (y + rh(r) > end) break;
            if (r == sel) {
                g.setClip(0, 0, w, h);
                g.setColor(4924552);
                g.fillRect(bx + 6, y, bw - 12, 13);
                g.setColor(14269439);
                g.drawRect(bx + 6, y, bw - 13, 12);
            }
            if (t == -1) txt(ap, g, w / 2, y + 3, 1, "PLAYER");
            else if (t == -2) txt(ap, g, w / 2, y + 3, 1, "ENEMY");
            else if (t == -3) {
                g.setClip(0, 0, w, h);
                g.setColor(4924552);
                g.fillRect(bx + 8, y, bw - 16, 1);
            } else if (t >= 8) txt(ap, g, w / 2, y + 3, 1, "RESET");
            else {
                txt(ap, g, bx + 12, y + 3, 0, SN[t % 4]);
                txt(ap, g, bx + bw - 12, y + 3, 2, num(v[t]));
            }
            y += rh(r);
        }
        g.setClip(0, 0, w, h);
        g.setColor(14269439);
        if (top > 0)
            g.fillTriangle(bx + bw - 14, by + 12, bx + bw - 8, by + 12, bx + bw - 11, by + 8);
        if (r < NR)
            g.fillTriangle(bx + bw - 14, by + bh - 13, bx + bw - 8, by + bh - 13, bx + bw - 11, by + bh - 9);
        txt(ap, g, w / 2, by + bh - 14, 1, RT[sel] >= 8 ? "OK: RESET" : "4 6: CHANGE");
    }
}
