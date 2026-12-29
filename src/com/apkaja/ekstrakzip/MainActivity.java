package com.apkaja.ekstrakzip;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.DocumentsContract;
import android.provider.OpenableColumns;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipFile;

/**
 * Ekstrak ZIP - APK Aja (com.apkaja.ekstrakzip)
 * Lihat isi ZIP, ekstrak ke folder pilihan (SAF, tanpa izin), kompres beberapa file jadi ZIP.
 * Tanpa iklan, tanpa izin, tanpa internet.
 */
public class MainActivity extends Activity {

    private static final int BG = 0xFF071A1E;
    private static final int CARD = 0xFF0F2A30;
    private static final int ACCENT = 0xFF2EC4B6;
    private static final int GOLD = 0xFFF5CD69;
    private static final int TEXT = 0xFFF2FAF6;
    private static final int MUTED = 0xFF8FB0B0;
    private static final int DARK = 0xFF04231F;
    private static final int ROW_BG = 0xFF0B2227;

    private static final int REQ_ZIP = 1001;
    private static final int REQ_DIR = 1002;
    private static final int REQ_FILES = 1003;
    private static final int REQ_SAVE = 1004;

    private File cacheDir;
    private File cacheZip;
    private String zipName = "";
    private long zipBytes = 0;
    private List<ZipLogic.EntryInfo> entries = null;
    private boolean busy = false;
    private int extractTotal = 0;

