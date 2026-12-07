package app.ninehundreds

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import app.ninehundreds.ui.AppRoot
import app.ninehundreds.ui.theme.NineTheme

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        handleIntent(intent)
        // A listener instead of overriding onNewIntent (its signature changed between versions).
        addOnNewIntentListener { handleIntent(it) }
        setContent {
            NineTheme {
                AppRoot(vm)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        vm.onResume()
    }

    /** The "Log" button of the time's-up notification opens the log form. */
    private fun handleIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_OPEN_LOG, false) == true) {
            vm.openLog()
            intent.removeExtra(EXTRA_OPEN_LOG)
        }
    }

    companion object {
        const val EXTRA_OPEN_LOG = "open_log"
    }
}
