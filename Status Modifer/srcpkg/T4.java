import javax.microedition.lcdui.*;
import java.io.*;
import java.util.*;

public class T4 {
    static int fails = 0, oks = 0;
    static void eq(String n, int got, int exp) { boolean ok = got == exp; if (ok) oks++; else { fails++; System.out.println("FAIL " + n + " got=" + got + " exp=" + exp); } }
    static void tr(String n, boolean c) { eq(n, c ? 1 : 0, 1); }
    static int f(int r, int a) { return Math.max(1, Math.min(r * (10 - a) / 10, r - a)); }

    public static void main(String[] x) throws Exception {
        a ap = new a(); ap.A = new e(); ap.z = new d(); ap.fg = 0; sfx.cv = ap;
        byte[][] Q = new byte[5][19]; byte[][] R = new byte[3][25]; byte[] F = new byte[7100]; byte[] eN = new byte[2];

        // ---------- STATUS: damage / armor / speed with the new 8-slot layout ----------
        Q[2][4] = 3; R[0][10] = 20; eN[1] = 5; eN[0] = 2;
        F[2323 + 60] = 4; F[2323 + 7] = 4;
        eq("zero unit", sted.adj(Q, R, F, eN, 60, 10, 17), 17);
        sted.v[0] = 10;
        eq("PL dmg+10 vs enemy unit", sted.adj(Q, R, F, eN, 60, 10, f(20, 3)), Math.min(127, f(30, 3)));
        eq("PL dmg not vs own unit", sted.adj(Q, R, F, eN, 7, 10, 14), 14);
        sted.v[0] = 0; sted.v[5] = 4;
        eq("EN armor+4 on enemy unit (v[5])", sted.adj(Q, R, F, eN, 60, 10, f(20, 3)), Math.max(1, f(20, 7)));
        eq("EN armor not on player unit", sted.adj(Q, R, F, eN, 7, 10, f(20, 3)), f(20, 3));
        sted.v[5] = 0; sted.v[4] = 50;
        eq("EN dmg+50 on player unit (v[4])", sted.adj(Q, R, F, eN, 7, 10, f(20, 3)), Math.min(127, f(70, 3)));
        eq("EN dmg does not hit enemy unit", sted.adj(Q, R, F, eN, 60, 10, f(20, 3)), f(20, 3));
        sted.v[4] = 0; sted.v[1] = 127;
        eq("PL armor 127 on player unit floor 1", sted.adj(Q, R, F, eN, 7, 10, f(20, 3)), 1);
        sted.v[1] = 0;
        sted.v[2] = 3; sted.v[6] = 9;
        eq("sp PL 8-3", sted.sp(8, 7), 5); eq("sp EN floor 2", sted.sp(9, 60), 2); eq("sp EN 9-9 clamp", sted.sp(5, 60), 2);
        sted.v[2] = 0; sted.v[6] = 0;
        // cooldown value must not leak into speed / dmg
        sted.v[3] = 9; sted.v[7] = 9;
        eq("cooldown slot doesnt change sp", sted.sp(8, 7), 8); eq("cooldown slot doesnt change adj", sted.adj(Q, R, F, eN, 60, 10, 17), 17);
        sted.v[3] = 0; sted.v[7] = 0;
        // panel helpers
        sted.v[0] = 3; sted.v[1] = 2; sted.v[2] = 2;
        eq("pd", sted.pd(8), 11); eq("pa", sted.pa(4), 6); eq("panel speed", 10 - sted.ps(6), 6);
        for (int i = 0; i < 8; i++) sted.v[i] = 0;

        // ---------- COOLDOWN: one value drives training + research + building ----------
        for (int i = 0; i < 8; i++) sted.v[i] = 0;
        F[6565 + 5] = 10; sted.tp(F, 5, 40); eq("tp N=0 unchanged", F[6565 + 5], 10);
        sted.v[3] = 3; sted.tp(F, 5, 40); eq("tp PLAYER +3", F[6565 + 5], 13);
        F[6565 + 5] = 39; sted.tp(F, 5, 40); eq("tp clamp to dur", F[6565 + 5], 40);
        sted.tp(F, 5, 40); eq("tp at dur stays", F[6565 + 5], 40);
        F[6565 + 60] = 10; sted.tp(F, 60, 40); eq("tp ENEMY not affected by PLAYER", F[6565 + 60], 10);
        sted.v[7] = 9; sted.tp(F, 60, 40); eq("tp ENEMY +9", F[6565 + 60], 19);
        F[6565 + 61] = 5; sted.tp(F, 61, 200); eq("tp dur>127", F[6565 + 61], 14);
        F[6565 + 61] = 120; sted.tp(F, 61, 200); eq("tp dur>127 clamp 127", F[6565 + 61], 127);
        F[6565 + 61] = 127; sted.tp(F, 61, 200); eq("tp stays 127 (no wrap)", F[6565 + 61], 127);
        F[6767 + 3] = 100; F[6565 + 3] = 20; sted.tr(F, 3); eq("tr PLAYER +3 (same value as training)", F[6565 + 3], 23);
        F[6565 + 3] = 99; sted.tr(F, 3); eq("tr clamp to research dur", F[6565 + 3], 100);
        F[6767 + 3] = 0; F[6565 + 3] = 0; sted.tr(F, 3); eq("tr dur 0 no-op", F[6565 + 3], 0);
        F[6767 + 53] = 50; F[6565 + 53] = 10; sted.tr(F, 53); eq("tr ENEMY +9", F[6565 + 53], 19);
        byte[] rr = new byte[500]; short[] ss = new short[142]; ss[59] = 100; rr[100 + 6] = (byte) 200;
        F[5656 + 8] = 6; F[5454 + 8] = (byte) 100; sted.tb(F, 8, rr, ss); eq("tb PLAYER +3 hp (same value)", F[5454 + 8] & 255, 103);
        F[5454 + 8] = (byte) 199; sted.tb(F, 8, rr, ss); eq("tb clamp to max hp (200)", F[5454 + 8] & 255, 200);
        sted.tb(F, 8, rr, ss); eq("tb at max stays", F[5454 + 8] & 255, 200);
        F[5454 + 8] = (byte) 250; sted.tb(F, 8, rr, ss); eq("tb above max unchanged", F[5454 + 8] & 255, 250);
        F[5656 + 58] = 6; F[5454 + 58] = (byte) 50; sted.tb(F, 58, rr, ss); eq("tb ENEMY +9", F[5454 + 58] & 255, 59);
        eq("id 0 ignored", sted.cn(0), 0); eq("id 101 ignored", sted.cn(101), 0);
        ap.fg = 1; eq("fg=1: side1 uses PLAYER value", sted.cn(60), 3); eq("fg=1: side0 uses ENEMY value", sted.cn(7), 9); ap.fg = 0;
        // speed / damage rows must not be changed by COOLDOWN and vice versa
        sted.v[3] = 5; eq("sp unaffected by cooldown", sted.sp(8, 7), 8); sted.v[3] = 0; sted.v[7] = 0;
        sted.v[2] = 4; F[6565 + 5] = 10; sted.tp(F, 5, 40); eq("SPEED row does not speed training", F[6565 + 5], 10); sted.v[2] = 0;
        for (int i = 0; i < 8; i++) sted.v[i] = 0;

        // ---------- record migration ----------
        sted.lv(new byte[]{1, 2, 3, 4, 5, 6});
        eq("legacy rec: P dmg", sted.v[0], 1); eq("legacy: P speed", sted.v[2], 3); eq("legacy: P cd", sted.v[3], 0);
        eq("legacy: E dmg", sted.v[4], 4); eq("legacy: E armor", sted.v[5], 5); eq("legacy: E speed", sted.v[6], 6); eq("legacy: E cd", sted.v[7], 0);
        sted.lv(new byte[]{1, 2, 3, 4, 5, 6, 7, 8});
        eq("new rec: P cd clamp 9", sted.v[3], 4); eq("new rec: E cd", sted.v[7], 8);
        sted.lv(new byte[]{(byte) 200, 127, 100, 100, 1, 1, 100, 100});
        eq("neg byte -> 0", sted.v[0], 0); eq("speed clamp 9", sted.v[2], 9); eq("cd clamp 9", sted.v[3], 9); eq("E speed clamp 9", sted.v[6], 9);
        sted.lv(null); eq("null rec zero", sted.v[3], 0);
        sted.lv(new byte[]{1, 2}); eq("short rec ignored", sted.v[0], 0);

        // ---------- STATUS keys ----------
        for (int i = 0; i < 8; i++) sted.v[i] = 0;
        sted.op(); eq("open", sted.open ? 1 : 0, 1); eq("sel start", sted.sel, 1);
        sted.ky(6); eq("right +1", sted.v[0], 1); sted.ky(3); eq("3 +10", sted.v[0], 11); sted.ky(1); eq("1 -10", sted.v[0], 1);
        sted.ky(4); sted.ky(4); eq("clamp 0", sted.v[0], 0);
        sted.ky(8); sted.ky(8); eq("sel speed row", sted.sel, 3); sted.ky(8); eq("sel COOLDOWN row", sted.sel, 4);
        sted.ky(6); eq("cooldown +1 (v[3])", sted.v[3], 1); eq("speed untouched", sted.v[2], 0);
        for (int i = 0; i < 20; i++) sted.ky(6); eq("cooldown clamp 9", sted.v[3], 9);
        sted.ky(8); eq("down to PLAYER RESET", sted.sel, 5); eq("RESET row type", sted.RT[sted.sel], 8);
        sted.ky(8); eq("skip separator+ENEMY header to ENEMY dmg", sted.sel, 8);
        eq("ENEMY dmg slot = 4", sted.RT[sted.sel], 4);
        for (int i = 0; i < 40; i++) sted.ky(3); eq("ENEMY dmg clamp 127", sted.v[4], 127);
        sted.ky(8); sted.ky(8); sted.ky(8); eq("ENEMY COOLDOWN row", sted.RT[sted.sel], 7);
        sted.ky(6); sted.ky(6); eq("ENEMY cooldown +2 (v[7])", sted.v[7], 2);
        sted.ky(8); eq("ENEMY RESET row", sted.RT[sted.sel], 9);
        sted.v[0] = 5; sted.v[1] = 5; sted.v[2] = 5; sted.v[3] = 5; sted.v[4] = 5; sted.v[5] = 5; sted.v[6] = 5; sted.v[7] = 5;
        sted.ky(5); eq("ENEMY reset clears 4..7", sted.v[4] + sted.v[5] + sted.v[6] + sted.v[7], 0); eq("ENEMY reset keeps PLAYER", sted.v[0] + sted.v[1] + sted.v[2] + sted.v[3], 20);
        sted.ky(8); eq("wrap to first selectable", sted.sel, 1);
        sted.ky(2); eq("up wraps to ENEMY RESET", sted.RT[sted.sel], 9);
        sted.sel = 5; sted.ky(10); eq("PLAYER reset clears 0..3", sted.v[0] + sted.v[1] + sted.v[2] + sted.v[3], 0);
        sted.ky(11); eq("back closes", sted.open ? 1 : 0, 0);

        // ---------- render, every mode, many heights, every selection ----------
        int[] hs = {320, 240, 200, 160, 400, 100, 64};
        for (int mode = 0; mode < 1; mode++) {
            sted.op();
            for (int hh = 0; hh < hs.length; hh++) {
                for (int se = 0; se < sted.NR; se++) {
                    if (sted.RT[se] == -3 || sted.RT[se] < 0) continue;
                    ap.H = hs[hh]; sted.sel = se; sted.top = 0; d.log.clear();
                    try { sted.pt(new Graphics(), ap); } catch (Throwable t) { fails++; System.out.println("FAIL render mode" + mode + " h" + hs[hh] + " sel" + se + " " + t); }
                    if (hs[hh] == 320 && se == 1) {
                        String all = d.log.toString();
                        tr("mode" + mode + " h320 shows title", all.contains(mode == 0 ? "STATUS MODIFER" : "x"));
                        tr("mode" + mode + " shows PLAYER/ENEMY", all.contains("PLAYER") && all.contains("ENEMY"));
                        if (mode == 0) tr("status h320 shows 2x COOLDOWN", all.indexOf("COOLDOWN") != all.lastIndexOf("COOLDOWN") && all.contains("COOLDOWN"));
                        if (mode == 0) System.out.println(all);
                    }
                }
            }
            // scrolling: at small height, selecting the last row must make it visible
            ap.H = 160; sted.sel = sted.NR - 1; sted.top = 0; d.log.clear(); sted.pt(new Graphics(), ap);
            tr("mode" + mode + " h160 last row (RESET) visible after scroll", d.log.toString().contains("RESET"));
            sted.ky(11);
        }
        System.out.println("checks ok=" + oks + " fails=" + fails);
        System.out.println(fails == 0 ? "ALL OK" : "FAILS=" + fails);
    }
}
