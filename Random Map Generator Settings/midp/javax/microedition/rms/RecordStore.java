package javax.microedition.rms;
import java.util.*;
public class RecordStore { static final Map<String,List<byte[]>> S=new HashMap<>(); final List<byte[]> r; RecordStore(List<byte[]> r){this.r=r;}
 public static synchronized RecordStore openRecordStore(String n,boolean c)throws Exception{ if(!S.containsKey(n)){if(!c)throw new Exception("no store");S.put(n,new ArrayList<>());} return new RecordStore(S.get(n));}
 public static void deleteRecordStore(String n)throws Exception{if(S.remove(n)==null)throw new Exception("no store");}
 public static void file(String f,boolean save)throws Exception{ java.io.File x=new java.io.File(f); if(save){try(java.io.ObjectOutputStream o=new java.io.ObjectOutputStream(new java.io.FileOutputStream(x))){o.writeObject(new HashMap<>(S));}} else if(x.exists()){try(java.io.ObjectInputStream i=new java.io.ObjectInputStream(new java.io.FileInputStream(x))){S.putAll((Map<String,List<byte[]>>)i.readObject());}} }
 public static byte[] peek(String n){List<byte[]> l=S.get(n);return l==null||l.isEmpty()?null:l.get(0);}
 public int addRecord(byte[] b,int o,int l)throws Exception{r.add(Arrays.copyOfRange(b,o,o+l));return r.size();}
 public void setRecord(int i,byte[] b,int o,int l)throws Exception{r.set(i-1,Arrays.copyOfRange(b,o,o+l));}
 public byte[] getRecord(int i)throws Exception{return r.get(i-1).clone();}
 public int getRecord(int i,byte[] d,int o)throws Exception{byte[] s=r.get(i-1);System.arraycopy(s,0,d,o,s.length);return s.length;}
 public int getNumRecords()throws Exception{return r.size();} public int getSize()throws Exception{int n=0;for(byte[] b:r)n+=b.length;return n;} public void closeRecordStore()throws Exception{} }
