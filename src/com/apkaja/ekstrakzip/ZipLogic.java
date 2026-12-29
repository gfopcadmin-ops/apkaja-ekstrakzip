package com.apkaja.ekstrakzip;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/** Operasi ZIP murni Java (dipakai Ekstrak ZIP dan bisa diuji di desktop). */
public class ZipLogic {

    public static class EntryInfo {
        public String name;
        public long size;
        public long compressed;
        public boolean dir;
        public int ratio() {
            if (dir || size <= 0) return 0;
            int r = (int) Math.round((1.0 - (double) compressed / (double) size) * 100.0);
            if (r < 0) r = 0;
            return r;
        }
    }

    public static class Result {
        public int files = 0;
        public int dirs = 0;
        public int failed = 0;
        public long bytes = 0;
        public final List<String> errors = new ArrayList<String>();
    }

    public interface Listener {
        void onProgress(int done, int total, String name);
        boolean cancelled();
    }

    public interface Sink {
        void dir(String path) throws IOException;
        OutputStream open(String path, long size) throws IOException;
    }

    public static String sanitize(String name) {
        if (name == null) return "";
        String n = name.replace('\\', '/');
        if (n.length() > 1 && n.charAt(1) == ':') n = n.substring(2);
        String[] parts = n.split("/");
        StringBuilder sb = new StringBuilder();
        for (String part : parts) {
            if (part.length() == 0 || part.equals(".") || part.equals("..")) continue;
            if (sb.length() > 0) sb.append('/');
            sb.append(part);
        }
        return sb.toString();
    }

    public static String human(long bytes) {
        Locale id = new Locale("id", "ID");
        if (bytes < 1024) return bytes + " B";
        double kb = bytes / 1024.0;
        if (kb < 1024) return String.format(id, "%.1f KB", kb);
        double mb = kb / 1024.0;
        if (mb < 1024) return String.format(id, "%.1f MB", mb);
        return String.format(id, "%.2f GB", mb / 1024.0);
    }

    public static String uniqueName(Set<String> used, String name) {
        if (!used.contains(name)) { used.add(name); return name; }
        int dot = name.lastIndexOf('.');
        String base = dot > 0 ? name.substring(0, dot) : name;
        String ext = dot > 0 ? name.substring(dot) : "";
        for (int i = 1; i < 100000; i++) {
            String cand = base + " (" + i + ")" + ext;
            if (!used.contains(cand)) { used.add(cand); return cand; }
        }
        String cand = base + "_" + System.nanoTime() + ext;
        used.add(cand);
        return cand;
    }

    public static List<EntryInfo> list(File zip) throws IOException {
        List<EntryInfo> out = new ArrayList<EntryInfo>();
        ZipFile zf = new ZipFile(zip);
        try {
            Enumeration<? extends ZipEntry> en = zf.entries();
            while (en.hasMoreElements()) {
                ZipEntry e = en.nextElement();
                EntryInfo info = new EntryInfo();
                info.name = e.getName();
                info.dir = e.isDirectory();
                info.size = Math.max(0, e.getSize());
                info.compressed = Math.max(0, e.getCompressedSize());
                out.add(info);
            }
        } finally {
            zf.close();
        }
        return out;
    }

    public static Result extractAll(File zip, Sink sink, Listener l) throws IOException {
        Result res = new Result();
        ZipFile zf = new ZipFile(zip);
        try {
            List<ZipEntry> entries = new ArrayList<ZipEntry>();
            Enumeration<? extends ZipEntry> en = zf.entries();
            while (en.hasMoreElements()) entries.add(en.nextElement());
            int total = entries.size();
            byte[] buf = new byte[32768];
            for (int i = 0; i < total; i++) {
                if (l != null) {
                    if (l.cancelled()) break;
                    l.onProgress(i, total, entries.get(i).getName());
                }
                ZipEntry e = entries.get(i);
                String path = sanitize(e.getName());
                if (path.length() == 0) continue;
                try {
                    if (e.isDirectory()) {
                        sink.dir(path);
                        res.dirs++;
                        continue;
                    }
                    int slash = path.lastIndexOf('/');
                    if (slash > 0) sink.dir(path.substring(0, slash));
                    InputStream in = new BufferedInputStream(zf.getInputStream(e), 32768);
                    OutputStream os = null;
                    try {
                        os = new BufferedOutputStream(sink.open(path, Math.max(0, e.getSize())), 32768);
                        int n;
                        while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
                        os.flush();
                    } finally {
                        try { if (os != null) os.close(); } catch (IOException ignore) {}
                        try { in.close(); } catch (IOException ignore) {}
                    }
                    res.files++;
                    res.bytes += Math.max(0, e.getSize());
                } catch (IOException ex) {
                    res.failed++;
                    if (res.errors.size() < 8) res.errors.add(path + ": " + ex.getMessage());
                }
            }
            if (l != null) l.onProgress(total, total, "");
        } finally {
            zf.close();
        }
        return res;
    }

    /** Tulis beberapa file ke OutputStream sebagai ZIP. names = nama entri di dalam arsip. */
    public static void compress(List<File> files, List<String> names, OutputStream out, Listener l) throws IOException {
        ZipOutputStream zos = new ZipOutputStream(new BufferedOutputStream(out, 32768));
        byte[] buf = new byte[32768];
        int total = files.size();
        try {
            for (int i = 0; i < total; i++) {
                if (l != null) {
                    if (l.cancelled()) break;
                    l.onProgress(i, total, names.get(i));
                }
                File f = files.get(i);
                ZipEntry e = new ZipEntry(names.get(i));
                if (f.isDirectory()) {
                    e.setMethod(ZipEntry.STORED);
                    e.setSize(0); e.setCompressedSize(0); e.setCrc(0);
                    zos.putNextEntry(e);
                    zos.closeEntry();
                    continue;
                }
                e.setTime(f.lastModified());
                zos.putNextEntry(e);
                InputStream in = new BufferedInputStream(new FileInputStream(f), 32768);
                try {
                    int n;
                    while ((n = in.read(buf)) > 0) zos.write(buf, 0, n);
                } finally {
                    in.close();
                }
                zos.closeEntry();
            }
            zos.finish();
        } finally {
            zos.flush();
        }
    }

    /** Kompres daftar file ke File tujuan (untuk pengujian desktop). */
    public static void compressToFile(List<File> files, List<String> names, File dest) throws IOException {
        FileOutputStream fos = new FileOutputStream(dest);
        try {
            compress(files, names, fos, null);
        } finally {
            fos.close();
        }
    }
}