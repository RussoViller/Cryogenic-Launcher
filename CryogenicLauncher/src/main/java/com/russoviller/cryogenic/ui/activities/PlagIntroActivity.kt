package com.russoviller.cryogenic.ui.activities

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.FrameLayout
import android.widget.VideoView

/** Intro do Plag Launcher, com botão para pular. Sem o vídeo, abre o launcher direto. */
class PlagIntroActivity : Activity() {
    private var done = false
    private var video: VideoView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = resources.getIdentifier("plag_intro", "raw", packageName)
        if (id == 0) {
            openLauncher()
            return
        }
        val player = VideoView(this)
        video = player
        val skip = Button(this).apply {
            text = "Pular ▶▶"
            setOnClickListener { openLauncher() }
        }
        val root = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            addView(player, FrameLayout.LayoutParams(-1, -1, Gravity.CENTER))
            addView(skip, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.END).apply { setMargins(0, 0, 48, 48) })
        }
        setContentView(root)
        player.setOnCompletionListener { openLauncher() }
        player.setOnErrorListener { _, _, _ -> openLauncher(); true }
        player.setVideoURI(Uri.parse("android.resource://$packageName/$id"))
        player.start()
    }

    override fun onResume() {
        super.onResume()
        video?.start()
    }

    private fun openLauncher() {
        if (done) return
        done = true
        startActivity(Intent(this, SplashActivity::class.java))
        finish()
    }
}
