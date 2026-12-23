package com.blow2unlock.app

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Bundle
import android.os.Process
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.content.Context
import android.os.SystemClock
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

class MainActivity : Activity() {
    private lateinit var candleView: CandleView
    private lateinit var status: TextView
    private lateinit var listenButton: Button
    private var detector: BlowDetector? = null
    private val requestMic = 41

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(8, 8, 12)
        window.navigationBarColor = Color.rgb(8, 8, 12)
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(28, 30, 28, 30)
            setBackgroundColor(Color.rgb(8, 8, 12))
        }
        val heading = TextView(this).apply {
            text = "BLOW2UNLOCK"
            textSize = 19f
            letterSpacing = 0.24f
            setTextColor(Color.rgb(232, 221, 202))
            gravity = Gravity.CENTER
        }
        val subheading = TextView(this).apply {
            text = "A little breath. A little magic."
            textSize = 13f
            setTextColor(Color.rgb(145, 137, 128))
            gravity = Gravity.CENTER
        }
        candleView = CandleView(this)
        status = TextView(this).apply {
            text = "Tap Start listening, then gently blow toward your phone."
            textSize = 14f
            setTextColor(Color.rgb(194, 184, 170))
            gravity = Gravity.CENTER
            setPadding(8, 12, 8, 18)
        }
        listenButton = Button(this).apply {
            text = "START LISTENING"
            setOnClickListener { startOrStop() }
        }
        val demoButton = Button(this).apply {
            text = "TRY THE ANIMATION"
            setOnClickListener { candleView.extinguish(); status.text = "Demo: candle extinguished. Tap the candle to relight." }
        }
        root.addView(heading, LinearLayout.LayoutParams(-1, -2))
        root.addView(subheading, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 8 })
        root.addView(candleView, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(status, LinearLayout.LayoutParams(-1, -2))
        root.addView(listenButton, LinearLayout.LayoutParams(-1, -2))
        root.addView(demoButton, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 8 })
        setContentView(root)
    }

    private fun startOrStop() {
        if (detector != null) {
            detector?.stop(); detector = null
            listenButton.text = "START LISTENING"
            status.text = "Listening stopped."
            return
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), requestMic)
            return
        }
        detector = BlowDetector(onBlow = {
            runOnUiThread {
                candleView.extinguish()
                status.text = "I felt a puff! Candle extinguished. Tap the candle to relight."
                detector?.stop(); detector = null
                listenButton.text = "START LISTENING"
            }
        }, onLevel = { level ->
            runOnUiThread { if (detector != null) status.text = "Listening… input level ${(level * 100).toInt()}%" }
        }).also { it.start() }
        listenButton.text = "STOP LISTENING"
        status.text = "Listening… gently blow toward the microphone."
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == requestMic && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) startOrStop()
        else status.text = "Microphone permission is needed for blow detection."
    }

    override fun onDestroy() { detector?.stop(); detector = null; super.onDestroy() }
}

private class BlowDetector(private val onBlow: () -> Unit, private val onLevel: (Double) -> Unit) {
    @Volatile private var running = false
    private var recorder: AudioRecord? = null
    private var worker: Thread? = null

    fun start() {
        if (running) return
        val rate = 16000
        val minBuffer = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (minBuffer <= 0) return
        val audio = AudioRecord(MediaRecorder.AudioSource.MIC, rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, max(minBuffer, 4096))
        if (audio.state != AudioRecord.STATE_INITIALIZED) { audio.release(); return }
        recorder = audio; running = true
        worker = Thread {
            Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
            val samples = ShortArray(1024)
            var consecutive = 0
            var lastTrigger = 0L
            try {
                audio.startRecording()
                while (running) {
                    val count = audio.read(samples, 0, samples.size)
                    if (count <= 0) continue
                    var sum = 0.0; var crossings = 0
                    for (i in 0 until count) {
                        val v = samples[i].toInt()
                        sum += v.toDouble() * v
                        if (i > 0 && ((samples[i - 1] < 0 && samples[i] >= 0) || (samples[i - 1] >= 0 && samples[i] < 0))) crossings++
                    }
                    val rms = sqrt(sum / count) / 32768.0
                    val zcr = crossings.toDouble() / count
                    onLevel(rms.coerceIn(0.0, 1.0))
                    // Prototype heuristic only: nearby speech/noise can trigger; tune per device.
                    val puffLike = rms > 0.055 && zcr > 0.055 && zcr < 0.42
                    consecutive = if (puffLike) consecutive + 1 else max(0, consecutive - 1)
                    val now = SystemClock.elapsedRealtime()
                    if (consecutive >= 3 && now - lastTrigger > 1800) {
                        lastTrigger = now; consecutive = 0; onBlow(); break
                    }
                }
            } catch (_: Exception) { /* Audio device may be unavailable or interrupted. */ }
            finally { try { if (audio.recordingState == AudioRecord.RECORDSTATE_RECORDING) audio.stop() } catch (_: Exception) {} }
        }.also { it.start() }
    }

