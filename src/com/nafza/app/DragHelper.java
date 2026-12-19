package com.nafza.app;

import android.view.DragEvent;
import android.view.View;
import android.widget.GridView;

import java.util.List;

/** Turns a long press on a grid cell into a drag that reorders the list. */
public final class DragHelper implements View.OnDragListener {

    public interface Callback {
        /** Long press released without moving: fall back to the plain long-press action. */
        void onHoldReleased(AppInfo app);
    }

    private static final int EDGE_DP = 48;
    private static final int STEP_DP = 10;

    private final GridView grid;
    private final AppAdapter adapter;
    private final Callback callback;
    private final int edge;
    private final int step;
    private AppInfo held;
    private boolean moved;

    public DragHelper(GridView grid, AppAdapter adapter, Callback callback) {
        this.grid = grid;
        this.adapter = adapter;
        this.callback = callback;
        float density = grid.getResources().getDisplayMetrics().density;
        this.edge = Math.round(EDGE_DP * density);
        this.step = Math.round(STEP_DP * density);
        grid.setOnDragListener(this);
    }

    @Override
    public boolean onDrag(View v, DragEvent event) {
        switch (event.getAction()) {
            case DragEvent.ACTION_DRAG_STARTED:
                moved = false;
                held = itemAt(adapter.dragFromPosition());
                return adapter.isDragging();
            case DragEvent.ACTION_DRAG_LOCATION:
                moved = true;
                int pos = position(event.getX(), event.getY());
                if (pos >= 0 && pos != adapter.dragToPosition()) adapter.dragOver(pos);
                autoScroll(event.getY());
                return true;
            case DragEvent.ACTION_DROP:
                int drop = position(event.getX(), event.getY());
                if (drop >= 0 && drop != adapter.dragFromPosition()) {
                    adapter.dragOver(drop);
                    adapter.endDrag(true);
                }
                return true;
            case DragEvent.ACTION_DRAG_ENDED:
                boolean wasHeld = adapter.isDragging();
                boolean releasedInPlace = !moved;
                adapter.endDrag(false);
                if (wasHeld && releasedInPlace && held != null && callback != null) {
                    callback.onHoldReleased(held);
                }
                held = null;
                return true;
            default:
                return true;
        }
    }

    /** Scrolls the grid while the finger rests near its top or bottom edge. */
    private void autoScroll(float y) {
        try {
            if (y < edge) grid.smoothScrollBy(-step, 0);
            else if (y > grid.getHeight() - edge) grid.smoothScrollBy(step, 0);
        } catch (Throwable ignored) {}
    }

    private int position(float x, float y) {
        try {
            return grid.pointToPosition((int) x, (int) y);
        } catch (Throwable t) {
            return -1;
        }
    }

    private AppInfo itemAt(int position) {
        if (position < 0) return null;
        List<AppInfo> items = adapter.currentItems();
        if (position >= items.size()) return null;
        return items.get(position);
    }
}
