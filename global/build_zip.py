import sys
import zipfile
from pathlib import Path

root = Path(__file__).resolve().parent
src = root / "qianmo_global"
out = Path(sys.argv[1]).resolve() if len(sys.argv) > 1 else root / "QianmoGlobal-1.2.zip"
names = ["module.prop", "post-fs-data.sh", "service.sh", "profile.conf", "originals.conf"]

with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as z:
    for name in names:
        z.write(src / name, name)
print(out, out.stat().st_size)
