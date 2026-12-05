"""Bangun res/rmbg.png (latar panel SELECT MAP tanpa isi) dan res/rmhl.png (sprite sorotan) dari screenshot J2ME Loader 240x320.
Pakai: python3 tools/mkres.py   (butuh Pillow; hasil sudah ada di res/, skrip ini hanya untuk membuat ulang)
Latar panel statis: piksel yang sama pada SELECT MAP dan NEW GAME = latar; yang beda -> ambil dari gambar yang piksel itu bukan isi."""
from PIL import Image
A = Image.open("tools/shots/select_map.png").convert("RGB")   # daftar peta, sorotan RANDOM MAP di y125..143
B = Image.open("tools/shots/new_game.png").convert("RGB")     # NEW GAME: isi lain
X0, Y0, X1, Y1 = 46, 100, 194, 222                              # kotak latar yang disimpan (termasuk panah y216..222)
def content(p): return p[1] >= 6 or p[0] >= 0x41
W, H = X1 - X0 + 1, Y1 - Y0 + 1
px = {}; unk = []
for y in range(Y0, Y1 + 1):
    for x in range(X0, X1 + 1):
        a, b = A.getpixel((x, y)), B.getpixel((x, y))
        if a == b and a[0] < 0xB0: px[(x, y)] = a      # sama = latar (kecuali piksel teks yang kebetulan sama di kedua gambar)
        elif a == b: unk.append((x, y))
        elif content(a) and not content(b): px[(x, y)] = b
        elif content(b) and not content(a): px[(x, y)] = a
        else: unk.append((x, y))
print("piksel tak diketahui (isi di kedua gambar):", len(unk))
for _ in range(6):                                              # isi dari baris sepuhan sama (+-2, +-4), paritas garis-pindai terjaga
    left = []
    for (x, y) in unk:
        c = [px[(x, y + d)] for d in (-2, 2, -4, 4) if (x, y + d) in px]
        if c: px[(x, y)] = tuple(sum(v[i] for v in c[:2]) // len(c[:2]) for i in range(3))
        else: left.append((x, y))
    unk = left
assert not unk, unk[:5]
bg = Image.new("RGB", (W, H))
for (x, y), v in px.items(): bg.putpixel((x - X0, y - Y0), v)
bg.save("res/rmbg.png", optimize=True)
# sprite sorotan: tepi kiri x60..72 (13), kolom ulang x73 (1), tepi kanan x167..179 (13); baris y125..143 (19)
hl = Image.new("RGB", (27, 19))
for r in range(19):
    for c in range(13): hl.putpixel((c, r), A.getpixel((60 + c, 125 + r)))
    hl.putpixel((13, r), A.getpixel((73, 125 + r)))
    for c in range(13): hl.putpixel((14 + c, r), A.getpixel((167 + c, 125 + r)))
hl.save("res/rmhl.png", optimize=True)
print("OK res/rmbg.png %dx%d, res/rmhl.png 27x19" % (W, H))
