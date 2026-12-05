import java.net.*;
import java.util.*;
import java.util.zip.*;
public class Ver {
    public static void main(String[] a) throws Exception {
        URL u = new java.io.File(a[0]).toURI().toURL();
        URLClassLoader cl = new URLClassLoader(new URL[]{u}, Ver.class.getClassLoader());
        ZipFile z = new ZipFile(a[0]);
        int ok = 0, bad = 0;
        for (Enumeration<? extends ZipEntry> en = z.entries(); en.hasMoreElements();) {
            String n = en.nextElement().getName();
            if (!n.endsWith(".class")) continue;
            String cn = n.substring(0, n.length() - 6).replace('/', '.');
            try {
                Class<?> c = Class.forName(cn, false, cl);
                c.getDeclaredMethods();   // forces link + verify
                c.getDeclaredFields();
                ok++;
            } catch (Throwable t) {
                bad++;
                System.out.println("FAIL " + cn + ": " + t);
            }
        }
        System.out.println("ok=" + ok + " bad=" + bad);
    }
}
