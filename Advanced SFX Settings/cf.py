#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""cf.py - toolkit kecil untuk memodifikasi class file J2ME (CLDC, StackMap gaya CLDC)."""
import struct

OPLEN = [1] * 256
for o in (16, 18, 188): OPLEN[o] = 2
for o in range(21, 26): OPLEN[o] = 2
for o in range(54, 59): OPLEN[o] = 2
OPLEN[169] = 2
for o in (17, 19, 20, 132, 187, 189, 192, 193, 198, 199): OPLEN[o] = 3
for o in range(153, 169): OPLEN[o] = 3
for o in range(178, 185): OPLEN[o] = 3
OPLEN[185] = 5; OPLEN[186] = 5; OPLEN[197] = 4
BRANCH = set(range(153, 169)) | {198, 199}
SWITCH = {170, 171}
BAD = {196, 200, 201, 168, 169}   # wide / goto_w / jsr_w / jsr / ret tidak didukung patcher


class CfError(Exception):
    pass


# ----------------------------------------------------------------------------------------------
class Method:
    def __init__(self, acc, name_i, desc_i, attrs):
        self.acc, self.name_i, self.desc_i, self.attrs = acc, name_i, desc_i, attrs   # attrs: [[name_i, bytes]]


class ClassFile:
    def __init__(self, data):
        d = bytes(data)
        if d[:4] != b'\xca\xfe\xba\xbe':
            raise CfError('bukan class file')
        self.minor, self.major = struct.unpack('>HH', d[4:8])
        n = struct.unpack('>H', d[8:10])[0]
        p = 10
        self.cp = [None]          # entri: (tag, bytes_isi_tanpa_tag)
        i = 1
        while i < n:
            t = d[p]
            if t == 1:
                l = struct.unpack('>H', d[p + 1:p + 3])[0]; e = d[p + 1:p + 3 + l]; p += 3 + l
            elif t in (3, 4): e = d[p + 1:p + 5]; p += 5
            elif t in (5, 6): e = d[p + 1:p + 9]; p += 9
            elif t in (7, 8): e = d[p + 1:p + 3]; p += 3
            elif t in (9, 10, 11, 12): e = d[p + 1:p + 5]; p += 5
            else: raise CfError('tag cp %d' % t)
            self.cp.append((t, e))
            if t in (5, 6):
                self.cp.append(None); i += 1
            i += 1
        q = p
        self.acc, self.this_i, self.super_i = struct.unpack('>HHH', d[q:q + 6]); q += 6
        ic = struct.unpack('>H', d[q:q + 2])[0]; q += 2 + 2 * ic
        nf = struct.unpack('>H', d[q:q + 2])[0]; q += 2
        for _ in range(nf):
            q += 6
            ac = struct.unpack('>H', d[q:q + 2])[0]; q += 2
            for _ in range(ac):
                ln = struct.unpack('>I', d[q + 2:q + 6])[0]; q += 6 + ln
        self.mid = d[p:q]              # access .. fields (mentah)
        nm = struct.unpack('>H', d[q:q + 2])[0]; q += 2
        self.methods = []
        for _ in range(nm):
            acc, ni, di, na = struct.unpack('>HHHH', d[q:q + 8]); q += 8
            attrs = []
            for _ in range(na):
                ani, ln = struct.unpack('>HI', d[q:q + 6])
                attrs.append([ani, d[q + 6:q + 6 + ln]]); q += 6 + ln
            self.methods.append(Method(acc, ni, di, attrs))
        self.tail = d[q:]              # atribut kelas

    # --- constant pool ---
    def utf(self, i):
        t, e = self.cp[i]
        if t != 1: raise CfError('cp #%d bukan Utf8' % i)
        return e[2:].decode('utf-8')

    def add_utf8(self, s):
        for i, e in enumerate(self.cp):
            if e and e[0] == 1 and e[1][2:] == s.encode('utf-8'):
                return i
        b = s.encode('utf-8')
        self.cp.append((1, struct.pack('>H', len(b)) + b))
        return len(self.cp) - 1

    def _add(self, tag, body):
        for i, e in enumerate(self.cp):
            if e and e[0] == tag and e[1] == body: return i
        self.cp.append((tag, body)); return len(self.cp) - 1

    def add_class(self, name):
        return self._add(7, struct.pack('>H', self.add_utf8(name)))

    def add_string(self, s):
        return self._add(8, struct.pack('>H', self.add_utf8(s)))

    def add_nat(self, name, desc):
        return self._add(12, struct.pack('>HH', self.add_utf8(name), self.add_utf8(desc)))

    def add_methodref(self, cls, name, desc):
        return self._add(10, struct.pack('>HH', self.add_class(cls), self.add_nat(name, desc)))

    def add_fieldref(self, cls, name, desc):
        return self._add(9, struct.pack('>HH', self.add_class(cls), self.add_nat(name, desc)))

    def class_name(self, ci):
        return self.utf(struct.unpack('>H', self.cp[ci][1])[0])

    def find_method(self, name, desc):
        r = [m for m in self.methods if self.utf(m.name_i) == name and self.utf(m.desc_i) == desc]
        if len(r) != 1: raise CfError('method %s%s tidak ketemu/ambigu' % (name, desc))
        return r[0]

    def code_attr(self, m):
        for a in m.attrs:
            if self.utf(a[0]) == 'Code': return a
        raise CfError('tidak ada Code')

    def to_bytes(self):
        out = bytearray(b'\xca\xfe\xba\xbe' + struct.pack('>HHH', self.minor, self.major, len(self.cp)))
        for e in self.cp:
            if e is None: continue
            if e[0] == 0: continue
            out += bytes([e[0]]) + e[1]
        out += self.mid
        out += struct.pack('>H', len(self.methods))
        for m in self.methods:
            out += struct.pack('>HHHH', m.acc, m.name_i, m.desc_i, len(m.attrs))
            for ani, b in m.attrs:
                out += struct.pack('>HI', ani, len(b)) + b
        out += self.tail
        return bytes(out)


