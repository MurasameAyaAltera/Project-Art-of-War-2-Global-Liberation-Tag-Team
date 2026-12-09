import javax.microedition.lcdui.Canvas;
import javax.microedition.lcdui.Graphics;
import javax.microedition.lcdui.Image;
import crk.RSet;
import crk.CCamp;
import crk.Maps;
import javax.microedition.rms.RecordStore;

/** Kotak START / SETTINGS untuk RANDOM MAP, gaya box Advanced SFX. */
final class rmn {
    // LEAVE: START sudah dipilih; kotak MAIN tetap digambar sampai game selesai pindah layar (lihat pt)
    private static final int OFF = 0, MAIN = 1, SET = 2, LEAVE = 3, REC = 4, RH = 14;
    private static final long LEAVE_MS = 3000;   // pengaman bila tombol OK tak pernah sampai ke gate() (longgar: tick HP lambat)
    private static final int BG = 0x1E0830, EDGE = 0x7A3FC4, LINE = 0x4B2488, HI = 0xD9BBFF;
    private static final String[] NAME = {
        "Layout", "Water", "Dirt", "Forest", "Mountain / Rock", "Enemy Buildings"};
    // Penjelasan singkat tiap baris MAP SETTINGS (2 baris, <= 19 huruf, tanpa tanda baca yang mungkin tak ada di font game)
    private static final String[][] DESC = {
        {"", ""},   // baris 0 (Layout): teks mengikuti pilihan, lihat RSet.hint
        {"Luas air di peta", "AUTO: acak sendiri"},
        {"Luas tanah kosong", "AUTO: acak sendiri"},
        {"Kepadatan hutan", "AUTO: acak sendiri"},
        {"Gunung dan batu", "AUTO: acak sendiri"},
        {"Jumlah bangunan", "musuh: 1 sampai 50"}};
    // diubah thread tombol dan thread game, dibaca thread paint -> volatile
    private static volatile int mode, sel, row, top;
    private static volatile boolean go, passed;
    // Menu CUSTOM GAME (layar di == 6) = menu BAWAAN game (digambar dan digerakkan game sendiri: sorotan geser, tombol tahan, dsb.).
    // Isinya diatur tabel data jar (resource a: item SELECT MAP, RANDOM MAP, CUSTOM CAMPAIGN, RECORD; teks di 0/s0, id 128..130).
    // Di sini hanya OK pada item 1..3 (bp game) yang diambil alih; atas/bawah/Back/OK SELECT MAP tetap urusan game.
    private static volatile a CV;              // kanvas game (diisi pt)
    private static short orig = -1;            // isi slot 0 (RANDOM MAP) sebelum disembunyikan dari daftar peta
    private static boolean hid;
    private static volatile boolean rnd;      // layar DIFFICULTY (di = 10) berasal dari START di kotak RANDOM MAP
    private static volatile long since;
    // Latar panel SELECT MAP (tembus ke peta dunia, garis pemisah bawaan) + sprite sorotan, dari jar (res/). null = pakai gambar solid.
    private static Image IBG, IHL;
    private static boolean resTried;
    // Sorotan item 0: y155. Lebar sorotan mengikuti lebar teks: teks + PAD (SETTINGS 68 -> 92, seperti panel bawaan).
    private static final int TOP0 = 155, PITCH = 14, HH = 19, PAD = 24;
    private static final int HW_MAX = 145;                  // lebar sorotan maksimum (bingkai panel bagian dalam 149 px)
    private static final int W_START = 44, W_SETTINGS = 68;

    /** Menggantikan p.a(10, true) di e.G() (thread game): RANDOM MAP (u == 7) ditahan sampai START dipilih.
     *  Tidak memanggil repaint(): tick game yang sama langsung merender lalu p() -> paint (sinkron dengan thread game). */
    static void gate(e p) {
        if (CCamp.pend) {             // START dari Custom Campaign: peta misi sudah di RMS aow2199 (u = 106)
            ccGo(p);
            return;
        }
        if (p.u == 7 && !go) {
            mode = MAIN;
            sel = 0;
            return;
        }
        go = false;
        p.a(10, true);
        if (mode == LEAVE) passed = true;   // layar tujuan sudah dipasang; frame game berikutnya adalah frame barunya
    }

