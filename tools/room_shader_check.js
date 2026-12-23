// Compiles the 3D shelf's shaders in Chromium's WebGL2, which takes the same language as the app's OpenGL ES 3.0.
//   NODE_PATH=$(npm root -g) node tools/room_shader_check.js
const fs = require('fs'), path = require('path'), { chromium } = require('playwright');
const src = fs.readFileSync(path.join(__dirname, '../android/app/src/main/java/com/ryzer/os/room/RoomShaders.kt'), 'utf8');
const sh = Object.fromEntries([...src.matchAll(/const val (\w+) = """([\s\S]*?)"""/g)].map(m => [m[1], m[2]]));
(async () => {
  const b = await chromium.launch({ args: ['--use-gl=angle', '--use-angle=swiftshader', '--enable-unsafe-swiftshader'] });
  const p = await b.newPage();
  const bad = await p.evaluate(sh => {
    const gl = document.createElement('canvas').getContext('webgl2'); if (!gl) return ['no WebGL2'];
    const out = [];
    for (const n of ['LIT', 'DEPTH', 'SHADE']) {
      const pr = gl.createProgram();
      for (const [t, k] of [[gl.VERTEX_SHADER, '_VERT'], [gl.FRAGMENT_SHADER, '_FRAG']]) {
        const s = gl.createShader(t); gl.shaderSource(s, sh[n + k]); gl.compileShader(s);
        if (!gl.getShaderParameter(s, gl.COMPILE_STATUS)) out.push(n + k + ': ' + gl.getShaderInfoLog(s));
        gl.attachShader(pr, s);
      }
      gl.linkProgram(pr); if (!gl.getProgramParameter(pr, gl.LINK_STATUS)) out.push(n + ': ' + gl.getProgramInfoLog(pr));
    }
    return out;
  }, sh);
  await b.close();
  console.log(bad.length ? bad.join('\n') : '3 programs ok'); process.exit(bad.length ? 1 : 0);
})();
