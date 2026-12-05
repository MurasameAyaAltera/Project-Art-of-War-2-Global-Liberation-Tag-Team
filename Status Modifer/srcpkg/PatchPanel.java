import jdk.internal.org.objectweb.asm.*;
import jdk.internal.org.objectweb.asm.tree.*;
import java.nio.file.*;
import java.util.*;
import static jdk.internal.org.objectweb.asm.Opcodes.*;

// Patch 2: show STATUS MODIFER totals in the unit info panel of the production buildings.
// Input: extracted AoW2_GL_STATUS_EDITOR.jar (already patched by Patcher), out dir, compiled sted.class.
// e.d(IIIII)V cases 7/8/9 read eA[4][t] (damage), eA[2][t] (armor), 10 - eA[0][t] (speed).
// After each BALOAD we insert sted.pd / sted.pa / sted.ps (static, (I)I).
public class PatchPanel {
    static void check(boolean ok, String msg) {
        if (!ok) throw new RuntimeException("CHECK FAILED: " + msg);
        System.out.println("ok: " + msg);
    }

    public static void main(String[] a) throws Exception {
        String src = a[0], out = a[1];
        Files.createDirectories(Paths.get(out));
        ClassNode e = new ClassNode();
        new ClassReader(Files.readAllBytes(Paths.get(src, "e.class"))).accept(e, 0);
        MethodNode d = null;
        for (Object o : e.methods) {
            MethodNode mn = (MethodNode) o;
            if (mn.name.equals("d") && mn.desc.equals("(IIIII)V")) d = mn;
        }
        check(d != null, "found e.d(IIIII)V");
        String[] names = {"ps", null, "pa", null, "pd"};   // by row index of eA: 0 speed, 2 armor, 4 damage
        int[] hits = new int[5];
        for (AbstractInsnNode in : d.instructions.toArray()) {
            if (in.getOpcode() != GETFIELD) continue;
            FieldInsnNode f = (FieldInsnNode) in;
            if (!(f.owner.equals("e") && f.name.equals("eA") && f.desc.equals("[[B"))) continue;
            AbstractInsnNode i1 = in.getNext(), i2 = i1.getNext(), i3 = i2.getNext(), i4 = i3.getNext();
            int k = i1.getOpcode() - ICONST_0;
            if (k < 0 || k > 4 || names[k] == null) continue;
            if (i2.getOpcode() != AALOAD) continue;
            if (!(i3.getOpcode() == ILOAD && ((VarInsnNode) i3).var == 7)) continue;
            if (i4.getOpcode() != BALOAD) continue;
            d.instructions.insert(i4, new MethodInsnNode(INVOKESTATIC, "sted", names[k], "(I)I", false));
            hits[k]++;
        }
        check(hits[0] == 1 && hits[2] == 1 && hits[4] == 1, "patched speed=" + hits[0] + " armor=" + hits[2] + " damage=" + hits[4]);
        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        e.accept(cw);
        Files.write(Paths.get(out, "e.class"), cw.toByteArray());

        ClassReader cr = new ClassReader(Files.readAllBytes(Paths.get(a[2])));
        ClassWriter cw2 = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        cr.accept(new ClassVisitor(ASM9, cw2) {
            public void visit(int v, int acc, String n, String sig, String sup, String[] itf) {
                super.visit(V1_5, acc, n, sig, sup, itf);
            }
        }, ClassReader.SKIP_FRAMES | ClassReader.SKIP_DEBUG);
        Files.write(Paths.get(out, "sted.class"), cw2.toByteArray());
        check(true, "sted.class -> v49 no frames");
    }
}
