package crk;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.InputStream;
import javax.microedition.rms.RecordStore;

/**
 * RANDOM MAP support for Art of War 2 - Global Confederation.
 *  - run()      replaces canvas.start() in aow2.startApp: starts the game, then registers the RANDOM MAP slot
 *  - pre(slot)  called at the start of e.e(int) (the map-slot loader): regenerates the map every time it is entered
 *  - loadMode / loadDone / onSave keep a saved game on the same random map (seed stored in RMS)
 * CLDC 1.0 safe.
 */
public class Maps {
    static final int RSLOT = 15, RID = 16;
    static final String NAME = "RANDOM MAP";

    static boolean loadFlag;
    static long cur, lastT;
    static byte[][] tpl;

    public static void run(canvas c) {
        c.start();
        try {
            install();
        } catch (Throwable t) {
            System.out.println(t);
        }
    }

    public static void loadMode() { loadFlag = true; }

    public static void loadDone() { loadFlag = false; }

    public static void onSave(int u) {
        try {
            if (u == RSLOT + 7 && cur != 0) writeSeed(cur);
        } catch (Throwable t) {
        }
    }

    public static void pre(int slot) {
        if (slot != RSLOT) return;
        try {
            long now = System.currentTimeMillis();
            long seed;
            if (loadFlag) {
                seed = readSeed();
                if (seed == 0) seed = fresh(now);
            } else if (cur != 0 && now - lastT < 3000) {
                seed = cur;                     // same entry loaded twice in a row: keep the same map
            } else {
                seed = fresh(now);
            }
            cur = seed;
            lastT = now;
            writeMap(RGen.make(seed, templates()));
        } catch (Throwable t) {
            System.out.println(t);
        }
    }

    static long counter;

    static long fresh(long now) {
        counter++;
        long s = now * 6364136223846793005L + counter * 1442695040888963407L + 12345L;
        s ^= (s >>> 29);
        if (s == 0) s = 1;
        return s;
    }

    // ------------------------------------------------------------------ resources
    static byte[][] templates() throws Exception {
        if (tpl == null) {
            byte[][] t = new byte[16][];
            for (int i = 1; i <= 15; i++) t[i] = readAll("/map" + i);
            tpl = t;
        }
        return tpl;
    }

    static byte[] readAll(String path) throws Exception {
        InputStream in = Maps.class.getResourceAsStream(path);
        if (in == null) return null;
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[1024];
        int n;
        while ((n = in.read(buf, 0, buf.length)) > 0) bo.write(buf, 0, n);
        in.close();
        return bo.toByteArray();
    }

    // ------------------------------------------------------------------ record stores
    static String slotStore(int slot) {
        StringBuffer sb = new StringBuffer();
        sb.append("aow21");
        if (slot < 10) sb.append('0');
        sb.append(slot);
        return sb.toString();
    }

    static void writeMap(byte[] data) throws Exception {
        RecordStore rs = RecordStore.openRecordStore(slotStore(RSLOT), true);
        if (rs.getNumRecords() == 0) rs.addRecord(data, 0, data.length);
        else rs.setRecord(1, data, 0, data.length);
        rs.closeRecordStore();
    }

    static void writeSeed(long seed) throws Exception {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        new DataOutputStream(bo).writeLong(seed);
        byte[] b = bo.toByteArray();
        RecordStore rs = RecordStore.openRecordStore("aow2rnd", true);
        if (rs.getNumRecords() == 0) rs.addRecord(b, 0, b.length);
        else rs.setRecord(1, b, 0, b.length);
        rs.closeRecordStore();
    }

    static long readSeed() {
        try {
            RecordStore rs = RecordStore.openRecordStore("aow2rnd", true);
            long v = 0;
            if (rs.getNumRecords() > 0) v = new DataInputStream(new ByteArrayInputStream(rs.getRecord(1))).readLong();
            rs.closeRecordStore();
            return v;
        } catch (Throwable t) {
            return 0;
        }
    }

    /** Adds the RANDOM MAP entry to the game's slot table (record 1 of "aow212") when it is not there yet. */
    static void install() throws Exception {
        RecordStore st = RecordStore.openRecordStore("aow212", true);
        if (st.getNumRecords() == 0) { st.closeRecordStore(); return; }
        byte[] old = st.getRecord(1);
        DataInputStream di = new DataInputStream(new ByteArrayInputStream(old));
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        DataOutputStream dos = new DataOutputStream(bo);
        byte[] head = new byte[21];
        di.readFully(head);
        dos.write(head, 0, 21);
        boolean changed = false;
        for (int s = 0; s < 100; s++) {
            int v = di.readShort();
            String nm = null;
            if (v >= 0) {
                int len = di.readByte();
                byte[] nb = new byte[len];
                di.readFully(nb);
                nm = new String(nb);
            }
            if (s == RSLOT && (v != RID || !NAME.equals(nm))) {
                v = RID;
                nm = NAME;
                changed = true;
            }
            dos.writeShort(v);
            if (v >= 0) {
                dos.writeByte(nm.length());
                for (int k = 0; k < nm.length(); k++) dos.writeByte(nm.charAt(k));
            }
        }
        byte[] rest = new byte[di.available()];
        di.readFully(rest);
        dos.write(rest, 0, rest.length);
        if (changed) {
            byte[] out = bo.toByteArray();
            st.setRecord(1, out, 0, out.length);
        }
        st.closeRecordStore();
        if (changed) {
            long seed = fresh(System.currentTimeMillis());
            writeMap(RGen.make(seed, templates()));
        }
    }
}
