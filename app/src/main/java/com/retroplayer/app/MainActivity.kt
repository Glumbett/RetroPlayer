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

/** Initial app shell. The Libretro playback engine is not integrated yet. */
class MainActivity : Activity() {
    private lateinit var selectedFile: TextView
    private val openVideoRequest = 1001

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
            text = "A standalone video player with RetroArch shader support"
            textSize = 14f; setTextColor(muted); gravity = Gravity.CENTER
            setPadding(0, 12, 0, 28)
        }
        val choose = Button(this).apply {
            text = "Choose video"; isAllCaps = false
            setOnClickListener { launchVideoPicker() }
        }
        selectedFile = TextView(this).apply {
            text = "No video selected"; textSize = 13f
            setTextColor(muted); gravity = Gravity.CENTER
            setPadding(0, 24, 0, 0)
        }
        val status = TextView(this).apply {
            text = "Development build 0.1.0 · Playback engine not integrated yet"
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
        layout.addView(selectedFile, fullWidth())
        layout.addView(status, fullWidth())
        setContentView(layout)
    }

    private fun launchVideoPicker() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "video/*"
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
        startActivityForResult(intent, openVideoRequest)
    }

    @Deprecated("Kept for minimal scaffold; migrate with playback layer.")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == openVideoRequest && resultCode == RESULT_OK) {
            val uri: Uri = data?.data ?: return
            try {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: SecurityException) { /* Temporary provider grant only. */ }
            selectedFile.text = "Selected: ${uri.lastPathSegment ?: uri}"
        }
    }
}