    private TextView tvZipInfo, tvZipList, btnPickZip, btnExtract, tvExtractStatus;
    private TextView tvCompInfo, btnPickFiles, btnSaveZip, tvCompStatus;
    private final List<File> compFiles = new ArrayList<File>();
    private final List<String> compNames = new ArrayList<String>();

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private GradientDrawable round(int fill, int stroke, float r) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setColor(fill);
        g.setCornerRadius(dp(r));
        if (stroke != 0) g.setStroke(dp(1.2f), stroke);
        return g;
    }

    private TextView label(String s, int color, float size, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextColor(color);
        t.setTextSize(size);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private TextView button(String s, int bg, int fg) {
        TextView b = label(s, fg, 16, true);
        b.setGravity(Gravity.CENTER);
        b.setBackground(round(bg, 0, 14));
        b.setPadding(dp(8), dp(13), dp(8), dp(13));
        return b;
    }

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(round(CARD, 0, 22));
        c.setPadding(dp(16), dp(16), dp(16), dp(16));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(14);
        c.setLayoutParams(lp);
        return c;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        cacheDir = new File(getCacheDir(), "zipkerja");
        if (!cacheDir.exists()) cacheDir.mkdirs();
        cacheZip = new File(cacheDir, "sumber.zip");

        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(BG);
        sv.setFillViewport(true);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(26), dp(16), dp(24));
        sv.addView(root);

        root.addView(label("Ekstrak ZIP", GOLD, 23, true));
        root.addView(label("Lihat isi, ekstrak, dan kompres ZIP \u2022 tanpa izin penyimpanan", MUTED, 12, false));

        // ---- Kartu 1: buka ZIP ----
        LinearLayout c1 = card();
        root.addView(c1);
        c1.addView(label("1. Buka file ZIP", GOLD, 15, true));
        btnPickZip = button("Pilih File ZIP", ACCENT, DARK);
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp1.topMargin = dp(10);
        c1.addView(btnPickZip, lp1);
        btnPickZip.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { pilihZip(); }
        });
        tvZipInfo = label("Belum ada file ZIP dipilih.", MUTED, 13, false);
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp2.topMargin = dp(10);
        c1.addView(tvZipInfo, lp2);
        btnExtract = button("Ekstrak Semua ke Folder\u2026", GOLD, DARK);
        btnExtract.setBackground(round(GOLD, 0, 14));
        btnExtract.setVisibility(View.GONE);
        LinearLayout.LayoutParams lp3 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp3.topMargin = dp(10);
        c1.addView(btnExtract, lp3);
        btnExtract.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { pilihFolderTujuan(); }
        });
        tvExtractStatus = label("", TEXT, 12.5f, false);
        tvExtractStatus.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams lp4 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp4.topMargin = dp(8);
        c1.addView(tvExtractStatus, lp4);

        // ---- Kartu 2: daftar isi ----
        LinearLayout c2 = card();
        root.addView(c2);
        c2.addView(label("Isi arsip", GOLD, 15, true));
        tvZipList = label("Pilih file ZIP untuk melihat daftar isinya (maksimal 250 baris ditampilkan).", MUTED, 11.5f, false);
        tvZipList.setTypeface(Typeface.MONOSPACE);
        tvZipList.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams lp5 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp5.topMargin = dp(8);
        c2.addView(tvZipList, lp5);

        // ---- Kartu 3: kompres ----
        LinearLayout c3 = card();
        root.addView(c3);
        c3.addView(label("2. Kompres file jadi ZIP", GOLD, 15, true));
        btnPickFiles = button("Pilih File yang Mau Dikompres", 0xFF3D5AFE, 0xFFFFFFFF);
        LinearLayout.LayoutParams lp6 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp6.topMargin = dp(10);
        c3.addView(btnPickFiles, lp6);
        btnPickFiles.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { pilihFileKompres(); }
        });
        tvCompInfo = label("Belum ada file dipilih.", MUTED, 13, false);
        tvCompInfo.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams lp7 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp7.topMargin = dp(10);
        c3.addView(tvCompInfo, lp7);
        btnSaveZip = button("Simpan sebagai ZIP\u2026", ACCENT, DARK);
        btnSaveZip.setVisibility(View.GONE);
        LinearLayout.LayoutParams lp8 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp8.topMargin = dp(10);
        c3.addView(btnSaveZip, lp8);
        btnSaveZip.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { simpanZip(); }
        });
        tvCompStatus = label("", TEXT, 12.5f, false);
        tvCompStatus.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams lp9 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp9.topMargin = dp(8);
        c3.addView(tvCompStatus, lp9);

        // ---- Catatan ----
        LinearLayout c4 = card();
        root.addView(c4);
        c4.addView(label("Catatan & izin", TEXT, 14, true));
        TextView n = label("\u2022 Aplikasi memakai pemilih file bawaan Android (SAF): kamu yang memilih file sumber dan folder tujuan, jadi tidak ada izin penyimpanan yang diminta.\n"
                + "\u2022 Nama entri dinormalisasi \u2014 tanda \u201c..\u201d dibuang supaya isi ZIP tidak bisa menulis ke luar folder tujuan.\n"
                + "\u2022 Tidak mendukung RAR, 7z, TAR, atau ZIP yang dilindungi kata sandi. File rusak/terenkripsi akan dilewati dan dihitung gagal.\n"
                + "\u2022 Semua proses berjalan lokal di HP; tidak ada data yang dikirim ke internet.", MUTED, 12.5f, false);
        n.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams lp10 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp10.topMargin = dp(6);
        c4.addView(n, lp10);

        TextView footer = label("APK Aja \u2022 apkaja.com \u2022 v1.0.0", 0xFF4F7A74, 11, false);
        footer.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams lp11 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp11.topMargin = dp(18);
        root.addView(footer, lp11);

        setContentView(sv);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        deleteTree(cacheDir);
    }

    private void deleteTree(File f) {
        if (f == null || !f.exists()) return;
        if (f.isDirectory()) {
            File[] kids = f.listFiles();
            if (kids != null) for (File k : kids) deleteTree(k);
        }
        f.delete();
    }

    // ==================== pilih & baca ZIP ====================

    private void pilihZip() {
        if (busy) { toast("Tunggu proses lain selesai"); return; }
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"application/zip", "application/x-zip-compressed", "application/octet-stream"});
        try {
            startActivityForResult(i, REQ_ZIP);
        } catch (Exception e) {
            i.removeExtra(Intent.EXTRA_MIME_TYPES);
            startActivityForResult(i, REQ_ZIP);
        }
    }

    private void pilihFolderTujuan() {
        if (busy || entries == null) return;
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        startActivityForResult(i, REQ_DIR);
    }

    private void pilihFileKompres() {
        if (busy) { toast("Tunggu proses lain selesai"); return; }
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        startActivityForResult(i, REQ_FILES);
    }

    private void simpanZip() {
        if (busy || compFiles.isEmpty()) return;
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/zip");
        i.putExtra(Intent.EXTRA_TITLE, "arsip_" + new java.text.SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(new java.util.Date()) + ".zip");
        startActivityForResult(i, REQ_SAVE);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK || data == null) return;
        if (req == REQ_ZIP) {
            Uri uri = data.getData();
            if (uri != null) muatZip(uri);
        } else if (req == REQ_DIR) {
            Uri tree = data.getData();
            if (tree != null) mulaiEkstrak(tree);
        } else if (req == REQ_FILES) {
            List<Uri> uris = new ArrayList<Uri>();
            if (data.getClipData() != null) {
                for (int i = 0; i < data.getClipData().getItemCount(); i++) uris.add(data.getClipData().getItemAt(i).getUri());
            } else if (data.getData() != null) {
                uris.add(data.getData());
            }
            if (!uris.isEmpty()) muatFileKompres(uris);
        } else if (req == REQ_SAVE) {
            Uri out = data.getData();
            if (out != null) mulaiKompres(out);
        }
    }

    private String displayName(Uri uri) {
        String name = uri.getLastPathSegment();
        ContentResolver cr = getContentResolver();
        Cursor c = null;
        try {
            c = cr.query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null);
            if (c != null && c.moveToFirst()) {
                String s = c.getString(0);
                if (s != null && s.length() > 0) name = s;
            }
        } catch (Exception ignore) {
        } finally {
            if (c != null) c.close();
        }
        if (name == null) name = "file";
        int slash = name.lastIndexOf('/');
        if (slash >= 0) name = name.substring(slash + 1);
        return name;
    }

    private void muatZip(final Uri uri) {
        busy = true;
        btnPickZip.setEnabled(false);
        btnExtract.setVisibility(View.GONE);
        tvZipInfo.setText("Membaca file ZIP\u2026");
        tvExtractStatus.setText("");
        entries = null;
        new Thread(new Runnable() {
            public void run() {
                String err = null;
                List<ZipLogic.EntryInfo> list = null;
                long bytes = 0;
                final String nm = displayName(uri);
                try {
                    deleteTree(cacheZip);
                    InputStream in = getContentResolver().openInputStream(uri);
                    if (in == null) throw new IOException("Tidak bisa membuka file");
                    java.io.FileOutputStream fos = new java.io.FileOutputStream(cacheZip);
                    byte[] buf = new byte[65536];
                    int n;
                    bytes = 0;
                    while ((n = in.read(buf)) > 0) { fos.write(buf, 0, n); bytes += n; }
                    fos.close(); in.close();
                    list = ZipLogic.list(cacheZip);
                } catch (Exception e) {
                    err = e instanceof java.util.zip.ZipException ? "Bukan file ZIP yang valid (atau ZIP terenkripsi/terpotong)." : ("Gagal membaca: " + e.getMessage());
                }
                final String ferr = err;
                final List<ZipLogic.EntryInfo> flist = list;
                final long fbytes = bytes;
                runOnUiThread(new Runnable() {
                    public void run() {
                        busy = false;
                        btnPickZip.setEnabled(true);
                        if (ferr != null || flist == null) {
                            zipName = ""; zipBytes = 0; entries = null;
                            tvZipInfo.setText(ferr);
                            tvZipList.setText("Tidak ada daftar isi.");
                            return;
                        }
                        zipName = nm;
                        zipBytes = fbytes;
                        entries = flist;
                        tampilDaftar();
                        btnExtract.setVisibility(View.VISIBLE);
                    }
                });
            }
        }).start();
    }

    private void tampilDaftar() {
        int nFiles = 0, nDirs = 0;
        long total = 0, comp = 0;
        for (ZipLogic.EntryInfo e : entries) {
            if (e.dir) nDirs++; else { nFiles++; total += e.size; comp += e.compressed; }
        }
        int ratio = total > 0 ? (int) Math.round((1.0 - (double) comp / (double) total) * 100.0) : 0;
        if (ratio < 0) ratio = 0;
        tvZipInfo.setText(zipName + "  \u2022  " + ZipLogic.human(zipBytes) + "\n"
                + nFiles + " file, " + nDirs + " folder  \u2022  isi asli " + ZipLogic.human(total)
                + "  \u2022  terkompresi " + ZipLogic.human(comp) + " (hemat " + ratio + "%)");
        StringBuilder sb = new StringBuilder();
        sb.append(String.format(Locale.US, "%-40s %11s %6s\n", "NAMA", "UKURAN", "RASIO"));
        int shown = 0;
        for (ZipLogic.EntryInfo e : entries) {
            if (shown >= 250) break;
            String nm = e.name;
            if (e.dir) {
                sb.append(trunc(nm, 40)).append("\n");
            } else {
                sb.append(String.format(Locale.US, "%-40s %11s %5d%%\n", trunc(nm, 40), ZipLogic.human(e.size), e.ratio()));
            }
            shown++;
        }
        if (entries.size() > shown) sb.append("\u2026 dan ").append(entries.size() - shown).append(" entri lain (tidak ditampilkan).\n");
        tvZipList.setText(sb.toString());
    }

    private static String trunc(String s, int max) {
        if (s == null) return "";
        if (s.length() <= max) return s;
        return "\u2026" + s.substring(s.length() - (max - 1));
    }

    // ==================== ekstrak (SAF tree) ====================

    /** Menulis ke folder yang dipilih pengguna lewat DocumentsContract (tanpa izin). */
    private class TreeSink implements ZipLogic.Sink {
        final Uri treeUri;
        final ContentResolver cr;
        final Map<String, String> dirIds = new HashMap<String, String>();

        TreeSink(Uri treeUri) {
            this.treeUri = treeUri;
            this.cr = getContentResolver();
            dirIds.put("", DocumentsContract.getTreeDocumentId(treeUri));
        }

        String findChild(String parentId, String name) {
            Cursor c = null;
            try {
                Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId);
                c = cr.query(children, new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME}, null, null, null);
                if (c != null) {
                    while (c.moveToNext()) {
                        if (name.equals(c.getString(1))) return c.getString(0);
                    }
                }
            } catch (Exception ignore) {
            } finally {
                if (c != null) c.close();
            }
            return null;
        }

        String ensureDir(String path) throws IOException {
            String have = dirIds.get(path);
            if (have != null) return have;
            int slash = path.lastIndexOf('/');
            String parent = slash > 0 ? path.substring(0, slash) : "";
            String leaf = slash > 0 ? path.substring(slash + 1) : path;
            String pid = ensureDir(parent);
            String id = findChild(pid, leaf);
            if (id == null) {
                Uri pu = DocumentsContract.buildDocumentUriUsingTree(treeUri, pid);
                Uri created = DocumentsContract.createDocument(cr, pu, DocumentsContract.Document.MIME_TYPE_DIR, leaf);
                if (created == null) throw new IOException("Tidak bisa membuat folder " + path);
                id = DocumentsContract.getDocumentId(created);
            }
            dirIds.put(path, id);
            return id;
        }

        public void dir(String path) throws IOException {
            ensureDir(path);
        }

        public OutputStream open(String path, long size) throws IOException {
            int slash = path.lastIndexOf('/');
            String parent = slash > 0 ? path.substring(0, slash) : "";
            String leaf = slash > 0 ? path.substring(slash + 1) : path;
            String pid = ensureDir(parent);
            String id = findChild(pid, leaf);
            Uri doc;
            if (id != null) {
                doc = DocumentsContract.buildDocumentUriUsingTree(treeUri, id);
            } else {
                Uri pu = DocumentsContract.buildDocumentUriUsingTree(treeUri, pid);
                doc = DocumentsContract.createDocument(cr, pu, "application/octet-stream", leaf);
                if (doc == null) throw new IOException("Tidak bisa membuat file " + leaf);
            }
            OutputStream os = cr.openOutputStream(doc, "wt");
            if (os == null) throw new IOException("Tidak bisa menulis " + leaf);
            return os;
        }
    }

    private void mulaiEkstrak(final Uri tree) {
        if (busy || entries == null) return;
        busy = true;
        btnExtract.setEnabled(false);
        btnPickZip.setEnabled(false);
        btnPickFiles.setEnabled(false);
        extractTotal = 0;
        tvExtractStatus.setText("Mengekstrak\u20260/0");
        new Thread(new Runnable() {
            public void run() {
                String err = null;
                ZipLogic.Result r = null;
                try {
                    TreeSink sink = new TreeSink(tree);
                    r = ZipLogic.extractAll(cacheZip, sink, new ZipLogic.Listener() {
                        public void onProgress(final int done, final int total, final String name) {
                            if (done == 0 || done == total || total != extractTotal) {
                                extractTotal = total;
                                runOnUiThread(new Runnable() {
                                    public void run() {
                                        tvExtractStatus.setText("Mengekstrak\u2026 " + done + "/" + total + (name.length() > 0 ? "  \u2022  " + trunc(name, 34) : ""));
                                    }
                                });
                            }
                        }
                        public boolean cancelled() { return false; }
                    });
                } catch (Exception e) {
                    err = e.getMessage() == null ? e.toString() : e.getMessage();
                }
                final String ferr = err;
                final ZipLogic.Result fr = r;
                runOnUiThread(new Runnable() {
                    public void run() {
                        busy = false;
                        btnExtract.setEnabled(true);
                        btnPickZip.setEnabled(true);
                        btnPickFiles.setEnabled(true);
                        if (ferr != null || fr == null) {
                            tvExtractStatus.setText("Gagal mengekstrak: " + ferr);
                            return;
                        }
                        StringBuilder sb = new StringBuilder();
                        sb.append("Selesai: ").append(fr.files).append(" file (").append(ZipLogic.human(fr.bytes)).append(") diekstrak");
                        if (fr.dirs > 0) sb.append(", ").append(fr.dirs).append(" folder dibuat");
                        sb.append(".");
                        if (fr.failed > 0) {
                            sb.append("\n").append(fr.failed).append(" entri gagal:");
                            for (String e : fr.errors) sb.append("\n\u2022 ").append(e);
                        }
                        tvExtractStatus.setText(sb.toString());
                    }
                });
            }
        }).start();
    }

    // ==================== kompres ====================

    private void muatFileKompres(final List<Uri> uris) {
        busy = true;
        btnPickFiles.setEnabled(false);
        btnSaveZip.setVisibility(View.GONE);
        tvCompInfo.setText("Menyiapkan " + uris.size() + " file\u2026");
        tvCompStatus.setText("");
        new Thread(new Runnable() {
            public void run() {
                final List<File> files = new ArrayList<File>();
                final List<String> names = new ArrayList<String>();
                final Set<String> used = new HashSet<String>();
                String err = null;
                long totalBytes = 0;
                try {
                    File dir = new File(cacheDir, "kompres");
                    deleteTree(dir);
                    dir.mkdirs();
                    int i = 0;
                    for (Uri u : uris) {
                        String nm = ZipLogic.uniqueName(used, ZipLogic.sanitize(displayName(u)));
                        File f = new File(dir, "c" + (i++));
                        InputStream in = getContentResolver().openInputStream(u);
                        if (in == null) throw new IOException("Tidak bisa membuka " + nm);
                        java.io.FileOutputStream fos = new java.io.FileOutputStream(f);
                        byte[] buf = new byte[65536];
                        int n;
                        while ((n = in.read(buf)) > 0) fos.write(buf, 0, n);
                        fos.close(); in.close();
                        files.add(f);
                        names.add(nm);
                        totalBytes += f.length();
                    }
                } catch (Exception e) {
                    err = e.getMessage() == null ? e.toString() : e.getMessage();
                }
                final String ferr = err;
                final long ftotal = totalBytes;
                runOnUiThread(new Runnable() {
                    public void run() {
                        busy = false;
                        btnPickFiles.setEnabled(true);
                        if (ferr != null) {
                            tvCompInfo.setText("Gagal menyiapkan file: " + ferr);
                            return;
                        }
                        compFiles.clear(); compFiles.addAll(files);
                        compNames.clear(); compNames.addAll(names);
                        StringBuilder sb = new StringBuilder();
                        sb.append(files.size()).append(" file dipilih \u2022 total ").append(ZipLogic.human(ftotal)).append("\n");
                        for (int i = 0; i < names.size() && i < 12; i++) {
                            sb.append("\u2022 ").append(names.get(i)).append("  (").append(ZipLogic.human(files.get(i).length())).append(")\n");
                        }
                        if (names.size() > 12) sb.append("\u2026 dan ").append(names.size() - 12).append(" file lain\n");
                        tvCompInfo.setText(sb.toString());
                        btnSaveZip.setVisibility(View.VISIBLE);
                    }
                });
            }
        }).start();
    }

    private void mulaiKompres(final Uri outUri) {
        if (busy || compFiles.isEmpty()) return;
        busy = true;
        btnSaveZip.setEnabled(false);
        btnPickFiles.setEnabled(false);
        tvCompStatus.setText("Mengompres\u2026");
        final long srcTotal = totalCompBytes();
        new Thread(new Runnable() {
            public void run() {
                String err = null;
                long outBytes = -1;
                try {
                    OutputStream os = getContentResolver().openOutputStream(outUri, "wt");
                    if (os == null) throw new IOException("Tidak bisa membuka tujuan");
                    try {
                        ZipLogic.compress(new ArrayList<File>(compFiles), new ArrayList<String>(compNames), os, new ZipLogic.Listener() {
                            public void onProgress(final int done, final int total, final String name) {
                                runOnUiThread(new Runnable() {
                                    public void run() {
                                        tvCompStatus.setText("Mengompres\u2026 " + done + "/" + total + (name.length() > 0 ? "  \u2022  " + trunc(name, 34) : ""));
                                    }
                                });
                            }
                            public boolean cancelled() { return false; }
                        });
                    } finally {
                        try { os.close(); } catch (IOException ignore) {}
                    }
                    // ukuran hasil
                    Cursor c = null;
                    try {
                        c = getContentResolver().query(outUri, new String[]{OpenableColumns.SIZE}, null, null, null);
                        if (c != null && c.moveToFirst() && !c.isNull(0)) outBytes = c.getLong(0);
                    } catch (Exception ignore) {
                    } finally {
                        if (c != null) c.close();
                    }
                } catch (Exception e) {
                    err = e.getMessage() == null ? e.toString() : e.getMessage();
                }
                final String ferr = err;
                final long fo = outBytes;
                runOnUiThread(new Runnable() {
                    public void run() {
                        busy = false;
                        btnSaveZip.setEnabled(true);
                        btnPickFiles.setEnabled(true);
                        if (ferr != null) {
                            tvCompStatus.setText("Gagal membuat ZIP: " + ferr);
                            return;
                        }
                        StringBuilder sb = new StringBuilder();
                        sb.append("ZIP tersimpan: ").append(compFiles.size()).append(" file, ").append(ZipLogic.human(srcTotal)).append(" \u2192 ");
                        if (fo >= 0) {
                            sb.append(ZipLogic.human(fo)).append(" (");
                            int save = srcTotal > 0 ? (int) Math.round((1.0 - (double) fo / (double) srcTotal) * 100.0) : 0;
                            if (save >= 0) sb.append("hemat ").append(save).append("%");
                            else sb.append("lebih besar ").append(-save).append("%");
                            sb.append(")");
                        } else {
                            sb.append("ukuran akhir tidak dilaporkan penyedia folder");
                        }
                        sb.append(".");
                        tvCompStatus.setText(sb.toString());
                    }
                });
            }
        }).start();
    }

    private long totalCompBytes() {
        long t = 0;
        for (File f : compFiles) t += f.length();
        return t;
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }
}