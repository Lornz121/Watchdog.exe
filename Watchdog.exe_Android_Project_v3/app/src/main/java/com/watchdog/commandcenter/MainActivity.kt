package com.watchdog.commandcenter

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 48, 36, 36)
        }
        layout.addView(TextView(this).apply {
            text = "WATCHDOG.EXE\\nServizio CPU controllato in background"
            textSize = 20f
        })
        layout.addView(Button(this).apply {
            text = "Avvia servizio"
            setOnClickListener {
                val intent = Intent(this@MainActivity, BackgroundService::class.java).setAction(BackgroundService.ACTION_START)
                startForegroundService(intent)
            }
        })
        layout.addView(Button(this).apply {
            text = "Arresta servizio"
            setOnClickListener {
                stopService(Intent(this@MainActivity, BackgroundService::class.java))
            }
        })
        setContentView(layout)
    }
}
