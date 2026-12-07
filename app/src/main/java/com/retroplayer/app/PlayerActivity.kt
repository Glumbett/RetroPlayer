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
import java.util.zip.ZipFile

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
            text = "NATIVE FFMPEG TEST\\n\\nExtracting core from APK…"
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
            val nativeFiles = File(nativeDir).listFiles()
                ?.sortedBy { it.name }
                ?.joinToString(separator = "\\n") { "  ${it.name} (${it.length()} bytes)" }
                ?: "(empty or unreadable)"
            val apkPath = applicationInfo.sourceDir
            val apkEntryName = "lib/arm64-v8a/libffmpeg_libretro_android.so"
            val extractedCore = File(codeCacheDir, "libffmpeg_libretro_android.so")
            var extractionNote = "APK CORE ENTRY: $apkEntryName\\n"

            try {
                // Android may keep native libraries inside base.apk instead of extracting
                // them into nativeLibraryDir. Copy the exact ABI entry to app-private storage.
                ZipFile(apkPath).use { apk ->
                    val entry = apk.getEntry(apkEntryName)
                        ?: throw IllegalStateException("Core entry is missing from base APK: $apkEntryName")
                    apk.getInputStream(entry).use { input ->
                        FileOutputStream(extractedCore).use { output -> input.copyTo(output) }
                    }
                }
                extractedCore.setReadable(true, true)
                extractionNote += "EXTRACTED CORE: ${extractedCore.absolutePath}\\n"
                extractionNote += "EXTRACTED SIZE: ${extractedCore.length()} bytes\\n"

                val cachedVideo = File(cacheDir, "retroplayer_ffmpeg_input")
                contentResolver.openInputStream(videoUri).use { input ->
                    requireNotNull(input) { "Android could not open the selected document." }
                    FileOutputStream(cachedVideo).use { output -> input.copyTo(output) }
                }

                val bridge = NativeCoreBridge()
                nativeBridge = bridge
                val result = bridge.nativeStart(extractedCore.absolutePath, cachedVideo.absolutePath)
                ffmpegStarted = result != null && result.startsWith("FFmpeg core initialized")

                val report = buildString {
                    appendLine("APP VERSION: ${packageManager.getPackageInfo(packageName, 0).versionName} (${packageManager.getPackageInfo(packageName, 0).versionCode})")
                    appendLine("PACKAGE: $packageName")
                    appendLine("APK SOURCE: $apkPath")
                    appendLine("NATIVE LIBRARY DIR: $nativeDir")
                    appendLine("NATIVE LIBRARY DIR CONTENTS:")
                    appendLine(nativeFiles)
                    appendLine(extractionNote)
                    appendLine("NATIVE CORE RESULT:")
                    appendLine(result ?: "Native core returned no status.")
                }
                runOnUiThread { status.text = report }
            } catch (error: Exception) {
                val report = buildString {
                    appendLine("NATIVE FFMPEG TEST FAILED")
                    appendLine("APP VERSION: ${packageManager.getPackageInfo(packageName, 0).versionName}")
                    appendLine("APK SOURCE: $apkPath")
                    appendLine("NATIVE LIBRARY DIR: $nativeDir")
                    appendLine("NATIVE LIBRARY DIR CONTENTS:")
                    appendLine(nativeFiles)
                    appendLine(extractionNote)
                    appendLine("ERROR:")
                    appendLine(error.message ?: error.javaClass.simpleName)
                }
                runOnUiThread { status.text = report }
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
