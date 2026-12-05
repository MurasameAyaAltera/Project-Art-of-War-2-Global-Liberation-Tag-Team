import org.objectweb.asm.*;
import java.io.*; import java.util.zip.*; import java.util.*;
public class AsmCheck {
  public static void main(String[] a) throws Exception {
    int bad=0, n=0;
    try (ZipFile z = new ZipFile(a[0])) {
      for (Enumeration<? extends ZipEntry> e = z.entries(); e.hasMoreElements();) {
        ZipEntry en = e.nextElement(); if (!en.getName().endsWith(".class")) continue;
        byte[] b = z.getInputStream(en).readAllBytes();
        int ver = ((b[6]&255)<<8)|(b[7]&255);
        n++;
        try { ClassReader cr = new ClassReader(b); ClassWriter cw = new ClassWriter(0); cr.accept(cw, 0); // pola transformer biasa
              if (a.length>1) { ClassWriter cw2 = new ClassWriter(ClassWriter.COMPUTE_MAXS); new ClassReader(b).accept(cw2, ClassReader.EXPAND_FRAMES);} 
        } catch (Throwable t) { bad++; System.out.println("GAGAL v"+ver+" "+en.getName()+" : "+t); }
      }
    }
    System.out.println("ASM: kelas="+n+" gagal="+bad); if (bad>0) System.exit(1);
  }
}
