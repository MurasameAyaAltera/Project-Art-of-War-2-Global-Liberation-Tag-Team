import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;

/**
 * Pemasang patch "produksi AI" untuk h.class (Infantry Center / Vehicle Factory berflag musuh ikut memproduksi unit).
 * Salinan apa adanya dari aowtool.ClassPatcher (ModEditor Tahap 4: patchEnemyProduction, hasEnemyProduction,
 * hasNativeEnemyProduction beserta fungsi bantunya). Pure Java, tanpa ASM; sudah dites byte-per-byte terhadap hasil Tahap 3.
 */
public final class EnemyProd {
    private EnemyProd() {}
    // ------------------------------------------------------------------ AI production for enemy-owned player-type buildings

    private static final String PROD_MARK = "aowmod.enemyprod";

    public static boolean hasEnemyProduction(byte[] cls) {
        return indexOf(cls, PROD_MARK.getBytes()) >= 0 || hasNativeEnemyProduction(cls);
    }

    /**
     * True when class h already carries the enemy production rule without this editor's marker string (a jar patched by hand with
     * the same technique). Recognised by the three appended blocks:
     *   J gate    : iconst_3; irem; ifle; goto
     *   J class   : iconst_3; irem; iconst_1; isub; istore; goto
     *   p / q tech: if_icmpne; K; iconst_1; if_icmplt; K; iconst_2; if_icmpgt; iconst_1; goto
     */
    public static boolean hasNativeEnemyProduction(byte[] cls) {
        final int[] G = {0x06, 0x70, 0x9E, -1, -1, 0xA7, -1, -1};
        final int[] K = {0x06, 0x70, 0x04, 0x64, 0x36, -1, 0xA7, -1, -1};
        final int[] T1 = {0xA0, -1, -1, 0x1B, 0x04, 0xA1, -1, -1, 0x1B, 0x05, 0xA3, -1, -1, 0x04, 0xA7};
        final int[] T2 = {0xA0, -1, -1, 0x1C, 0x04, 0xA1, -1, -1, 0x1C, 0x05, 0xA3, -1, -1, 0x04, 0xA7};
        boolean g = false, k = false, t1 = false, t2 = false;
        for (int i = 0; i + 15 <= cls.length; i++) {
            if (mw(cls, i, G)) g = true;
            if (mw(cls, i, K)) k = true;
            if (mw(cls, i, T1)) t1 = true;
            if (mw(cls, i, T2)) t2 = true;
        }
        return g && k && t1 && t2;
    }

    /** "Class.name:desc" of a Fieldref constant, or "" for anything else. */
    private static String fieldRef(byte[] c, int[] off, int idx) {
        if (idx <= 0 || idx >= off.length - 1 || off[idx] == 0 || c[off[idx]] != 9) return "";
        int cls = u16(c, off[idx] + 1), nt = u16(c, off[idx] + 3);
        int cn = u16(c, off[cls] + 1), nm = u16(c, off[nt] + 1), ds = u16(c, off[nt] + 3);
        return utf(c, off, cn) + "." + utf(c, off, nm) + ":" + utf(c, off, ds);
    }

    /** Offsets of every constant-pool entry; the extra last element is the end of the pool. */
    private static int[] cpOffsets(byte[] cls) throws IOException {
        int cpCount = u16(cls, 8);
        int[] off = new int[cpCount + 1];
        int p = 10;
        for (int i = 1; i < cpCount; i++) {
            off[i] = p;
            int t = cls[p] & 255;
            switch (t) {
                case 1: p += 3 + u16(cls, p + 1); break;
                case 3: case 4: case 9: case 10: case 11: case 12: case 17: case 18: p += 5; break;
                case 5: case 6: p += 9; i++; break;
                case 7: case 8: case 16: p += 3; break;
                case 15: p += 4; break;
                default: throw new IOException("unknown constant tag " + t);
            }
        }
        off[cpCount] = p;
        return off;
    }

