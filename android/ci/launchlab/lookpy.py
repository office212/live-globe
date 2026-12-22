import sys, glob
if sys.argv[1] == 'wav':
    import wave, math, struct
    w = wave.open(sys.argv[2], 'wb'); w.setnchannels(1); w.setsampwidth(2); w.setframerate(8000)
    w.writeframes(b''.join(struct.pack('<h', int(4000 * math.sin(i * .3))) for i in range(8000 * 600))); sys.exit()
from PIL import Image, ImageChops, ImageStat
def raw(f):
    d = open(f, 'rb').read(); w, h = int.from_bytes(d[:4], 'little'), int.from_bytes(d[4:8], 'little'); return Image.frombytes('RGBA', (w, h), d[-w * h * 4:])
if sys.argv[1] == 'move':
    a, b = (raw(f).convert('L').crop((100, 400, 900, 1300)) for f in sys.argv[2:4]); d = ImageChops.difference(a, b)
    print('LAB_M', sys.argv[4], 'mean difference %.2f' % ImageStat.Stat(d).mean[0], 'pixels changed %.1f%%' % (100 * sum(d.histogram()[12:]) / (800 * 900)))
else:
    out = []
    for f in sorted(glob.glob(sys.argv[2] + '/*.png')):
        im = Image.open(f).convert('L'); w, h = im.size
        out.append('%d/%d' % (ImageStat.Stat(im.crop((0, 30, w, 70))).mean[0], ImageStat.Stat(im.crop((0, h - 60, w, h - 15))).mean[0]))
    print('LAB_C brightness top/bottom bar, 10 a second:', ' '.join(out))
