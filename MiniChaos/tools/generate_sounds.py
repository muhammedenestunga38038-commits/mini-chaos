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
# Tengai Shinsei: kehanet uğultusu, gök yarılması, alevli düşüş, çarpma, toz
def lowpass(x, k):
    return np.convolve(x, np.ones(k) / k, "same")
s = t(3.0); env = np.minimum(s / 1.5, 1) * np.minimum((3.0 - s) / 0.6, 1)
x = sum(np.sin(2 * np.pi * f * s + i) / (i + 1) for i, f in enumerate((41, 43.5, 62, 87)))
save("tengai_omen", env * (x + 3 * lowpass(noise(len(s), 40), 60) * (1 + np.sin(2 * np.pi * 1.3 * s))))
s = t(2.6); env = np.minimum(s / 0.15, 1) * np.exp(-s * 1.1)
x = sum(np.sin(2 * np.pi * np.cumsum(f * (1 - 0.25 * s / 2.6)) / SR) for f in (55, 82.5, 110, 165))
save("tengai_reveal", env * (x + 6 * lowpass(noise(len(s), 12), 20) * np.exp(-s * 3)))
s = t(6.6); env = np.minimum(s / 6.0, 1) ** 1.6 * np.minimum((6.6 - s) / 0.15, 1)
roar = lowpass(noise(len(s), 4), 25) * 7 + lowpass(noise(len(s), 2), 6) * 1.5
save("tengai_descent", env * (roar * (1 + 0.35 * np.sin(2 * np.pi * np.cumsum(5 + 7 * s / 6.6) / SR)) + np.sin(2 * np.pi * np.cumsum(38 + 30 * s / 6.6) / SR) * 1.5))
s = t(4.0)
boom = np.sin(2 * np.pi * np.cumsum(70 * np.exp(-s * 1.4) + 22) / SR) * np.exp(-s * 1.3) * 3
crack = noise(len(s), 2) * np.exp(-s * 18) * 2.5
rumble = lowpass(noise(len(s), 60), 90) * 14 * np.exp(-s * 0.8)
save("tengai_impact", np.tanh((boom + crack + rumble) * 1.6))
s = t(3.5); env = np.minimum(s / 0.3, 1) * np.exp(-s * 0.9)
pebbles = noise(len(s), 2) * (rng.random(len(s)) > 0.996)
save("tengai_aftermath", env * (lowpass(noise(len(s), 30), 80) * 8 + lowpass(pebbles, 6) * 12))
print("ok")
