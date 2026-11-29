package com.mmusic.app

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null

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
        connectMediaController()

        // మీ Blogger వెబ్‌సైట్ URL ఇక్కడ పెట్టండి
        webView.loadUrl("https://mmusicofficial.blogspot.com")
    }

    private fun startPlaybackService() {
        val serviceIntent = Intent(this, PlaybackService::class.java)
        ContextCompat.startForegroundService(this, serviceIntent)
    }

    private fun connectMediaController() {
        val sessionToken = SessionToken(this, ComponentName(this, PlaybackService::class.java))
        controllerFuture = MediaController.Builder(this, sessionToken).buildAsync()
        controllerFuture?.addListener({
            mediaController = try {
                controllerFuture?.get()
            } catch (_: Exception) {
                null
            }
        }, MoreExecutors.directExecutor())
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

                val metadata = MediaMetadata.Builder()
                    .setTitle(currentTitle)
                    .setArtist(currentArtist)
                    .build()

                val mediaItem = MediaItem.Builder()
                    .setUri(audioUrl.trim())
                    .setMediaMetadata(metadata)
                    .build()

                mediaController?.apply {
                    setMediaItem(mediaItem)
                    prepare()
                    play()
                }
            }
        }

        @JavascriptInterface
        fun pause() {
            runOnUiThread {
                mediaController?.pause()
            }
        }

        @JavascriptInterface
        fun resume() {
            runOnUiThread {
                mediaController?.play()
            }
        }

        @JavascriptInterface
        fun seek(positionMs: Long) {
            runOnUiThread {
                mediaController?.seekTo(positionMs.coerceAtLeast(0L))
            }
        }

        @JavascriptInterface
        fun state(): String {
            val ctrl = mediaController ?: return """{"playing":false,"positionMs":0,"durationMs":0}"""
            val playing = ctrl.isPlaying
            val pos = ctrl.currentPosition.coerceAtLeast(0L)
            val dur = if (ctrl.duration > 0) ctrl.duration else 0L
            val safeTitle = currentTitle.replace("\"", "\\\"")
            val safeArtist = currentArtist.replace("\"", "\\\"")
            return """{"playing":$playing,"positionMs":$pos,"durationMs":$dur,"title":"$safeTitle","artist":"$safeArtist"}"""
        }
    }

    override fun onBackPressed() {
        if (::webView.isInitialized && webView.canGoBack()) {
            webView.goBack()
        } else {
            super.onBackPressed()
        }
    }

    override fun onDestroy() {
        controllerFuture?.let { MediaController.releaseFuture(it) }
        super.onDestroy()
    }
}
