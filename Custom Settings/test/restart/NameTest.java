import java.lang.reflect.*;
public class NameTest {
    static int fail=0;
    static void chk(String n, boolean ok){ System.out.println((ok?"LULUS ":"GAGAL ")+n); if(!ok) fail++; }
    public static void main(String[] a) throws Exception {
        Field uf = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe"); uf.setAccessible(true);
        sun.misc.Unsafe U = (sun.misc.Unsafe) uf.get(null);
        Class<?> ec = Class.forName("e"), rc = Class.forName("rmn");
        Method m = rc.getDeclaredMethod("ccName", ec); m.setAccessible(true);
        Field H=ec.getDeclaredField("H"), u=ec.getDeclaredField("u"), J=ec.getDeclaredField("J");
        for (Field f: new Field[]{H,u,J}) f.setAccessible(true);
        Object E = U.allocateInstance(ec);
        // 1. Custom Campaign, J[99]=null
        H.setInt(E,1); u.setInt(E,106); J.set(E,new String[100]);
        m.invoke(null,E); String[] j=(String[])J.get(E);
        chk("J[99] null -> terisi: "+j[99], j[99]!=null && j[99].length()>0);
        String first=j[99];
        m.invoke(null,E); chk("dipanggil ulang (Restart berulang) tetap sama", first.equals(((String[])J.get(E))[99]));
        j[99]="X"; m.invoke(null,E); chk("nilai yang sudah ada tidak ditimpa", "X".equals(j[99]));
        // 2. bukan Custom Campaign
        j=new String[100]; J.set(E,j); H.setInt(E,0); u.setInt(E,106); m.invoke(null,E); chk("H=0 tak disentuh", j[99]==null);
        H.setInt(E,1); u.setInt(E,9); m.invoke(null,E); chk("u=9 tak disentuh", j[99]==null);
        // 3. pengaman
        J.set(E,null); u.setInt(E,106); m.invoke(null,E); chk("J null: tanpa exception", true);
        J.set(E,new String[50]); m.invoke(null,E); chk("J pendek: tanpa exception", true);
        System.out.println(fail==0?"SEMUA LULUS":"ADA GAGAL"); System.exit(fail);
    }
}