    /** Menggantikan sfx.ky di a.keyPressed (thread tombol); Status Modifier (sted) dipanggil lebih dulu bila jar dasar memilikinya. true = tombol sudah dipakai.
     *  Sengaja TANPA repaint(): paint di luar tick game berjalan bersamaan dengan render game (bitmap S[1],
     *  antrean teks m.z) dan itulah sumber kedip. Tick game (100 ms) memanggil p() -> paint tiap putaran. */
    public static boolean ky(int k) {
        if (sted.ky(k)) return true;   //STED Status Modifier (kelas sted di jar dasar) mendapat tombol lebih dulu
        if (sfx.ky(k)) return true;
        if (pendSw != 0 && System.currentTimeMillis() - swSince < 1000) return true;   // pindah layar sedang menunggu thread game: tombol diabaikan
        if (CCamp.st != CCamp.OFF) {
            e g = game();
            if (g == null) return false;
            int cs = CCamp.st;
            boolean ok = k == 5 || k == 10;
            if (cs == CCamp.RUN) return false;   // pertempuran: tombol milik game
            if (cs == CCamp.DIFF) {
                // Layar DIFFICULTY BAWAAN game (di = 10, dipasang ccPoll di thread game). Atas/bawah milik game; OK/Back dipakai di sini
                // dan TIDAK diteruskan (OK bawaan memanggil e.c(-3): menimpa save kampanye asli aow214 dan membuat u = 106 hang).
                if (g.di != 10) return true;
                if (k == 11) {                   // Back: batalkan kampanye, kembali ke CUSTOM GAME
                    CCamp.cancel();
                    queue(CCamp.multi() ? SW_LIST : SW_CUSTOM, 0);   // di diganti di thread game (pt), bukan di sini: mencegah kedip bitmap lama; beberapa campaign: kembali ke daftar
                    return true;
                }
                if (ok) {                        // kursor game (bp) = indeks DN: EASY..IMPOSSIBLE
                    CCamp.pick(g.bp);                // latar CUSTOM GAME untuk Intro / kartu dipasang ccPoll di thread game
                    return true;
                }
                return false;
            }
            if (cs != CCamp.WON) winOk = false;
            if (cs == CCamp.WON) {
                // Urutan bawaan game: popup MISSION COMPLETE! (di 25) -> OK -> layar STATISTIK (hasil pertempuran) -> OK -> lanjut.
                // OK di popup diteruskan ke game (layar statistik digambar game sendiri); OK / Back di layar statistik dipakai di sini
                // untuk kartu misi berikutnya / TO BE CONTINUED. ccPoll memasang latar globe menu SEBELUM kartu/TBC digambar.
                if (g.di == 25) {
                    if (ok) {
                        winOk = true;
                        return false;
                    }
                    return true;
                }
                if (g.di == -1 || !winOk || !(ok || k == 11)) return true;   // transisi / tombol lain: dimakan (jangan sampai ke game)
                winOk = false;
                bgPending = true;
                k = 5;
            }
            int r = CCamp.key(k);
            if ((cs == CCamp.ASK || cs == CCamp.LIST) && CCamp.st == CCamp.DIFF) queue(SW_BG10, cs == CCamp.LIST ? 3 : 2);   // NEW CAMPAIGN / campaign tanpa progres -> DIFFICULTY bawaan (di diganti di thread game; frame ini masih menggambar kotak ASK / LIST)
            if (r == CCamp.R_START) {
                // sama seperti START di RANDOM MAP: pasang layar daftar (di = 7, kursor slot pertama) lalu teruskan OK;
                // e.G() menghitung u lalu memanggil gate(), yang melihat CCamp.pend dan memulai misi.
                restore(g);
                g.di = 7;
                g.bp = Math.min(g.t, g.ah[g.ai[132] + g.C]) + 1;
                g.u = 0;
                since = System.currentTimeMillis();
                if (k == 11) {              // Back dipakai sebagai OK (kartu Restart / misi berikutnya): jangan teruskan Back asli ke game (= kembali ke CUSTOM GAME); beri game tombol OK
                    a v = CV;
                    if (v != null) {
                        v.fZ = 5;
                        v.ga = false;
                        v.gb = 0;
                        return true;
                    }
                }
                return false;
            }
            if (r == CCamp.R_EXIT) {            // OK di TO BE CONTINUED...: tamat, kembali ke MENU UTAMA (di = 0)
                queue(SW_MAIN, 0);
                return true;
            }
            if (CCamp.st == CCamp.OFF && (ccHad || cs == CCamp.INTRO || cs == CCamp.CARD)) {   // ccHad bisa false (CONTINUE: layar di = 6 sudah aktif, ccMenuBg tak dipanggil)   // Back di Intro / kartu MISSION: kembali ke CUSTOM GAME (beberapa campaign: ke daftar campaign)
                // st sudah OFF: kotak layar asal (cs) tetap digambar pada frame pindah (ov = 10 + cs), kalau tidak bitmap CUSTOM GAME bawaan sempat berkedip
                queue(CCamp.multi() ? SW_LIST : SW_CUSTOM, cs == CCamp.INTRO || cs == CCamp.CARD || cs == CCamp.ASK || cs == CCamp.LIST ? 10 + cs : 1);
            }
            return r != CCamp.R_PASS;
        }
        if (mode == OFF) {
            e g = game();
            if (g != null && g.di == 7 && !rnd && k == 11) {   // Back dari daftar SELECT MAP: layar DIFFICULTY bawaan menimpa catatan kursor (bw/bx); kembali ke NEW GAME dengan kursor di SELECT MAP
                g.bw = 6;
                g.bx = 0;
                g.by = 0;
            }
            if (g != null && g.di == 6) return newGame(g, k);
            if (g != null && g.di == 5 && cctx != 0 && g.h.eQ == 0) return contKey(g, k);   // eQ == 0: layar menu; eQ == 1: pertempuran (di tetap 5 sesudah CONTINUE)
            if (g != null && rnd && g.di == 10 && k == 11) {
                // Back di layar DIFFICULTY setelah START random: bawaan game kembali ke daftar SELECT MAP; arahkan ke CUSTOM GAME
                // (bawaan, kursor di RANDOM MAP) + kotak RANDOM MAP. Pindah layar dikerjakan thread game (doSwitch SW_RND).
                rnd = false;
                queue(SW_RND, 0);
                return true;
            }
        }
        if (mode == REC) {
            if (k == 5 || k == 10 || k == 11) mode = OFF;   // OK atau Back: kembali ke NEW GAME
            else if (k == 2 && recTop > 0) recTop--;        // atas / bawah: gulir satu butir
            else if (k == 8 && recTop < REC_N - REC_VIS) recTop++;
            return true;                                    // tombol lain diabaikan
        }
        if (mode == OFF || mode == LEAVE) {
            if (k != 5 && k != 10 && k != -1) {   // -1 = tombol tak dikenal game: abaikan
                go = false;
                mode = OFF;
                passed = false;
            }
            return false;
        }
        if (mode == MAIN) {
            if (k == 2 || k == 8) {
                sel ^= 1;
            } else if (k == 11) {
                mode = OFF;
            } else if (k == 5 || k == 10) {
                if (sel == 0) {
                    e E = game();
                    if (E != null && E.di == 6) {
                        // RANDOM MAP dipilih dari NEW GAME: tidak ada daftar peta. Pasang keadaan layar daftar (di = 7, kursor di slot
                        // pertama, yaitu RANDOM MAP) lalu teruskan OK: e.G() menghitung u = 7 dan gate() meloloskannya seperti biasa.
                        restore(E);
                        rnd = true;
                        E.di = 7;
                        E.bp = Math.min(E.t, E.ah[E.ai[132] + E.C]) + 1;
                        E.u = 0;
                    }
                    // teruskan OK ke game: e.G() jalan lagi dan gate() meloloskannya.
                    // Kotak tetap tergambar (LEAVE) agar SELECT MAP polos tidak sempat terlihat.
                    passed = false;
                    since = System.currentTimeMillis();
                    go = true;
                    mode = LEAVE;
                    return false;
                }
                mode = SET;
                row = 0;
                top = 0;
            }
        } else {
            if (k == 2) row = (row + RSet.N - 1) % RSet.N;
            else if (k == 8) row = (row + 1) % RSet.N;
            else if (k == 4) RSet.step(row, -1);
            else if (k == 6) RSet.step(row, 1);
            else if (k == 1) RSet.step(row, -5);
            else if (k == 3) RSet.step(row, 5);
            else if (k == 5 || k == 10) RSet.ok(row);
            else if (k == 11) mode = MAIN;
        }
        return true;
    }

