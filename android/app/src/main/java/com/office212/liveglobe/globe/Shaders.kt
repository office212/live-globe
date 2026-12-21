package com.office212.liveglobe.globe

internal object Shaders {
    const val EARTH_VS = """#version 300 es
layout(location=0) in vec3 aPos;
layout(location=1) in vec2 aUV;
uniform mat4 uVP;
out vec3 vN; out vec2 vUV; out vec3 vP;
void main() { vN = aPos; vUV = aUV; vP = aPos; gl_Position = uVP * vec4(aPos, 1.0); }
"""

    // Day texture lit by the real sun; on the night side, city lights; sun glint on water; a blue haze toward the limb.
    const val EARTH_FS = """#version 300 es
precision highp float;
in vec3 vN; in vec2 vUV; in vec3 vP;
uniform sampler2D uDay; uniform sampler2D uNight; uniform sampler2D uFill;
uniform vec3 uSun; uniform vec3 uEye;
// globe skins (globe.js SKINS): 0 = the photo (night, the default); others repaint land and sea in the skin's palette
uniform int uSkin; uniform vec3 uLand; uniform vec3 uSea0; uniform vec3 uSea1; uniform vec3 uGlow; uniform vec2 uShadeCity;
// the country colouring (heat map / passport), premultiplied, equirectangular like the day texture
uniform float uFillOn;
out vec4 o;
void main() {
  vec3 N = normalize(vN);
  vec3 V = normalize(uEye - vP);
  float ndl = dot(N, uSun);
  float day = smoothstep(-0.10, 0.22, ndl);
  vec3 albedo = texture(uDay, vUV).rgb;
  vec2 nw = texture(uNight, vUV).rg;
  float diff = max(ndl, 0.0);
  vec3 lit = albedo * (0.10 + 1.05 * pow(diff, 0.75));
  float city = pow(nw.r, 1.6);
  vec3 lights = vec3(1.0, 0.76, 0.42) * city * 1.9 + vec3(1.0, 0.9, 0.7) * city * city * 0.6;
  vec3 night = albedo * vec3(0.035, 0.045, 0.075) + lights;
  vec3 col = mix(night, lit, day);
  // sun glint on the oceans
  vec3 H = normalize(uSun + V);
  // a tight glint, faded toward the limb so it never smears into a grey blob at the edge of the disc
  float spec = pow(max(dot(N, H), 0.0), 140.0) * nw.g * smoothstep(0.05, 0.35, ndl) * smoothstep(0.15, 0.5, dot(N, V));
  col += vec3(1.0, 0.9, 0.72) * spec * 0.42;
  // warm band along the terminator
  float tw = exp(-pow((ndl - 0.02) / 0.09, 2.0));
  col += vec3(0.9, 0.38, 0.12) * tw * 0.10;
  // atmosphere seen through toward the edge of the disc
  float fr = pow(1.0 - max(dot(N, V), 0.0), 2.6);
  vec3 haze = mix(vec3(0.05, 0.09, 0.22), vec3(0.42, 0.66, 1.0), smoothstep(-0.25, 0.35, ndl));
  col = mix(col, haze, fr * 0.72);
  if (uSkin > 0) {
    float facing = max(dot(N, V), 0.0);
    float rel = dot(albedo, vec3(0.299, 0.587, 0.114));
    vec3 sea = mix(uSea1, uSea0, pow(facing, 1.5));
    vec3 base = mix(uLand * (0.84 + 0.32 * rel), sea, smoothstep(0.3, 0.7, nw.g));
    col = base * mix(uShadeCity.x, 1.0, day) + lights * (1.0 - day) * uShadeCity.y;
    col = mix(col, uGlow, pow(1.0 - facing, 3.0) * 0.35);
  }
  if (uFillOn > 0.0) {
    vec4 f = texture(uFill, vUV);
    float k = uFillOn * 0.6 * smoothstep(0.0, 0.25, dot(N, V));
    col = col * (1.0 - f.a * k) + f.rgb * k;
  }
  o = vec4(col, 1.0);
}
"""

    // A quad in the plane of the earth's silhouette, so the rim glow hugs the true outline at any zoom.
    const val ATMO_VS = """#version 300 es
layout(location=0) in vec2 aQ;
uniform mat4 uP; uniform float uRs; uniform float uZ;
out vec2 vQ;
void main() { vQ = aQ; gl_Position = uP * vec4(aQ * uRs, -uZ, 1.0); }
"""
    const val ATMO_FS = """#version 300 es
precision highp float;
in vec2 vQ;
uniform vec3 uSunV; uniform float uRs; uniform float uInvD;
uniform vec4 uGlowTint; // rgb + how much the skin's glow replaces the blue rim
out vec4 o;
void main() {
  float r = length(vQ);
  vec2 dir = r > 0.0 ? vQ / r : vec2(0.0);
  vec3 n = vec3(dir * uRs, uInvD);
  float light = smoothstep(-0.35, 0.45, dot(n, uSunV));
  float a;
  if (r < 1.0) a = pow(r, 14.0) * 0.55;
  else a = exp(-(r - 1.0) * 26.0) * 0.85 + exp(-(r - 1.0) * 7.0) * 0.10;
  vec3 c = mix(vec3(0.10, 0.18, 0.42), vec3(0.45, 0.70, 1.0), light);
  c = mix(c, uGlowTint.rgb, uGlowTint.a);
  a *= mix(0.30, 1.0, light);
  o = vec4(c * a, a);
}
"""

