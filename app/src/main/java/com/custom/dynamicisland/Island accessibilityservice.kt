package com.custom.dynamicisland

import android.accessibilityservice.AccessibilityService
import android.animation.ValueAnimator
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.ClipDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.dynamicanimation.animation.DynamicAnimation
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce
import java.util.Locale

class IslandAccessibilityService : AccessibilityService() {

    private lateinit var windowManager: WindowManager
    private lateinit var rootContainer: FrameLayout
    private lateinit var islandCard: FrameLayout
    private lateinit var bgArtView: ImageView
    private lateinit var bgScrim: View

    private lateinit var compactRow: LinearLayout
    private lateinit var miniArt: ImageView
    private lateinit var miniWave: TextView

    private lateinit var expandedColumn: LinearLayout
    private lateinit var bigArt: ImageView
    private lateinit var songTitle: TextView
    private lateinit var songArtist: TextView
    private lateinit var timeElapsed: TextView
    private lateinit var timeTotal: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var btnPlayPause: TextView

    private var isExpanded = false
    private var hasActiveMedia = false
    private var sizeAnimator: ValueAnimator? = null
    private val handler = Handler(Looper.getMainLooper())

    private val updateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                "com.custom.dynamicisland.MEDIA_UPDATE" -> {
                    val wasInactive = !hasActiveMedia
                    hasActiveMedia = true
                    val title = intent.getStringExtra("title") ?: ""
                    val artist = intent.getStringExtra("artist") ?: ""
                    val duration = intent.getLongExtra("duration", 0L)
                    val position = intent.getLongExtra("position", 0L)
                    val isPlaying = intent.getBooleanExtra("isPlaying", false)
                    val artBytes = intent.getByteArrayExtra("artBytes")

                    updateMediaUI(title, artist, position, duration, isPlaying, artBytes)
                    if (wasInactive && !isExpanded) collapseCard()
                }
                "com.custom.dynamicisland.MEDIA_STOPPED" -> {
                    hasActiveMedia = false
                    miniArt.visibility = View.GONE
                    miniWave.visibility = View.GONE
                    if (!isExpanded) collapseCard()
                }
                "com.custom.dynamicisland.NEW_NOTIFICATION" -> {
                    if (!hasActiveMedia) {
                        val title = intent.getStringExtra("title") ?: return
                        val text = intent.getStringExtra("text") ?: ""
                        songTitle.text = title
                        songArtist.text = text
                        expandCard()
                        handler.removeCallbacksAndMessages(null)
                        handler.postDelayed({ collapseCard() }, 4000)
                    }
                }
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        buildRichIslandView()

        val filter = IntentFilter().apply {
            addAction("com.custom.dynamicisland.MEDIA_UPDATE")
            addAction("com.custom.dynamicisland.MEDIA_STOPPED")
            addAction("com.custom.dynamicisland.NEW_NOTIFICATION")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(updateReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(updateReceiver, filter)
        }
    }

    private fun buildRichIslandView() {
        val d = resources.displayMetrics.density
        rootContainer = FrameLayout(this)

        islandCard = FrameLayout(this).apply {
            setLayerType(View.LAYER_TYPE_HARDWARE, null)
            clipToOutline = true
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#141416"))
                cornerRadius = 28f * d
            }
            elevation = 14f * d
        }

        bgArtView = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            alpha = 0f
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                setRenderEffect(RenderEffect.createBlurEffect(45f, 45f, Shader.TileMode.CLAMP))
            }
        }
        bgScrim = View(this).apply {
            setBackgroundColor(Color.parseColor("#88000000"))
            alpha = 0f
        }
        islandCard.addView(bgArtView, FrameLayout.LayoutParams(-1, -1))
        islandCard.addView(bgScrim, FrameLayout.LayoutParams(-1, -1))

        compactRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding((8 * d).toInt(), 0, (10 * d).toInt(), 0)
        }
        miniArt = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            clipToOutline = true
            background = GradientDrawable().apply { cornerRadius = 10f * d }
            visibility = View.GONE
        }
        val spacer = View(this)
        miniWave = TextView(this).apply {
            text = "ılılı"
            setTextColor(Color.parseColor("#A7F3D0"))
            textSize = 11f
            visibility = View.GONE
        }
        compactRow.addView(miniArt, LinearLayout.LayoutParams((20 * d).toInt(), (20 * d).toInt()))
        compactRow.addView(spacer, LinearLayout.LayoutParams(0, 1, 1f))
        compactRow.addView(miniWave)
        islandCard.addView(compactRow, FrameLayout.LayoutParams(-1, (32 * d).toInt()))

        expandedColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            alpha = 0f
            visibility = View.GONE
            setPadding((16 * d).toInt(), (14 * d).toInt(), (16 * d).toInt(), (14 * d).toInt())
        }

        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        bigArt = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            clipToOutline = true
            background = GradientDrawable().apply {
                setColor(Color.DKGRAY)
                cornerRadius = 14f * d
            }
        }
        val textCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((12 * d).toInt(), 0, 0, 0)
        }
        songTitle = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            text = "Realme Dynamic Island"
        }
        songArtist = TextView(this).apply {
            setTextColor(Color.parseColor("#D1D5DB"))
            textSize = 13f
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            text = "Tap to collapse"
        }
        textCol.addView(songTitle)
        textCol.addView(songArtist)
        topRow.addView(bigArt, LinearLayout.LayoutParams((54 * d).toInt(), (54 * d).toInt()))
        topRow.addView(textCol, LinearLayout.LayoutParams(0, -2, 1f))
        expandedColumn.addView(topRow)

        val progRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, (14 * d).toInt(), 0, (10 * d).toInt())
        }
        timeElapsed = TextView(this).apply {
            text = "00:00"
            setTextColor(Color.parseColor("#E5E7EB"))
            textSize = 11f
        }

        val trackBg = GradientDrawable().apply {
            setColor(Color.parseColor("#44FFFFFF"))
            cornerRadius = 4f * d
        }
        val progressFill = ClipDrawable(
            GradientDrawable().apply {
                setColor(Color.WHITE)
                cornerRadius = 4f * d
            },
            Gravity.START,
            ClipDrawable.HORIZONTAL
        )
        progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 1000
            progress = 0
            progressDrawable = LayerDrawable(arrayOf(trackBg, progressFill))
        }

        timeTotal = TextView(this).apply {
            text = "00:00"
            setTextColor(Color.parseColor("#E5E7EB"))
            textSize = 11f
        }
        progRow.addView(timeElapsed)
        val barParams = LinearLayout.LayoutParams(0, (4 * d).toInt(), 1f).apply {
            setMargins((10 * d).toInt(), 0, (10 * d).toInt(), 0)
        }
        progRow.addView(progressBar, barParams)