    /** Menggantikan sfx.pt di a.paint. */
    public static void pt(Graphics g, Canvas c) {
        sted.pt(g, c);   //STED Status Modifier menggambar panelnya sebelum sfx
        sfx.pt(g, c);
        int md = mode;                  // satu salinan: nilai tak berubah di tengah menggambar
        a m = (a) c;
        CV = m;
        if (m.A == null) return;       // game belum selesai start
        ccName(m.A);                   // Restart misi Custom Campaign: J[99] tak boleh null saat layar di = 9 digambar
        int d = m.A.di;
        if (d == 25) {                 // MISSION COMPLETE! (e.m(): a(25 + gs - 1), gs == 1 = menang); sekali per kemenangan
            if (!winSeen) {
                winSeen = true;
                recWin(m.A);
                onWin(m.A);
            }
        } else if (d != -1) {
            winSeen = false;           // di = -1 sesaat saat pertempuran berakhir: jangan reset
        }
        if (d != lastD) {
            int od = lastD;
            lastD = d;
            onScreen(m.A, d, od);
        }
        if (d == 0) {
            rnd = false;
            restore(m.A);
            flush();                    // simpan catatan bila ada perubahan (kembali ke menu utama)
            if (CCamp.st != CCamp.OFF) {
                ccEnd(m.A);
                CCamp.reset();
            }
            mainMenu(m.A);
        } else if (md == OFF && !CCamp.pend && (d == 6 || d == 7)) {
            hide(m.A);                  // RANDOM MAP tidak muncul di daftar SELECT MAP / DELETE MAP
        }
        int sw = pendSw;
        if (sw != 0) {
            // frame pindah: bitmap game masih layar lama; gambar kotak lama, lalu ganti di (frame berikutnya dirender game untuk layar baru)
            pendSw = 0;
            int ov = swOv;
            if (ov == 3) ccBox(m, g, CCamp.LIST);
            else if (ov == 2) ccBox(m, g, CCamp.ASK);
            else if (ov >= 10) ccBox(m, g, ov - 10);   // ov 1 = CUSTOM GAME bawaan: bitmap game sudah benar, tidak ada yang digambar
            doSwitch(m.A, sw);
            return;
        }
        if (md == OFF && CCamp.st != CCamp.OFF && ccPoll(m, g)) return;
        if (md == OFF) return;           // CUSTOM GAME (di = 6) digambar game sendiri
        if (md == REC) {
            recBox(m, g);
            return;
        }
        if (md == LEAVE) {
            // lepas kotak hanya pada frame hasil render game sesudah gate() lolos (p() menandai fH = true)
            if ((passed && m.fH) || System.currentTimeMillis() - since > LEAVE_MS) {
                mode = OFF;
                passed = false;
                return;
            }
        }
        int sl = sel, rw = row;
        boolean set = md == SET;
        int w = c.getWidth(), h = c.getHeight();
        int rows = Math.max(1, Math.min(RSet.N, (h - 86) / RH));   // 26 px ekstra untuk penjelasan
        int pw = Math.min(w - 40, 200);
        int pb = Math.max(136, rows * RH + 41), ph = pb + 26;   // pb: bagian daftar + OK; ph: ditambah 2 baris penjelasan
        if (ph > h) { ph = h; pb = ph - 26; }
        int x = (w - pw) / 2, y = (h - ph) / 2;

        if (!set) {
            // Panel SELECT MAP bawaan: koordinat layar tetap (bitmap game selalu di (-15,-10)), tengah x = 120.
            anim(3, TOP0 + PITCH * sl, sl == 0 ? W_START : W_SETTINGS, sl, 2);
            panel(g, hlY, hlT);
            g.setClip(0, 0, w, h);
            txt(m, g, 120, 106, 1, "RANDOM MAP");    // judul, teks-atas y106 (garis pemisah y121-123 ikut latar)
            txt(m, g, 120, TOP0 + 6 + hlO[0], 1, "START");
            txt(m, g, 120, TOP0 + PITCH + 6 + hlO[1], 1, "SETTINGS");
            return;
        }

        g.setClip(0, 0, w, h);
        g.setColor(BG);
        g.fillRect(x, y, pw, ph);
        g.setColor(EDGE);
        g.drawRect(x, y, pw - 1, ph - 1);
        g.setColor(LINE);
        g.drawRect(x + 2, y + 2, pw - 5, ph - 5);
        g.fillRect(x + 8, y + 18, pw - 16, 1);

        int tp = top;
        if (rw < tp) tp = rw;
        if (rw >= tp + rows) tp = rw - rows + 1;
        if (tp > RSet.N - rows) tp = RSet.N - rows;
        top = tp;
        txt(m, g, w / 2, y + 7, 1, "MAP SETTINGS");
        g.setClip(0, 0, w, h);
        g.setColor(LINE);
        g.fillRect(x + 8, y + pb - 19, pw - 16, 1);
        int gap = Math.max(0, (pb - 40 - rows * RH) / 2);   // daftar di tengah antara garis judul (y+18) dan garis OK (y+pb-19)
        for (int i = 0; i < rows; i++) {
            int r = tp + i, iy = y + 21 + gap + i * RH;
            if (r == rw) bar(g, w, h, x + 6, iy, pw - 12);
            txt(m, g, x + 12, iy + 3, 0, NAME[r]);
            txt(m, g, x + pw - 12, iy + 3, 2, RSet.text(r));
        }
        g.setClip(0, 0, w, h);
        g.setColor(HI);
        if (tp > 0) g.fillTriangle(x + pw - 14, y + 12, x + pw - 8, y + 12, x + pw - 11, y + 8);
        if (tp + rows < RSet.N)
            g.fillTriangle(x + pw - 14, y + pb - 13, x + pw - 8, y + pb - 13, x + pw - 11, y + pb - 9);
        txt(m, g, w / 2, y + pb - 14, 1, "OK: CHANGE");
        g.setClip(0, 0, w, h);
        g.setColor(LINE);
        g.fillRect(x + 8, y + pb - 3, pw - 16, 1);
        String[] ds = rw == RSet.LAYOUT ? new String[] {RSet.hint(0), RSet.hint(1)} : DESC[rw];
        txt(m, g, w / 2, y + pb + 2, 1, ds[0]);
        txt(m, g, w / 2, y + pb + 12, 1, ds[1]);
    }

    private static e game() {
        a v = CV;
        return v == null ? null : v.A;
    }

    /** Tombol di layar CUSTOM GAME bawaan (mode OFF). Hanya OK pada item 1..3 diambil alih (true = dipakai di sini);
     *  atas/bawah/Back dan OK pada SELECT MAP (item 0) dibiarkan ke game: sorotan geser, tombol tahan, dan efeknya bawaan. */
    private static boolean newGame(e E, int k) {
        hide(E);
        if (k != 5 && k != 10) return false;
        int s = E.bp;                           // kursor bawaan game
        if (s == 0 && selSaved(E) >= 0) {       // SELECT MAP dengan save: CONTINUE / NEW GAME dulu (di 5), bukan daftar peta
            openCont(C_SEL);
            return true;
        }
        if (s == 1) {                           // RANDOM MAP
            if (rndSaved()) {                   // ada save RANDOM MAP: CONTINUE / NEW GAME; NEW GAME = kotak START/SETTINGS
                openCont(C_RND);
                return true;
            }
            mode = MAIN;
            sel = 0;
            return true;
        }
        if (s == 2) {                           // CUSTOM CAMPAIGN
            CCamp.open();
            if (CCamp.st == CCamp.DIFF) queue(SW_BG10, 1);   // tanpa progres: langsung DIFFICULTY bawaan (di diganti di thread game)
            return true;
        }
        if (s == 3) {                           // RECORD
            recLoad();
            recTop = 0;
            mode = REC;
            return true;
        }
        return false;                           // SELECT MAP: OK bawaan -> daftar peta
    }

    /** Sembunyikan slot RANDOM MAP (slot 0) dari tabel peta game supaya tidak masuk daftar SELECT MAP / DELETE MAP. */
    private static void hide(e E) {
        if (E.I[0] >= 0) {
            orig = E.I[0];
            E.I[0] = -1;
            hid = true;
        }
    }

    private static void restore(e E) {
        if (hid) {
            if (E.I[0] < 0) E.I[0] = orig;
            hid = false;
        }
    }

    // ---- CUSTOM CAMPAIGN: pemasangan ke game (logika layar dan data ada di crk.CCamp)
    // Kotak CUSTOM CAMPAIGN memakai bingkai panel SELECT MAP bawaan (panel()), sama seperti CUSTOM GAME dan RECORD.
    private static final int CB_TOP = 124, CB_H = 89, GLY = 7;   // isi panel: bawah garis judul y124 .. tepi bawah y213; tinggi huruf terlihat 7 (terukur dari tangkapan layar)
    private static int ccPrevS, ccPrevH, ccPrevs, ccPrevW;   // S (profil aow212, byte 371), H, s, w (kesulitan kampanye) sebelum kampanye menyentuhnya
    private static boolean ccHad;
    private static volatile boolean winOk;        // OK di popup MISSION COMPLETE! sudah diteruskan ke game: berikutnya layar statistik
    private static volatile boolean bgPending;   // pasang latar globe menu (sesudah popup MISSION COMPLETE! bawaan)

    /** Thread game (dari gate): pasang peta misi u = 106 (RMS aow2199) lalu LANGSUNG mulai pertempuran, tanpa layar DIFFICULTY / START bawaan game.
     *  Layar DIFFICULTY bawaan dengan u = 106 membuat game hang (jalur misi bawaan memakai u kecil); kesulitan dipilih di CCamp.DIFF dan diisi ke E.w di sini.
     *  Urutannya meniru e.c(-6) untuk H != 0: x = y = 0, s = -1, aj(); lalu Q = -1, O = true, j(), a.eQ = 1, ar = 4. */
    private static void ccGo(e p) {
        boolean ld = CCamp.takeLoad();
        ccName(p);
        ccSave(p);
        go = false;
        p.H = 1;
        p.u = 106;
        p.w = CCamp.diff;
        p.K = CCamp.diff;
        if (ld) {
            // CONTINUE dari SAVE: meniru jalur LOAD bawaan e.b(-2) untuk H != 0: u = s, O = false, j() memuat peta (aow2199, sudah
            // dipasang CCamp.stage), ao() memuat save pertempuran (store aow21c<k> lewat ldn), lalu eQ = 1, ar = 4.
            p.s = 106;
            p.O = false;
            Maps.loadMode();
            p.j();
            Maps.loadDone();
            p.ao();
            p.h.eQ = 1;
            p.ar = 4;
            CCamp.running();
            return;
        }
        p.x = 0;
        p.y = 0;
        p.s = -1;
        p.aj();
        p.Q = -1;
        p.O = true;
        p.j();
        p.h.eQ = 1;
        p.ar = 4;
        CCamp.running();
    }