    fun stop() {
        running = false
        try { recorder?.let { if (it.recordingState == AudioRecord.RECORDSTATE_RECORDING) it.stop() } } catch (_: Exception) {}
        try { worker?.join(400) } catch (_: InterruptedException) { Thread.currentThread().interrupt() }
        recorder?.release(); recorder = null; worker = null
    }
}

private class CandleView(context: Context) : View(context) {
    private val wax = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(224, 205, 177) }
    private val wick = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(55, 42, 34); strokeWidth = 5f; strokeCap = Paint.Cap.ROUND }
    private val flameOuter = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 139, 37) }
    private val flameInner = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 224, 133) }
    private val smokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(100, 190, 190, 190); style = Paint.Style.STROKE; strokeWidth = 5f }
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(25, 255, 160, 55) }
    private var lit = true
    private var extinguishedAt = 0L

    init { setOnClickListener { lit = true; invalidate() } }
    fun extinguish() { lit = false; extinguishedAt = SystemClock.elapsedRealtime(); invalidate() }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f; val base = height * 0.76f
        val candleW = width * 0.22f; val candleH = height * 0.34f
        if (lit) canvas.drawCircle(cx, base - candleH * 0.65f, candleW * 2.5f, glow)
        val body = RectF(cx - candleW / 2, base - candleH, cx + candleW / 2, base)
        canvas.drawRoundRect(body, 13f, 13f, wax)
        canvas.drawLine(cx, base - candleH - 1, cx, base - candleH + 13, wick)
        if (lit) {
            val flame = Path().apply { moveTo(cx, base - candleH - 10); cubicTo(cx - candleW * 0.9f, base - candleH - 45, cx - candleW * 0.1f, base - candleH - 88, cx + 2, base - candleH - 105); cubicTo(cx + candleW * 0.5f, base - candleH - 70, cx + candleW * 0.85f, base - candleH - 38, cx, base - candleH - 10); close() }
            canvas.drawPath(flame, flameOuter)
            val inner = Path().apply { moveTo(cx, base - candleH - 14); cubicTo(cx - 10, base - candleH - 42, cx + 5, base - candleH - 60, cx + 2, base - candleH - 70); cubicTo(cx + 23, base - candleH - 42, cx + 16, base - candleH - 25, cx, base - candleH - 14); close() }
            canvas.drawPath(inner, flameInner)
        } else {
            val elapsed = (SystemClock.elapsedRealtime() - extinguishedAt).coerceAtMost(1800).toFloat()
            if (elapsed < 1800) {
                val p = Path().apply { moveTo(cx, base - candleH - 8); cubicTo(cx - 22, base - candleH - 35 - elapsed * 0.025f, cx + 28, base - candleH - 55 - elapsed * 0.04f, cx + 7, base - candleH - 90 - elapsed * 0.05f) }
                canvas.drawPath(p, smokePaint)
                postInvalidateDelayed(50)
            }
        }
        val hint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(130, 121, 111); textSize = 13f; textAlign = Paint.Align.CENTER }
        canvas.drawText(if (lit) "BLOW GENTLY TO EXTINGUISH" else "TAP THE CANDLE TO RELIGHT", cx, height * 0.9f, hint)
    }
}
