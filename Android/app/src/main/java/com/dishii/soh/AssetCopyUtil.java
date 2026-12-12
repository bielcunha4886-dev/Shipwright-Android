package com.dishii.soh;

import android.content.res.AssetManager;
import java.io.*;
import java.util.Arrays;

final class AssetCopyUtil {
    static synchronized void prepare(AssetManager assets, File root, boolean refresh) throws IOException {
        ensureDirectory(root);
        ensureDirectory(new File(root, "mods"));
        File otr = new File(root, "soh.otr");
        if (!matches(assets, otr)) {
            copy(assets, "soh.otr", otr);
            if (!matches(assets, otr)) throw new IOException("Falha ao verificar " + otr);
        }
        if (refresh) copyTree(assets, "assets", new File(root, "assets"));
    }

    private static void ensureDirectory(File dir) throws IOException {
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("Falha ao criar " + dir);
    }

    private static boolean matches(AssetManager assets, File file) throws IOException {
        if (!file.isFile() || file.length() == 0) return false;
        try (DataInputStream local = new DataInputStream(new BufferedInputStream(new FileInputStream(file)));
             InputStream bundled = assets.open("soh.otr")) {
            byte[] expected = new byte[32768], actual = new byte[32768];
            int count;
            while ((count = bundled.read(expected)) != -1) {
                local.readFully(actual, 0, count);
                if (!Arrays.equals(expected, actual)) return false;
            }
            return local.read() == -1;
        } catch (EOFException truncated) {
            return false;
        }
    }

    private static void copyTree(AssetManager assets, String path, File dir) throws IOException {
        ensureDirectory(dir);
        String[] entries = assets.list(path);
        if (entries == null || entries.length == 0) throw new IOException("Pasta vazia: " + path);
        for (String name : entries) {
            String child = path + "/" + name;
            File target = new File(dir, name);
            String[] children = assets.list(child);
            if (children == null) throw new IOException(child);
            if (children.length == 0) copy(assets, child, target);
            else copyTree(assets, child, target);
        }
    }

    private static void copy(AssetManager assets, String path, File target) throws IOException {
        File tmp = new File(target.getParentFile(), target.getName() + ".installing");
        try (InputStream in = assets.open(path); OutputStream out = new FileOutputStream(tmp)) {
            byte[] buffer = new byte[32768];
            int n;
            while ((n = in.read(buffer)) != -1) out.write(buffer, 0, n);
        }
        if (!tmp.renameTo(target)) throw new IOException("Falha ao instalar " + target);
    }
}
