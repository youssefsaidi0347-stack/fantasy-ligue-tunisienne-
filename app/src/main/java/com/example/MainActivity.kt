package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.audio.AudioPreferences
import com.example.audio.StadiumMusicManager
import com.example.ui.FantasyApp
import com.example.ui.theme.FantasyLigueTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.parseColor("#172B4D")),
            navigationBarStyle = SystemBarStyle.dark(Color.parseColor("#101F39")),
        )
        setContent {
            FantasyLigueTheme {
                FantasyApp()
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val settings = AudioPreferences.load(applicationContext)
        StadiumMusicManager.startOrResume(applicationContext, settings)
    }

    override fun onStop() {
        super.onStop()
        StadiumMusicManager.pauseWithFade()
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing) {
            StadiumMusicManager.release()
        }
    }
}
