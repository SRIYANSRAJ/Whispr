package com.example.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.model.DictationPhase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sin

class FloatingPillService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var coordinator: DictationCoordinator
    private lateinit var windowManager: WindowManager
    private var pillView: FloatingPillView? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    override fun onCreate() {
        super.onCreate()
        coordinator = WhisprGraph.coordinator(this)
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager

        createNotificationChannel()
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        if (!Settings.canDrawOverlays(this)) {
            coordinator.logDiag("Overlay permission missing; stopping FloatingPillService.")
            stopSelf()
            return
        }

        attachOverlayPill()
        observeCoordinatorState()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        pillView?.let { view ->
            runCatching { windowManager.removeView(view) }
        }
        pillView = null
        scope.cancel()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachOverlayPill() {
        val density = resources.displayMetrics.density
        val widthPx = (176 * density).toInt()
        val heightPx = (48 * density).toInt()
        val screenWidth = resources.displayMetrics.widthPixels
        val screenHeight = resources.displayMetrics.heightPixels

        val savedPrefs = coordinator.currentLocalPrefs
        val initialX = if (savedPrefs.pillOffsetX != Int.MIN_VALUE) {
            savedPrefs.pillOffsetX
        } else {
            (screenWidth - widthPx) / 2
        }
        val initialY = if (savedPrefs.pillOffsetY != Int.MIN_VALUE) {
            savedPrefs.pillOffsetY
        } else {
            screenHeight - heightPx - (88 * density).toInt()
        }

        val params = WindowManager.LayoutParams(
            widthPx,
            heightPx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = initialX
            y = initialY
        }
        layoutParams = params

        val view = FloatingPillView(
            context = this,
            onTouchAction = { action -> handlePillAction(action) },
            onMove = { dx, dy ->
                params.x = (params.x + dx).coerceIn(0, (screenWidth - widthPx).coerceAtLeast(0))
                params.y = (params.y + dy).coerceIn(0, (screenHeight - heightPx).coerceAtLeast(0))
                runCatching { windowManager.updateViewLayout(pillView, params) }
            },
            onDragFinished = {
                scope.launch {
                    coordinator.localPrefsRepo.setPillOffset(params.x, params.y)
                }
            }
        )
        pillView = view
        windowManager.addView(view, params)
    }

    private fun observeCoordinatorState() {
        scope.launch {
            coordinator.phase.collectLatest { phase ->
                pillView?.updatePhase(phase)
            }
        }
        scope.launch {
            coordinator.waveformBars.collectLatest { bars ->
                pillView?.updateBars(bars)
            }
        }
        scope.launch {
            while (true) {
                val p = coordinator.phase.value
                if (p is DictationPhase.Recording || p.isBusy) {
                    pillView?.invalidate()
                }
                delay(45L)
            }
        }
    }

    private enum class PillTouchAction {
        PRESS_DOWN,
        RELEASE_SHORT,
        RELEASE_HOLD,
        LOCK_HANDS_FREE,
        UNLOCK_AND_STOP,
    }

    private var pendingShortTapJob: kotlinx.coroutines.Job? = null

    private fun handlePillAction(action: PillTouchAction) {
        when (action) {
            PillTouchAction.PRESS_DOWN -> {
                pendingShortTapJob?.cancel()
                pendingShortTapJob = null
                if (coordinator.phase.value is DictationPhase.Idle || coordinator.phase.value is DictationPhase.Error) {
                    coordinator.startRecording(fromOverlay = true, handsFreeLocked = false)
                }
            }
            PillTouchAction.LOCK_HANDS_FREE -> {
                pendingShortTapJob?.cancel()
                pendingShortTapJob = null
                val cur = coordinator.phase.value
                if (cur is DictationPhase.Recording) {
                    coordinator.setHandsFreeLocked(true)
                } else if (cur is DictationPhase.Idle || cur is DictationPhase.Error) {
                    coordinator.startRecording(fromOverlay = true, handsFreeLocked = true)
                }
            }
            PillTouchAction.RELEASE_SHORT -> {
                if (coordinator.currentConfig.handsFree) {
                    pendingShortTapJob?.cancel()
                    pendingShortTapJob = scope.launch {
                        delay(320L)
                        if (coordinator.phase.value is DictationPhase.Recording) {
                            coordinator.stopRecordingAndProcess()
                        }
                    }
                } else if (coordinator.phase.value is DictationPhase.Recording) {
                    coordinator.stopRecordingAndProcess()
                }
            }
            PillTouchAction.RELEASE_HOLD,
            PillTouchAction.UNLOCK_AND_STOP -> {
                pendingShortTapJob?.cancel()
                pendingShortTapJob = null
                if (coordinator.phase.value is DictationPhase.Recording) {
                    coordinator.stopRecordingAndProcess()
                }
            }
        }
    }

    private fun createNotificationChannel() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.pill_notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.pill_notification_channel_desc)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = Intent(this, FloatingPillService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_whispr_mic)
            .setContentTitle(getString(R.string.pill_notification_title))
            .setContentText(getString(R.string.pill_notification_text))
            .setContentIntent(openPending)
            .addAction(0, "Stop pill", stopPending)
            .setOngoing(true)
            .build()
    }

    private inner class FloatingPillView(
        context: Context,
        private val onTouchAction: (PillTouchAction) -> Unit,
        private val onMove: (Int, Int) -> Unit,
        private val onDragFinished: () -> Unit,
    ) : View(context) {

        private val density = context.resources.displayMetrics.density
        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F1118")
            style = Paint.Style.FILL
        }
        private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#2B3044")
            style = Paint.Style.STROKE
            strokeWidth = 1.5f * density
        }
        private val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#7579F7")
            style = Paint.Style.FILL
        }
        private val badgeBarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F1118")
            strokeCap = Paint.Cap.ROUND
            strokeWidth = 2.6f * density
        }
        private val meterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#8C92A8")
            strokeCap = Paint.Cap.ROUND
            strokeWidth = 4.2f * density
        }
        private val rect = RectF()

        private var phase: DictationPhase = DictationPhase.Idle
        private var bars: List<Float> = List(9) { 0.08f }

        private var downRawX = 0f
        private var downRawY = 0f
        private var lastRawX = 0f
        private var lastRawY = 0f
        private var downTimeMs = 0L
        private var lastShortTapUpMs = 0L
        private var isDragging = false

        fun updatePhase(newPhase: DictationPhase) {
            phase = newPhase
            invalidate()
        }

        fun updateBars(sourceBars: List<Float>) {
            val tail = sourceBars.takeLast(9)
            bars = if (tail.size == 9) tail else List(9) { 0.08f }
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            val inset = 1.5f * density
            rect.set(inset, inset, w - inset, h - inset)
            val radius = h / 2f

            borderPaint.color = when (phase) {
                is DictationPhase.Recording -> Color.parseColor("#7579F7")
                else -> if (phase.isBusy) Color.parseColor("#5EEAD4") else Color.parseColor("#2B3044")
            }

            canvas.drawRoundRect(rect, radius, radius, bgPaint)
            canvas.drawRoundRect(rect, radius, radius, borderPaint)

            // Left circular Whispr emblem
            val badgeRadius = 15f * density
            val badgeCx = 24f * density
            val badgeCy = h / 2f
            canvas.drawCircle(badgeCx, badgeCy, badgeRadius, badgePaint)

            val emblemHeights = floatArrayOf(4f, 8f, 11f, 7f, 3.5f)
            for (i in 0 until 5) {
                val x = badgeCx - (7f * density) + i * (3.5f * density)
                val half = emblemHeights[i] * 0.65f * density
                canvas.drawLine(x, badgeCy - half, x, badgeCy + half, badgeBarPaint)
            }

            // 9 live waveform bars
            val startX = 56f * density
            val stepX = 11.5f * density
            val now = SystemClock.uptimeMillis()
            meterPaint.color = when {
                phase is DictationPhase.Recording -> Color.parseColor("#7579F7")
                phase.isBusy -> Color.parseColor("#5EEAD4")
                else -> Color.parseColor("#3A4060")
            }

            for (i in 0 until 9) {
                val level = when {
                    phase is DictationPhase.Recording -> bars.getOrElse(i) { 0.1f }.coerceIn(0.1f, 1f)
                    phase.isBusy -> (0.22f + 0.25f * abs(sin(now / 220.0 + i * 0.45))).toFloat()
                    else -> 0.12f
                }
                val halfBar = (2.2f + level * 12f) * density
                val x = startX + i * stepX
                canvas.drawLine(x, badgeCy - halfBar, x, badgeCy + halfBar, meterPaint)
            }
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            val handsFreeEnabled = coordinator.currentConfig.handsFree
            val touchSlop = 10f * density

            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    lastRawX = event.rawX
                    lastRawY = event.rawY
                    downTimeMs = SystemClock.uptimeMillis()
                    isDragging = false

                    val cur = phase
                    if (cur is DictationPhase.Recording && cur.isHandsFreeLocked) {
                        onTouchAction(PillTouchAction.UNLOCK_AND_STOP)
                        return true
                    }
                    if (cur is DictationPhase.Idle || cur is DictationPhase.Error) {
                        if (handsFreeEnabled && (downTimeMs - lastShortTapUpMs) < 700L) {
                            onTouchAction(PillTouchAction.LOCK_HANDS_FREE)
                        } else {
                            onTouchAction(PillTouchAction.PRESS_DOWN)
                        }
                    }
                    return true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dxTotal = event.rawX - downRawX
                    val dyTotal = event.rawY - downRawY
                    if (!isDragging && (abs(dxTotal) > touchSlop || abs(dyTotal) > touchSlop)) {
                        isDragging = true
                        if (phase is DictationPhase.Recording && !(phase as DictationPhase.Recording).isHandsFreeLocked) {
                            coordinator.cancelRecording()
                        }
                    }
                    if (isDragging) {
                        onMove((event.rawX - lastRawX).toInt(), (event.rawY - lastRawY).toInt())
                    }
                    lastRawX = event.rawX
                    lastRawY = event.rawY
                    return true
                }

                MotionEvent.ACTION_UP,
                MotionEvent.ACTION_CANCEL -> {
                    if (isDragging) {
                        onDragFinished()
                        isDragging = false
                        return true
                    }
                    val cur = phase
                    if (cur is DictationPhase.Recording) {
                        if (cur.isHandsFreeLocked) {
                            // Locked via double-tap; stay recording until next tap
                            return true
                        }
                        val heldMs = SystemClock.uptimeMillis() - downTimeMs
                        if (heldMs < 300L) {
                            lastShortTapUpMs = SystemClock.uptimeMillis()
                            onTouchAction(PillTouchAction.RELEASE_SHORT)
                        } else {
                            onTouchAction(PillTouchAction.RELEASE_HOLD)
                        }
                    }
                    return true
                }
            }
            return super.onTouchEvent(event)
        }
    }

    companion object {
        private const val CHANNEL_ID = "voxa_pill_channel"
        private const val NOTIFICATION_ID = 4201
        private const val ACTION_STOP = "com.example.action.STOP_PILL"

        fun start(context: Context) {
            val intent = Intent(context, FloatingPillService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, FloatingPillService::class.java))
        }
    }
}
