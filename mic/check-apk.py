"""Check the packaged release, including libultraship's compiled paths."""
import subprocess
import sys
import zipfile

apk, aapt = sys.argv[1:]
info = subprocess.check_output([aapt, "dump", "badging", apk], text=True)
assert "package: name='com.dishii.soh.microfone'" in info
assert "android.permission.RECORD_AUDIO" in info
assert "launchable-activity: name='com.dishii.soh.MainActivity'" in info
for permission in ("READ_EXTERNAL_STORAGE", "WRITE_EXTERNAL_STORAGE", "MANAGE_EXTERNAL_STORAGE"):
    assert "android.permission." + permission not in info
with zipfile.ZipFile(apk) as archive:
    assert archive.getinfo("assets/soh.otr").file_size > 0
    assert any(name.startswith("assets/assets/extractor/") for name in archive.namelist())
    dex = archive.read("classes.dex")
    assert b"getExternalFilesDir" in dex
    assert b"Lcom/dishii/soh/MicPanel;" in dex
    assert b"Ativar microfone" in dex
    assert b"Landroid/media/AudioRecord;" in dex
    libs = [name for name in archive.namelist() if name.startswith("lib/") and name.endswith(".so")]
    assert {name.split("/")[1] for name in libs} == {"arm64-v8a"}
    native = b"".join(archive.read(name) for name in libs)
    assert b"/storage/emulated/0/SOH" not in native
    assert b"SDL_AndroidGetExternalStoragePath" in archive.read("lib/arm64-v8a/libsoh.so")
    assert b"Java_com_dishii_soh_MainActivity_nativeHandleSelectedFile" in native
    for method in (b"listening", b"samples"):
        assert b"Java_com_dishii_soh_OcarinaMic_" + method in native