    const val STAR_VS = """#version 300 es
layout(location=0) in vec3 aDir;
layout(location=1) in vec2 aSB;
uniform mat4 uP; uniform mat4 uR; uniform float uPx;
out float vB;
void main() {
  vec4 p = uP * uR * vec4(aDir * 50.0, 1.0);
  gl_Position = p.xyww;
  gl_PointSize = aSB.x * uPx;
  vB = aSB.y;
}
"""
    const val STAR_FS = """#version 300 es
precision mediump float;
in float vB; out vec4 o;
void main() {
  float r = length(gl_PointCoord * 2.0 - 1.0);
  float a = (1.0 - smoothstep(0.2, 1.0, r)) * vB;
  o = vec4(vec3(0.85, 0.9, 1.0) * a, a);
}
"""

    const val LINE_VS = """#version 300 es
layout(location=0) in vec3 aPos;
uniform mat4 uVP; uniform vec3 uEye;
out float vF;
void main() { vF = dot(normalize(aPos), normalize(uEye - aPos)); gl_Position = uVP * vec4(aPos, 1.0); }
"""
    const val LINE_FS = """#version 300 es
precision mediump float;
in float vF; uniform vec4 uCol; out vec4 o;
void main() { float a = uCol.a * smoothstep(0.0, 0.25, vF); o = vec4(uCol.rgb * a, a); }
"""

    // Station and country markers: a soft glowing dot, hidden smoothly as it turns behind the earth.
    const val MARK_VS = """#version 300 es
layout(location=0) in vec3 aPos;
layout(location=1) in vec4 aCol;
layout(location=2) in vec2 aSF;
uniform mat4 uVP; uniform vec3 uEye; uniform float uScale; uniform float uFade;
out vec4 vCol; out float vSize;
void main() {
  float f = dot(normalize(aPos), normalize(uEye - aPos));
  float vis = smoothstep(0.02, 0.2, f);
  float fade = mix(1.0, uFade, aSF.y);
  gl_Position = uVP * vec4(aPos, 1.0);
  gl_PointSize = aSF.x * uScale;
  vSize = gl_PointSize;
  vCol = vec4(aCol.rgb, aCol.a * vis * fade);
}
"""
    const val MARK_FS = """#version 300 es
precision mediump float;
in vec4 vCol; in float vSize; out vec4 o;
void main() {
  float r = length(gl_PointCoord * 2.0 - 1.0);
  float aa = 2.5 / max(vSize, 1.0);
  float core = 1.0 - smoothstep(0.34 - aa, 0.34 + aa, r);
  float rim = (1.0 - smoothstep(0.40, 0.40 + aa, r)) - core;
  float glow = exp(-r * r * 5.0) * 0.45;
  float a = (core + rim * 0.9 + glow * (1.0 - core)) * vCol.a;
  vec3 c = mix(vCol.rgb, vec3(0.03, 0.04, 0.08), rim * 0.85);
  o = vec4(c * a, a);
}
"""

    // The selected country or the playing station: an expanding ring.
    const val PULSE_FS = """#version 300 es
precision mediump float;
in vec4 vCol; in float vSize; uniform float uT; out vec4 o;
void main() {
  float r = length(gl_PointCoord * 2.0 - 1.0);
  float aa = 2.5 / max(vSize, 1.0);
  float ring = 1.0 - smoothstep(0.0, 0.05 + aa, abs(r - 0.62));
  float wave = fract(uT);
  float wr = 1.0 - smoothstep(0.0, 0.04 + aa, abs(r - (0.3 + wave * 0.7)));
  float a = (ring * 0.95 + wr * (1.0 - wave) * 0.7) * vCol.a;
  o = vec4(vCol.rgb * a, a);
}
"""

    // The sun marker (globe.js: where the sun is straight overhead): a gold disc with eight short rays.
    const val SUN_FS = """#version 300 es
precision mediump float;
in vec4 vCol; in float vSize; out vec4 o;
void main() {
  vec2 p = gl_PointCoord * 2.0 - 1.0;
  float r = length(p);
  float aa = 2.5 / max(vSize, 1.0);
  float disc = 1.0 - smoothstep(0.36 - aa, 0.36 + aa, r);
  float ang = atan(p.y, p.x) * 1.2732395; // 8 rays: angle / (pi/4)
  float spoke = 1.0 - smoothstep(0.10, 0.10 + aa * 3.0, abs(fract(ang + 0.5) - 0.5));
  float ray = spoke * step(0.56, r) * (1.0 - smoothstep(0.92 - aa, 0.92, r));
  float a = max(disc, ray) * vCol.a;
  o = vec4(vCol.rgb * a, a);
}
"""

    const val TEXT_VS = """#version 300 es
layout(location=0) in vec2 aXY;
layout(location=1) in vec2 aUV;
layout(location=2) in float aA;
uniform vec2 uScreen;
out vec2 vUV; out float vA;
void main() { vUV = aUV; vA = aA; gl_Position = vec4(aXY.x / uScreen.x * 2.0 - 1.0, 1.0 - aXY.y / uScreen.y * 2.0, 0.0, 1.0); }
"""
    const val TEXT_FS = """#version 300 es
precision mediump float;
in vec2 vUV; in float vA; uniform sampler2D uTex; out vec4 o;
void main() { o = texture(uTex, vUV) * vA; }
"""
}
