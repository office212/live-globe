# Applies one lab variant to the checked-out app source, on the runner only. Usage: variant.py <name>[+<name>...]
import re, sys, pathlib
R = pathlib.Path("android/app/src/main/java/com/office212/liveglobe")
def sub(f, old, new, n=1):
    p = R / f; s = p.read_text()
    assert s.count(old) >= 1, (f, old); p.write_text(s.replace(old, new) if n == 0 else s.replace(old, new, n))
def nohero(): sub("ui/CountryInfo.kt", "if (!state.settings.heroPhoto || state.settings.saver) return", "if (System.nanoTime() != 0L) return")
def oldshader():
    p = R / "globe/Shaders.kt"; s = p.read_text()
    s = s.replace(" uniform sampler2D uFill;", ""); s = re.sub(r"  if \(uSkin > 0\) \{.*?\n  \}\n", "", s, flags=re.S); s = re.sub(r"  if \(uFillOn > 0\.0\) \{.*?\n  \}\n", "", s, flags=re.S)
    assert "texture(uFill" not in s and "if (uSkin" not in s; p.write_text(s)
    sub("globe/GlobeRenderer.kt", "glActiveTexture(GL_TEXTURE2); glBindTexture(GL_TEXTURE_2D, fillTex)", "")
def nolights(): sub("globe/GlobeRenderer.kt", "if (showLights && markLights > 0)", "if (showLights && markLights < 0)")
def nosun(): sub("globe/GlobeRenderer.kt", "if (dayNight && sunMark) drawSun()", "")
def nolabels(): sub("globe/GlobeRenderer.kt", "if (showLabels) drawLabels", "if (w < 0) drawLabels")
def nomsaa(): sub("globe/GlobeView.kt", "intArrayOf(4, 0)", "intArrayOf(0)")
def nolines():
    # no line and no point is ever drawn: the only primitives that go through the emulator function that dies
    p = R / "globe/GlobeRenderer.kt"; s = p.read_text()
    s, n = re.subn(r"glDrawArrays\(GL_(LINES|POINTS), ([^,]+), [^)]+\)", r"glDrawArrays(GL_\1, \2, 0)", s); assert n >= 9, n; p.write_text(s)
def now(): pass
for v in sys.argv[1].split("+"): globals()[v]()
