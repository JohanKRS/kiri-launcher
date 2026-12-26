"""Check the local Android artifacts that CI publishes or prepares for Play."""
from pathlib import Path
from zipfile import ZipFile


OUTPUT = Path(__file__).resolve().parent.parent / "app" / "build" / "outputs"
PLAY_EXCLUSIONS = (
    "MANAGE_EXTERNAL_STORAGE",
    "QUERY_ALL_PACKAGES",
    "READ_MEDIA_IMAGES",
    "READ_MEDIA_VISUAL_USER_SELECTED",
)


def check(package):
    bundle = package.suffix == ".aab"
    with ZipFile(package) as archive:
        path = "base/manifest/AndroidManifest.xml" if bundle else "AndroidManifest.xml"
        manifest = archive.read(path).replace(b"\0", b"")
        if b"io.github.johankrs.kiri" not in manifest:
            raise ValueError(f"{package.name} has no recognizable Kiri manifest")
        if (b"profileable" in manifest) != (package.name == "app-optimized.apk"):
            raise ValueError(f"Only the optimized test build should be profileable via shell: {package.name}")
        if bundle:
            for permission in PLAY_EXCLUSIONS:
                if permission.encode("ascii") in manifest:
                    raise ValueError(f"{package.name} declares {permission}")
        dex_files = [name for name in archive.namelist() if name.endswith(".dex")]
        if not dex_files:
            raise ValueError(f"{package.name} contains no executable classes")
        for dex in dex_files:
            code = archive.read(dex)
            for excluded in (b"kiri/personal", b"kiri/benchmark"):
                if excluded in code:
                    raise ValueError(f"{package.name} contains a reference to {excluded!r}")
        if package.name != "app-debug.apk":
            root = "BUNDLE-METADATA/com.android.tools.build.profiles" if bundle else "assets/dexopt"
            for name, magic in (("baseline.prof", b"pro\x00"), ("baseline.profm", b"prm\x00")):
                data = archive.read(f"{root}/{name}")
                if not data.startswith(magic) or len(data) <= 8:
                    raise ValueError(f"{package.name} has an invalid {name}")
                print(f"{package.name} {name} {len(data)} bytes")
    print(f"Checked {package.name}")


if __name__ == "__main__":
    for target in ("apk/debug/app-debug.apk", "apk/optimized/app-optimized.apk", "bundle/play/app-play.aab"):
        check(OUTPUT / target)
