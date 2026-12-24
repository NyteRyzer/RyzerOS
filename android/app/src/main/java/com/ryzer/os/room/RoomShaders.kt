package com.ryzer.os.room

/** The engine's three programs, in GLSL ES 3.00. tools/room_shader_check.js reads them from this file. */
object RoomShaders {
    const val LIT_VERT = """#version 300 es
layout(location=0) in vec3 aPos; layout(location=1) in vec3 aNormal; layout(location=2) in vec2 aUv;
uniform mat4 uViewProj, uModel, uShadowMat;
uniform vec3 uUv;            // pictures per unit, shift, flip (1 = printed picture, used as it is)
out vec3 vPos, vNormal; out vec2 vUv; out vec3 vShadow;
void main() {
  vec4 p = uModel * vec4(aPos, 1.0);
  vPos = p.xyz; vNormal = mat3(uModel) * aNormal;
  vUv = uUv.z > 0.5 ? aUv : aUv * uUv.x + vec2(uUv.y, uUv.y * 1.7);
  vShadow = (uShadowMat * vec4(p.xyz + normalize(vNormal) * 0.022, 1.0)).xyz * 0.5 + 0.5;
  gl_Position = uViewProj * p;
}
"""

    const val LIT_FRAG = """#version 300 es
precision highp float;
precision highp sampler2DShadow;
in vec3 vPos, vNormal; in vec2 vUv; in vec3 vShadow;
uniform sampler2D uTex, uTexNight;
uniform sampler2DShadow uShadow;
uniform vec4 uColor;         // used where there is no picture
uniform vec3 uHas;           // picture, night picture, shadow map size (0 = none)
uniform vec4 uMat;           // roughness, coat, glow, glass
uniform vec3 uEye;
uniform vec2 uNight;         // lamps 0..1, seconds
out vec4 oColor;

const vec3 SUN = vec3(-0.5376, 0.5843, 0.6077);
const vec3 LAMP = vec3(0.0, 0.7682, 0.6402);

float bar(float d, float half_, float soft) { return smoothstep(half_ - soft, half_ + soft, abs(d)); }

// Sun through a window: where the light that reaches p crossed the frame
float window(vec3 p) {
  vec3 q = p + SUN * ((3.6 - p.z) / SUN.z);
  float x = q.x + q.y * 0.12 + 1.1 + uNight.y * 0.004;
  float soft = 0.035 + 0.012 * (3.6 - p.z);
  float post = bar(mod(x, 5.2) - 2.6, 0.15, soft);
  float edge = bar(mod(q.y + 0.6, 7.4) - 3.7, 0.13, soft);
  return post * edge;
}

float shadow() {
  if (uHas.z < 1.0) return 1.0;
  if (any(lessThan(vShadow, vec3(0.0))) || any(greaterThan(vShadow, vec3(1.0)))) return 1.0;
  float px = 1.0 / uHas.z, s = 0.0;
  float r = 1.25;
  s += texture(uShadow, vShadow + vec3(-r, -r * 0.4, 0.0) * px); s += texture(uShadow, vShadow + vec3(r * 0.4, -r, 0.0) * px);
  s += texture(uShadow, vShadow + vec3(r, r * 0.4, 0.0) * px);   s += texture(uShadow, vShadow + vec3(-r * 0.4, r, 0.0) * px);
  return s * 0.25;
}

float spec(vec3 n, vec3 v, vec3 l, float rough) {
  vec3 h = normalize(v + l); float a = rough * rough, a2 = a * a;
  float nh = max(dot(n, h), 0.0), d = nh * nh * (a2 - 1.0) + 1.0;
  return a2 / (3.1416 * d * d) * 0.25 / max(0.12, dot(l, h) * dot(l, h));
}

// A soft bright panel above and in front, the way a glossy sleeve would mirror a room
float room(vec3 r, float rough) {
  float s = 0.12 + rough * 0.5;
  float up = smoothstep(0.62 - s, 0.62 + s, r.y * 0.8 + r.z * 0.35);
  float side = 1.0 - smoothstep(0.5 - s, 0.8 + s, abs(r.x + 0.25));
  return 0.12 + up * side;
}

vec3 film(vec3 c) { return clamp((c * (2.51 * c + 0.03)) / (c * (2.43 * c + 0.59) + 0.14), 0.0, 1.0); }

void main() {
  vec3 n = normalize(vNormal), v = normalize(uEye - vPos);
  float night = uNight.x;
  vec3 base = uColor.rgb;
  if (uHas.x > 0.5) base = texture(uTex, vUv).rgb;
  if (uHas.y > 0.5) base = mix(base, texture(uTexNight, vUv).rgb, night);
  base = base * base;                                        // close enough to linear light
  float rough = uMat.x, coat = uMat.y;
  float open = shadow();

  float day = 1.0 - night;
  float pool = 0.30 + 0.70 * pow(0.5 + 0.5 * cos(vPos.x * 1.2566), 1.3);
  vec3 sunC = vec3(1.0, 0.93, 0.82) * 3.0 * day * window(vPos) * open;
  vec3 lampC = vec3(1.0, 0.79, 0.56) * 3.3 * night * pool * open;
  vec3 l1 = SUN, l2 = LAMP;
  float d1 = max(dot(n, l1), 0.0), d2 = max(dot(n, l2), 0.0);

  vec3 sky = mix(vec3(0.62, 0.66, 0.72), vec3(0.38, 0.29, 0.215), night);
  vec3 ground = mix(vec3(0.40, 0.33, 0.26), vec3(0.20, 0.14, 0.095), night);
  vec3 ambient = mix(ground, sky, n.y * 0.5 + 0.5) * (0.82 + 0.18 * n.z);

  vec3 c = base * (ambient + (sunC * d1 + lampC * d2) * 0.62);
  c += (sunC * d1 * spec(n, v, l1, rough) + lampC * d2 * spec(n, v, l2, rough)) * 0.04;

  vec3 r = reflect(-v, n);
  float fres = 0.04 + 0.6 * pow(1.0 - max(dot(n, v), 0.0), 5.0);
  vec3 roomC = mix(vec3(1.0, 0.98, 0.95), vec3(0.62, 0.40, 0.22), night) * room(r, rough);
  c += roomC * fres * (coat + 0.35 * (1.0 - rough));
  c += (sunC * d1 * spec(n, v, l1, 0.16) + lampC * d2 * spec(n, v, l2, 0.2)) * 0.035 * coat;
  c += base * uMat.z * 1.6;

  float alpha = 1.0;
  if (uMat.w > 0.5) {                                        // clear plastic: only what it mirrors
    c = roomC * (fres * 1.5 + 0.015) + (sunC * d1 * spec(n, v, l1, 0.12) + lampC * d2 * spec(n, v, l2, 0.14)) * 0.04;
    alpha = 0.03 + fres * 0.5;
  }
  oColor = vec4(sqrt(film(c * mix(0.80, 1.0, night))), alpha);
}
"""

