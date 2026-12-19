"""Screenshots the Arc Energy banner and section headers in banners.html with headless Chrome into branding/banners/.

Run from the repository root after make_icon.py: python branding/source/render_banners.py
"""
import subprocess
import tempfile
from pathlib import Path

from PIL import Image

HERE = Path(__file__).resolve().parent
OUT = HERE.parent / "banners"
CHROME = r"C:\Program Files\Google\Chrome\Application\chrome.exe"
PROFILE = tempfile.mkdtemp(prefix="arcenergy-chrome-")

ASSETS = {
    "banner": (800, 150, 2),
    **{f"h_{k}": (800, 46, 2) for k in ("features", "how", "multiblocks", "compat", "faq", "more")},
}

OUT.mkdir(parents=True, exist_ok=True)
page = (HERE / "banners.html").as_uri()
for name, (w, h, scale) in ASSETS.items():
    target = OUT / f"{name}.png"
    win_h = max(h, 400)
    for attempt in range(2):
        try:
            subprocess.run([
                CHROME, "--headless=new", "--disable-gpu", "--hide-scrollbars", f"--force-device-scale-factor={scale}",
                "--allow-file-access-from-files", f"--user-data-dir={PROFILE}", "--virtual-time-budget=2000",
                f"--window-size={w},{win_h}", f"--screenshot={target}", f"{page}#{name}",
            ], check=True, capture_output=True, timeout=60)
            break
        except subprocess.TimeoutExpired:
            if attempt:
                raise
    if win_h != h:
        with Image.open(target) as im:
            cropped = im.crop((0, 0, w * scale, h * scale))
            cropped.load()
        cropped.save(target, optimize=True)
    print("wrote", target.name)
