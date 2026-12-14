package app.icenux.wpview.sample

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import app.icenux.wpview.WpView
import app.icenux.wpview.contract.ViewerItem
import app.icenux.wpview.contract.WpViewCallbacks
import app.icenux.wpview.contract.WpViewState
import coil3.ImageLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Shows [WpView] over locally generated mock photos. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val mockDir = File(cacheDir, "mock")
        setContent {
            val imageLoader = remember { ImageLoader.Builder(this).build() }
            var items by remember { mutableStateOf(emptyList<ViewerItem>()) }
            var index by rememberSaveable { mutableIntStateOf(0) }
            LaunchedEffect(Unit) {
                items = withContext(Dispatchers.IO) { MockMedia.generate(mockDir) }
            }
            WpView(
                state = WpViewState(items = items, index = index, itemState = emptyMap()),
                callbacks = WpViewCallbacks(
                    onIndexChange = { index = it },
                    onClose = { finish() },
                ),
                imageLoader = imageLoader,
            )
        }
    }
}