    /** Layar misi (di = 9, juga sesudah Pause > Restart) menggambar nama peta e.J[u - 7]. Custom Campaign memakai u = 106 -> J[99], slot yang
     *  kosong (null) -> NullPointerException mematikan thread game (hang). Isi J[99] dengan nama misi; aman dipanggil berulang. */
    private static void ccName(e p) {
        try {
            if (p.H != 1 || p.u != 106) return;
            String[] j = p.J;
            if (j == null || j.length <= 99 || (j[99] != null && j[99].length() > 0)) return;
            String n = CCamp.head != null && CCamp.head.length > 0 && CCamp.head[0] != null && CCamp.head[0].length() > 0 ? CCamp.head[0] : CCamp.title();
            j[99] = n;
        } catch (Throwable x) {
        }
    }

    // Pindah layar yang diminta thread tombol dikerjakan di thread game (akhir pt), sesudah frame ini digambar. Bila di diganti dari thread tombol,
    // bitmap hasil render game masih milik layar lama tetapi pt sudah melihat di baru: itulah kedip (NEW GAME bawaan tampak satu frame).
    private static final int SW_BG10 = 1, SW_BG6 = 2, SW_CUSTOM = 3, SW_MAIN = 4, SW_RND = 5, SW_LIST = 6, SW_CONT = 7, SW_CBACK = 8, SW_CNEW = 9;
    private static volatile int pendSw, swOv;   // swOv: kotak yang masih digambar pada frame pindah (0 tak ada, 1 CUSTOM GAME bawaan = tidak digambar apa pun, 2 ASK, 3 LIST)
    private static volatile long swSince;

    private static void queue(int sw, int ov) {
        swOv = ov;
        swSince = System.currentTimeMillis();
        pendSw = sw;
    }

    private static void doSwitch(e E, int sw) {
        if (sw == SW_BG10) ccMenuBg(E, 10);
        else if (sw == SW_BG6) ccMenuBg(E, 6);
        else if (sw == SW_CUSTOM) {
            ccEnd(E);
            toCustomGame(E);
        } else if (sw == SW_LIST) {      // beberapa campaign: CUSTOM GAME bawaan lalu daftar campaign di atasnya
            ccEnd(E);
            toCustomGame(E);
            CCamp.relist();
        } else if (sw == SW_MAIN) {
            ccEnd(E);
            toMainMenu(E);
        } else if (sw == SW_RND) {       // Back dari DIFFICULTY random: CUSTOM GAME bawaan (kursor RANDOM MAP) + kotak RANDOM MAP
            hide(E);
            toCustomGame(E, 1);
            sel = 0;
            mode = MAIN;
        } else if (sw == SW_CONT) {      // CONTINUE / NEW GAME (di 5) untuk SELECT MAP atau RANDOM MAP
            showCont(E, swCtx);
        } else if (sw == SW_CBACK) {     // Back di CONTINUE / NEW GAME: kembali ke CUSTOM GAME, kursor di menu asalnya
            int c = swCtx;
            cctx = 0;
            toCustomGame(E, c == C_RND ? 1 : 0);
        } else if (sw == SW_CNEW) {      // NEW GAME
            int c = swCtx;
            cctx = 0;
            if (c == C_RND) {            // RANDOM MAP: kotak START / SETTINGS di atas CUSTOM GAME (seperti sebelum ada save)
                hide(E);
                toCustomGame(E, 1);
                sel = 0;
                mode = MAIN;
            } else {                     // SELECT MAP: daftar peta bawaan (di 7); Back daftar -> CUSTOM GAME
                hide(E);
                E.a(7, true);
                E.bw = 6;
                E.bx = 0;
                E.by = 0;
            }
        }
    }

    // Sorotan meluncur ke item baru (efek seperti menu DIFFICULTY bawaan): posisi dan lebar mendekati target tiap frame; snap bila layar baru muncul.
    private static int hlK = -1, hlY, hlT;
    private static final int[] hlO = new int[8];   // geser teks per item (piksel): item di atas yang dipilih naik, di bawahnya turun
    private static long hlTime;
    private static final int PUSH = 2;             // terukur dari menu DIFFICULTY bawaan: tetangga sorotan terdorong sekitar 2 px (video, 15 fps, 1 px per frame)

    private static int ease(int c, int t) {
        int d = t - c;
        if (d >= -2 && d <= 2) return t;
        return c + d * 2 / 3;
    }

    private static int step1(int c, int t) {
        return c < t ? c + 1 : (c > t ? c - 1 : c);
    }

    /** Sorotan meluncur ke item baru dan teks tetangganya bergeser (efek menu bawaan). sel = item terpilih, n = jumlah item (<= 8). */
    private static void anim(int key, int ty, int tw, int sel, int n) {
        long now = System.currentTimeMillis();
        boolean snap = key != hlK || now - hlTime > 400;
        if (snap) {
            hlK = key;
            hlY = ty;
            hlT = tw;
        } else {
            hlY = ease(hlY, ty);
            hlT = ease(hlT, tw);
        }
        for (int i = 0; i < hlO.length; i++) {
            int t = i >= n ? 0 : (i < sel ? -PUSH : (i > sel ? PUSH : 0));
            hlO[i] = snap ? t : step1(hlO[i], t);
        }
        hlTime = now;
    }

    /** Akhiri kampanye: kembalikan S (+ simpan profil), H, s. */
    private static void ccEnd(e E) {
        if (!ccHad) return;
        ccHad = false;
        if (E.S != ccPrevS || E.w != ccPrevW) {
            E.S = ccPrevS;
            E.w = ccPrevW;
            E.al();
        }
        E.H = ccPrevH;
        E.s = ccPrevs;
    }

    private static void ccSave(e p) {
        if (!ccHad) {
            ccPrevS = p.S;
            ccPrevH = p.H;
            ccPrevs = p.s;
            ccPrevW = p.w;
            ccHad = true;
        }
    }

    /** Thread game: pasang layar menu berlatar globe ungu (DIFFICULTY bawaan, di = 10, u = 7 = indeks valid 0..29), keluar dari state pertempuran.
     *  h.eQ = 0 -> a.run memanggil e.f() (latar menu), ar = 4 -> latar digambar ulang penuh sehingga peta pertempuran terakhir hilang.
     *  Dipakai untuk: layar DIFFICULTY kampanye, dan latar kartu MISSION / TO BE CONTINUED... sesudah popup MISSION COMPLETE! bawaan. */
    private static void ccMenuBg(e E, int scr) {
        ccSave(E);
        E.H = 1;
        E.u = 7;
        E.h.eQ = 0;
        E.a(scr, true);
        E.ar = 4;
        int d = CCamp.diff;
        E.bp = scr == 10 ? (d < 0 ? 0 : (d > 4 ? 4 : d)) : 0;    // DIFFICULTY: kursor awal = pilihan terakhir
    }

    /** Kembali ke CUSTOM GAME (di = 6), kursor di item CUSTOM CAMPAIGN. */
    private static void toCustomGame(e E) {
        toCustomGame(E, 2);
    }

    /** Pasang layar CUSTOM GAME bawaan (thread game) dengan kursor game di item bp (0 SELECT MAP, 1 RANDOM MAP, 2 CUSTOM CAMPAIGN, 3 RECORD). */
    private static void toCustomGame(e E, int bp) {
        E.h.eQ = 0;
        E.a(6, true);
        E.ar = 4;
        E.bp = bp;
        // e.a(int, boolean) mencatat layar sebelumnya di bw (Back bawaan = a(bw)). Dari DIFFICULTY bw = 10, sehingga Back di CUSTOM GAME
        // masuk ke DIFFICULTY bawaan (u = 7 = RANDOM MAP). Samakan dengan masuk dari menu utama: bw = 0, kursor menu utama (CUSTOM GAME = 1).
        E.bw = 0;
        E.bx = 1;
        E.by = 0;
    }

