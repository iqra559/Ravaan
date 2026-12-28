package com.example.mdaproject.presentation.passenger;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.mdaproject.R;
import com.example.mdaproject.platform.LanguagePreference;
import com.example.mdaproject.data.local.entity.RibbonStop;
import com.example.mdaproject.databinding.ItemRibbonBusBinding;
import com.example.mdaproject.databinding.ItemRibbonStopBinding;

import java.util.ArrayList;
import java.util.List;

/** The route as a vertical coloured line with one ring per stop; the two ends are larger. */
class RibbonAdapter extends RecyclerView.Adapter<RibbonAdapter.StopHolder> {

    interface Listener {
        void onStop(View view, RibbonStop stop);
    }

    /** A bus shown under the stop it is at or has just left. */
    static final class Pill {
        final int position;
        final String label;
        final String note;
        /** Grey while the position is not live. */
        final boolean live;

        Pill(int position, String label, String note, boolean live) {
            this.position = position;
            this.label = label;
            this.note = note;
            this.live = live;
        }
    }

    private final List<RibbonStop> stops = new ArrayList<>();
    private final List<Pill> pills = new ArrayList<>();
    /** Arrival text for each stop position; empty when there is none. */
    private String[] etas = new String[0];
    /** Stops before this position have no bus coming. */
    private int fadeBefore;
    private String shown = "";
    private final Listener listener;
    private int color;

    RibbonAdapter(Listener listener) {
        this.listener = listener;
    }

    void submit(List<RibbonStop> newStops) {
        stops.clear();
        stops.addAll(newStops);
        notifyDataSetChanged();
    }

    void setLive(String[] newEtas, List<Pill> newPills, int newFadeBefore) {
        StringBuilder next = new StringBuilder().append(newFadeBefore);
        for (String eta : newEtas) {
            next.append(eta).append(';');
        }
        for (Pill pill : newPills) {
            next.append(pill.position).append(pill.label).append(pill.note).append(pill.live);
        }
        // Redraw only when something visible has changed.
        if (next.toString().equals(shown)) {
            return;
        }
        shown = next.toString();
        etas = newEtas;
        fadeBefore = newFadeBefore;
        pills.clear();
        pills.addAll(newPills);
        notifyDataSetChanged();
    }

    void setColor(int newColor) {
        if (color != newColor) {
            color = newColor;
            notifyDataSetChanged();
        }
    }

    @Override
    public int getItemCount() {
        return stops.size();
    }

    @NonNull
    @Override
    public StopHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new StopHolder(ItemRibbonStopBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull StopHolder holder, int position) {
        Context context = holder.itemView.getContext();
        ItemRibbonStopBinding binding = holder.binding;
        boolean first = position == 0;
        boolean last = position == stops.size() - 1;

        RibbonStop stop = stops.get(position);
        binding.name.setText(LanguagePreference.name(context, stop.nameEn, stop.nameUr));
        binding.getRoot().setOnClickListener(v -> listener.onStop(v, stop));
        binding.name.setTypeface(ResourcesCompat.getFont(context,
                first || last ? R.font.ui_bold : R.font.ui_medium));

        // Line: rounded only at the two ends of the route.
        float round = dp(context, 3);
        float top = first ? round : 0;
        float bottom = last ? round : 0;
        GradientDrawable line = new GradientDrawable();
        line.setColor(color);
        line.setCornerRadii(new float[]{top, top, top, top, bottom, bottom, bottom, bottom});
        binding.line.setBackground(line);

        GradientDrawable ring = new GradientDrawable();
        ring.setShape(GradientDrawable.OVAL);
        ring.setColor(ContextCompat.getColor(context, R.color.ravaan_background));
        ring.setStroke((int) dp(context, 3.5f), color);
        binding.dot.setBackground(ring);
        int size = (int) dp(context, first || last ? 18 : 14);
        ViewGroup.LayoutParams params = binding.dot.getLayoutParams();
        params.width = size;
        params.height = size;
        binding.dot.setLayoutParams(params);
        showLive(holder, position);
    }

    private void showLive(StopHolder holder, int position) {
        ItemRibbonStopBinding binding = holder.binding;
        Context context = binding.getRoot().getContext();
        binding.eta.setText(position < etas.length ? etas[position] : "");
        binding.getRoot().setAlpha(position < fadeBefore ? 0.5f : 1f);
        binding.buses.removeAllViews();
        for (Pill pill : pills) {
            if (pill.position != position) {
                continue;
            }
            ItemRibbonBusBinding bus = ItemRibbonBusBinding.inflate(
                    LayoutInflater.from(context), binding.buses, true);
            bus.label.setText(pill.label);
            bus.note.setText(pill.note);
            bus.label.setBackgroundTintList(ColorStateList.valueOf(pill.live ? color
                    : ContextCompat.getColor(context, R.color.ravaan_text_muted)));
        }
    }

    private static float dp(Context context, float value) {
        return value * context.getResources().getDisplayMetrics().density;
    }

    static class StopHolder extends RecyclerView.ViewHolder {
        private final ItemRibbonStopBinding binding;

        StopHolder(ItemRibbonStopBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
