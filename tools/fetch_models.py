"""Restore the exact four 0.3.0 models. Requires Python 3.9+ and no third-party packages."""
import argparse
import hashlib
from pathlib import Path
import shutil
import tempfile
import urllib.request
from zipfile import ZipFile

ASSETS = Path(__file__).resolve().parents[1] / "app/src/main/assets"
REMBG = "https://github.com/danielgatis/rembg/releases/download/v0.0.0/"
MODELS = {
    "mobilenet.onnx": (
        "c0c3f76d93fa3fd6580652a45618618a220fced18babf65774ed169de0432ad5",
        "https://media.githubusercontent.com/media/onnx/models/main/validated/vision/classification/mobilenet/model/mobilenetv2-12.onnx",
    ),
    "u2netp.onnx": (
        "309c8469258dda742793dce0ebea8e6dd393174f89934733ecc8b14c76f4ddd8",
        REMBG + "u2netp.onnx",
    ),
    "yolox_tiny.onnx": (
        "427cc366d34e27ff7a03e2899b5e3671425c262ea2291f88bb942bc1cc70b0f7",
        "https://github.com/Megvii-BaseDetection/YOLOX/releases/download/0.1.1rc0/yolox_tiny.onnx",
    ),
    "u2net.onnx": (
        "8d10d2f3bb75ae3b6d527c77944fc5e7dcd94b29809d47a739a7a728a912b491",
        REMBG + "u2net.onnx",
    ),
}


def digest(path):
    h = hashlib.sha256()
    with path.open("rb") as f:
        for block in iter(lambda: f.read(1024 * 1024), b""):
            h.update(block)
    return h.hexdigest()


def restore(filename, expected, url, args):
    dest = ASSETS / filename
    if dest.exists():
        if digest(dest) == expected:
            return
        raise ValueError("local file differs, move it aside before restoring")
    if args.check:
        raise FileNotFoundError("missing")
    print("Restoring", filename, flush=True)
    with tempfile.TemporaryDirectory(dir=ASSETS, prefix=".model-") as d:
        temp = Path(d) / filename
        with temp.open("wb") as out:
            if args.apk:
                with ZipFile(args.apk) as z, z.open("assets/" + filename) as f:
                    shutil.copyfileobj(f, out)
            else:
                with urllib.request.urlopen(url, timeout=120) as response:
                    shutil.copyfileobj(response, out)
        if digest(temp) != expected:
            raise ValueError("SHA-256 mismatch, rejected")
        temp.replace(dest)


def main():
    p = argparse.ArgumentParser(description=__doc__)
    group = p.add_mutually_exclusive_group()
    group.add_argument("--apk", type=Path, help="extract from WordPlusOne-V2s.apk instead of downloading")
    group.add_argument("--check", action="store_true", help="verify local files without downloading")
    args = p.parse_args()
    errors = []
    for name, (expected, url) in MODELS.items():
        try:
            restore(name, expected, url, args)
            print("OK", name, flush=True)
        except Exception as err:
            errors.append(f"{name}: {err}")
    if errors:
        raise SystemExit("\n".join(errors + ["See DEVELOPMENT.md for the offline APK option."]))


if __name__ == "__main__":
    main()
