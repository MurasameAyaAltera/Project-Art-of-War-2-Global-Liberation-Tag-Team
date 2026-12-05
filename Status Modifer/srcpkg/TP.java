// logic tests for the production-panel helpers (sted.pd / pa / ps)
public class TP {
    static int fails = 0;
    static void eq(String n, int got, int exp) { boolean ok = got == exp; if (!ok) fails++; System.out.println((ok ? "ok   " : "FAIL ") + n + " got=" + got + " exp=" + exp); }
    public static void main(String[] x) {
        for (int i = 0; i < 6; i++) sted.v[i] = 0;
        eq("pd zero", sted.pd(8), 8); eq("pa zero", sted.pa(4), 4); eq("ps zero", sted.ps(6), 6);
        sted.v[0] = 3; sted.v[1] = 2; sted.v[2] = 2; sted.v[3] = 50; sted.v[4] = 50; sted.v[5] = 9;
        eq("pd +3 (Grenadier 8 -> 11)", sted.pd(8), 11);
        eq("pa +2 (Zeus 4 -> 6)", sted.pa(4), 6);
        eq("panel speed 10-ps (Grenadier 4 -> 6)", 10 - sted.ps(6), 6);
        eq("panel speed not capped at 8 (base 8 +2 -> 4)", 10 - sted.ps(4), 8);
        eq("enemy bonus not used by pd", sted.pd(8), 11);
        sted.v[0] = 127; sted.v[1] = 127; sted.v[2] = 9;
        eq("pd cap 127", sted.pd(24), 127); eq("pa cap 127", sted.pa(4), 127);
        eq("speed N=9, frames 6 -> panel shows 13", 10 - sted.ps(6), 13);
        eq("speed N=9, frames 2 -> panel shows 17", 10 - sted.ps(2), 17);
        System.out.println(fails == 0 ? "ALL OK" : "FAILS=" + fails);
    }
}
