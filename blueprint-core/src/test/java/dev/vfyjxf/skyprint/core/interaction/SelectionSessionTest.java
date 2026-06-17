package dev.vfyjxf.skyprint.core.interaction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.vfyjxf.skyprint.core.math.Vec3i;

import org.junit.jupiter.api.Test;

final class SelectionSessionTest {
    @Test
    void startsIdle() {
        SelectionSession session = SelectionSession.idle();

        assertEquals(InteractionMode.idle, session.mode());
        assertTrue(session.selection().isEmpty());
        assertTrue(session.dragAnchor().isEmpty());
    }

    @Test
    void dragLifecycleCreatesStableSelection() {
        SelectionSession session = SelectionSession.idle()
                .beginDrag(new Vec3i(3, 3, 3))
                .updateDrag(new Vec3i(1, 2, 5));

        assertEquals(InteractionMode.selecting, session.mode());
        assertEquals(SelectionBox.between(new Vec3i(3, 3, 3), new Vec3i(1, 2, 5)), session.selection().orElseThrow());
        assertEquals(new Vec3i(3, 3, 3), session.dragAnchor().orElseThrow());

        SelectionSession selected = session.commitDrag(new Vec3i(2, 4, 4));

        assertEquals(InteractionMode.selected, selected.mode());
        assertEquals(SelectionBox.between(new Vec3i(3, 3, 3), new Vec3i(2, 4, 4)), selected.selection().orElseThrow());
        assertTrue(selected.dragAnchor().isEmpty());
    }

    @Test
    void newDragReplacesPreviousSelection() {
        SelectionSession selected = SelectionSession.idle()
                .beginDrag(new Vec3i(0, 0, 0))
                .commitDrag(new Vec3i(1, 1, 1));

        SelectionSession dragging = selected.beginDrag(new Vec3i(10, 0, 10));

        assertEquals(InteractionMode.selecting, dragging.mode());
        assertEquals(SelectionBox.between(new Vec3i(10, 0, 10), new Vec3i(10, 0, 10)),
                dragging.selection().orElseThrow());
        assertEquals(new Vec3i(10, 0, 10), dragging.dragAnchor().orElseThrow());
    }

    @Test
    void cancelAndClearReturnToIdle() {
        SelectionSession dragging = SelectionSession.idle().beginDrag(new Vec3i(0, 0, 0));
        SelectionSession selected = dragging.commitDrag(new Vec3i(1, 1, 1));

        SelectionSession cancelledDrag = dragging.cancel();
        SelectionSession cancelledSelection = selected.cancel();
        SelectionSession cleared = selected.clear();

        assertEquals(InteractionMode.idle, cancelledDrag.mode());
        assertTrue(cancelledDrag.selection().isEmpty());
        assertTrue(cancelledDrag.dragAnchor().isEmpty());

        assertEquals(InteractionMode.idle, cancelledSelection.mode());
        assertTrue(cancelledSelection.selection().isEmpty());
        assertTrue(cancelledSelection.dragAnchor().isEmpty());

        assertEquals(InteractionMode.idle, cleared.mode());
        assertTrue(cleared.selection().isEmpty());
        assertTrue(cleared.dragAnchor().isEmpty());
        assertFalse(selected.selection().isEmpty());
    }

    @Test
    void updateAndCommitRequireActiveDrag() {
        SelectionSession idle = SelectionSession.idle();
        SelectionSession selected = idle.beginDrag(new Vec3i(0, 0, 0)).commitDrag(new Vec3i(1, 1, 1));

        assertThrows(IllegalStateException.class, () -> idle.updateDrag(new Vec3i(1, 1, 1)));
        assertThrows(IllegalStateException.class, () -> idle.commitDrag(new Vec3i(1, 1, 1)));
        assertThrows(IllegalStateException.class, () -> selected.updateDrag(new Vec3i(1, 1, 1)));
        assertThrows(IllegalStateException.class, () -> selected.commitDrag(new Vec3i(1, 1, 1)));
    }

    @Test
    void rejectsNullDragPositions() {
        SelectionSession selecting = SelectionSession.idle().beginDrag(new Vec3i(0, 0, 0));

        assertThrows(NullPointerException.class, () -> SelectionSession.idle().beginDrag(null));
        assertThrows(NullPointerException.class, () -> selecting.updateDrag(null));
        assertThrows(NullPointerException.class, () -> selecting.commitDrag(null));
    }
}
