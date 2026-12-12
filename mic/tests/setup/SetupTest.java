package com.dishii.soh;

import android.content.res.AssetManager;
import java.io.*;
import java.nio.file.*;

public class SetupTest {
    public static void main(String[] args) throws IOException {
        File bundled = new File("Android/app/src/main/assets");
        AssetManager assets = new AssetManager(bundled);
        Path shared = Paths.get(args[0]);
        Files.writeString(shared.resolve("SOH-Microfone"), "blocked");
        Files.writeString(shared.resolve("SOH"), "original");
        Path root = shared.resolve("Android/data/com.dishii.soh.microfone/files");
        Path otr = root.resolve("soh.otr");
        Path expected = bundled.toPath().resolve("soh.otr");
        AssetCopyUtil.prepare(assets, root.toFile(), true);
        assert Files.mismatch(otr, expected) == -1;
        assert Files.isDirectory(root.resolve("assets/extractor"));
        String[] preserved = {"oot.otr", "oot-mq.otr", "mods/test", "shipofharkinian.json"};
        for (String file : preserved) Files.writeString(root.resolve(file), "keep");
        Files.write(otr, new byte[]{1, 2, 3});
        AssetCopyUtil.prepare(assets, root.toFile(), false);
        assert Files.mismatch(otr, expected) == -1;
        Files.delete(otr);
        Files.writeString(root.resolve("soh.otr.installing"), "partial");
        AssetCopyUtil.prepare(assets, root.toFile(), true);
        assert Files.mismatch(otr, expected) == -1;
        for (String file : preserved) assert Files.readString(root.resolve(file)).equals("keep");
        assert Files.readString(shared.resolve("SOH")).equals("original");
        assert Files.readString(shared.resolve("SOH-Microfone")).equals("blocked");
        try {
            AssetCopyUtil.prepare(assets, otr.toFile(), true);
            throw new AssertionError("Invalid destination accepted");
        } catch (IOException expectedFailure) {}
    }
}
