"""Buat res/aowtool/*.class (v49, tanpa StackMapTable) dari sumber aowtool milik map editor.
Pakai: python3 tools/mkaowtool.py <folder app/src/main/java/aowtool milik editor>      (butuh javac; JDK 8-21)
Dipakai build.sh/patch.py: kelas-kelas ini menggantikan seluruh aowtool/* di jar (RPost memakai RandomGen.Options.layout dari v1.7.4+)."""
import sys, os, glob, shutil, subprocess, tempfile, types
here = os.path.dirname(os.path.abspath(__file__))
head = open(os.path.join(here, "patch.py")).read().split('RES = ("rmbg.png"')[0]     # pakai downgrade49/check49 yang sama
m = types.ModuleType("pp"); exec(head, m.__dict__)
src = sys.argv[1]
files = [os.path.join(src, n + ".java") for n in ("AowMap", "Passability", "MapScript", "Briefing", "RandomGen")]
out = os.path.join(here, "..", "res", "aowtool"); tmp = tempfile.mkdtemp()
jv = ["--release", "8"]
if subprocess.call(["javac", "--release", "8", "-version"], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL) != 0: jv = ["-source", "8", "-target", "8"]
subprocess.check_call(["javac", "-nowarn", "-Xlint:-options"] + jv + ["-XDstringConcat=inline", "-g:none", "-d", tmp] + files)
shutil.rmtree(out, ignore_errors=True); os.makedirs(out)
for f in sorted(glob.glob(os.path.join(tmp, "aowtool", "*.class"))):
    d, rm = m.downgrade49(open(f, "rb").read(), os.path.basename(f)); m.check49(d, f)
    open(os.path.join(out, os.path.basename(f)), "wb").write(d)
    print("v49 %-24s StackMapTable dibuang: %d" % (os.path.basename(f), rm))
