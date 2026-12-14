package app.icenux.wpview.sample

import android.app.PictureInPictureParams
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
import app.icenux.wpview.contract.FaceBox
import app.icenux.wpview.contract.HasMore
import app.icenux.wpview.contract.ItemState
import app.icenux.wpview.contract.TagOption
import app.icenux.wpview.contract.ViewerItem
import app.icenux.wpview.contract.WpViewCallbacks
import app.icenux.wpview.contract.WpViewState
import coil3.ImageLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** How many items the sample hands to the viewer at once; more come through `onRequestMore`. */
private const val WINDOW = 10

/** Every action of the bottom bar; the sample applies the intents to its own state like a host. */
private val SampleCapabilities = Capabilities(
    rate = true, favorite = true, tag = true, rotate = true, crop = true, delete = true, info = true,
    share = true, present = true, colorLabel = true, edit = true, faces = true, videoFrame = true,
)

private val SampleTags = listOf(TagOption("forest", "Forest"), TagOption("family", "Family"), TagOption("trip", "Trip"))

/** One marked face on every photo, so the face boxes can be tried out. */
private val SampleFaces = listOf(FaceBox("face-1", x = 0.4f, y = 0.3f, w = 0.2f, h = 0.3f, name = "User"))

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
            var itemState by remember { mutableStateOf(emptyMap<String, ItemState>()) }
            // The settings panel is opened by the host; the sample opens it from the context menu.
            var settingsOpen by rememberSaveable { mutableStateOf(false) }
            fun update(id: String, change: (ItemState) -> ItemState) {
                itemState = itemState + (id to change(itemState[id] ?: ItemState(faces = SampleFaces)))
            }
            fun toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_SHORT).show()
            LaunchedEffect(Unit) {
                all = withContext(Dispatchers.IO) { MockMedia.generate(this@MainActivity, mockDir) }
            }
            val window = if (all.isEmpty()) emptyList() else all.subList(start, end.coerceAtMost(all.size))
            WpView(
                state = WpViewState(
                    items = window,
                    index = position - start,
                    itemState = window.associate { it.id to (itemState[it.id] ?: ItemState(faces = SampleFaces)) },
                    capabilities = SampleCapabilities,
                    availableTags = SampleTags,
                    // Shown from the start; the "Hide faces" pill hides them (the viewer keeps that state).
                    showFaces = true,
                    hasMore = HasMore(prev = start > 0, next = end < MockMedia.COUNT),
                    settingsOpen = settingsOpen,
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
                        settingsOpen = true
                    },
                    onSettingsOpenChange = { settingsOpen = it },
                    onClose = { finish() },
                    onRate = { id, value -> update(id) { it.copy(rating = value) } },
                    onFavorite = { id, next -> update(id) { it.copy(favorite = next) } },
                    onColorLabel = { id, label -> update(id) { it.copy(colorLabel = label) } },
                    onTagToggle = { id, tag ->
                        update(id) { state ->
                            val tags = state.tags.orEmpty()
                            state.copy(tags = if (tag in tags) tags - tag else tags + tag)
                        }
                    },
                    onEdit = { id, patch -> toast(getString(R.string.sample_intent, "edit ${patch::class.simpleName}", id)) },
                    onInfoOpen = { toast(getString(R.string.sample_intent, "info", it)) },
                    onShare = { toast(getString(R.string.sample_intent, "share", it)) },
                    onDelete = { toast(getString(R.string.sample_intent, "delete", it)) },
                    onFaceTap = { id, face, _ -> toast(getString(R.string.sample_intent, "face $face", id)) },
                    onVideoFrame = { id, image, _ -> toast(getString(R.string.sample_intent, "frame ${image.file.name}", id)) },
                    // The window's shape and button come from the viewer; the empty params are combined with them.
                    onPictureInPictureRequest = { enterPictureInPictureMode(PictureInPictureParams.Builder().build()) },
                ),
                imageLoader = imageLoader,
            )
        }
    }
}
