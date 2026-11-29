package com.mmusic.app

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Build
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient

class MainActivity : Activity() {

    private lateinit var webView: WebView
    private var mediaPlayer: MediaPlayer? = null

    private var currentTitle: String = "M Music"
    private var currentArtist: String = "Unknown Artist"
    private var currentArtUrl: String = ""

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        webView = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
            webViewClient = WebViewClient()
            webChromeClient = WebChromeClient()
            addJavascriptInterface(NativePlayerBridge(), "Android")
        }
        setContentView(webView)

        startPlaybackService()
        webView.loadUrl("https://wave-music-9zbc.onrender.com/")
    }

    private fun startPlaybackService() {
        try {
            val intent = Intent(this, PlaybackService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(intent)
            } else {
                startService(intent)
            }
        } catch (_: Exception) {
        }
    }

    private fun playDirectAudio(audioUrl: String) {
        try {
            mediaPlayer?.release()
            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                setDataSource(audioUrl.trim())
                setOnPreparedListener { it.start() }
                prepareAsync()
            }
        } catch (_: Exception) {
        }
    }

    inner class NativePlayerBridge {

        @JavascriptInterface
        fun play(audioUrl: String, title: String, artist: String, artUrl: String) {
            if (audioUrl.isBlank()) return
            runOnUiThread {
                startPlaybackService()
                currentTitle = title.ifBlank { "M Music" }
                currentArtist = artist.ifBlank { "Unknown Artist" }
                currentArtUrl = artUrl
                playDirectAudio(audioUrl)
            }
        }

        @JavascriptInterface
        fun pause() {
            runOnUiThread {
                try {
                    if (mediaPlayer?.isPlaying == true) {
                        mediaPlayer?.pause()
                    }
                } catch (_: Exception) {
                }
            }
        }

        @JavascriptInterface
        fun resume() {
            runOnUiThread {
                try {
                    mediaPlayer?.start()
                } catch (_: Exception) {
                }
            }
        }

        @JavascriptInterface
        fun seek(positionMs: Long) {
            runOnUiThread {
                try {
                    mediaPlayer?.seekTo(positionMs.coerceAtLeast(0L).toInt())
                } catch (_: Exception) {
                }
            }
        }

        @JavascriptInterface
        fun state(): String {
            val mp = mediaPlayer ?: return """{"playing":false,"positionMs":0,"durationMs":0}"""
            val playing = try { mp.isPlaying } catch (_: Exception) { false }
            val pos = try { mp.currentPosition.coerceAtLeast(0) } catch (_: Exception) { 0 }
            val dur = try { mp.duration.coerceAtLeast(0) } catch (_: Exception) { 0 }
            val safeTitle = currentTitle.replace("\"", "\\\"")
            val safeArtist = currentArtist.replace("\"", "\\\"")
            return """{"playing":$playing,"positionMs":$pos,"durationMs":$dur,"title":"$safeTitle","artist":"$safeArtist"}"""
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (::webView.isInitialized && webView.canGoBack()) {
            webView.goBack()
        } else {
            @Suppress("DEPRECATION")
            super.onBackPressed()
        }
    }

    override fun onDestroy() {
        try {
            mediaPlayer?.release()
            mediaPlayer = null
        } catch (_: Exception) {
        }
        super.onDestroy()
    }
}