# ----------------------------------------------------------------------------------------------
class Ins:
    def __init__(self, op, raw=None):
        self.op = op
        self.raw = bytearray(raw if raw is not None else [op])
        self.tgt = None         # Ins (cabang)
        self.sw = None          # (dflt, low/high atau keys, [targets]) untuk switch
        self.off = None

    def __repr__(self):
        return '<Ins %d @%s>' % (self.op, self.off)


def decode(code):
    ins, by = [], {}
    p = 0
    while p < len(code):
        op = code[p]
        if op in BAD: raise CfError('opcode %d tidak didukung (@%d)' % (op, p))
        if op in SWITCH:
            q = (p + 4) & ~3
            dflt = struct.unpack('>i', code[q:q + 4])[0]
            if op == 170:
                lo, hi = struct.unpack('>ii', code[q + 4:q + 12])
                n = hi - lo + 1
                offs = list(struct.unpack('>%di' % n, code[q + 12:q + 12 + 4 * n]))
                end = q + 12 + 4 * n
                i = Ins(op); i.sw = ['t', dflt, (lo, hi), offs]
            else:
                npairs = struct.unpack('>i', code[q + 4:q + 8])[0]
                keys, offs = [], []
                for k in range(npairs):
                    kk, oo = struct.unpack('>ii', code[q + 8 + 8 * k:q + 16 + 8 * k])
                    keys.append(kk); offs.append(oo)
                end = q + 8 + 8 * npairs
                i = Ins(op); i.sw = ['l', dflt, keys, offs]
            i.off = p; i._len = end - p
            i._abs = (p + dflt, [p + o for o in offs])
        else:
            ln = OPLEN[op]
            i = Ins(op, code[p:p + ln]); i.off = p
            if op in BRANCH:
                i._abs = p + struct.unpack('>h', bytes(i.raw[1:3]))[0]
            end = p + ln
        ins.append(i); by[p] = i
        p = end
    if p != len(code): raise CfError('dekode gagal')
    for i in ins:
        if i.op in SWITCH:
            d, offs = i._abs
            i.sw[1] = by[d]; i.sw[3] = [by[o] for o in offs]
        elif i.op in BRANCH:
            i.tgt = by[i._abs]
    return ins, by


