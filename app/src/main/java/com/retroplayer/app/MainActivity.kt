package com.retroplayer.app

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/** RetroPlayer library entry screen. */
class MainActivity : Activity() {
    private lateinit var selectedFile: TextView
    private val openVideoRequest = 1001
    private var useFfmpegTest = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val background = android.graphics.Color.rgb(13, 15, 20)
        val white = android.graphics.Color.WHITE
        val muted = android.graphics.Color.rgb(170, 178, 190)
        window.statusBarColor = background
        window.navigationBarColor = background

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(32, 32, 32, 32)
            setBackgroundColor(background)
        }
        val title = TextView(this).apply {
            text = "RETROPLAYER"; textSize = 28f
            setTextColor(white); gravity = Gravity.CENTER; letterSpacing = 0.12f
        }
        val subtitle = TextView(this).apply {
            text = "Your videos. A better way to watch."
            textSize = 14f; setTextColor(muted); gravity = Gravity.CENTER
            setPadding(0, 12, 0, 28)
        }
        val choose = Button(this).apply {
            text = "Play with Media3"; isAllCaps = false
            setOnClickListener { launchVideoPicker(false) }
        }
        val ffmpegTest = Button(this).apply {
            text = "Test native FFmpeg (Step 1)"; isAllCaps = false
            setOnClickListener { launchVideoPicker(true) }
        }
        selectedFile = TextView(this).apply {
            text = "Choose a video stored on your device"
            textSize = 13f; setTextColor(muted); gravity = Gravity.CENTER
            setPadding(0, 24, 0, 0)
        }
        val status = TextView(this).apply {
            text = "0.3.0-alpha2 · Native core initialization test"
            textSize = 11f; setTextColor(muted); gravity = Gravity.CENTER
            setPadding(0, 48, 0, 0)
        }
        fun fullWidth() = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        layout.addView(title, fullWidth())
        layout.addView(subtitle, fullWidth())
        layout.addView(choose, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))
        layout.addView(ffmpegTest, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))
        layout.addView(selectedFile, fullWidth())
        layout.addView(status, fullWidth())
        setContentView(layout)
    }

    private fun launchVideoPicker(ffmpegTest: Boolean) {
        useFfmpegTest = ffmpegTest
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "video/*"
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
        startActivityForResult(intent, openVideoRequest)
    }

    @Deprecated("Kept for compatibility with the initial app shell.")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == openVideoRequest && resultCode == RESULT_OK) {
            val uri: Uri = data?.data ?: return
            try {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: SecurityException) {
                // Some document providers only grant temporary access.
            }
            val name = uri.lastPathSegment?.substringAfterLast('/') ?: "Selected video"
            selectedFile.text = "Selected: $name"
            startActivity(Intent(this, PlayerActivity::class.java).apply {
                this.data = uri
                putExtra(PlayerActivity.EXTRA_FFMPEG_STEP1, useFfmpegTest)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            })
        }
    }
}
