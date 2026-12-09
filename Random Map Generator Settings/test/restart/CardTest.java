import java.lang.reflect.*;
public class CardTest {
    static int fail=0;
    static void chk(String n, boolean ok){ System.out.println((ok?"LULUS ":"GAGAL ")+n); if(!ok) fail++; }
    public static void main(String[] a) throws Exception {
        Class<?> c = Class.forName("crk.CCamp");
        Field st=c.getDeclaredField("st"), cur=c.getDeclaredField("cur"), tt=c.getDeclaredField("tt"), bb=c.getDeclaredField("bb");
        for (Field f: new Field[]{st,cur,tt,bb}) f.setAccessible(true);
        Method r=c.getMethod("restartCard");
        st.setInt(null,5); cur.setInt(null,9);
        chk("data belum dimuat -> false", !(Boolean)r.invoke(null));
        tt.set(null,new String[]{"A","B","C","D","E","F","G","H","I","Final Unity"});
        bb.set(null,new String[]{"","","","","","","","","","Ini adalah pertempuran terakhir di benteng utama"});
        chk("RUN + misi 10 -> true", (Boolean)r.invoke(null));
        chk("st = CARD (4)", st.getInt(null)==4);
        String[] h=(String[])c.getField("head").get(null);
        chk("judul kartu: "+String.join("|",h), h.length>0 && h[0].equals("FINAL UNITY"));
        st.setInt(null,0); chk("st != RUN -> false", !(Boolean)r.invoke(null));
        st.setInt(null,5); cur.setInt(null,99); chk("cur di luar rentang -> false", !(Boolean)r.invoke(null));
        System.out.println(fail==0?"SEMUA LULUS":"ADA GAGAL"); System.exit(fail);
    }
}
