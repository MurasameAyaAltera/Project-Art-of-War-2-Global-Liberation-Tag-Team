import jdk.internal.org.objectweb.asm.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

public class Patcher {
    static final int API = Opcodes.ASM9;

    static byte[] patch(byte[] cls, final String which) {
        ClassReader cr = new ClassReader(cls);
        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        final int[] hits = new int[4];
        cr.accept(new ClassVisitor(API, cw) {
            public MethodVisitor visitMethod(int acc, final String name, final String desc, String sig, String[] ex) {
                MethodVisitor mv = super.visitMethod(acc, name, desc, sig, ex);
                if (which.equals("aow2")) {
                    return new MethodVisitor(API, mv) {
                        public void visitMethodInsn(int op, String o, String n, String d, boolean itf) {
                            if (op == Opcodes.INVOKEVIRTUAL && o.equals("crk/canvas") && n.equals("start") && d.equals("()V")) {
                                hits[0]++;
                                super.visitMethodInsn(Opcodes.INVOKESTATIC, "crk/Maps", "run", "(Lcrk/canvas;)V", false);
                            } else super.visitMethodInsn(op, o, n, d, itf);
                        }
                    };
                }
                // class e
                if (name.equals("e") && desc.equals("(I)V")) {
                    hits[0]++;
                    return new MethodVisitor(API, mv) {
                        public void visitCode() {
                            super.visitCode();
                            super.visitVarInsn(Opcodes.ILOAD, 1);
                            super.visitMethodInsn(Opcodes.INVOKESTATIC, "crk/Maps", "pre", "(I)V", false);
                        }
                    };
                }
                if (name.equals("an") && desc.equals("()V")) {
                    hits[1]++;
                    return new MethodVisitor(API, mv) {
                        public void visitCode() {
                            super.visitCode();
                            super.visitVarInsn(Opcodes.ALOAD, 0);
                            super.visitFieldInsn(Opcodes.GETFIELD, "e", "u", "I");
                            super.visitMethodInsn(Opcodes.INVOKESTATIC, "crk/Maps", "onSave", "(I)V", false);
                        }
                    };
                }
                if (name.equals("b") && desc.equals("(B)V")) {
                    return new MethodVisitor(API, mv) {
                        public void visitMethodInsn(int op, String o, String n, String d, boolean itf) {
                            if (op == Opcodes.INVOKESPECIAL && o.equals("e") && n.equals("j") && d.equals("()V")) {
                                hits[2]++;
                                super.visitMethodInsn(Opcodes.INVOKESTATIC, "crk/Maps", "loadMode", "()V", false);
                                super.visitMethodInsn(op, o, n, d, itf);
                                super.visitMethodInsn(Opcodes.INVOKESTATIC, "crk/Maps", "loadDone", "()V", false);
                            } else super.visitMethodInsn(op, o, n, d, itf);
                        }
                    };
                }
                return mv;
            }
        }, 0);
        if (which.equals("aow2")) { if (hits[0] != 1) throw new RuntimeException("aow2 start() sites: " + hits[0]); }
        else if (hits[0] != 1 || hits[1] != 1 || hits[2] != 2)
            throw new RuntimeException("class e patch sites: e(I)=" + hits[0] + " an=" + hits[1] + " load j()=" + hits[2]);
        return cw.toByteArray();
    }

    /** Re-labels a javac class as version 49 and drops stack map frames (J2ME Loader / old preverifiers). */
    static byte[] as49(byte[] cls) {
        ClassReader cr = new ClassReader(cls);
        ClassWriter cw = new ClassWriter(0);
        cr.accept(new ClassVisitor(API, cw) {
            public void visit(int v, int acc, String n, String s, String sup, String[] i) { super.visit(Opcodes.V1_5, acc, n, s, sup, i); }
        }, ClassReader.SKIP_FRAMES);
        return cw.toByteArray();
    }

    public static void main(String[] a) throws Exception {
        String inJar = a[0], classes = a[1], outJar = a[2];
        LinkedHashMap<String, byte[]> files = new LinkedHashMap<String, byte[]>();
        try (ZipInputStream zi = new ZipInputStream(new FileInputStream(inJar))) {
            ZipEntry e;
            while ((e = zi.getNextEntry()) != null) {
                if (e.isDirectory()) continue;
                files.put(e.getName(), zi.readAllBytes());
            }
        }
        // Jar yang sudah memakai crk/RPost (jar rm3+ dari paket Setting RGen): hook aow2/e dan crk/Maps sudah terpasang
        // (Maps di jar itu sudah diarahkan ke RSet/RPost), jadi hanya RGen yang diganti.
        boolean hooked = files.containsKey("crk/RPost.class") && files.containsKey("crk/Maps.class");
        if (!hooked) {
            files.put("aow2.class", patch(files.get("aow2.class"), "aow2"));
            files.put("e.class", patch(files.get("e.class"), "e"));
        } else System.out.println("hook aow2/e/Maps sudah ada: dilewati (hanya RGen diganti)");
        for (String c : new String[]{"crk/Maps.class", "crk/RGen.class", "crk/RGen$Theme.class"}) {
            if (hooked && c.equals("crk/Maps.class")) continue;
            files.put(c, as49(Files.readAllBytes(Paths.get(classes, c))));
        }
        // Produksi AI untuk Infantry Center / Vehicle Factory berflag musuh (patch h.class, Tahap 3/4).
        byte[] hc = files.get("h.class");
        if (hc == null) throw new RuntimeException("h.class tidak ada di jar: bukan jar Art of War 2 - GL?");
        if (EnemyProd.hasEnemyProduction(hc)) System.out.println("h.class sudah memuat patch produksi AI: dilewati");
        else {
            files.put("h.class", EnemyProd.patchEnemyProduction(hc));
            System.out.println("h.class dipatch: produksi AI bangunan tipe pemain milik musuh");
        }
        try (ZipOutputStream zo = new ZipOutputStream(new FileOutputStream(outJar))) {
            String mf = "META-INF/MANIFEST.MF";
            if (files.containsKey(mf)) { zo.putNextEntry(new ZipEntry(mf)); zo.write(files.remove(mf)); zo.closeEntry(); }
            for (Map.Entry<String, byte[]> en : files.entrySet()) { zo.putNextEntry(new ZipEntry(en.getKey())); zo.write(en.getValue()); zo.closeEntry(); }
        }
        System.out.println("wrote " + outJar);
    }
}
