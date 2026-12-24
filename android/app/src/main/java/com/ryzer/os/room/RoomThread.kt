package com.ryzer.os.room

import android.opengl.*
import android.opengl.GLES30.*
import android.os.SystemClock
import android.view.SurfaceHolder
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** One scene in a part of a screen, in pixels from the top left. */
class RoomView(val scene: Scene, val x: Int, val y: Int, val w: Int, val h: Int)

/** Decides what is shown. Called on the drawing thread. */
interface RoomSource : Pictures {
    /** Moves things on by [dtMs]. Returns whether there is something new to draw. */
    fun frame(dtMs: Float): Boolean
    /** How long to rest when nothing moves; [RoomThread.wake] ends it. */
    val restMs: Long get() = 8
    fun views(surface: Int, w: Int, h: Int): List<RoomView>
    /** A picture was put on screen [id]. */
    fun shown(id: Int) {}
    /** The screens that are really being drawn on changed. */
    fun screens(ids: Set<Int>) {}
}

/**
 * Draws a [RoomSource] on any number of surfaces with one OpenGL context, so pictures are loaded once.
 * [onFail] is called at most once, when 3D can't be shown on this device.
 */
class RoomThread(private val source: RoomSource, private var tier: Tier, private val onFail: (String) -> Unit) : Thread("room") {
    private class Target(val holder: SurfaceHolder) { var egl: EGLSurface = EGL14.EGL_NO_SURFACE; var small = 0; var smallW = 0; var smallH = 0; val rb = IntArray(2) }

    private val lock = Object()
    private val jobs = ArrayDeque<() -> Unit>()
    private var running = true
    private var paused = false
    private var poked = false
    private var stale = true   // a screen came back or changed, so it needs a picture even if nothing moves
    private val targets = sortedMapOf<Int, Target>()
    private var display: EGLDisplay = EGL14.EGL_NO_DISPLAY
    private var context: EGLContext = EGL14.EGL_NO_CONTEXT
    private var config: EGLConfig? = null
    private var gl: RoomGl? = null
    private val born = SystemClock.elapsedRealtime()
    private var complete = false     // every picture is there
    private var told = 0         // in the log, the first few times
    private var rebuilt = 0      // resets of the chip shortly after each other
    private var lostAt = 0L
    /** The graphics chip's name, once known. */
    @Volatile var chip = ""; private set
    /** How many samples smooth every edge; a chip may give more than was asked for. */
    @Volatile var samples = 0; private set
    private var drawn = emptySet<Int>()
    private var mainFailures = 0
    private var lastError = 0

    private fun post(job: () -> Unit) = synchronized(lock) { jobs.add(job); lock.notifyAll() }

    fun attach(id: Int, holder: SurfaceHolder) = post { drop(id); targets[id] = Target(holder) }

    /** Returns once the surface is no longer used, as Android requires before it takes the surface away. */
    fun detach(id: Int) {
        if (!isAlive) return
        val done = CountDownLatch(1)
        post { drop(id); done.countDown() }
        done.await(3, TimeUnit.SECONDS)
    }

    /** Changes the quality. Everything is set up again, because smoothing belongs to the surfaces. */
    fun quality(t: Tier) = post { if (t != tier) { tier = t; tearDown() } }
    fun pause(p: Boolean) = synchronized(lock) { paused = p; if (!p) stale = true; lock.notifyAll() }
    /** There is something new to show. */
    fun wake() = synchronized(lock) { poked = true; lock.notifyAll() }
    fun quit() { synchronized(lock) { running = false; lock.notifyAll() }; join(3000) }

    override fun run() {
        var last = 0L
        try {
            while (true) {
                var job: (() -> Unit)?
                synchronized(lock) {
                    while (running && jobs.isEmpty() && (paused || targets.isEmpty())) { last = 0; lock.wait() }
                    if (!running) return
                    job = jobs.removeFirstOrNull()
                }
                if (job != null) { job!!(); stale = true; continue }
                val now = SystemClock.elapsedRealtimeNanos()
                val dt = if (last == 0L) 16f else (now - last) / 1e6f
                last = now
                val moved = source.frame(dt)
                val due = synchronized(lock) {
                    val d = moved || stale || gl?.loading == true
                    if (d) stale = false else if (jobs.isEmpty() && !poked && !paused && running) lock.wait(source.restMs)
                    poked = false
                    d
                }
                if (!due) continue
                if (!drawAll()) return
                if (gl?.loading == true) complete = false
                else if (!complete && drawn.isNotEmpty()) { complete = true; if (told++ < 6) android.util.Log.i("RyzerRoom", "PICTURES ${SystemClock.elapsedRealtime() - born} ms (${gl?.work})") }
            }
        } catch (e: Throwable) {
            fail(e.message ?: e.javaClass.simpleName)
        } finally {
            runCatching { tearDown() }
            synchronized(lock) { running = false; while (jobs.isNotEmpty()) runCatching { jobs.removeFirst()() } }   // nobody may wait forever
        }
    }