    /**
     * Lets the AI of the enemy side produce units from PLAYER-type buildings (Infantry Center = type 2, Vehicle Factory = type 3)
     * that carry the enemy owner flag. Stock game: only the red types 10/11 produce for the enemy. Three places in class h change,
     * each by a goto into a block appended at the END of that method's code (nothing moves, no branch offset / exception table
     * changes, max_stack and max_locals stay):
     *   J, gate  : "iconst_3; if_icmple skip"        -> "(category % 3) <= 0 ? skip : go"   (categories 1,2,4,5 pass; 0,3,-1 skip)
     *   J, class : "iconst_4; isub; istore 4"        -> "(category % 3) - 1; istore 4"      (1->0, 2->1, 4->0, 5->1)
     *   p and q  : "e.bm[category]" (tech level)      -> 1 when the building side is the enemy (gE == a.fh) and category is 1 or 2
     * Players keep their own tech level; maps without enemy-owned type 2/3 buildings behave exactly as before. Each site must occur
     * exactly once, otherwise an IOException is thrown and nothing is changed.
     */
    public static byte[] patchEnemyProduction(byte[] cls) throws IOException {
        if (hasEnemyProduction(cls)) return cls;
        int[] off = cpOffsets(cls);
        int cpCount = off.length - 1, cpEnd = off[cpCount];
        int p = cpEnd + 6;
        p += 2 + u16(cls, p) * 2;
        final int[] P1 = {0x33, 0x06, 0xA4, -1, -1, 0x2A, 0xB4, -1, -1, 0x11, 0x1A, 0x6F, 0x1D, 0x60, 0x33, 0x9C};
        final int[] P2 = {0x33, 0x07, 0x64, 0x36, -1, 0x1C, 0x15, -1, 0x9F};
        final int[][] P3 = {{0x2A, 0xB4, -1, -1, 0xB4, -1, -1, 0x1B, 0x33, 0x60, 0x33, 0x60},
                            {0x2A, 0xB4, -1, -1, 0xB4, -1, -1, 0x1C, 0x33, 0x60, 0x33, 0x60}};
        int jAttr = -1, jBody = -1, jLen = 0, j1 = -1, j2 = -1, jMethods = 0;
        int[] kAttr = {-1, -1}, kBody = {-1, -1}, kLen = new int[2], kAt = new int[2], kMeth = new int[2];
        int totalP1 = 0, totalP2 = 0;
        for (int pass = 0; pass < 2; pass++) {
            int n = u16(cls, p); p += 2;
            for (int i = 0; i < n; i++) {
                p += 6;
                int ac = u16(cls, p); p += 2;
                for (int k = 0; k < ac; k++) {
                    String an = utf(cls, off, u16(cls, p));
                    int al = i32(cls, p + 2);
                    if (pass == 1 && an.equals("Code")) {
                        int b = p + 6, cl = i32(cls, b + 4), cs = b + 8;
                        int a1 = -1, a2 = -1, n1 = 0, n2 = 0;
                        int[] at = {-1, -1}, nn = {0, 0};
                        for (int j = 0; j + 16 <= cl; j++) {
                            if (mw(cls, cs + j, P1)) { a1 = j; n1++; }
                            if (mw(cls, cs + j, P2)) { a2 = j; n2++; }
                            for (int v = 0; v < 2; v++) if (mw(cls, cs + j, P3[v])) { at[v] = j; nn[v]++; }
                        }
                        totalP1 += n1; totalP2 += n2;
                        if (n1 == 1 && n2 == 1) { jMethods++; jAttr = p; jBody = b; jLen = cl; j1 = a1; j2 = a2; }
                        for (int v = 0; v < 2; v++) if (nn[v] > 0) {
                            if (nn[v] != 1 || kBody[v] >= 0) throw new IOException("enemy production pattern P3 is not unique - is this the expected game jar?");
                            kAttr[v] = p; kBody[v] = b; kLen[v] = cl; kAt[v] = at[v];
                        }
                    }
                    p += 6 + al;
                }
            }
        }
        if (jMethods != 1 || totalP1 != 1 || totalP2 != 1 || kBody[0] < 0 || kBody[1] < 0 || kBody[0] == kBody[1] || kBody[0] == jBody || kBody[1] == jBody)
            throw new IOException("enemy production patterns not found - is this the expected game jar?");

        // field references the new blocks need: h.gE, h.a (type a) and a.fh; verified against the fields the original code reads
        int ofs0 = kBody[0] + 8 + kAt[0];
        String fb = fieldRef(cls, off, u16(cls, ofs0 + 2)), fbm = fieldRef(cls, off, u16(cls, ofs0 + 5));
        int dot = fb.indexOf('.');
        if (dot < 0 || !fb.endsWith(":Le;") || !fbm.endsWith(":[B") || !fbm.startsWith("e.bm:"))
            throw new IOException("enemy production: unexpected field references (" + fb + ", " + fbm + ")");
        String self = fb.substring(0, dot);
        int gE = -1, fA = -1, fh = -1;
        for (int i = 1; i < cpCount; i++) {
            if (off[i] == 0 || cls[off[i]] != 9) continue;
            String s = fieldRef(cls, off, i);
            if (s.equals(self + ".gE:I")) gE = i;
            else if (s.equals(self + ".a:La;")) fA = i;
            else if (s.equals("a.fh:I")) fh = i;
        }
        if (gE < 0 || fA < 0 || fh < 0) throw new IOException("enemy production: fields gE / a / a.fh not found");

        byte[] c = cls.clone();
        ByteArrayOutputStream[] add = {new ByteArrayOutputStream(), new ByteArrayOutputStream(), new ByteArrayOutputStream()};
        int jcs = jBody + 8;
        int C1 = jLen;
        int tgt1 = (j1 + 2) + s16(cls, jcs + j1 + 3);        // where "if_icmple" jumped (iconst_3 sits at j1+1, if_icmple at j1+2)
        int s1 = j1 + 1, cont1 = s1 + 4;
        ByteArrayOutputStream o = add[0];
        o.write(0x06); o.write(0x70);
        o.write(0x9E); w16(o, tgt1 - (C1 + 2));
        o.write(0xA7); w16(o, cont1 - (C1 + 5));
        int C2 = jLen + o.size();
        int s2 = j2 + 1, cont2 = s2 + 4, loc = cls[jcs + s2 + 3] & 255;
        o.write(0x06); o.write(0x70); o.write(0x04); o.write(0x64); o.write(0x36); o.write(loc);
        o.write(0xA7); w16(o, cont2 - (C2 + 6));
        put3(c, jcs + s1, 0xA7, C1 - s1); c[jcs + s1 + 3] = 0;
        put3(c, jcs + s2, 0xA7, C2 - s2); c[jcs + s2 + 3] = 0;
        wi32(c, jBody + 4, jLen + o.size());
        wi32(c, jAttr + 2, i32(cls, jAttr + 2) + o.size());
        for (int v = 0; v < 2; v++) {
            int cs = kBody[v] + 8, s = kAt[v], C = kLen[v], K = v == 0 ? 0x1B : 0x1C, cont = s + 9;
            int hb = u16(cls, cs + s + 2), hbm = u16(cls, cs + s + 5);
            ByteArrayOutputStream q = add[v + 1];
            q.write(0x2A); q.write(0xB4); w16(q, gE);
            q.write(0x2A); q.write(0xB4); w16(q, fA);
            q.write(0xB4); w16(q, fh);
            q.write(0xA0); w16(q, 17);
            q.write(K); q.write(0x04); q.write(0xA1); w16(q, 12);
            q.write(K); q.write(0x05); q.write(0xA3); w16(q, 7);
            q.write(0x04); q.write(0xA7); w16(q, cont - (C + 25));
            q.write(0x2A); q.write(0xB4); w16(q, hb);
            q.write(0xB4); w16(q, hbm);
            q.write(K); q.write(0x33);
            q.write(0xA7); w16(q, cont - (C + 37));
            if (q.size() != 40) throw new IOException("internal error: block size " + q.size());
            put3(c, cs + s, 0xA7, C - s);
            for (int z = 3; z < 9; z++) c[cs + s + z] = 0;
            wi32(c, kBody[v] + 4, C + q.size());
            wi32(c, kAttr[v] + 2, i32(cls, kAttr[v] + 2) + q.size());
        }
        // splice: marker constant at the end of the pool, each block at the end of its method's code (ascending file position)
        int[][] ins = new int[3][];                   // {file position, index into add}
        ins[0] = new int[] {jBody + 8 + jLen, 0};
        ins[1] = new int[] {kBody[0] + 8 + kLen[0], 1};
        ins[2] = new int[] {kBody[1] + 8 + kLen[1], 2};
        java.util.Arrays.sort(ins, new java.util.Comparator<int[]>() { public int compare(int[] x, int[] y) { return x[0] - y[0]; } });
        ByteArrayOutputStream mark = new ByteArrayOutputStream();
        DataOutputStream md = new DataOutputStream(mark);
        md.writeByte(1); md.writeUTF(PROD_MARK);
        byte[] mk = mark.toByteArray();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(c, 0, cpEnd);
        out.write(mk, 0, mk.length);
        int pos = cpEnd;
        for (int[] x : ins) {
            out.write(c, pos, x[0] - pos);
            byte[] ab = add[x[1]].toByteArray();
            out.write(ab, 0, ab.length);
            pos = x[0];
        }
        out.write(c, pos, c.length - pos);
        byte[] r = out.toByteArray();
        r[8] = (byte) ((cpCount + 1) >> 8); r[9] = (byte) (cpCount + 1);
        return r;
    }

