"""Check the packaged release, including libultraship's compiled paths."""
import subprocess
import sys
import zipfile

apk, aapt = sys.argv[1:]
info = subprocess.check_output([aapt, "dump", "badging", apk], text=True)
assert "package: name='com.dishii.soh.microfone'" in info
assert "android.permission.RECORD_AUDIO" in info
assert "launchable-activity: name='com.dishii.soh.MainActivity'" in info
with zipfile.ZipFile(apk) as archive:
    libs = [name for name in archive.namelist() if name.startswith("lib/") and name.endswith(".so")]
    assert {name.split("/")[1] for name in libs} == {"arm64-v8a"}
    native = b"".join(archive.read(name) for name in libs)
    assert b"/storage/emulated/0/SOH-Microfone" in native
    assert b"/storage/emulated/0/SOH\0" not in native
    for method in (b"listening", b"samples"):
        assert b"Java_com_dishii_soh_OcarinaMic_" + method in native
