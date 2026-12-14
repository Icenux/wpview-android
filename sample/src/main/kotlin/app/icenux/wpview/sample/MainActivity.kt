package app.icenux.wpview.sample

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import app.icenux.wpview.WpView
import app.icenux.wpview.contract.Capabilities
import app.icenux.wpview.contract.Direction
import app.icenux.wpview.contract.HasMore
import app.icenux.wpview.contract.ViewerItem
import app.icenux.wpview.contract.WpViewCallbacks
import app.icenux.wpview.contract.WpViewState
import coil3.ImageLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** How many items the sample hands to the viewer at once; more come through `onRequestMore`. */
private const val WINDOW = 10

/**
 * Shows [WpView] over locally generated mock media. Like a real host it owns the index and gives
 * the viewer only a window of the gallery, extending it when the viewer asks.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val mockDir = File(cacheDir, "mock")
        setContent {
            val imageLoader = remember { ImageLoader.Builder(this).build() }
            var all by remember { mutableStateOf(emptyList<ViewerItem>()) }
            // Position in the whole gallery and the window [start, end) shown to the viewer.
            var position by rememberSaveable { mutableIntStateOf(12) }
            var start by rememberSaveable { mutableIntStateOf(10) }
            var end by rememberSaveable { mutableIntStateOf(10 + WINDOW) }
            LaunchedEffect(Unit) {
                all = withContext(Dispatchers.IO) { MockMedia.generate(this@MainActivity, mockDir) }
            }
            val window = if (all.isEmpty()) emptyList() else all.subList(start, end.coerceAtMost(all.size))
            WpView(
                state = WpViewState(
                    items = window,
                    index = position - start,
                    itemState = emptyMap(),
                    capabilities = Capabilities(present = true),
                    hasMore = HasMore(prev = start > 0, next = end < MockMedia.COUNT),
                ),
                callbacks = WpViewCallbacks(
                    onIndexChange = { position = start + it },
                    onRequestMore = { direction ->
                        when (direction) {
                            Direction.Prev -> start = (start - WINDOW).coerceAtLeast(0)
                            Direction.Next -> end = (end + WINDOW).coerceAtMost(MockMedia.COUNT)
                        }
                    },
                    onContextMenu = { id, at ->
                        val text = getString(R.string.sample_context_menu, id, at.x.toInt(), at.y.toInt())
                        Toast.makeText(this, text, Toast.LENGTH_SHORT).show()
                    },
                    onClose = { finish() },
                ),
                imageLoader = imageLoader,
            )
        }
    }
}