    /** Kembali ke MENU UTAMA (di = 0: CAMPAIGN, CUSTOM GAME, ...) berlatar globe menu, bukan medan tempur. */
    private static void toMainMenu(e E) {
        E.h.eQ = 0;
        E.a(0, true);
        E.ar = 4;
        E.bw = -1;                // seperti keadaan awal menu utama: Back tak punya layar sebelumnya
        E.bx = -1;
        E.by = 0;
        rnd = false;
    }

    /** Dipanggil dari pt (mode OFF, CCamp aktif). true = frame ini sudah ditangani (jangan gambar menu NEW GAME). */
    private static boolean ccPoll(a m, Graphics g) {
        e E = m.A;
        int d = E.di, s = CCamp.st;
        if (s == CCamp.RUN) {
            if (d == 25 && E.u == 106) {
                // menang: pulihkan S sebelum game sempat menyimpannya ke profil, naikkan + simpan progres.
                // Popup MISSION COMPLETE! BAWAAN tampil sendiri (tanpa kotak kita); OK ditangani rmn.ky.
                E.S = ccPrevS;
                E.w = ccPrevW;
                E.al();
                CCamp.win();
            } else if (d == 9 && E.u == 106) {
                // Pause > Restart > OK: layar misi bawaan berjudul "Extra Mission / <nama peta>" untuk semua misi. Ganti dengan kartu MISSION
                // misi ini (OK -> ccGo memulai ulang peta dan pertempuran seperti awal misi).
                if (CCamp.restartCard()) {
                    ccMenuBg(E, 6);
                    ccBox(m, g, CCamp.CARD);     // frame ini masih berisi layar "Extra Mission" bawaan: tutup langsung dengan kartu (cegah blink)
                    return true;
                }
            } else if (d == 0 || d == 6) {       // keluar ke menu lewat jalur lain
                ccEnd(E);
                CCamp.reset();
            }
            return false;
        }
        if (s == CCamp.WON) {                     // popup MISSION COMPLETE! lalu layar statistik: digambar game sendiri
            if (E.S != ccPrevS || E.w != ccPrevW) {   // pengaman: layar statistik tidak boleh menambah skor profil dari misi kampanye
                E.S = ccPrevS;
                E.w = ccPrevW;
                E.al();
            }
            return false;
        }
        if (s == CCamp.TBC) {
            // tamat: layar bawaan game "To be continued..." (di = 47, teks t0[39]) berlatar globe; OK/Back ditangani rmn.ky
            if (d != 47) {
                bgPending = false;
                ccMenuBg(E, 47);
            }
            return false;
        }
        if (s == CCamp.DIFF) {
            // layar DIFFICULTY bawaan digambar game sendiri; pasang bila belum (return false: tak ada kotak kita)
            if (d != 10) {
                bgPending = false;
                ccMenuBg(E, 10);
            }
            return false;
        }
        if ((s == CCamp.INTRO || s == CCamp.CARD) && !CCamp.pend && (bgPending || d != 6)) {
            // Intro / kartu MISSION: bingkai panel CUSTOM GAME (di = 6) sebagai latar; bgPending = sesudah popup MISSION COMPLETE! bawaan
            bgPending = false;
            ccMenuBg(E, 6);
            return false;
        }
        if (CCamp.pend && System.currentTimeMillis() - since > LEAVE_MS) {
            // OK tak pernah sampai ke gate(): batalkan, kembali ke CUSTOM GAME
            CCamp.reset();
            ccEnd(E);
            toCustomGame(E);
            return false;
        }
        ccBox(m, g);
        return true;
    }

    /** Lebar teks kira-kira di font game (rata-rata 8.9 px per huruf, terukur dari CUSTOM CAMPAIGN = 133 px); untuk lebar sorotan. */
    private static int ccTw(String s) {
        return Math.min(s.length() * 89 / 10, HW_MAX - PAD);
    }

    /** Kotak CUSTOM CAMPAIGN: bingkai + latar panel SELECT MAP bawaan, semua teks di tengah (x 120), blok teks diseimbangkan atas-bawah
     *  di antara garis judul (y123) dan tepi bawah isi panel (y213). Judul di y106 seperti CUSTOM GAME / RECORD. */
    private static void ccBox(a m, Graphics g) {
        ccBox(m, g, CCamp.st);
    }

    private static void ccBox(a m, Graphics g, int s) {
        int w = m.getWidth(), h = m.getHeight();
        String title = s == CCamp.CARD ? "MISSION " + (CCamp.cur + 1) : (s == CCamp.LIST ? "CUSTOM CAMPAIGN" : CCamp.title());   // beberapa campaign: judul = nama campaign
        if (s == CCamp.LIST) {
            int cnt = CCamp.nc, vis = Math.min(cnt, CCamp.LV), tp = CCamp.ctop, cs = CCamp.csel;
            if (vis < 1) return;
            int hy = CB_TOP + (CB_H - ((vis - 1) * PITCH + HH)) / 2 - 3;   // blok daftar diseimbangkan atas-bawah di isi panel
            int sl = cs - tp;
            if (sl < 0) sl = 0;
            if (sl >= vis) sl = vis - 1;
            anim(4, hy + PITCH * sl, ccTw(CCamp.name(tp + sl)), sl, vis);
            panel(g, hlY, hlT);
            caps(g);
            g.setClip(0, 0, w, h);
            txt(m, g, 120, 106, 1, title);
            for (int i = 0; i < vis; i++) txt(m, g, 120, hy + PITCH * i + 6 + hlO[i], 1, CCamp.name(tp + i));
            if (cnt > vis) {                       // panah gulir seperti Intro: bawah kiri, atas kanan; yang tak berlaku diredupkan
                g.setClip(0, 0, w, h);
                g.setColor(tp + vis < cnt ? HI : LINE);
                g.fillTriangle(108, 218, 116, 218, 112, 222);
                g.setColor(tp > 0 ? HI : LINE);
                g.fillTriangle(124, 222, 132, 222, 128, 218);
            }
            return;
        }
        if (s == CCamp.ASK) {
            String[] it = {"CONTINUE", "NEW CAMPAIGN"};
            int as = CCamp.sel < 0 ? 0 : (CCamp.sel > 1 ? 1 : CCamp.sel);   // pengaman: indeks item ASK selalu 0/1
            int hy = 142;                          // atas sorotan item 0: huruf dari y148 sampai y189, tengah blok = tengah isi panel
            anim(2, hy + PITCH * as, ccTw(it[as]), as, 3);   // item 2 = baris MISSION n OF N (selalu di bawah)
            panel(g, hlY, hlT);
            caps(g);
            g.setClip(0, 0, w, h);
            txt(m, g, 120, 106, 1, title);
            for (int i = 0; i < 2; i++) txt(m, g, 120, hy + PITCH * i + 6 + hlO[i], 1, it[i]);
            txt(m, g, 120, hy + 2 * PITCH + 8 + hlO[2], 1, "MISSION " + (CCamp.cur + 1) + " OF " + CCamp.n);
            return;
        }
        panel(g, 0, 0);                            // tanpa sorotan
        caps(g);
        g.setClip(0, 0, w, h);
        txt(m, g, 120, 106, 1, title);
        if (s == CCamp.MSG) {
            String[] ml = CCamp.wrap(CCamp.san(CCamp.msg), CCamp.W);
            int n = Math.max(1, ml.length), y = CB_TOP + (CB_H - ((n - 1) * RH + GLY)) / 2;
            for (int i = 0; i < ml.length; i++) txt(m, g, 120, y + i * RH, 1, ml[i]);
            return;
        }
        int rows = CCamp.rowsFor(s), top = CCamp.top;
        String[] ln = CCamp.lines;
        String[] hd = s == CCamp.CARD ? CCamp.head : new String[0];
        int hn = s == CCamp.CARD ? hd.length + 1 : 0;      // judul misi + 1 baris kosong
        int bn = ln.length <= rows ? ln.length : rows;     // satu halaman: tengah menurut isinya; banyak halaman: tinggi halaman penuh (posisi tetap saat gulir)
        int n = Math.max(1, hn + bn), y = CB_TOP + (CB_H - ((n - 1) * RH + GLY)) / 2;
        for (int i = 0; i < hd.length; i++) txt(m, g, 120, y + i * RH, 1, hd[i]);
        y += hn * RH;
        for (int i = 0; i < rows && top + i < ln.length; i++) txt(m, g, 120, y + i * RH, 1, ln[top + i]);
        g.setClip(0, 0, w, h);
        g.setColor(HI);
        // panah gulir seperti bawaan game: dua segitiga berdampingan di bawah semuanya (bawah kiri x108..116, atas kanan x124..132); yang tak berlaku diredupkan
        g.setColor(top + rows < ln.length ? HI : LINE);
        g.fillTriangle(108, 218, 116, 218, 112, 222);
        g.setColor(top > 0 ? HI : LINE);
        g.fillTriangle(124, 222, 132, 222, 128, 218);
    }

