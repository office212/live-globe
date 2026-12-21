import sys
p = sys.argv[1]; s = open(p).read()
i = s.index('  if (uSkin > 0) {'); j = s.index('  o = vec4(col, 1.0);', i)
open(p, 'w').write(s[:i] + s[j:])
