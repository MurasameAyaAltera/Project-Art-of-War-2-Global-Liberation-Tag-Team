"""Buat paket data uji cc/* dari peta di jar: Intro multi-halaman + 3 misi (map2, map3, map4).
Pakai: python3 -I mkcc.py <jar masukan> <direktori keluaran>   -> <out>/cc/c, <out>/cc/m1..m3
Format cc/c: u8 1, u8 N, UTF intro, N x (UTF judul, UTF briefing, UTF resource peta). UTF = writeUTF Java (u16 panjang + UTF-8)."""
import sys, os, zipfile, struct

def utf(s):
    b = s.encode("utf-8"); assert len(b) < 65536
    return struct.pack(">H", len(b)) + b

INTRO = ("In the year 2150 the Confederation lost contact with its northern outposts. Supply convoys vanished "
         "& radio towers went silent one by one.\n"
         "Command has chosen you to lead the relief force. Your orders are simple: restore the outposts, "
         "protect the supply lines & destroy anything that stands in the way.\n"
         "The road ahead is long and every mission builds on the last. Good luck, Commander!")
MISSIONS = [
    ("First Contact", "Enemy scouts were spotted near the old ford.\nBuild a base, train infantry & destroy every enemy building.", "map2"),
    ("Crater Run", "A convoy is trapped inside the crater field. Reach the crater, hold your ground and wipe out the raiders before they dig in.", "map3"),
    ("Last Stand: Survive!", "This is the last outpost. Reinforcements will not come. Hold out and crush the enemy base. Do not retreat!", "map4"),
]

def main():
    jar, out = sys.argv[1:3]
    z = zipfile.ZipFile(jar)
    os.makedirs(os.path.join(out, "cc"), exist_ok=True)
    c = bytes([1, len(MISSIONS)]) + utf(INTRO)
    for i, (t, b, src) in enumerate(MISSIONS, 1):
        data = z.read(src)
        assert struct.unpack(">H", data[:2])[0] + 2 == len(data) and len(data) - 2 <= 19900, src
        open(os.path.join(out, "cc", "m%d" % i), "wb").write(data)
        c += utf(t) + utf(b) + utf("cc/m%d" % i)
    open(os.path.join(out, "cc", "c"), "wb").write(c)
    print("OK cc/c %d byte, %d misi" % (len(c), len(MISSIONS)))

main()
