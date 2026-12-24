package com.ryzer.os.demo

import android.app.Activity
import android.graphics.Canvas
import android.graphics.Paint
import android.os.Bundle
import android.util.Log
import android.view.KeyEvent
import android.view.View
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import kotlin.concurrent.thread
import kotlin.math.abs
import kotlin.math.sin

/**
 * Stands in for an emulator when Ryzer is tested: a moving picture that writes down when it is paused, resumed or
 * closed, which buttons reach it, and the network commands RetroArch would take.
 */
class StandInActivity : Activity() {
    private var running = false
    private var frame = 0
    private var ownMenu = false
    private var quits = 0
    private var socket: DatagramSocket? = null
    private lateinit var view: View

    private fun say(what: String) { Log.i("StandIn", what) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        say("OPENED ${intent.data?.lastPathSegment ?: intent.getStringExtra("ROM")}")
        view = object : View(this) {
            private val p = Paint(Paint.ANTI_ALIAS_FLAG)
            override fun onDraw(c: Canvas) {
                val w = width.toFloat(); val h = height.toFloat(); val u = h / 12
                c.drawColor(0xFF6FA8DC.toInt())
                for (i in 0..5) { p.color = 0xFFEAF2FA.toInt(); c.drawCircle((i * w / 4 - frame * .6f).mod(w + 4 * u) - 2 * u, u * (2 + i % 3), u * .8f, p) }
                p.color = 0xFF5B8C3E.toInt(); c.drawRect(0f, h - 2 * u, w, h, p)
                p.color = 0xFFB5652E.toInt(); for (i in 0..12) { val x = (i * 3 * u - frame * 3f).mod(w + 3 * u) - 3 * u; c.drawRect(x, h - 5 * u, x + u, h - 4 * u, p) }
                p.color = 0xFFD8433B.toInt(); c.drawRect(w * .3f, h - 3 * u - abs(sin(frame / 14f)) * 2 * u, w * .3f + u, h - 2 * u - abs(sin(frame / 14f)) * 2 * u, p)
                if (running) { frame++; postInvalidateOnAnimation() }
            }
        }
        setContentView(view)
        thread { listen() }
    }

    private fun listen() = runCatching {
        DatagramSocket(55355, InetAddress.getByName("127.0.0.1")).use { s ->
            socket = s
            while (!isDestroyed) {
                val p = DatagramPacket(ByteArray(256), 256); s.receive(p)
                val m = String(p.data, 0, p.length); say("COMMAND $m")
                if (m == "VERSION") "1.0-standin\n".toByteArray().let { s.send(DatagramPacket(it, it.size, p.socketAddress)) }
                if (m == "QUIT" && ++quits == 2) runOnUiThread { finishAndRemoveTask() }
            }
        }
    }

    override fun onResume() { super.onResume(); say("RESUMED at $frame"); running = true; view.invalidate() }
    override fun onPause() { super.onPause(); say("PAUSED at $frame"); running = false }
    override fun onDestroy() { super.onDestroy(); say("CLOSED"); socket?.close() }

    override fun dispatchKeyEvent(e: KeyEvent): Boolean {
        say("KEY ${if (e.action == KeyEvent.ACTION_DOWN) "down" else "up"} ${e.keyCode}")
        if (e.keyCode == KeyEvent.KEYCODE_BACK) { if (e.action == KeyEvent.ACTION_UP) { ownMenu = !ownMenu; say("OWN MENU $ownMenu") }; return true }
        return true
    }
}