    const val DEPTH_VERT = """#version 300 es
layout(location=0) in vec3 aPos;
uniform mat4 uViewProj, uModel;
void main() { gl_Position = uViewProj * uModel * vec4(aPos, 1.0); }
"""

    const val DEPTH_FRAG = """#version 300 es
precision mediump float;
void main() {}
"""

    const val SHADE_VERT = """#version 300 es
layout(location=0) in vec3 aPos; layout(location=2) in vec2 aUv;
uniform mat4 uViewProj, uModel;
out vec2 vUv;
void main() { vUv = aUv; gl_Position = uViewProj * uModel * vec4(aPos, 1.0); }
"""

    // Painted shadows: under a case (uKind 0) and under a board (uKind 1)
    const val SHADE_FRAG = """#version 300 es
precision highp float;
in vec2 vUv;
uniform vec4 uColor; uniform vec3 uKind;      // kind, strength, width / depth of the case
out vec4 oColor;
void main() {
  float a;
  if (uKind.x > 1.5) a = 1.0;
  else if (uKind.x > 0.5) { float t = 1.0 - vUv.y; a = t * t; }
  else {
    vec2 q = abs(vUv - 0.5) * 2.0;
    vec2 e = smoothstep(vec2(1.0), vec2(1.0 - min(0.9, 0.5 / uKind.z), 0.35), q);
    a = e.x * e.y;
  }
  oColor = vec4(uColor.rgb, uColor.a * a * uKind.y);
}
"""
}
