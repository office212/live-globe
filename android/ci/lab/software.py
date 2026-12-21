import sys
p = sys.argv[1]; s = open(p).read(); a = "        val http = DefaultHttpDataSource.Factory()"
assert a in s
s = s.replace(a, """        renderers.setMediaCodecSelector { m, sec, tun -> androidx.media3.exoplayer.mediacodec.MediaCodecSelector.DEFAULT.getDecoderInfos(m, sec, tun).sortedBy { if (it.softwareOnly) 0 else 1 } }
""" + a, 1); open(p, "w").write(s)
