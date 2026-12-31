package app.icenux.wpview.actions

import androidx.compose.ui.unit.IntRect
import app.icenux.wpview.contract.Capabilities
import app.icenux.wpview.contract.EditPatch
import app.icenux.wpview.contract.EditedImage
import app.icenux.wpview.contract.ItemState
import app.icenux.wpview.contract.wpviewCallbacks
import org.junit.Test
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Port of the web registry tests (S-30) plus the order of the bottom bar (`ux.md`). */
class GateTest {
    private val events = mutableListOf<String>()

    private val all = Capabilities(
        rate = true, favorite = true, tag = true, rotate = true, crop = true, delete = true, info = true,
        share = true, present = true, colorLabel = true, edit = true, restore = true, faces = true,
        videoFrame = true,
    )

    private fun callbacks() = wpviewCallbacks(
        onIndexChange = {},
        onRate = { id, v -> events += "rate:$id:$v" },
        onFavorite = { id, v -> events += "favorite:$id:$v" },
        onTagToggle = { id, t -> events += "tag:$id:$t" },
        onEdit = { id, p -> events += "edit:$id:${p::class.simpleName}" },
        onDelete = { events += "delete:$it" },
        onInfoOpen = { events += "info:$it" },
        onShare = { events += "share:$it" },
        onColorLabel = { id, l -> events += "label:$id:$l" },
        onRestore = { events += "restore:$it" },
        onFaceTap = { id, f, _ -> events += "face:$id:$f" },
        onVideoFrame = { id, _, at -> events += "frame:$id:$at" },
        onPictureInPictureRequest = { events += "pip:$it" },
    )

    private val image = EditedImage(File("x.jpg"), "image/jpeg")

    @Test
    fun `S-30 a missing capability means disabled`() {
        assertFalse(isEnabled(Action.Rate, Capabilities(), callbacks()))
        assertFalse(isEnabled(Action.Rate, Capabilities(rate = false), callbacks()))
    }

    @Test
    fun `S-30 a capability without its handler is disabled`() {
        assertFalse(isEnabled(Action.Rate, Capabilities(rate = true), wpviewCallbacks(onIndexChange = {})))
        assertFalse(isEnabled(Action.Restore, Capabilities(restore = true), wpviewCallbacks(onIndexChange = {})))
    }

    @Test
    fun `S-30 enabled only with the capability and the handler`() {
        val callbacks = callbacks()
        for (action in Action.entries) {
            assertTrue(isEnabled(action, all, callbacks), "$action")
            if (action != Action.PictureInPicture) assertFalse(isEnabled(action, Capabilities(), callbacks), "$action")
        }
    }

    @Test
    fun `S-30 saving a video frame needs videoFrame and onVideoFrame, picture-in-picture only its handler`() {
        val gate = Gate(Capabilities(), callbacks())
        gate.videoFrame("v", image, 42_000)
        gate.pictureInPicture(auto = false)
        gate.pictureInPicture(auto = true)
        assertEquals(listOf("pip:false", "pip:true"), events)
        Gate(Capabilities(videoFrame = true), callbacks()).videoFrame("v", image, 42_000)
        assertEquals("frame:v:42000", events.last())
        val silent = Gate(Capabilities(videoFrame = true), wpviewCallbacks(onIndexChange = {}))
        assertFalse(silent.isEnabled(Action.VideoFrame))
        assertFalse(silent.isEnabled(Action.PictureInPicture))
        silent.videoFrame("v", image, 1)
        silent.pictureInPicture(auto = true)
        assertEquals(3, events.size)
    }

    @Test
    fun `S-30 the slideshow needs only its capability`() {
        assertTrue(isEnabled(Action.Slideshow, Capabilities(present = true), wpviewCallbacks(onIndexChange = {})))
        assertFalse(isEnabled(Action.Slideshow, Capabilities(), wpviewCallbacks(onIndexChange = {})))
    }

    @Test
    fun `S-30 rotate, crop and edit share onEdit but have their own capabilities`() {
        val gate = Gate(Capabilities(rotate = true), callbacks())
        gate.edit("a", EditPatch.Rotate(90, image))
        gate.edit("a", EditPatch.Crop(IntRect(0, 0, 1, 1), image))
        gate.edit("a", EditPatch.Editor(emptyList(), image))
        assertEquals(listOf("edit:a:Rotate"), events)
        events.clear()
        Gate(Capabilities(crop = true, edit = true), callbacks()).run {
            edit("a", EditPatch.Rotate(90, image))
            edit("a", EditPatch.Crop(IntRect(0, 0, 1, 1), image))
            edit("a", EditPatch.Editor(emptyList(), image))
        }
        assertEquals(listOf("edit:a:Crop", "edit:a:Editor"), events)
    }

