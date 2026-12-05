import jdk.internal.org.objectweb.asm.*;
import jdk.internal.org.objectweb.asm.tree.*;
import java.nio.file.*;
import java.util.*;
import static jdk.internal.org.objectweb.asm.Opcodes.*;

public class Patcher {
    static String SRC, OUT;

    static ClassNode read(String name) throws Exception {
        ClassReader cr = new ClassReader(Files.readAllBytes(Paths.get(SRC, name + ".class")));
        ClassNode cn = new ClassNode();
        cr.accept(cn, 0);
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

    static AbstractInsnNode[] arr(MethodNode mn) {
        return mn.instructions.toArray();
    }

    public static void main(String[] a) throws Exception {
        SRC = a[0];
        OUT = a[1];
        Files.createDirectories(Paths.get(OUT));
        patchH();
        patchE();
        patchRmn();
        patchSfx();
        stedTo49(a[2]);
    }

    // ---------------- h ----------------
    static void patchH() throws Exception {
        ClassNode h = read("h");
        // 1. redirect apply-damage calls
        int count = 0, redirected = 0;
        for (Object o : h.methods) {
            MethodNode mn = (MethodNode) o;
            for (AbstractInsnNode in : arr(mn)) {
                if (in instanceof MethodInsnNode) {
                    MethodInsnNode mi = (MethodInsnNode) in;
                    if (mi.getOpcode() == INVOKESPECIAL && mi.owner.equals("h") && mi.name.equals("a") && mi.desc.equals("(IIIIII)V")) {
                        count++;
                        if (count == 1) {
                            // must be the instant-kill call: HP array (1616) used as damage
                            boolean has1616 = false;
                            AbstractInsnNode p = in;
                            for (int i = 0; i < 40 && p != null; i++, p = p.getPrevious())
                                if (p instanceof IntInsnNode && ((IntInsnNode) p).operand == 1616) has1616 = true;
                            check(has1616, "call #1 is instant-kill (uses F[1616+..]) in " + mn.name + mn.desc + " -> left untouched");
                        } else {
                            mi.name = "zAp";
                            redirected++;
                        }
                    }
                }
            }
        }
        check(count == 8 && redirected == 7, "apply-damage calls total=" + count + " redirected=" + redirected);

        // 2. add zAp wrapper
        MethodNode z = new MethodNode(ACC_PRIVATE, "zAp", "(IIIIII)V", null, null);
        InsnList il = z.instructions;
        il.add(new VarInsnNode(ALOAD, 0)); il.add(new FieldInsnNode(GETFIELD, "h", "Q", "[[B"));
        il.add(new VarInsnNode(ALOAD, 0)); il.add(new FieldInsnNode(GETFIELD, "h", "R", "[[B"));
        il.add(new VarInsnNode(ALOAD, 0)); il.add(new FieldInsnNode(GETFIELD, "h", "F", "[B"));
        il.add(new VarInsnNode(ALOAD, 0)); il.add(new FieldInsnNode(GETFIELD, "h", "eN", "[B"));
        il.add(new VarInsnNode(ILOAD, 1));
        il.add(new VarInsnNode(ILOAD, 3));
        il.add(new VarInsnNode(ILOAD, 4));
        il.add(new MethodInsnNode(INVOKESTATIC, "sted", "adj", "([[B[[B[B[BIII)I"));
        il.add(new VarInsnNode(ISTORE, 4));
        il.add(new VarInsnNode(ALOAD, 0));
        for (int i = 1; i <= 6; i++) il.add(new VarInsnNode(ILOAD, i));
        il.add(new MethodInsnNode(INVOKESPECIAL, "h", "a", "(IIIIII)V"));
        il.add(new InsnNode(RETURN));
        h.methods.add(z);

        // 3. speed hooks
        int sp = 0;
        sp += speed(m(h, "m", "()V"));
        sp += speed(m(h, "s", "()V"));
        sp += speed(m(h, "h", "(I)V"));
        check(sp == 4, "speed hook sites = " + sp);
        write(h, "h");
    }

    static int speed(MethodNode mn) {
        int n = 0;
        AbstractInsnNode[] ins = arr(mn);
        for (int i = 0; i + 2 < ins.length; i++) {
            if (ins[i] instanceof FieldInsnNode && ins[i].getOpcode() == GETFIELD
                && ((FieldInsnNode) ins[i]).owner.equals("h") && ((FieldInsnNode) ins[i]).name.equals("Q")
                && ins[i + 1].getOpcode() == ICONST_0 && ins[i + 2].getOpcode() == AALOAD) {
                int bal = 0;
                boolean useGF = false;
                int ivar = -1;
                for (int j = i + 3; j < ins.length; j++) {
                    AbstractInsnNode x = ins[j];
                    if (x instanceof FieldInsnNode && ((FieldInsnNode) x).name.equals("gF")) useGF = true;
                    if (x.getOpcode() == ILOAD) ivar = ((VarInsnNode) x).var;
                    if (x.getOpcode() == BALOAD) {
                        bal++;
                        if (bal == 2) {
                            InsnList add = new InsnList();
                            if (useGF) {
                                add.add(new VarInsnNode(ALOAD, 0));
                                add.add(new FieldInsnNode(GETFIELD, "h", "gF", "I"));
                            } else {
                                if (ivar < 0) throw new RuntimeException("no slot var in " + mn.name);
                                add.add(new VarInsnNode(ILOAD, ivar));
                            }
                            add.add(new MethodInsnNode(INVOKESTATIC, "sted", "sp", "(II)I"));
                            mn.instructions.insert(x, add);
                            System.out.println("  speed site in " + mn.name + mn.desc + " slot=" + (useGF ? "gF" : "iload " + ivar));
                            n++;
                            break;
                        }
                    }
                }
            }
        }
        return n;
    }

    // ---------------- e ----------------
    static void guard(MethodNode mn) {
        InsnList g = new InsnList();
        LabelNode ok = new LabelNode();
        g.add(new FieldInsnNode(GETSTATIC, "sted", "open", "Z"));
        g.add(new JumpInsnNode(IFEQ, ok));
        g.add(new InsnNode(RETURN));
        g.add(ok);
        mn.instructions.insert(g);
    }

    static void patchE() throws Exception {
        ClassNode e = read("e");
        // dm: label for id 80
        MethodNode dm = m(e, "dm", "(Ld;IIII)V");
        InsnList l = new InsnList();
        LabelNode skip = new LabelNode();
        l.add(new VarInsnNode(ILOAD, 4));
        l.add(new IntInsnNode(BIPUSH, 80));
        l.add(new JumpInsnNode(IF_ICMPNE, skip));
        l.add(new VarInsnNode(ALOAD, 0));
        l.add(new VarInsnNode(ILOAD, 1));
        l.add(new VarInsnNode(ILOAD, 2));
        l.add(new VarInsnNode(ILOAD, 3));
        l.add(new LdcInsnNode("STATUS MODIFER"));
        l.add(new InsnNode(ICONST_M1));
        l.add(new MethodInsnNode(INVOKEVIRTUAL, "d", "a", "(IIILjava/lang/String;I)V"));
        l.add(new InsnNode(RETURN));
        l.add(skip);
        dm.instructions.insert(l);
        check(true, "e.dm hook");

        // a(B): id 80 -> sted.op()
        MethodNode ab = m(e, "a", "(B)V");
        AbstractInsnNode opCall = null;
        for (AbstractInsnNode in : arr(ab))
            if (in instanceof MethodInsnNode && ((MethodInsnNode) in).owner.equals("sfx") && ((MethodInsnNode) in).name.equals("op")) opCall = in;
        check(opCall != null, "found sfx.op call in e.a(B)");
        AbstractInsnNode p = opCall.getPrevious();
        check(p.getOpcode() == IF_ICMPNE, "prev = IF_ICMPNE");
        p = p.getPrevious();
        check(p.getOpcode() == BIPUSH && ((IntInsnNode) p).operand == 126, "prev = BIPUSH 126");
        p = p.getPrevious();
        check(p.getOpcode() == ILOAD && ((VarInsnNode) p).var == 1, "prev = ILOAD 1");
        InsnList h = new InsnList();
        LabelNode sk = new LabelNode();
        h.add(new VarInsnNode(ILOAD, 1));
        h.add(new IntInsnNode(BIPUSH, 80));
        h.add(new JumpInsnNode(IF_ICMPNE, sk));
        h.add(new MethodInsnNode(INVOKESTATIC, "sted", "op", "()V"));
        h.add(new InsnNode(RETURN));
        h.add(sk);
        ab.instructions.insertBefore(p, h);

        guard(m(e, "a", "(Z)V"));
        guard(m(e, "f", "()V"));
        check(true, "e guards");
        write(e, "e");
    }

    // ---------------- rmn / sfx ----------------
    static void patchRmn() throws Exception {
        ClassNode r = read("rmn");
        MethodNode ky = m(r, "ky", "(I)Z");
        InsnList k = new InsnList();
        LabelNode ok = new LabelNode();
        k.add(new VarInsnNode(ILOAD, 0));
        k.add(new MethodInsnNode(INVOKESTATIC, "sted", "ky", "(I)Z"));
        k.add(new JumpInsnNode(IFEQ, ok));
        k.add(new InsnNode(ICONST_1));
        k.add(new InsnNode(IRETURN));
        k.add(ok);
        ky.instructions.insert(k);
        MethodNode pt = m(r, "pt", "(Ljavax/microedition/lcdui/Graphics;Ljavax/microedition/lcdui/Canvas;)V");
        InsnList q = new InsnList();
        q.add(new VarInsnNode(ALOAD, 0));
        q.add(new VarInsnNode(ALOAD, 1));
        q.add(new MethodInsnNode(INVOKESTATIC, "sted", "pt", "(Ljavax/microedition/lcdui/Graphics;Ljavax/microedition/lcdui/Canvas;)V"));
        pt.instructions.insert(q);
        check(true, "rmn hooks");
        write(r, "rmn");
    }

    static void patchSfx() throws Exception {
        ClassNode s = read("sfx");
        MethodNode ld = m(s, "ld", "()V");
        InsnList l = new InsnList();
        l.add(new MethodInsnNode(INVOKESTATIC, "sted", "ld", "()V"));
        ld.instructions.insert(l);
        check(true, "sfx.ld hook");
        write(s, "sfx");
    }

    static void stedTo49(String path) throws Exception {
        ClassReader cr = new ClassReader(Files.readAllBytes(Paths.get(path)));
        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        cr.accept(new ClassVisitor(ASM9, cw) {
            public void visit(int v, int acc, String n, String sig, String sup, String[] itf) {
                super.visit(V1_5, acc, n, sig, sup, itf);
            }
        }, ClassReader.SKIP_FRAMES | ClassReader.SKIP_DEBUG);
        Files.write(Paths.get(OUT, "sted.class"), cw.toByteArray());
        check(true, "sted.class -> v49 no frames");
    }
}
