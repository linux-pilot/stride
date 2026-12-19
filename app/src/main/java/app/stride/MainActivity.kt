package app.stride

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import app.stride.ui.StrideApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { StrideApp() }
    }

    override fun onStart() {
        super.onStart()
        stride.updater.onReturn()
        stride.updater.checkIfDue()
    }

    override fun onStop() {
        super.onStop()
        // Leaving the app is the least disruptive moment to install a downloaded update.
        if (!isChangingConfigurations) stride.updater.installInBackground()
    }
}