    @Test
    fun `S-30 a host's own editor needs the edit capability and onEditRequest, not onEdit`() {
        val own = wpviewCallbacks(onIndexChange = {}, onEditRequest = { events += "editRequest:$it" })
        val gate = Gate(Capabilities(rotate = true, crop = true, edit = true), own)
        assertTrue(gate.isEnabled(Action.Edit))
        assertFalse(gate.isEnabled(Action.RotateRight))
        assertFalse(gate.isEnabled(Action.Crop))
        gate.editRequest("a")
        assertEquals(listOf("editRequest:a"), events)
        val off = Gate(Capabilities(), own)
        assertFalse(off.isEnabled(Action.Edit))
        off.editRequest("a")
        Gate(all, callbacks()).editRequest("a")
        assertEquals(1, events.size)
    }

    @Test
    fun `S-30 emits forward only when enabled`() {
        val on = Gate(all, callbacks())
        on.rate("a", 4)
        on.favorite("a", true)
        on.tagToggle("a", "x")
        on.colorLabel("a", null)
        on.delete("a")
        on.restore("a")
        on.info("a")
        on.share("a")
        on.faceTap("a", "f1", androidx.compose.ui.geometry.Offset.Zero)
        assertEquals(
            listOf("rate:a:4", "favorite:a:true", "tag:a:x", "label:a:null", "delete:a", "restore:a", "info:a", "share:a", "face:a:f1"),
            events,
        )
        events.clear()
        val off = Gate(Capabilities(), callbacks())
        off.rate("a", 4)
        off.favorite("a", true)
        off.tagToggle("a", "x")
        off.colorLabel("a", null)
        off.delete("a")
        off.restore("a")
        off.info("a")
        off.share("a")
        assertEquals(emptyList(), events)
    }

    @Test
    fun `S-30 a missing handler never throws`() {
        val gate = Gate(all, wpviewCallbacks(onIndexChange = {}))
        gate.rate("a", 3)
        gate.delete("a")
        gate.edit("a", EditPatch.Rotate(90, image))
    }

    @Test
    fun `the bottom bar follows the order of the spec table`() {
        val gate = Gate(all.copy(restore = false), callbacks())
        assertEquals(
            listOf(
                Action.Rate, Action.Favorite, Action.ColorLabel, Action.Tags, Action.RotateLeft, Action.RotateRight,
                Action.Crop, Action.Edit, Action.Info, Action.Share, Action.Delete,
            ),
            barSlots(isVideo = false, shown = ItemState(), gate = gate::isEnabled).map { it.action },
        )
    }

    @Test
    fun `S-36 a video has no rotate, crop or edit`() {
        val gate = Gate(all.copy(restore = false), callbacks())
        assertEquals(
            listOf(Action.Rate, Action.Favorite, Action.ColorLabel, Action.Tags, Action.Info, Action.Share, Action.Delete),
            barSlots(isVideo = true, shown = ItemState(), gate = gate::isEnabled).map { it.action },
        )
    }

    @Test
    fun `S-34 in trash mode restore replaces delete`() {
        val gate = Gate(Capabilities(info = true, restore = true, delete = true), callbacks())
        assertEquals(listOf(Action.Info, Action.Restore), barSlots(false, ItemState(), gate::isEnabled).map { it.action })
    }

    @Test
    fun `S-25 values without their capability are shown read-only`() {
        val gate = Gate(Capabilities(), callbacks())
        val shown = ItemState(rating = 4, favorite = true, colorLabel = app.icenux.wpview.contract.ColorLabel.Red, tags = listOf("x"))
        assertEquals(
            listOf(BarSlot(Action.Rate, false), BarSlot(Action.Favorite, false), BarSlot(Action.ColorLabel, false)),
            barSlots(false, shown, gate::isEnabled),
        )
        assertEquals(emptyList(), barSlots(false, ItemState(rating = 0, favorite = false), gate::isEnabled))
    }
}
