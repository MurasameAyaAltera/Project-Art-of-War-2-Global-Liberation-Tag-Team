package javax.microedition.rms;
public class RecordStore {
 public static RecordStore openRecordStore(String n, boolean c) throws RecordStoreException { return null; }
 public static void deleteRecordStore(String n) throws RecordStoreException {}
 public void closeRecordStore() throws RecordStoreException {}
 public int getNumRecords() throws RecordStoreException { return 0; }
 public byte[] getRecord(int i) throws RecordStoreException { return null; }
 public int addRecord(byte[] d,int o,int l) throws RecordStoreException { return 0; }
 public void setRecord(int i,byte[] d,int o,int l) throws RecordStoreException {}
}
