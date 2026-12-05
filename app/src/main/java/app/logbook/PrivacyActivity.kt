package app.logbook

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import app.logbook.design.*

/** Shown by Health Connect when you ask why this app wants step access. */
class PrivacyActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LogbookTheme {
                Column(Modifier.fillMaxSize().background(Palette.bg).safeDrawingPadding().padding(Space.lg),
                    verticalArrangement = Arrangement.spacedBy(Space.md)) {
                    Text("How Logbook uses your steps", style = Type.title)
                    Note("Logbook reads your daily step total from Health Connect to show it next to your training and food.")
                    Note("It reads steps only. It does not write anything to Health Connect, and it has no internet " +
                        "permission, so your data never leaves this phone.")
                    Note("You can turn step access off at any time in Health Connect.")
                }
            }
        }
    }
}
