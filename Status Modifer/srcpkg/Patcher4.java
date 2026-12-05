import jdk.internal.org.objectweb.asm.*;
import jdk.internal.org.objectweb.asm.tree.*;
import java.nio.file.*;
import java.util.*;
import static jdk.internal.org.objectweb.asm.Opcodes.*;

// Patch 3: COOLDOWN row of STATUS MODIFER = training / building / research speed. Patches h.class only (+ new sted.class) on top of AoW2_GL_STATUS_EDITOR.jar
// usage: Patcher4 <extracted jar dir> <out dir> <compiled sted.class>
public class Patcher4 {
    static String SRC, OUT;

    static ClassNode read(String name) throws Exception {
        ClassNode cn = new ClassNode();
        new ClassReader(Files.readAllBytes(Paths.get(SRC, name + ".class"))).accept(cn, 0);
        return cn;
    }

    static void write(ClassNode cn, String name) throws Exception {
        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        cn.accept(cw);
        Files.write(Paths.get(OUT, name + ".class"), cw.toByteArray());
    }

    static MethodNode m(ClassNode c, String n, String d) {
        for (Object o : c.methods) {
            MethodNode mn = (MethodNode) o;
            if (mn.name.equals(n) && mn.desc.equals(d)) return mn;
        }
        throw new RuntimeException("method not found " + c.name + "." + n + d);
    }

    static void check(boolean ok, String msg) {
        if (!ok) throw new RuntimeException("CHECK FAILED: " + msg);
        System.out.println("ok: " + msg);
    }

    static boolean real(AbstractInsnNode n) { return n.getOpcode() >= 0; }

    static List<AbstractInsnNode> reals(MethodNode mn) {
        List<AbstractInsnNode> l = new ArrayList<AbstractInsnNode>();
        for (AbstractInsnNode n : mn.instructions.toArray()) if (real(n)) l.add(n);
        return l;
    }

    // find every "F[off+id]++" store: ... DUP2 BALOAD ICONST_1 IADD I2B BASTORE ; returns BASTORE nodes
    static List<AbstractInsnNode> incs(MethodNode mn, int off, int needIconst3Within) {
        List<AbstractInsnNode> r = reals(mn), out = new ArrayList<AbstractInsnNode>();
        for (int i = 0; i + 5 < r.size(); i++) {
            if (r.get(i).getOpcode() == DUP2 && r.get(i + 1).getOpcode() == BALOAD && r.get(i + 2).getOpcode() == ICONST_1
                && r.get(i + 3).getOpcode() == IADD && r.get(i + 4).getOpcode() == I2B && r.get(i + 5).getOpcode() == BASTORE) {
                boolean hit = false;
                for (int j = i - 1; j >= 0 && j >= i - 8; j--) {
                    AbstractInsnNode x = r.get(j);
                    if (x.getOpcode() == SIPUSH && ((IntInsnNode) x).operand == off) { hit = true; break; }
                }
                if (!hit) continue;
                if (needIconst3Within > 0) {
                    boolean c3 = false;
                    for (int j = i - 1; j >= 1 && j >= i - needIconst3Within; j--)
                        if (r.get(j).getOpcode() == ICONST_3 && r.get(j + 1).getOpcode() == IAND) c3 = true;
                    if (!c3) continue;
                }
                out.add(r.get(i + 5));
            }
        }
        return out;
    }

    static InsnList loadF() {
        InsnList l = new InsnList();
        l.add(new VarInsnNode(ALOAD, 0)); l.add(new FieldInsnNode(GETFIELD, "h", "F", "[B"));
        l.add(new VarInsnNode(ALOAD, 0)); l.add(new FieldInsnNode(GETFIELD, "h", "gF", "I"));
        return l;
    }

    public static void main(String[] a) throws Exception {
        SRC = a[0]; OUT = a[1];
        Files.createDirectories(Paths.get(OUT));
        patchH();
        ClassReader cr = new ClassReader(Files.readAllBytes(Paths.get(a[2])));
        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        cr.accept(new ClassVisitor(ASM9, cw) {
            public void visit(int v, int acc, String n, String sig, String sup, String[] itf) {
                super.visit(V1_5, acc, n, sig, sup, itf);
            }
        }, ClassReader.SKIP_FRAMES | ClassReader.SKIP_DEBUG);
        Files.write(Paths.get(OUT, "sted.class"), cw.toByteArray());
        check(true, "sted.class -> v49 no frames");
    }

    static void patchH() throws Exception {
        ClassNode h = read("h");
        // ---- training: h.p() ----
        MethodNode p = m(h, "p", "()V");
        List<AbstractInsnNode> ip = incs(p, 6565, 0);
        System.out.println("p(): 6565 increments = " + ip.size());
        check(ip.size() == 1, "h.p() has exactly one F[6565+id]++");
        InsnList l = loadF();
        l.add(new VarInsnNode(ILOAD, 3));
        l.add(new MethodInsnNode(INVOKESTATIC, "sted", "tp", "([BII)V"));
        p.instructions.insert(ip.get(0), l);
        // ---- research: h.n() (lab branch, guarded by (fi & 3) == 0) ----
        MethodNode n = m(h, "n", "()V");
        List<AbstractInsnNode> all = incs(n, 6565, 0), lab = incs(n, 6565, 40);
        System.out.println("n(): 6565 increments = " + all.size() + ", with (x&3) guard = " + lab.size());
        check(all.size() == 2 && lab.size() == 1, "h.n() research increment identified");
        InsnList l2 = loadF();
        l2.add(new MethodInsnNode(INVOKESTATIC, "sted", "tr", "([BI)V"));
        n.instructions.insert(lab.get(0), l2);
        // ---- construction: h.o() hp growth ----
        MethodNode o = m(h, "o", "()Z");
        List<AbstractInsnNode> io = incs(o, 5454, 0);
        System.out.println("o(): 5454 increments = " + io.size());
        check(io.size() == 2, "h.o() has two hp increments (construction first, regen second)");
        InsnList l3 = loadF();
        l3.add(new VarInsnNode(ALOAD, 0)); l3.add(new FieldInsnNode(GETFIELD, "h", "r", "[B"));
        l3.add(new VarInsnNode(ALOAD, 0)); l3.add(new FieldInsnNode(GETFIELD, "h", "s", "[S"));
        l3.add(new MethodInsnNode(INVOKESTATIC, "sted", "tb", "([BI[B[S)V"));
        o.instructions.insert(io.get(0), l3);
        write(h, "h");
    }
}