class Patcher:
    """Edit satu method: sisip/ganti instruksi, hitung ulang offset, exception table dan StackMap (CLDC)."""

    def __init__(self, cf, name, desc):
        self.cf = cf
        self.m = cf.find_method(name, desc)
        self.ca = cf.code_attr(self.m)
        b = self.ca[1]
        self.ml, self.ll, cl = struct.unpack('>HHI', b[:8])
        code = b[8:8 + cl]
        rest = b[8 + cl:]
        self.ins, self.by = decode(code)
        et = struct.unpack('>H', rest[:2])[0]
        self.exc_raw = [list(struct.unpack('>HHHH', rest[2 + i * 8:10 + i * 8])) for i in range(et)]
        q = 2 + et * 8
        ac = struct.unpack('>H', rest[q:q + 2])[0]; q += 2
        self.attrs = []
        for _ in range(ac):
            ni, l = struct.unpack('>HI', rest[q:q + 6])
            self.attrs.append([ni, rest[q + 6:q + 6 + l]]); q += 6 + l
        self.code_len = cl
        # exception table -> objek
        self.exc = []
        for s, e, h, t in self.exc_raw:
            self.exc.append([self.by[s], self.by[e] if e in self.by else None, self.by[h], t])
        # frames
        self.sm_i = None
        for k, (ni, _) in enumerate(self.attrs):
            nm = cf.utf(ni)
            if nm == 'StackMapTable': raise CfError('StackMapTable tidak didukung')
            if nm == 'StackMap': self.sm_i = k
        self.frames = {}
        if self.sm_i is not None:
            body = self.attrs[self.sm_i][1]
            n = struct.unpack('>H', body[:2])[0]; p = 2
            for _ in range(n):
                off, lc = struct.unpack('>HH', body[p:p + 4]); st = p + 2; p += 4
                for _ in range(lc): p += 3 if body[p] in (7, 8) else 1
                sc = struct.unpack('>H', body[p:p + 2])[0]; p += 2
                for _ in range(sc): p += 3 if body[p] in (7, 8) else 1
                self.frames[self.by[off]] = bytes(body[st:p])

    # --- helper pembuat instruksi ---
    @staticmethod
    def op(opcode, *operand):
        return Ins(opcode, bytes([opcode]) + bytes(operand))

    @staticmethod
    def pushi(v):
        if -1 <= v <= 5: return Ins(3 + v)
        if -128 <= v <= 127: return Ins(16, bytes([16, v & 0xFF]))
        return Ins(17, bytes([17]) + struct.pack('>h', v))

    def invokestatic(self, cls, name, desc):
        return Ins(184, bytes([184]) + struct.pack('>H', self.cf.add_methodref(cls, name, desc)))

    @staticmethod
    def branch(opcode, target=None):
        i = Ins(opcode, bytes([opcode, 0, 0])); i.tgt = target; return i

    def at(self, off):
        return self.by[off]

    # --- edit ---
    def insert_before(self, x, block, exc_inside=True):
        """Sisipkan block sebelum instruksi x. Lompatan/handler/frame yang menuju x pindah ke block[0]."""
        k = self.ins.index(x)
        self.ins[k:k] = block
        head = block[0]
        for i in self.ins:
            if i in block: continue
            if i.op in BRANCH and i.tgt is x: i.tgt = head
            elif i.op in SWITCH:
                if i.sw[1] is x: i.sw[1] = head
                i.sw[3] = [head if t is x else t for t in i.sw[3]]
        for e in self.exc:
            if e[0] is x and exc_inside: e[0] = head
            if e[1] is x and not exc_inside: e[1] = head
            if e[2] is x: e[2] = head
        if x in self.frames:
            self.frames[head] = self.frames.pop(x)

    def replace_with_nops(self, first, count):
        k = self.ins.index(first)
        for j in range(count):
            self.ins[k + j].op = 0
            self.ins[k + j].raw = bytearray([0])
            self.ins[k + j].tgt = None

    def set_frame(self, ins, raw):
        self.frames[ins] = bytes(raw)

    def frame_raw(self, locals_, stack=()):
        out = struct.pack('>H', len(locals_))
        for t in locals_: out += self._vt(t)
        out += struct.pack('>H', len(stack))
        for t in stack: out += self._vt(t)
        return out

    def _vt(self, t):
        if t == 'I': return b'\x01'
        if t == 'T': return b'\x00'
        if t == 'N': return b'\x05'
        if isinstance(t, str):      # nama kelas
            return b'\x07' + struct.pack('>H', self.cf.add_class(t))
        raise CfError('tipe frame %r' % (t,))

    # --- susun ulang ---
    def build(self, max_stack=None, max_locals=None):
        off = 0
        for i in self.ins:
            i.off = off
            if i.op in SWITCH:
                pad = (4 - (off + 1) % 4) % 4
                n = len(i.sw[3])
                i._len = 1 + pad + (12 + 4 * n if i.op == 170 else 8 + 8 * n)
            else:
                i._len = len(i.raw)
            off += i._len
        total = off
        out = bytearray()
        for i in self.ins:
            if i.op in SWITCH:
                pad = (4 - (i.off + 1) % 4) % 4
                out += bytes([i.op]) + b'\x00' * pad
                out += struct.pack('>i', i.sw[1].off - i.off)
                if i.sw[0] == 't':
                    out += struct.pack('>ii', i.sw[2][0], i.sw[2][1])
                    for t in i.sw[3]: out += struct.pack('>i', t.off - i.off)
                else:
                    out += struct.pack('>i', len(i.sw[3]))
                    for kk, t in zip(i.sw[2], i.sw[3]): out += struct.pack('>ii', kk, t.off - i.off)
            elif i.op in BRANCH:
                if i.tgt is None: raise CfError('cabang tanpa target')
                d = i.tgt.off - i.off
                if not -32768 <= d <= 32767: raise CfError('lompatan terlalu jauh')
                out += bytes([i.op]) + struct.pack('>h', d)
            else:
                out += bytes(i.raw)
        assert len(out) == total, (len(out), total)
        exc = []
        for s, e, h, t in self.exc:
            exc.append([s.off, e.off if e is not None else total, h.off, t])
        attrs = [list(a) for a in self.attrs]
        if self.sm_i is not None or self.frames:
            if self.sm_i is None:
                attrs.append([self.cf.add_utf8('StackMap'), b''])
                sm_i = len(attrs) - 1
            else:
                sm_i = self.sm_i
            fr = sorted((i.off, raw) for i, raw in self.frames.items())
            offs = [o for o, _ in fr]
            if len(set(offs)) != len(offs): raise CfError('dua frame di offset yang sama: %s' % offs)
            b = struct.pack('>H', len(fr))
            for o, raw in fr: b += struct.pack('>H', o) + raw
            attrs[sm_i][1] = b
        ms = max(self.ml, max_stack or 0)
        ml = max(self.ll, max_locals or 0)
        body = struct.pack('>HHI', ms, ml, len(out)) + bytes(out)
        body += struct.pack('>H', len(exc)) + b''.join(struct.pack('>HHHH', *e) for e in exc)
        body += struct.pack('>H', len(attrs)) + b''.join(struct.pack('>HI', ni, len(bb)) + bb for ni, bb in attrs)
        self.ca[1] = body
        return total

    def validate(self):
        """Setiap target lompatan / handler harus punya frame (aturan preverifier CLDC)."""
        need = set()
        for i in self.ins:
            if i.op in BRANCH: need.add(i.tgt)
            elif i.op in SWITCH:
                need.add(i.sw[1]); need.update(i.sw[3])
        for e in self.exc: need.add(e[2])
        miss = sorted(t.off for t in need if t not in self.frames)
        if miss and self.sm_i is not None:
            raise CfError('target tanpa frame di offset: %s' % miss)
        return True


