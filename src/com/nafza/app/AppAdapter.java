package com.nafza.app;

import android.content.Context;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class AppAdapter extends BaseAdapter {

    public interface Listener {
        void onAppClick(AppInfo app);

        void onAppLongClick(AppInfo app);

        void onOrderChanged(List<AppInfo> ordered);
    }

    private final LayoutInflater inflater;
    private final List<AppInfo> items = new ArrayList<AppInfo>();
    private final Listener listener;
    private final int rippleRes;
    private Set<String> favs = new HashSet<String>();
    private boolean dragEnabled = false;
    private int dragFrom = -1;
    private int dragTo = -1;

    public AppAdapter(Context ctx, Listener listener) {
        this.inflater = LayoutInflater.from(ctx);
        this.listener = listener;
        TypedValue tv = new TypedValue();
        int res = 0;
        try {
            ctx.getTheme().resolveAttribute(android.R.attr.selectableItemBackground, tv, true);
            res = tv.resourceId;
        } catch (Throwable ignored) {}
        this.rippleRes = res;
    }

    public void setItems(List<AppInfo> list) {
        items.clear();
        if (list != null) items.addAll(list);
        resetDrag();
        notifyDataSetChanged();
    }

    public void setFavorites(Set<String> set) {
        favs = set == null ? new HashSet<String>() : new HashSet<String>(set);
        notifyDataSetChanged();
    }

    public void setDragEnabled(boolean enabled) {
        dragEnabled = enabled;
    }

    public List<AppInfo> currentItems() {
        return new ArrayList<AppInfo>(items);
    }

    @Override
    public int getCount() { return items.size(); }

    @Override
    public Object getItem(int position) { return items.get(position); }

    @Override
    public long getItemId(int position) { return position; }

    /** Starts a drag for this row; false when the row cannot be moved. */
    private boolean beginDrag(View row, int position) {
        if (!dragEnabled || items.size() < 2 || position < 0 || position >= items.size()) return false;
        dragFrom = position;
        dragTo = position;
        View.DragShadowBuilder shadow = new View.DragShadowBuilder(row);
        boolean started;
        try {
            started = row.startDrag(null, shadow, Integer.valueOf(position), 0);
        } catch (Throwable t) {
            started = false;
        }
        if (!started) {
            dragFrom = -1;
            dragTo = -1;
            return false;
        }
        return true;
    }

    /** Live feedback while the finger moves over another cell. */
    public void dragOver(int position) {
        if (dragFrom < 0) return;
        if (position < 0 || position >= items.size()) return;
        if (position == dragTo) return;
        dragTo = position;
        notifyDataSetChanged();
    }

    /** Finishes a drag: reorders the list and reports the new order. */
    public void endDrag(boolean dropped) {
        if (dragFrom < 0) return;
        int from = dragFrom;
        int to = dragTo;
        boolean moved = dropped && to >= 0 && to < items.size() && to != from;
        if (moved) {
            AppInfo item = items.remove(from);
            items.add(to, item);
        }
        resetDrag();
        notifyDataSetChanged();
        if (moved && listener != null) listener.onOrderChanged(new ArrayList<AppInfo>(items));
    }

    /** Drops drag state without touching the order. */
    public void resetDrag() {
        dragFrom = -1;
        dragTo = -1;
    }

    public boolean isDragging() { return dragFrom >= 0; }

    public int dragFromPosition() { return dragFrom; }

    public int dragToPosition() { return dragTo; }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        View v = convertView;
        if (v == null) v = inflater.inflate(R.layout.item_app, parent, false);
        final AppInfo app = items.get(position);
        final int pos = position;
        ImageView icon = (ImageView) v.findViewById(R.id.icon);
        TextView name = (TextView) v.findViewById(R.id.name);
        TextView star = (TextView) v.findViewById(R.id.star);
        icon.setImageDrawable(app.icon);
        name.setText(app.label);
        star.setVisibility(favs.contains(app.pkg) ? View.VISIBLE : View.GONE);
        v.setAlpha(dragFrom >= 0 && position == dragFrom ? 0.35f : 1f);
        if (dragFrom >= 0 && position == dragTo) {
            v.setBackgroundResource(R.drawable.bg_drop_target);
        } else {
            if (rippleRes != 0) v.setBackgroundResource(rippleRes);
            else v.setBackground(null);
        }
        v.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                if (listener != null) listener.onAppClick(app);
            }
        });
        v.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View view) {
                if (beginDrag(view, pos)) return true;
                if (listener != null) listener.onAppLongClick(app);
                return true;
            }
        });
        return v;
    }
}
