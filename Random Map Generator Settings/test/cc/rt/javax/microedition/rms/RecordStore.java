package javax.microedition.rms;
import java.util.*;
/** RMS dalam memori, hanya untuk uji headless CCUnit. */
public class RecordStore {
  static final Map<String, List<byte[]>> DB = new HashMap<>();
  final List<byte[]> r;
  RecordStore(List<byte[]> r) { this.r = r; }
  public static RecordStore openRecordStore(String n, boolean c) throws RecordStoreException {
    if (!c && !DB.containsKey(n)) throw new RecordStoreNotFoundException(n);   // seperti MIDP: create = false pada store yang tak ada
    return new RecordStore(DB.computeIfAbsent(n, k -> new ArrayList<>()));
  }
  public static boolean exists(String n) { return DB.containsKey(n); }
  public static int count(String n) { List<byte[]> l = DB.get(n); return l == null ? -1 : l.size(); }
  public static void deleteRecordStore(String n) throws RecordStoreException { DB.remove(n); }
  public void closeRecordStore() throws RecordStoreException {}
  public int getNumRecords() throws RecordStoreException { return r.size(); }
  public byte[] getRecord(int i) throws RecordStoreException { return r.get(i - 1).clone(); }
  public int addRecord(byte[] d, int o, int l) throws RecordStoreException { r.add(Arrays.copyOfRange(d, o, o + l)); return r.size(); }
  public void setRecord(int i, byte[] d, int o, int l) throws RecordStoreException { r.set(i - 1, Arrays.copyOfRange(d, o, o + l)); }
  public static void poke(String n, byte[] d) { List<byte[]> l = DB.computeIfAbsent(n, k -> new ArrayList<>()); if (l.isEmpty()) l.add(d.clone()); else l.set(0, d.clone()); }
  public static byte[] peek(String n) { List<byte[]> l = DB.get(n); return l == null || l.isEmpty() ? null : l.get(0); }
}