# ----------------------------------------------------------------------------------------------
# Konversi hasil javac (StackMapTable, v52) -> format CLDC (StackMap, v45.3)
# ----------------------------------------------------------------------------------------------
def _parse_desc_args(desc):
    i = 1; out = []
    while desc[i] != ')':
        c = desc[i]
        if c in 'BCSZI': out.append(('I',)); i += 1
        elif c == 'F': out.append(('F',)); i += 1
        elif c == 'J': out.append(('J',)); i += 1
        elif c == 'D': out.append(('D',)); i += 1
        elif c == 'L':
            j = desc.index(';', i); out.append(('L', desc[i + 1:j])); i = j + 1
        elif c == '[':
            j = i
            while desc[j] == '[': j += 1
            if desc[j] == 'L': j = desc.index(';', j)
            out.append(('L', desc[i:j + 1] if desc[j] == ';' else desc[i:j + 1])); i = j + 1
        else: raise CfError('descriptor ' + desc)
    return out


def to_cldc(data):
    cf = ClassFile(data)
    cf.major, cf.minor = 45, 3
    name_sm = cf.add_utf8('StackMap')
    this_name = cf.class_name(cf.this_i)
    for m in cf.methods:
        for a in m.attrs:
            if cf.utf(a[0]) != 'Code': continue
            b = a[1]
            ml, ll, cl = struct.unpack('>HHI', b[:8])
            code = b[8:8 + cl]; rest = b[8 + cl:]
            et = struct.unpack('>H', rest[:2])[0]
            exc = rest[2:2 + et * 8]
            q = 2 + et * 8
            ac = struct.unpack('>H', rest[q:q + 2])[0]; q += 2
            attrs = []
            for _ in range(ac):
                ni, l = struct.unpack('>HI', rest[q:q + 6]); body = rest[q + 6:q + 6 + l]; q += 6 + l
                nm = cf.utf(ni)
                if nm == 'StackMapTable':
                    attrs.append([name_sm, _convert_smt(cf, m, body)])
                elif nm in ('LineNumberTable', 'LocalVariableTable'):
                    continue
                else:
                    attrs.append([ni, body])
            nb = struct.pack('>HHI', ml, ll, cl) + code + struct.pack('>H', et) + exc
            nb += struct.pack('>H', len(attrs)) + b''.join(struct.pack('>HI', ni, len(x)) + x for ni, x in attrs)
            a[1] = nb
    return cf


