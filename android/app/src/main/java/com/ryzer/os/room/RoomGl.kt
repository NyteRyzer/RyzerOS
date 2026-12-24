package com.ryzer.os.room

import android.graphics.Bitmap
import android.opengl.GLES30.*
import android.opengl.GLUtils
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import kotlin.math.sqrt

/** Makes the picture called [key]; runs away from the drawing thread. */
fun interface Pictures { fun make(key: String): Bitmap? }

/** Draws [Scene]s with OpenGL ES 3.0. Every call belongs on the thread that owns the context. */
class RoomGl(private val tier: Tier, private val pictures: Pictures) {
    private class Program(val id: Int, names: List<String>) { private val at = names.associateWith { glGetUniformLocation(id, it) }; operator fun get(n: String) = at.getValue(n) }
    private class Mesh(val vao: Int, val count: Int)
    private class Texture(val id: Int, val buffer: Int = 0)

    private val lit = program(RoomShaders.LIT_VERT, RoomShaders.LIT_FRAG, "uViewProj", "uModel", "uShadowMat", "uUv", "uTex", "uTexNight", "uShadow", "uColor", "uHas", "uMat", "uEye", "uNight")
    private val depth = program(RoomShaders.DEPTH_VERT, RoomShaders.DEPTH_FRAG, "uViewProj", "uModel")
    private val shade = program(RoomShaders.SHADE_VERT, RoomShaders.SHADE_FRAG, "uViewProj", "uModel", "uColor", "uKind")
    private val meshes = HashMap<String, Mesh>()
    private val textures = HashMap<String, Texture>()
    private val budget = TextureBudget<String>(tier.textureMb * 1024L * 1024L) { k -> textures.remove(k)?.let { glDeleteTextures(1, intArrayOf(it.id), 0) } }
    // Two, so covers don't wait for the wood; just below normal, so a busy device still gets round to them
    private val loader = Executors.newFixedThreadPool(2) { r -> Thread(r, "room-pictures").apply { priority = Thread.NORM_PRIORITY - 1 } }
    private val ready = ConcurrentHashMap<String, Bitmap>()
    private val asked: MutableSet<String> = java.util.Collections.newSetFromMap(ConcurrentHashMap())
    /** Pictures the frame being drawn needs, and the one before it: anything else that arrives late is thrown away. */
    @Volatile private var wanted: MutableSet<String> = java.util.Collections.newSetFromMap(ConcurrentHashMap())
    @Volatile private var before: Set<String> = emptySet()
    private val missing: MutableSet<String> = java.util.Collections.newSetFromMap(ConcurrentHashMap())
    private val shadowMaps = ArrayList<Texture>()
    private var uploads = 0
    private var uploading = 0L      // nanoseconds, in this frame
    private var frameAt = 0L
    private var frameMs = 16f
    /** Pictures that are still on their way; the scene should be drawn again once they are here. */
    val loading get() = asked.isNotEmpty()
    /** For the log: how many pictures were made, and how long that took. */
    @Volatile private var making = 0L
    @Volatile private var count = 0
    private var frames = 0
    val work get() = "$count made in ${making / 1_000_000} ms, $frames frames"

    init {
        glPixelStorei(GL_UNPACK_ALIGNMENT, 1)   // covers can be an odd number of pixels wide
        shadowMap(0)
    }

    /** One shadow map for every picture on a screen: they are all drawn first, so the screen itself is drawn in one go. */
    private fun shadowMap(i: Int): Texture {
        while (shadowMaps.size <= i) shadowMaps.add(newShadowMap())
        return shadowMaps[i]
    }