    // ---- Stage 5: SAVE terpisah per menu.
    // e.an() (SAVE di Pause) / e.ao() (LOAD) memakai store "aow21" + svn(E) / ldn(E) (patch tools/savesplit.py pada e.class):
    //   H == 0 (CAMPAIGN bawaan)          -> aow211 (tidak berubah)
    //   u == 106 (CUSTOM CAMPAIGN ke-k)   -> aow21c<k> (CCamp.saveSuffix)
    //   u == 7 (RANDOM MAP)               -> aow21r (seed + setting peta tetap di aow2rnd lewat Maps.onSave)
    //   selain itu (SELECT MAP)           -> aow214 (store lama; save lama SELECT MAP tetap terbaca)
    // e.s (u peta yang tersimpan; dibaca LOAD = e.b(-2)) hanya satu untuk semua menu, jadi rmn mengisinya menurut menu:
    //   menu utama: -1 (CUSTOM GAME tidak lagi membuka CONTINUE/NEW GAME bawaan), layar Pause / konfirmasi LOAD: save menu yang sedang dimainkan,
    //   layar CONTINUE/NEW GAME (di 5): save menu itu. u peta save SELECT MAP disimpan di RMS aow2sv (1 byte).
    private static final String SV_STORE = "aow2sv", P_SAVE = "aow21", SUF_SEL = "4", SUF_RND = "r";
    private static final int C_SEL = 1, C_RND = 2;
    private static final int T_SEL = 14, T_RND = 40, T_CUSTOM = 10;   // id judul layar di 5 (0/s0): Select Map, Random Map (id 40), Custom Game (asli)
    private static int selU = -1, lastD = -1;
    private static boolean svLoaded;
    private static volatile int cctx, swCtx;    // cctx: menu pemilik layar di 5 yang sedang tampil (0 = bukan milik kita)

    private static String suffix(e E) {
        if (E.H == 0) return "1";
        if (E.u == 106) return CCamp.saveSuffix();
        if (E.u == 7) return SUF_RND;
        return SUF_SEL;
    }

    /** e.an() (SAVE): akhiran nama store. SELECT MAP: catat u peta yang disimpan. */
    static String svn(e E) {
        String x = suffix(E);
        if (x == SUF_SEL) {
            svLoad();
            if (selU != E.u) {
                selU = E.u;
                svWrite();
            }
        }
        return x;
    }

    /** e.ao() (LOAD): akhiran nama store. */
    static String ldn(e E) {
        return suffix(E);
    }

    private static synchronized void svLoad() {
        if (svLoaded) return;
        svLoaded = true;
        RecordStore rs = null;
        try {
            rs = RecordStore.openRecordStore(SV_STORE, true);
            if (rs.getNumRecords() > 0) {
                byte[] b = rs.getRecord(1);
                if (b != null && b.length >= 2 && b[0] == 1) selU = b[1];
            }
        } catch (Throwable t) {
        } finally {
            close(rs);
        }
    }

    private static synchronized void svWrite() {
        RecordStore rs = null;
        try {
            byte[] b = {1, (byte) selU};
            rs = RecordStore.openRecordStore(SV_STORE, true);
            if (rs.getNumRecords() == 0) rs.addRecord(b, 0, b.length);
            else rs.setRecord(1, b, 0, b.length);
        } catch (Throwable t) {
        } finally {
            close(rs);
        }
    }

    private static void close(RecordStore rs) {
        try {
            if (rs != null) rs.closeRecordStore();
        } catch (Throwable t) {
        }
    }

    /** true bila store ada dan berisi record (e.an() menghapus lalu menulis ulang store: kosong/tak ada = belum pernah disimpan). */
    private static boolean has(String name) {
        RecordStore rs = null;
        try {
            rs = RecordStore.openRecordStore(name, false);
            return rs.getNumRecords() > 0;
        } catch (Throwable t) {
            return false;
        } finally {
            close(rs);
        }
    }

    /** u peta save SELECT MAP, -1 bila tak ada / slot petanya sudah tidak ada. */
    private static int selSaved(e E) {
        svLoad();
        int u = selU;
        if (u < 8 || u >= 106 || E.I == null || u - 7 >= E.I.length || E.I[u - 7] < 0) return -1;
        return has(P_SAVE + SUF_SEL) ? u : -1;
    }

    private static boolean rndSaved() {
        return has(P_SAVE + SUF_RND);
    }

    /** u peta save menu yang sedang dimainkan (untuk LOAD di Pause), -1 bila menu itu belum punya save. */
    private static int playSaved(e E) {
        if (E.u == 106) return has(P_SAVE + CCamp.saveSuffix()) ? 106 : -1;
        if (E.u == 7) return rndSaved() ? 7 : -1;
        return selSaved(E);
    }

    /** Dipanggil pt sekali tiap kali layar (di) berganti. */
    private static void onScreen(e E, int d, int od) {
        if (od == 5 && d != 5) {                        // keluar dari CONTINUE / NEW GAME: judul layar 5 kembali asli
            cctx = 0;
            title5(E, T_CUSTOM);
        }
        if (od == 7 && d == 6 && !rnd && mode == OFF && CCamp.st == CCamp.OFF) E.bp = 0;   // pengaman: kembali dari daftar SELECT MAP -> kursor SELECT MAP
        if ((d == 1 || d == 22) && E.H != 0) E.s = playSaved(E);   // Pause / konfirmasi LOAD: hanya save menu ini
    }

    private static boolean svInit, winSeen;

    /** Menang (di 25). SELECT MAP: save peta yang baru dimenangkan dihapus (selesai = mulai baru lagi). RANDOM MAP (u 7): save aow21r dihapus.
     *  Save peta SELECT MAP lain, CUSTOM CAMPAIGN (CCamp.dropSave), dan CAMPAIGN bawaan tidak disentuh. */
    private static void onWin(e E) {
        if (E.H == 0) return;
        if (E.u == 7) {
            try {
                RecordStore.deleteRecordStore(P_SAVE + SUF_RND);
            } catch (Throwable t) {
            }
            return;
        }
        if (E.u < 8 || E.u >= 106) return;
        svLoad();
        if (E.u != selU) return;
        try {
            RecordStore.deleteRecordStore(P_SAVE + SUF_SEL);
        } catch (Throwable t) {
        }
        selU = -1;
        svWrite();
    }

    /** Menu utama (tiap frame): CUSTOM GAME langsung ke menunya (e.a(5) melompat ke di 6 bila s < 0). Sekali: pindahkan save lama. */
    private static void mainMenu(e E) {
        if (!svInit) {
            svInit = true;
            migrate(E);
        }
        cctx = 0;
        if (E.s != -1) E.s = -1;
    }

    /** Save lama (sebelum Stage 5) semuanya di aow214; e.s = u petanya. RANDOM MAP (7) disalin ke aow21r; SELECT MAP: u dicatat.
     *  Save CUSTOM CAMPAIGN lama (106) tidak dipindah (peta misinya di aow2199 mungkin sudah berganti). */
    private static void migrate(e E) {
        svLoad();
        RecordStore rs = null;
        try {
            rs = RecordStore.openRecordStore(SV_STORE, true);
            boolean had = rs.getNumRecords() > 0;
            close(rs);
            rs = null;
            if (had) return;
            int s = E.s;
            if (s == 7 && has(P_SAVE + SUF_SEL) && !rndSaved()) copy(P_SAVE + SUF_SEL, P_SAVE + SUF_RND);
            selU = s >= 8 && s < 106 ? s : -1;
            svWrite();
        } catch (Throwable t) {
        } finally {
            close(rs);
        }
    }

