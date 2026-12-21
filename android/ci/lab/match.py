# For each app screenshot: which frame of the same broadcast is it, and at which zoom? 1.00 = the whole picture.
import glob, sys
import numpy as np
from PIL import Image
def norm(a): a = a.astype(np.float32).ravel(); a -= a.mean(); return a / (np.linalg.norm(a) + 1e-6)
ch = sys.argv[1]; Z = (1.0, .667, .5, .444, .333)
air = {z: [] for z in Z}; names = sorted(glob.glob('shots/air-*.jpg'))
for f in names:
    try: a = Image.open(f).convert('L')
    except Exception: continue  # the last one may be cut off
    for z in Z: air[z].append(norm(np.asarray(a.crop((0, 0, int(480 * z), int(270 * z))).resize((96, 54)))))
print('LAB_LIVE', ch, 'broadcast frames', len(names))
if not names: sys.exit()
M = {z: np.stack(v) for z, v in air.items()}
whole = crop = unclear = 0
for f in sorted(glob.glob('shots/app-*.png')):
    im = Image.open(f).convert('L'); w, h = im.size
    a = norm(np.asarray(im.crop((0, 136, w, 136 + w * 9 // 16)).resize((96, 54))))
    s = {z: float((M[z] @ a).max()) for z in Z}; best = max(s, key=s.get)
    v = 'unclear' if s[best] < .8 else 'WHOLE' if best == 1.0 or s[1.0] > .9 else 'CROPPED'
    whole += v == 'WHOLE'; crop += v == 'CROPPED'; unclear += v == 'unclear'
    print('LAB_LIVE', ch, f[-6:-4], v, 'whole=%.2f' % s[1.0], 'best zoom=%.2f %.2f' % (best, s[best]))
print('LAB_LIVE', ch, 'TOTAL whole=%d cropped=%d unclear=%d' % (whole, crop, unclear))
