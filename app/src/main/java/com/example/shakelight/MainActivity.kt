package com.example.shakelight

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // No permission prompts at launch. The two buttons on the main screen grant
        // Activity recognition and the battery optimization exemption when you want them.
        setContent { AppRoot() }
    }

    override fun onStart() {
        super.onStart()
        Engine.setUiVisible(true)
    }

    override fun onStop() {
        // The white "Screen" light only makes sense while the app is visible.
        if (Store.config.value.mode == Mode.SCREEN) Torch.turnOff()
        Engine.setUiVisible(false)
        super.onStop()
    }
}