    private fun newShadowMap(): Texture {
        val t = IntArray(1); val f = IntArray(1)
        val n = tier.shadow.coerceAtLeast(1)
        glGenTextures(1, t, 0); glBindTexture(GL_TEXTURE_2D, t[0])
        glTexStorage2D(GL_TEXTURE_2D, 1, GL_DEPTH_COMPONENT16, n, n)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_COMPARE_MODE, GL_COMPARE_REF_TO_TEXTURE)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_COMPARE_FUNC, GL_LEQUAL)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE)
        if (tier.shadow > 0) {
            glGenFramebuffers(1, f, 0); glBindFramebuffer(GL_FRAMEBUFFER, f[0])
            glFramebufferTexture2D(GL_FRAMEBUFFER, GL_DEPTH_ATTACHMENT, GL_TEXTURE_2D, t[0], 0)
            glDrawBuffers(1, intArrayOf(GL_NONE), 0); glReadBuffer(GL_NONE)
            check(glCheckFramebufferStatus(GL_FRAMEBUFFER) == GL_FRAMEBUFFER_COMPLETE) { "shadow map not supported" }
            glBindFramebuffer(GL_FRAMEBUFFER, 0)
        }
        return Texture(t[0], f[0])
    }

    private fun program(vert: String, frag: String, vararg names: String): Program {
        val p = glCreateProgram()
        for ((type, text) in listOf(GL_VERTEX_SHADER to vert, GL_FRAGMENT_SHADER to frag)) {
            val s = glCreateShader(type); glShaderSource(s, text); glCompileShader(s)
            val ok = IntArray(1); glGetShaderiv(s, GL_COMPILE_STATUS, ok, 0)
            check(ok[0] != 0) { "shader: " + glGetShaderInfoLog(s) }
            glAttachShader(p, s); glDeleteShader(s)
        }
        glLinkProgram(p)
        val ok = IntArray(1); glGetProgramiv(p, GL_LINK_STATUS, ok, 0)
        check(ok[0] != 0) { "program: " + glGetProgramInfoLog(p) }
        return Program(p, names.toList())
    }

    private fun mesh(s: Solid) = meshes.getOrPut(s.meshKey) {
        val d = s.mesh(); val a = IntArray(1); val b = IntArray(2)
        glGenVertexArrays(1, a, 0); glGenBuffers(2, b, 0); glBindVertexArray(a[0])
        glBindBuffer(GL_ARRAY_BUFFER, b[0])
        glBufferData(GL_ARRAY_BUFFER, d.vertices.size * 4, ByteBuffer.allocateDirect(d.vertices.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().put(d.vertices).apply { position(0) }, GL_STATIC_DRAW)
        glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, b[1])
        glBufferData(GL_ELEMENT_ARRAY_BUFFER, d.indices.size * 2, ByteBuffer.allocateDirect(d.indices.size * 2).order(ByteOrder.nativeOrder()).asShortBuffer().put(d.indices).apply { position(0) }, GL_STATIC_DRAW)
        for ((i, size, off) in listOf(Triple(0, 3, 0), Triple(1, 3, 12), Triple(2, 2, 24))) { glEnableVertexAttribArray(i); glVertexAttribPointer(i, size, GL_FLOAT, false, 32, off) }
        glBindVertexArray(0)
        Mesh(a[0], d.indices.size)
    }

    private fun draw(s: Solid) { val m = mesh(s); glBindVertexArray(m.vao); glDrawElements(GL_TRIANGLES, m.count, GL_UNSIGNED_SHORT, 0) }

    /** The picture if it is on the graphics chip; otherwise it is fetched in the background and null is returned meanwhile. */
    private fun texture(key: String?): Texture? {
        if (key == null) return null
        textures[key]?.let { budget.use(key); return it }
        wanted.add(key)
        val b = ready[key]
        if (b == null) {
            if (key !in missing && asked.add(key)) loader.execute {
                if (key !in wanted && key !in before) { asked.remove(key); return@execute }   // scrolled past already
                val t0 = System.nanoTime(); val made = runCatching { pictures.make(key) }.getOrNull(); making += System.nanoTime() - t0; count++
                if (made != null) ready[key] = made else { missing.add(key); asked.remove(key) }
            }
            return null
        }
        if (!mayUpload(uploads, uploading / 1e6f, frameMs)) return null
        val began = System.nanoTime()
        uploads++; ready.remove(key); asked.remove(key)
        val t = IntArray(1); glGenTextures(1, t, 0); glBindTexture(GL_TEXTURE_2D, t[0])
        GLUtils.texImage2D(GL_TEXTURE_2D, 0, b, 0); glGenerateMipmap(GL_TEXTURE_2D)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR_MIPMAP_LINEAR); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR)
        if (printed(key)) { glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE) }
        if (tier != Tier.LOW && sharp) glTexParameterf(GL_TEXTURE_2D, ANISOTROPY, 4f)
        val made = Texture(t[0]); textures[key] = made
        budget.add(key, b.allocationByteCount * 4L / 3)
        b.recycle(); uploading += System.nanoTime() - began
        return made
    }
    private val sharp = (glGetString(GL_EXTENSIONS) ?: "").contains("texture_filter_anisotropic")
    private fun printed(key: String) = ':' in key

    fun beginFrame() {
        budget.newFrame(); frames++
        System.nanoTime().let { if (frameAt != 0L) frameMs = (it - frameAt) / 1e6f; frameAt = it }
        uploads = 0; uploading = 0; before = wanted; wanted = java.util.Collections.newSetFromMap(ConcurrentHashMap())
        for (k in ready.keys) if (k !in before) { ready.remove(k)?.recycle(); asked.remove(k) }
    }

    /** Draws [views] on a surface that is [h] pixels high, at [k] times its size, into the buffer [target]. */
    fun draw(views: List<RoomView>, target: Int, h: Int, k: Float) {
        views.forEachIndexed { i, v -> shadow(v.scene, shadowMap(i)) }
        // Wiped once for all of them: with smoothing on, some drivers wipe the whole screen even when asked for a part
        glBindFramebuffer(GL_FRAMEBUFFER, target); glDisable(GL_SCISSOR_TEST); glDepthMask(true)
        glClearColor(0f, 0f, 0f, 1f); glClear(GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT)
        views.forEachIndexed { i, v -> picture(v.scene, shadowMap(i), (v.x * k).toInt(), ((h - v.y - v.h) * k).toInt(), (v.w * k).toInt(), (v.h * k).toInt()) }
    }

    private fun shadow(s: Scene, map: Texture) {
        if (tier.shadow == 0) return
        glEnable(GL_DEPTH_TEST); glEnable(GL_CULL_FACE); glDisable(GL_BLEND); glDepthMask(true)
        glBindFramebuffer(GL_FRAMEBUFFER, map.buffer); glDisable(GL_SCISSOR_TEST); glViewport(0, 0, tier.shadow, tier.shadow)
        glClear(GL_DEPTH_BUFFER_BIT); glEnable(GL_POLYGON_OFFSET_FILL); glPolygonOffset(1.5f, 3f)
        glUseProgram(depth.id); glUniformMatrix4fv(depth["uViewProj"], 1, false, s.lightMatrix().m, 0)
        for (o in s.solids) if (o.kind == Kind.SOLID && casts(o)) { glUniformMatrix4fv(depth["uModel"], 1, false, o.model.m, 0); draw(o) }
        glDisable(GL_POLYGON_OFFSET_FILL)
    }

    private fun picture(s: Scene, map: Texture, x: Int, y: Int, w: Int, h: Int) {
        val light = s.lightMatrix()
        glEnable(GL_DEPTH_TEST); glEnable(GL_CULL_FACE); glDisable(GL_BLEND); glDepthMask(true)
        glViewport(x, y, w, h)
        val vp = (s.projection * s.view).m
        useLit(s, vp, light, map)
        // Nearest first: what they hide is never worked out. The wall comes last.
        for (o in s.solids.asReversed()) if (o.kind == Kind.SOLID) lit(o)

        glEnable(GL_BLEND); glDepthMask(false); glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA)
        glUseProgram(shade.id); glUniformMatrix4fv(shade["uViewProj"], 1, false, vp, 0)
        for (o in s.solids) if (o.kind == Kind.CONTACT || o.kind == Kind.SHADE || o.kind == Kind.DIM) {
            glUniformMatrix4fv(shade["uModel"], 1, false, o.model.m, 0); color(shade["uColor"], o.paint.color)
            val m = o.model.m; fun len(i: Int) = sqrt(m[i] * m[i] + m[i + 1] * m[i + 1] + m[i + 2] * m[i + 2])
            if (o.kind != Kind.CONTACT) glUniform3f(shade["uKind"], if (o.kind == Kind.DIM) 2f else 1f, 1f, 1f) else glUniform3f(shade["uKind"], 0f, if (tier.shadow > 0) .55f else 1f, len(0) / len(8))
            draw(o)
        }
        if (s.solids.any { it.kind == Kind.GLASS }) {
            useLit(s, vp, light, map); glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA)
            for (o in s.solids) if (o.kind == Kind.GLASS) lit(o)
        }
        s.solids.firstOrNull { it.kind == Kind.FADE }?.let { o ->
            glDisable(GL_DEPTH_TEST); glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA); glUseProgram(shade.id)
            glUniformMatrix4fv(shade["uViewProj"], 1, false, vp, 0); glUniformMatrix4fv(shade["uModel"], 1, false, o.model.m, 0)
            color(shade["uColor"], o.paint.color); glUniform3f(shade["uKind"], 2f, 1f, 1f); draw(o); glEnable(GL_DEPTH_TEST)
        }
        glDepthMask(true); glDisable(GL_BLEND); glBindVertexArray(0)
    }

    private fun casts(o: Solid) = o.meshKey.endsWith("BODY") || o.meshKey.startsWith("board")

    private fun useLit(s: Scene, vp: FloatArray, light: Mat4, map: Texture) {
        glUseProgram(lit.id)
        glUniformMatrix4fv(lit["uViewProj"], 1, false, vp, 0); glUniformMatrix4fv(lit["uShadowMat"], 1, false, light.m, 0)
        glUniform3fv(lit["uEye"], 1, s.eye, 0); glUniform2f(lit["uNight"], s.night, s.time)
        glUniform1i(lit["uTex"], 0); glUniform1i(lit["uTexNight"], 1); glUniform1i(lit["uShadow"], 2)
        glActiveTexture(GL_TEXTURE2); glBindTexture(GL_TEXTURE_2D, map.id)
        glActiveTexture(GL_TEXTURE0)
    }

    private fun lit(o: Solid) {
        val p = o.paint
        val day = texture(p.tex); val night = texture(p.texNight)
        glUniformMatrix4fv(lit["uModel"], 1, false, o.model.m, 0)
        glUniform3f(lit["uUv"], p.repeat, p.shift, if (p.tex != null && printed(p.tex)) 1f else 0f)
        color(lit["uColor"], p.color)
        glUniform3f(lit["uHas"], if (day != null) 1f else 0f, if (night != null) 1f else 0f, tier.shadow.toFloat())
        glUniform4f(lit["uMat"], p.rough, p.coat, p.glow, if (o.kind == Kind.GLASS) 1f else 0f)
        glActiveTexture(GL_TEXTURE1); glBindTexture(GL_TEXTURE_2D, night?.id ?: 0)
        glActiveTexture(GL_TEXTURE0); glBindTexture(GL_TEXTURE_2D, day?.id ?: 0)
        draw(o)
    }

    private fun color(at: Int, c: Int) = glUniform4f(at, (c shr 16 and 255) / 255f, (c shr 8 and 255) / 255f, (c and 255) / 255f, (c ushr 24) / 255f)

    /** Stops the background work. The chip's memory goes with its context. */
    fun close() { loader.shutdownNow(); ready.clear() }

    private companion object { const val ANISOTROPY = 0x84FE }
}
