# For each app screenshot: which broadcast frame, at which zoom, is it? zoom 1.00 from the corner = the whole picture.
import glob
import numpy as np
from PIL import Image
def norm(a): a = a.astype(float); a -= a.mean(); return a / (a.std() + 1e-6)
air = [(f, Image.open(f).convert('L')) for f in sorted(glob.glob('shots/air-*.jpg'))]
print('LAB_KAN broadcast frames', len(air))
for f in sorted(glob.glob('shots/app-*.png')):
    im = Image.open(f).convert('L'); w, h = im.size
    app = norm(np.asarray(im.crop((0, 136, w, 136 + w * 9 // 16)).resize((96, 54))))
    best = []
    for z in (1.0, .9, .75, .667, .5, .333):
        for ax in ((0, 0), (1, 0), (.5, .5)) if z < 1 else ((0, 0),):
            for g, a in air:
                W, H = a.size; cw, ch = W * z, H * z; x, y = (W - cw) * ax[0], (H - ch) * ax[1]
                best.append(((app * norm(np.asarray(a.crop((x, y, x + cw, y + ch)).resize((96, 54))))).mean(), z, ax, g[-7:-4]))
    best.sort(reverse=True)
    print('LAB_KAN', f[6:-4], 'best', ['%.3f zoom=%.2f at=%s frame=%s' % b for b in best[:1]], '| best whole %.3f' % max(b[0] for b in best if b[1] == 1.0))