def _convert_smt(cf, m, body):
    desc = cf.utf(m.desc_i)
    static = bool(m.acc & 8)
    init = []
    if not static:
        init.append(b'\x07' + struct.pack('>H', cf.add_class(cf.class_name(cf.this_i))) if cf.utf(m.name_i) != '<init>' else b'\x06')
    for t in _parse_desc_args(desc):
        if t[0] == 'I': init.append(b'\x01')
        elif t[0] == 'F': init.append(b'\x02')
        elif t[0] in 'JD': raise CfError('long/double tidak didukung di konversi')
        else: init.append(b'\x07' + struct.pack('>H', cf.add_class(t[1])))
    n = struct.unpack('>H', body[:2])[0]
    p = 2
    locs = list(init)
    off = -1
    frames = []

    def rd_vt(p):
        t = body[p]
        if t in (7, 8): return body[p:p + 3], p + 3
        return body[p:p + 1], p + 1

    for _ in range(n):
        ft = body[p]; p += 1
        stack = []
        if ft <= 63: delta = ft
        elif ft <= 127:
            delta = ft - 64; v, p = rd_vt(p); stack = [v]
        elif ft == 247:
            delta = struct.unpack('>H', body[p:p + 2])[0]; p += 2; v, p = rd_vt(p); stack = [v]
        elif 248 <= ft <= 250:
            delta = struct.unpack('>H', body[p:p + 2])[0]; p += 2
            del locs[len(locs) - (251 - ft):]
        elif ft == 251:
            delta = struct.unpack('>H', body[p:p + 2])[0]; p += 2
        elif 252 <= ft <= 254:
            delta = struct.unpack('>H', body[p:p + 2])[0]; p += 2
            for _ in range(ft - 251):
                v, p = rd_vt(p); locs.append(v)
        elif ft == 255:
            delta = struct.unpack('>H', body[p:p + 2])[0]; p += 2
            nl = struct.unpack('>H', body[p:p + 2])[0]; p += 2
            locs = []
            for _ in range(nl):
                v, p = rd_vt(p); locs.append(v)
            ns = struct.unpack('>H', body[p:p + 2])[0]; p += 2
            for _ in range(ns):
                v, p = rd_vt(p); stack.append(v)
        else:
            raise CfError('frame type %d' % ft)
        off = off + delta + 1
        if any(l in (b'\x03', b'\x04') for l in locs + stack):
            raise CfError('long/double dalam frame tidak didukung')
        # trailing Top dibuang tidak perlu: pertahankan apa adanya
        raw = struct.pack('>H', len(locs)) + b''.join(locs) + struct.pack('>H', len(stack)) + b''.join(stack)
        frames.append((off, raw))
    if p != len(body): raise CfError('StackMapTable sisa byte')
    out = struct.pack('>H', len(frames))
    for off, raw in frames: out += struct.pack('>H', off) + raw
    return out


def _remove(self, first, count):
    k = self.ins.index(first)
    gone = self.ins[k:k + count]
    nxt = self.ins[k + count]
    del self.ins[k:k + count]
    for i in self.ins:
        if i.op in BRANCH and i.tgt in gone: i.tgt = nxt
    for e in self.exc:
        for j in (0, 1, 2):
            if e[j] in gone: e[j] = nxt
    for g in gone:
        if g in self.frames: self.frames[nxt] = self.frames.pop(g)
Patcher.remove = _remove