    private var failed = false
    private fun fail(why: String) { if (!failed) { failed = true; onFail(why) } }

    private fun drawAll(): Boolean {
        if (display == EGL14.EGL_NO_DISPLAY && !setUp()) return false
        var begun = false; val done = LinkedHashSet<Int>()
        for ((id, t) in targets.toMap()) {
            if (t.egl == EGL14.EGL_NO_SURFACE) {
                val s = runCatching { EGL14.eglCreateWindowSurface(display, config, t.holder.surface, intArrayOf(EGL14.EGL_NONE), 0) }.getOrNull()
                if (s == null || s == EGL14.EGL_NO_SURFACE) { gone(id, t); continue }
                t.egl = s
            }
            if (!EGL14.eglMakeCurrent(display, t.egl, t.egl, context)) { if (lost()) return true; gone(id, t); continue }
            val g = gl ?: RoomGl(tier, source).also { gl = it; chip = glGetString(GL_RENDERER) ?: "" }
            if (!begun) { g.beginFrame(); begun = true }
            // Only one screen may wait for its refresh; waiting for both would halve the speed
            EGL14.eglSwapInterval(display, if (id == targets.firstKey()) 1 else 0)
            val q = IntArray(2)
            EGL14.eglQuerySurface(display, t.egl, EGL14.EGL_WIDTH, q, 0); EGL14.eglQuerySurface(display, t.egl, EGL14.EGL_HEIGHT, q, 1)
            val (w, h) = q
            if (w <= 0 || h <= 0) continue
            val k = tier.scale; val fb = if (k < 1f) small(t, (w * k).toInt().coerceAtLeast(1), (h * k).toInt().coerceAtLeast(1)) else 0
            g.draw(source.views(id, w, h), fb, h, k)
            if (fb != 0) {
                glDisable(GL_SCISSOR_TEST)
                glBindFramebuffer(GL_READ_FRAMEBUFFER, fb); glBindFramebuffer(GL_DRAW_FRAMEBUFFER, 0)
                glBlitFramebuffer(0, 0, t.smallW, t.smallH, 0, 0, w, h, GL_COLOR_BUFFER_BIT, GL_LINEAR)
                glInvalidateFramebuffer(GL_READ_FRAMEBUFFER, 1, intArrayOf(GL_DEPTH_ATTACHMENT), 0)
                glBindFramebuffer(GL_FRAMEBUFFER, 0)
            }
            glGetError().let { if (it != 0) android.util.Log.e("RyzerRoom", "GL_ERROR 0x" + Integer.toHexString(it)) }
            if (!EGL14.eglSwapBuffers(display, t.egl)) { if (lost()) return true; gone(id, t); continue }   // this screen is gone; the others go on
            done.add(id); source.shown(id); if (id == 0) mainFailures = 0
        }
        if (done != drawn && (done.isNotEmpty() || targets.isEmpty())) { drawn = done; source.screens(done) }
        return !failed
    }

    /** A screen that can't be drawn on. The main one is tried again before giving up; another one is let go. */
    private fun gone(id: Int, t: Target) {
        val valid = runCatching { t.holder.surface.isValid }.getOrDefault(false)
        if (id != 0 || !valid) { drop(id); return }
        release(t)
        if (++mainFailures > 5) fail("the screen can't be drawn on (0x${Integer.toHexString(lastError)})") else { SystemClock.sleep(50); again() }
    }

    /** This frame didn't reach the screen: draw another one even if nothing moves. */
    private fun again() = synchronized(lock) { stale = true }

