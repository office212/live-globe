import sys
from PIL import Image
im = Image.open(sys.argv[1]).convert('RGB'); w, h = im.size
C = {'R': (255, 0, 0), 'G': (0, 255, 0), 'B': (0, 0, 255), 'Y': (255, 255, 0), 'W': (255, 255, 255), '.': (0, 0, 0)}
def name(p): return min(C, key=lambda k: sum((a - b) ** 2 for a, b in zip(C[k], p)))
# the upright player: a 16:9 picture under the status bar; print its left-to-right colours on 7 lines
top = 136  # the Pixel 7 status bar
ph = w * 9 // 16
print(sys.argv[2], 'top=%d' % top, ' / '.join(''.join(name(im.getpixel((int((i + .5) * w / 16), min(h - 1, top + int((j + .5) * ph / 7))))) for i in range(16)) for j in range(7)))
