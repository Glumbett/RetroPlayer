package com.retroplayer.app

import android.app.Activity
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import java.io.File
import java.io.FileOutputStream

/** Media3 playback plus an explicit native FFmpeg core-open test mode. */
class PlayerActivity : Activity() {
    companion object {
        const val EXTRA_FFMPEG_STEP1 = "com.retroplayer.app.EXTRA_FFMPEG_STEP1"
    }

    private var player: ExoPlayer? = null
    private lateinit var playerView: PlayerView
    private var nativeBridge: NativeCoreBridge? = null
    private var ffmpegStarted = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val videoUri = intent.data
        if (videoUri == null) {
            Toast.makeText(this, "No video was provided", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        )

        if (intent.getBooleanExtra(EXTRA_FFMPEG_STEP1, false)) {
            runFfmpegStep1(videoUri)
            return
        }

        playerView = PlayerView(this).apply {
            useController = true
            controllerAutoShow = true
            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
            setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
            setBackgroundColor(android.graphics.Color.BLACK)
        }
        setContentView(FrameLayout(this).apply {
            setBackgroundColor(android.graphics.Color.BLACK)
            addView(playerView, FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            ))
        })

        val exoPlayer = ExoPlayer.Builder(this).build()
        player = exoPlayer
        playerView.player = exoPlayer
        exoPlayer.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                Toast.makeText(
                    this@PlayerActivity,
                    "Unable to play this video: ${error.errorCodeName}",
                    Toast.LENGTH_LONG
                ).show()
            }
        })
        exoPlayer.setMediaItem(MediaItem.fromUri(videoUri))
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    private fun runFfmpegStep1(videoUri: android.net.Uri) {
        val status = TextView(this).apply {
            text = "NATIVE FFMPEG DIAGNOSTICS\n\nCopying selected video to app cache…"
            textSize = 14f
            setTextColor(android.graphics.Color.WHITE)
            gravity = android.view.Gravity.CENTER_VERTICAL
            setPadding(24, 24, 24, 24)
            setBackgroundColor(android.graphics.Color.BLACK)
        }
        val scroll = android.widget.ScrollView(this).apply {
            setBackgroundColor(android.graphics.Color.BLACK)
            isFillViewport = true
            addView(status)
        }
        setContentView(scroll)

        Thread {
            val nativeDir = applicationInfo.nativeLibraryDir
            val expectedCore = File(nativeDir, "libffmpeg_libretro_android.so")
            val visibleLibraries = File(nativeDir).listFiles()
                ?.sortedBy { it.name }
                ?.joinToString(separator = "\\n") { "  ${it.name} (${it.length()} bytes)" }
                ?: "(directory missing or unreadable)"
            val diagnosticHeader = buildString {
                appendLine("APP VERSION: ${packageManager.getPackageInfo(packageName, 0).versionName} (${packageManager.getPackageInfo(packageName, 0).longVersionCode})")
                appendLine("PACKAGE: $packageName")
                appendLine("NATIVE LIBRARY DIR: $nativeDir")
                appendLine("EXPECTED CORE: ${expectedCore.absolutePath}")
                appendLine("EXPECTED CORE EXISTS: ${expectedCore.isFile}")
                appendLine("LIBRARIES VISIBLE IN DIRECTORY:")
                appendLine(visibleLibraries)
                appendLine("APK SOURCE: ${applicationInfo.sourceDir}")
                appendLine("SPLIT APKs: ${applicationInfo.splitSourceDirs?.joinToString() ?: "(none)"}")
            }

            try {
                val cachedVideo = File(cacheDir, "retroplayer_ffmpeg_input")
                contentResolver.openInputStream(videoUri).use { input ->
                    requireNotNull(input) { "Android could not open the selected document." }
                    FileOutputStream(cachedVideo).use { output -> input.copyTo(output) }
                }

                if (!expectedCore.isFile) {
                    throw IllegalStateException("FFmpeg core library is not visible in nativeLibraryDir.")
                }

                val bridge = NativeCoreBridge()
                nativeBridge = bridge
                val result = bridge.nativeStart(expectedCore.absolutePath, cachedVideo.absolutePath)
                ffmpegStarted = result != null && result.startsWith("FFmpeg core initialized")
                runOnUiThread {
                    status.text = diagnosticHeader + "\\nNATIVE CORE RESULT:\\n" +
                        (result ?: "Native core returned no status.")
                }
            } catch (error: Exception) {
                runOnUiThread {
                    status.text = diagnosticHeader + "\\nTEST ERROR:\\n" +
                        "${error.message ?: error.javaClass.simpleName}"
                }
            }
        }.start()
    }

    override fun onStop() {
        if (::playerView.isInitialized) playerView.player = null
        player?.release()
        player = null
        if (ffmpegStarted) {
            nativeBridge?.nativeStop()
            ffmpegStarted = false
        }
        super.onStop()
    }
}