    /** Byte pattern match where -1 is a wildcard. */
    private static boolean mw(byte[] c, int at, int[] v) {
        if (at + v.length > c.length) return false;
        for (int i = 0; i < v.length; i++) if (v[i] >= 0 && (c[at + i] & 255) != v[i]) return false;
        return true;
    }

    private static boolean m(byte[] c, int at, int... v) {
        if (at + v.length > c.length) return false;
        for (int i = 0; i < v.length; i++) if ((c[at + i] & 255) != v[i]) return false;
        return true;
    }
    private static void put3(byte[] c, int at, int op, int rel) {
        c[at] = (byte) op; c[at + 1] = (byte) (rel >> 8); c[at + 2] = (byte) rel;
    }
    private static void w16(ByteArrayOutputStream o, int v) { o.write(v >> 8); o.write(v); }
    private static void wi32(byte[] b, int at, int v) { b[at] = (byte) (v >> 24); b[at + 1] = (byte) (v >> 16); b[at + 2] = (byte) (v >> 8); b[at + 3] = (byte) v; }
    private static int i32(byte[] b, int o) { return ((b[o] & 255) << 24) | ((b[o + 1] & 255) << 16) | ((b[o + 2] & 255) << 8) | (b[o + 3] & 255); }
    private static int s16(byte[] b, int o) { return (short) (((b[o] & 255) << 8) | (b[o + 1] & 255)); }
    static String utf(byte[] c, int[] off, int idx) {
        int o = off[idx];
        return new String(c, o + 3, u16(c, o + 1));
    }
    static int u16(byte[] b, int o) { return ((b[o] & 255) << 8) | (b[o + 1] & 255); }
    static int indexOf(byte[] h, byte[] n) {
        outer:
        for (int i = 0; i + n.length <= h.length; i++) {
            for (int j = 0; j < n.length; j++) if (h[i + j] != n[j]) continue outer;
            return i;
        }
        return -1;
    }
}
