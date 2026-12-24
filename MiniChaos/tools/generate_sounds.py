#!/usr/bin/env python3
"""Blade Works için özgün sentez sesler (numpy -> ffmpeg/Vorbis). Proje kökünden çalıştır."""
import subprocess, wave, tempfile, os
from pathlib import Path
import numpy as np
OUT = Path(__file__).resolve().parents[1] / "src/main/resources/assets/mini_chaos/sounds"
SR = 44100
rng = np.random.default_rng(3)


def t(sec):
    return np.arange(int(SR * sec)) / SR


def save(name, x):
    x = x / (np.abs(x).max() + 1e-9) * 0.75
    fade = int(SR * 0.01)
    x[:fade] *= np.linspace(0, 1, fade)
    x[-fade:] *= np.linspace(1, 0, fade)
    with tempfile.NamedTemporaryFile(suffix=".wav", delete=False) as tmp:
        with wave.open(tmp.name, "wb") as w:
            w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR)
            w.writeframes((x * 32767).astype("<i2").tobytes())
    subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-i", tmp.name, "-c:a", "libvorbis", "-q:a", "4",
                    str(OUT / f"{name}.ogg")], check=True)
    os.unlink(tmp.name)


def noise(n, smooth):
    x = rng.standard_normal(n + smooth)
    return np.convolve(x, np.ones(smooth) / smooth, "same")[:n]


# portal: yükselen parıltılı akor + nefes
s = t(0.9); env = np.minimum(s / 0.25, 1) * np.exp(-np.maximum(s - 0.3, 0) * 4)
glide = 1 + 0.25 * np.minimum(s / 0.4, 1)
x = sum(np.sin(2 * np.pi * np.cumsum(f * glide) / SR + i) / (i + 1) for i, f in enumerate((440, 660, 990, 1485)))
save("ubw_portal_open", env * (x * (1 + 0.3 * np.sin(2 * np.pi * 23 * s)) + 2.0 * noise(len(s), 6)))
# kılıç fırlatma: hızlı ıslık
s = t(0.55); env = np.exp(-((s - 0.13) / 0.09) ** 2) + 0.35 * np.exp(-s * 6) * (s > 0.13)
sweep = np.sin(2 * np.pi * np.cumsum(500 + 2600 * np.exp(-((s - 0.14) / 0.08) ** 2)) / SR)
save("ubw_sword_launch", env * (noise(len(s), 3) * 2.2 + 0.35 * sweep))
# çarpma: uyumsuz metal kısmiler + tok darbe
s = t(0.8)
x = sum(np.sin(2 * np.pi * f * s) * np.exp(-s * d) for f, d in ((820, 7), (1327, 9), (2211, 11), (3173, 15), (4459, 22)))
x += 2.5 * np.sin(2 * np.pi * 85 * s) * np.exp(-s * 16) + 3 * noise(len(s), 2) * np.exp(-s * 55)
save("ubw_sword_impact", x)
print("ok")
