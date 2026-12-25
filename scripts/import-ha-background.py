#!/usr/bin/env python3
"""Copies the Nida backgrounds from the Home Assistant panel into the TV app, so the TV shows the same pictures:
--img-appbg (the light landscape of the dashboard) for the day, --img-heroramadan (the night scene) for the evening.
    python3 -I scripts/import-ha-background.py [path/to/nida-panel.js]   (run from androidtv/)"""
import base64, re, subprocess, sys
from pathlib import Path

PICTURES = {"--img-appbg": "dashboard_background_day.webp", "--img-heroramadan": "dashboard_background_night.webp"}

panel = Path(sys.argv[1] if len(sys.argv) > 1 else "../../Nida/custom_components/nida/frontend/nida-panel.js")
css = panel.read_text()
for var, name in PICTURES.items():
    match = re.search(re.escape(var) + r':\s*url\("data:image/webp;base64,([A-Za-z0-9+/=]+)"\)', css)
    if not match:
        sys.exit(f"{var} not found in {panel}")
    out = Path("app/src/main/res/drawable-nodpi") / name
    out.write_bytes(base64.b64decode(match.group(1)))
    print(f"Wrote {out} ({out.stat().st_size} bytes)")

# The crescent of the night scene sits where the TV shows the next prayer. Cut it out as its own picture (light on
# transparent, so the app can place it elsewhere) and fill its spot with clean sky from further right.
# The scene comes as a card with a white rounded frame; cut that off (40 px left and right, 30 px at the top), or it
# shows as a light bar wherever the picture fills the screen.
night = Path("app/src/main/res/drawable-nodpi/dashboard_background_night.webp")
moon = Path("app/src/main/res/drawable-nodpi/dashboard_moon.png")
plain = Path("app/src/main/res/drawable-nodpi/dashboard_background_night.jpg")
subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-i", str(night), "-vf",
    "crop=85:90:265:38,format=rgba,geq=r='r(X,Y)':g='g(X,Y)':b='b(X,Y)':"
    "a='clip((0.3*r(X,Y)+0.59*g(X,Y)+0.11*b(X,Y)-28)*2.2,0,255)'", str(moon)], check=True)
subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-i", str(night), "-filter_complex",
    "[0]split[a][b];[b]crop=95:100:370:33,boxblur=1[p];[a][p]overlay=260:33,crop=iw-80:ih-30:40:30:exact=1", "-q:v", "3", str(plain)], check=True)
night.unlink()
print(f"Wrote {moon} and {plain}")