    /** The low quality's smaller picture for one surface. */
    private fun small(t: Target, w: Int, h: Int): Int {
        if (t.small != 0 && t.smallW == w && t.smallH == h) return t.small
        freeSmall(t)
        val f = IntArray(1); glGenFramebuffers(1, f, 0); glGenRenderbuffers(2, t.rb, 0)
        glBindFramebuffer(GL_FRAMEBUFFER, f[0])
        for ((i, fmt, at) in listOf(Triple(0, GL_RGBA8, GL_COLOR_ATTACHMENT0), Triple(1, GL_DEPTH_COMPONENT24, GL_DEPTH_ATTACHMENT))) {
            glBindRenderbuffer(GL_RENDERBUFFER, t.rb[i]); glRenderbufferStorage(GL_RENDERBUFFER, fmt, w, h)
            glFramebufferRenderbuffer(GL_FRAMEBUFFER, at, GL_RENDERBUFFER, t.rb[i])
        }
        t.small = f[0]; t.smallW = w; t.smallH = h
        return f[0]
    }

    private fun freeSmall(t: Target) { if (t.small != 0) { glDeleteFramebuffers(1, intArrayOf(t.small), 0); glDeleteRenderbuffers(2, t.rb, 0); t.small = 0 } }

    private fun lost(): Boolean {
        lastError = EGL14.eglGetError()
        if (lastError != EGL14.EGL_CONTEXT_LOST) return false
        val now = SystemClock.elapsedRealtime()
        rebuilt = if (now - lostAt < 60_000) rebuilt + 1 else 1; lostAt = now
        check(rebuilt <= 3) { "the graphics chip keeps resetting" }
        tearDown(); again()
        return true
    }

    private fun setUp(): Boolean {
        val d = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY); val v = IntArray(2)
        if (d == EGL14.EGL_NO_DISPLAY || !EGL14.eglInitialize(d, v, 0, v, 1)) { fail("no OpenGL"); return false }
        display = d
        for (samples in listOf(tier.samples, minOf(tier.samples, 2), 0).distinct()) {
            val want = intArrayOf(EGL14.EGL_RENDERABLE_TYPE, EGLExt.EGL_OPENGL_ES3_BIT_KHR, EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT,
                EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_DEPTH_SIZE, 24,
                EGL14.EGL_SAMPLE_BUFFERS, if (samples > 0) 1 else 0, EGL14.EGL_SAMPLES, samples, EGL14.EGL_NONE)
            val c = arrayOfNulls<EGLConfig>(64); val n = IntArray(1)
            if (!EGL14.eglChooseConfig(d, want, 0, c, 0, c.size, n, 0) || n[0] == 0) continue
            fun has(q: EGLConfig?, what: Int) = IntArray(1).also { EGL14.eglGetConfigAttrib(d, q, what, it, 0) }[0]
            // Deeper colour is listed first, but costs more on small chips: plain 8-bit is enough
            val plain = c.take(n[0]).firstOrNull { q -> listOf(EGL14.EGL_RED_SIZE, EGL14.EGL_GREEN_SIZE, EGL14.EGL_BLUE_SIZE).all { has(q, it) == 8 } } ?: c[0]
            config = plain; this.samples = has(plain, EGL14.EGL_SAMPLES)
            break
        }
        if (config != null) context = EGL14.eglCreateContext(d, config, EGL14.EGL_NO_CONTEXT, intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE), 0)
        if (config == null || context == EGL14.EGL_NO_CONTEXT) { fail(if (chip.isEmpty()) NEEDS_ES3 else "the 3D view couldn't start again"); return false }
        return true
    }

    private fun drop(id: Int) {
        val t = targets.remove(id) ?: return
        release(t)
    }

    private fun release(t: Target) {
        if (t.egl == EGL14.EGL_NO_SURFACE) return
        if (t.small != 0 && EGL14.eglMakeCurrent(display, t.egl, t.egl, context)) freeSmall(t)
        EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
        EGL14.eglDestroySurface(display, t.egl); t.egl = EGL14.EGL_NO_SURFACE; t.small = 0
    }

    /** Lets go of everything on the chip; the surfaces stay attached and are set up again with the next frame. */
    private fun tearDown() {
        gl?.close(); gl = null
        if (display == EGL14.EGL_NO_DISPLAY) return
        targets.values.forEach(::release)
        EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
        if (context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context)
        context = EGL14.EGL_NO_CONTEXT; config = null; display = EGL14.EGL_NO_DISPLAY
    }

    companion object { const val NEEDS_ES3 = "it needs OpenGL ES 3.0" }
}