    private static void copy(String from, String to) {
        RecordStore a = null, b = null;
        try {
            a = RecordStore.openRecordStore(from, false);
            b = RecordStore.openRecordStore(to, true);
            int n = a.getNumRecords();
            for (int i = 1; i <= n; i++) {
                byte[] r = a.getRecord(i);
                b.addRecord(r, 0, r == null ? 0 : r.length);
            }
        } catch (Throwable t) {
        } finally {
            close(a);
            close(b);
        }
    }

    /** Ganti judul layar di 5 di tabel menu yang sudah dimuat game (resource a, potongan 82). */
    private static void title5(e E, int id) {
        try {
            int i = E.ai[82] + 5;
            if (E.ah[i] != (byte) id) E.ah[i] = (byte) id;
        } catch (Throwable t) {
        }
    }

    /** Thread tombol: minta layar CONTINUE / NEW GAME untuk menu c (dipasang di thread game, doSwitch). */
    private static void openCont(int c) {
        swCtx = c;
        queue(SW_CONT, 1);
    }

    /** Thread game: layar bawaan di 5 (CONTINUE / NEW GAME) berjudul SELECT MAP / RANDOM MAP; CONTINUE = e.b(-2) bawaan (LOAD save menu ini). */
    private static void showCont(e E, int c) {
        int u = c == C_SEL ? selSaved(E) : (rndSaved() ? 7 : -1);
        if (u < 0) {                                    // save hilang sejak tombol ditekan: perilaku lama
            if (c == C_RND) {
                sel = 0;
                mode = MAIN;
            } else {
                hide(E);
                E.a(7, true);
                E.bw = 6;
                E.bx = 0;
                E.by = 0;
            }
            return;
        }
        if (c == C_RND) restore(E);                     // peta acak dimuat dari slot 0
        title5(E, c == C_SEL ? T_SEL : T_RND);
        E.H = 1;
        E.s = u;                                        // e.a(5) melompat ke di 6 bila s < 0
        E.a(5, true);
        E.bp = 0;
        E.bw = 6;                                       // cadangan: Back bawaan (bila sampai ke game) -> CUSTOM GAME
        E.bx = c == C_RND ? 1 : 0;
        E.by = 0;
        cctx = c;
    }

    /** Tombol di layar CONTINUE / NEW GAME milik SELECT MAP / RANDOM MAP. Atas/bawah dan OK pada CONTINUE milik game. */
    private static boolean contKey(e E, int k) {
        int c = cctx;
        if (k == 11) {
            swCtx = c;
            queue(SW_CBACK, 0);
            return true;
        }
        if (k != 5 && k != 10) return false;
        if (E.bp == 1) {                                // NEW GAME
            swCtx = c;
            queue(SW_CNEW, 0);
            return true;
        }
        // CONTINUE: e.b(-2) bawaan, H = 1: u = s, j() memuat peta, ao() memuat save (store menurut ldn).
        // e.b(-2) tidak mengubah di (tetap 5) dan langsung memulai pertempuran (h.eQ = 1), jadi kepemilikan layar di 5 dilepas di sini:
        // kalau tidak, tombol Back (soft kanan) di pertempuran ditangkap contKey dan membuka CUSTOM GAME, bukan menu Pause.
        if (c == C_RND) restore(E);
        E.H = 1;
        E.s = c == C_SEL ? selU : 7;
        cctx = 0;
        return false;
    }

    // ---- RECORD: total sepanjang masa, disimpan di RMS "aow2rec" (5 long: musuh dikalahkan, bangunan musuh dihancurkan, ms bermain,
    //      unit + bangunan pemain yang hancur, total skor dari tiap kemenangan). Rekaman lama 24 byte (3 long) tetap terbaca; lost/score mulai 0.
    private static final String REC_STORE = "aow2rec";
    private static final long SAVE_MS = 20000;
    private static long kills, blds, playMs, lost, score, lastTick, lastSave;
    private static boolean recLoaded, dirty;

    private static synchronized void recLoad() {
        if (recLoaded) return;
        recLoaded = true;
        try {
            RecordStore rs = RecordStore.openRecordStore(REC_STORE, true);
            if (rs.getNumRecords() > 0) {
                byte[] b = rs.getRecord(1);
                if (b != null && b.length >= 24) {
                    kills = rd(b, 0);
                    blds = rd(b, 8);
                    playMs = rd(b, 16);
                    if (b.length >= 40) {
                        lost = rd(b, 24);
                        score = rd(b, 32);
                    }
                }
            }
            rs.closeRecordStore();
        } catch (Throwable t) {
        }
    }

    private static long rd(byte[] b, int o) {
        long v = 0;
        for (int i = 0; i < 8; i++) v = (v << 8) | (b[o + i] & 0xFF);
        return v;
    }

    private static void wr(byte[] b, int o, long v) {
        for (int i = 7; i >= 0; i--) {
            b[o + i] = (byte) v;
            v >>= 8;
        }
    }

    private static synchronized void recSave() {
        dirty = false;
        lastSave = System.currentTimeMillis();
        try {
            byte[] b = new byte[40];
            wr(b, 0, kills);
            wr(b, 8, blds);
            wr(b, 16, playMs);
            wr(b, 24, lost);
            wr(b, 32, score);
            RecordStore rs = RecordStore.openRecordStore(REC_STORE, true);
            if (rs.getNumRecords() == 0) rs.addRecord(b, 0, b.length);
            else rs.setRecord(1, b, 0, b.length);
            rs.closeRecordStore();
        } catch (Throwable t) {
        }
    }

    private static void flush() {
        if (dirty) recSave();
    }

    /** Dipanggil h.a(BII) tepat saat sebuah unit mati (sekali per unit). Unit regu (i-1)/50 yang bukan regu pemain = musuh. */
    static synchronized void ku(h H, int i) {
        recLoad();
        try {
            if ((i - 1) / 50 != H.a.fg) kills++;
            else lost++;                                // unit pemain mati
            dirty = true;
        } catch (Throwable t) {
        }
    }

    /** Dipanggil h.a(BI) tepat saat sebuah bangunan hancur (sekali per bangunan). */
    static synchronized void kb(h H, int i) {
        recLoad();
        try {
            if ((i - 1) / 50 != H.a.fg) blds++;
            else lost++;                                // bangunan pemain hancur
            dirty = true;
        } catch (Throwable t) {
        }
    }

    /** Dipanggil di awal h.b() (satu tick pertempuran). Waktu bermain = jeda antar tick; jeda > 3 detik (pause/jeda aplikasi) tidak dihitung. */
    static synchronized void tk() {
        recLoad();
        long now = System.currentTimeMillis();
        long d = now - lastTick;
        lastTick = now;
        if (d > 0 && d < 3000) {
            playMs += d;
            dirty = true;
        }
        if (dirty && now - lastSave > SAVE_MS) recSave();
    }

    /** Menang (di 25, sekali per kemenangan): tambahkan SCORE pertempuran itu (e.m(): a.eM[fg][9]) ke total skor Record. Semua mode. */
    private static synchronized void recWin(e E) {
        recLoad();
        try {
            int sc = E.h.eM[E.h.fg][9];
            if (sc > 0) {
                score += sc;
                dirty = true;
                recSave();
            }
        } catch (Throwable t) {
        }
    }

    private static String two(long v) {
        return v < 10 ? "0" + v : "" + v;
    }

    private static String clock(long ms) {
        long s = ms / 1000;
        return (s / 3600) + "H " + two(s / 60 % 60) + "M " + two(s % 60) + "S";
    }

    /** Layar RECORD: judul, lalu butir (label di atas, nilai di bawah, di tengah) yang digulir atas/bawah, REC_VIS butir per layar
     *  (ENEMY KILLS, DESTROYED, UNITS LOST, TOTAL SCORE, PLAY TIME). Panah gulir seperti layar intro. */
    private static void recBox(a m, Graphics g) {
        recLoad();
        panel(g, 0, 0);
        g.setClip(0, 0, m.getWidth(), m.getHeight());
        long k, b, t, l, sc;
        synchronized (rmn.class) {
            k = kills;
            b = blds;
            t = playMs;
            l = lost;
            sc = score;
        }
        txt(m, g, 120, 106, 1, "RECORD");
        String[] lb = {"ENEMY KILLS", "DESTROYED", "UNITS LOST", "TOTAL SCORE", "PLAY TIME"};
        String[] vl = {"" + k, "" + b, "" + l, "" + sc, clock(t)};
        int top = recTop;
        for (int i = 0; i < REC_VIS && top + i < REC_N; i++) {
            txt(m, g, 120, REC_TOP + REC_PITCH * i, 1, lb[top + i]);
            txt(m, g, 120, REC_TOP + REC_PITCH * i + 12, 1, vl[top + i]);
        }
        g.setClip(0, 0, m.getWidth(), m.getHeight());
        g.setColor(top + REC_VIS < REC_N ? HI : LINE);
        g.fillTriangle(108, 218, 116, 218, 112, 222);
        g.setColor(top > 0 ? HI : LINE);
        g.fillTriangle(124, 222, 132, 222, 128, 218);
    }

    private static final int REC_TOP = 130, REC_PITCH = 28, REC_N = 5, REC_VIS = 3;
    private static volatile int recTop;

    // Sorotan BAWAAN item CUSTOM CAMPAIGN di menu CUSTOM GAME (teks 133 + 24 = 157 px) lebih lebar dari latar panel (rmbg 149 px, x46..194):
    // ujung kiri (x41..45) dan kanan (x195..199) sorotan itu tertinggal di luar area yang ditimpa panel() dan tampak sebagai kotak sisa.
    // caps() menggambar ulang lajur itu (bingkai dalam + isi panel, pola garis-pindai genap/ganjil) pada baris sorotan item 2 (y168..186).
    // Warna diambil dari baris bersih pada tangkapan layar layar CUSTOM CAMPAIGN (x40..45 kiri, x195..199 kanan).
    private static final int CAP_Y = 167, CAP_H = 21;
    private static final int[] CAPL_E = {0x6C527D, 0x4A295C, 0x320D45, 0x27003A, 0x27003A, 0x27003A};
    private static final int[] CAPL_O = {0x705283, 0x4E2964, 0x370D50, 0x2C0046, 0x2C0046, 0x2C0046};
    private static final int[] CAPR_E = {0x2B0040, 0x2B0040, 0x360D4A, 0x4E2962, 0x705283};
    private static final int[] CAPR_O = {0x31004D, 0x31004D, 0x3B0D56, 0x53296C, 0x74528A};
    private static Image capL, capR;
    private static boolean capTried;

    private static Image capImg(int[] ev, int[] od) {
        int w = ev.length;
        int[] px = new int[w * CAP_H];
        for (int r = 0; r < CAP_H; r++) {
            int[] c = ((CAP_Y + r) & 1) == 0 ? ev : od;
            for (int i = 0; i < w; i++) px[r * w + i] = c[i];
        }
        return Image.createRGBImage(px, w, CAP_H, false);
    }

    private static void caps(Graphics g) {
        if (!capTried) {
            capTried = true;
            try {
                capL = capImg(CAPL_E, CAPL_O);
                capR = capImg(CAPR_E, CAPR_O);
            } catch (Throwable t) {
                capL = null;
                capR = null;
            }
        }
        if (capL == null || capR == null) return;
        g.setClip(0, 0, 240, 320);
        g.drawImage(capL, 40, CAP_Y, 20);
        g.drawImage(capR, 195, CAP_Y, 20);
    }

    private static void load() {
        if (resTried) return;
        resTried = true;
        try {
            Image b = Image.createImage("/rmbg.png"), h = Image.createImage("/rmhl.png");
            IHL = h;
            IBG = b;
        } catch (Throwable t) {
            IBG = null;
            IHL = null;
        }
    }

    /** Menimpa isi panel SELECT MAP bawaan (daftar peta) dengan latar aslinya (tembus ke peta dunia) lalu menggambar sorotan.
     *  Bentuk yang ditimpa: persegi x56..184,y100..220 + pita x46..194,y108..213 + panah y216..222; bingkai tak disentuh. */
    private static void panel(Graphics g, int hy, int tw) {
        int HW = Math.max(tw, 0) + PAD;
        load();
        Image bg = IBG, hl = IHL;
        if (bg != null && hl != null) {
            g.setClip(56, 100, 129, 121);
            g.drawImage(bg, 46, 100, 20);
            g.setClip(46, 108, 149, 106);
            g.drawImage(bg, 46, 100, 20);
            g.setClip(108, 216, 9, 7);
            g.drawImage(bg, 46, 100, 20);
            if (tw <= 0) {            // tanpa sorotan (layar RECORD)
                g.setClip(0, 0, 240, 320);
                return;
            }
            int top = hy, x = 120 - HW / 2, mid = HW - 26;
            g.setClip(x, top, 13, HH);
            g.drawImage(hl, x, top, 20);
            for (int i = 0; i < mid; i++) {
                g.setClip(x + 13 + i, top, 1, HH);
                g.drawImage(hl, x + i, top, 20);
            }
            g.setClip(x + HW - 13, top, 13, HH);
            g.drawImage(hl, x + HW - 27, top, 20);
            g.setClip(0, 0, 240, 320);
            return;
        }
        // cadangan bila res/ hilang: warna solid garis-pindai
        g.setClip(0, 0, 240, 320);
        for (int y = 100; y <= 222; y++) {
            g.setColor((y & 1) == 0 ? 0x2D0043 : 0x35004F);
            if (y >= 216) g.fillRect(108, y, 9, 1);
            else if (y >= 108 && y <= 213) g.fillRect(46, y, 149, 1);
            else if (y <= 220) g.fillRect(56, y, 129, 1);
        }
        g.setColor(EDGE);
        g.fillRect(78, 121, 92, 3);
        if (tw > 0) hilite(g, 120 - HW / 2, hy, HW, HH);
    }

    /** Sorotan bersiku (sudut dipotong) untuk item yang dipilih. */
    private static void hilite(Graphics g, int x, int y, int bw, int bh) {
        g.setColor(LINE);
        g.fillRect(x, y, bw, bh);
        g.setColor(HI);
        g.fillRect(x + 2, y, bw - 4, 1);
        g.fillRect(x + 2, y + bh - 1, bw - 4, 1);
        g.fillRect(x, y + 2, 1, bh - 4);
        g.fillRect(x + bw - 1, y + 2, 1, bh - 4);
        g.fillRect(x + 1, y + 1, 1, 1);
        g.fillRect(x + bw - 2, y + 1, 1, 1);
        g.fillRect(x + 1, y + bh - 2, 1, 1);
        g.fillRect(x + bw - 2, y + bh - 2, 1, 1);
    }

    private static void bar(Graphics g, int w, int h, int x, int y, int bw) {
        g.setClip(0, 0, w, h);
        g.setColor(LINE);
        g.fillRect(x, y, bw, RH - 1);
        g.setColor(HI);
        g.drawRect(x, y, bw - 1, RH - 2);
    }

    /** Font game; sama dengan sfx.txt (private). align: 0 kiri, 1 tengah, 2 kanan. */
    private static void txt(a m, Graphics g, int x, int y, int align, String s) {
        int dx = 15 + m.A.eP, dy = 10 + m.A.eQ;
        g.translate(-dx, -dy);
        m.z.a(x, y, align, s, -1);
        m.z.a(g);
        g.translate(dx, dy);
    }
}
