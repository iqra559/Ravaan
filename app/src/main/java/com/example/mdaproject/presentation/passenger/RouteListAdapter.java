package com.example.mdaproject.presentation.passenger;

import android.content.Context;
import android.view.View;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;

import androidx.recyclerview.widget.RecyclerView;

import com.example.mdaproject.R;
import com.example.mdaproject.platform.LanguagePreference;
import com.example.mdaproject.data.local.entity.RouteRow;
import com.example.mdaproject.data.local.entity.StopRow;
import com.example.mdaproject.databinding.ItemStopBinding;
import com.example.mdaproject.databinding.ItemRouteBinding;
import com.example.mdaproject.databinding.ItemRouteHeaderBinding;
import com.example.mdaproject.domain.ServiceType;

import java.util.ArrayList;
import java.util.List;

/** Route and stop cards with headings; used by the Routes, Search and Saved screens. */
class RouteListAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    interface Listener {
        void onOpen(View view, RouteRow row);

        void onToggleSaved(RouteRow row);

        default void onOpen(View view, StopRow row) {
        }

        default void onToggleSaved(StopRow row) {
        }
    }

    private static final int TYPE_HEADER = 0;
    private static final int TYPE_ROUTE = 1;
    private static final int TYPE_STOP = 2;

    /** A {@link ServiceType} or a String is a heading; RouteRow and StopRow are cards. */
    private final List<Object> items = new ArrayList<>();
    private final Listener listener;
    /** True when routes are not grouped by service, so each card must name its service. */
    private boolean nameService;

    RouteListAdapter(Listener listener) {
        this.listener = listener;
    }

    /** A mixed list of section titles, routes and stops. */
    void submitMixed(List<Object> newItems) {
        nameService = true;
        items.clear();
        items.addAll(newItems);
        notifyDataSetChanged();
    }

    /** The rows must already be ordered by service. */
    void submit(List<RouteRow> rows) {
        items.clear();
        String service = null;
        for (RouteRow row : rows) {
            if (!row.serviceType.equals(service)) {
                service = row.serviceType;
                items.add(ServiceType.valueOf(service));
            }
            items.add(row);
        }
        notifyDataSetChanged();
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    @Override
    public int getItemViewType(int position) {
        Object item = items.get(position);
        if (item instanceof RouteRow) {
            return TYPE_ROUTE;
        }
        return item instanceof StopRow ? TYPE_STOP : TYPE_HEADER;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == TYPE_HEADER) {
            return new HeaderHolder(ItemRouteHeaderBinding.inflate(inflater, parent, false));
        }
        if (viewType == TYPE_STOP) {
            return new StopHolder(ItemStopBinding.inflate(inflater, parent, false));
        }
        return new RouteHolder(ItemRouteBinding.inflate(inflater, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        Context context = holder.itemView.getContext();
        if (holder instanceof HeaderHolder) {
            HeaderHolder header = (HeaderHolder) holder;
            Object item = items.get(position);
            if (item instanceof ServiceType) {
                ServiceType type = (ServiceType) item;
                header.binding.title.setText(ServiceStyle.groupTitle(type));
                header.binding.title.setTextColor(
                        ContextCompat.getColor(context, ServiceStyle.textColor(type)));
            } else {
                header.binding.title.setText((String) item);
                header.binding.title.setTextColor(
                        ContextCompat.getColor(context, R.color.ravaan_text_secondary));
            }
            return;
        }
        if (holder instanceof StopHolder) {
            bindStop((StopHolder) holder, (StopRow) items.get(position));
            return;
        }

        RouteRow row = (RouteRow) items.get(position);
        ServiceType type = ServiceType.valueOf(row.serviceType);
        int color = ContextCompat.getColor(context, ServiceStyle.color(type));
        ItemRouteBinding binding = ((RouteHolder) holder).binding;

        binding.stripe.getBackground().mutate().setTint(color);
        binding.code.setText(row.routeCode);
        binding.code.setTextColor(
                ContextCompat.getColor(context, ServiceStyle.textColor(type)));
        RouteNames.show(binding.ends, row);
        String stops = context.getResources()
                .getQuantityString(R.plurals.stop_count, row.stopCount, row.stopCount);
        if (nameService) {
            binding.meta.setText(context.getString(R.string.meta_two,
                    context.getString(ServiceStyle.shortName(type)), stops));
        } else {
            binding.meta.setText(type == ServiceType.PINK
                    ? context.getString(R.string.women_only_meta, stops) : stops);
        }
        binding.buses.setText(context.getResources()
                .getQuantityString(R.plurals.bus_count, row.busCount, row.busCount));

        Bookmarks.show(binding.save, row.saved,
                row.routeCode + " " + context.getString(ServiceStyle.chipName(type)),
                ServiceStyle.textColor(type), R.color.ravaan_text_muted);
        binding.save.setOnClickListener(v -> listener.onToggleSaved(row));
        binding.getRoot().setOnClickListener(v -> listener.onOpen(v, row));
    }

    private void bindStop(StopHolder holder, StopRow row) {
        ItemStopBinding binding = holder.binding;
        Context context = binding.getRoot().getContext();
        String name = LanguagePreference.name(context, row.nameEn, row.nameUr);
        binding.name.setText(name);
        // In English the Urdu name is shown underneath; in Urdu one name is enough.
        binding.nameUr.setText(row.nameUr);
        binding.nameUr.setVisibility(
                LanguagePreference.isUrdu(context) ? View.GONE : View.VISIBLE);
        Bookmarks.show(binding.save, row.saved, name,
                R.color.ravaan_text_primary, R.color.ravaan_text_muted);
        binding.save.setOnClickListener(v -> listener.onToggleSaved(row));
        binding.getRoot().setOnClickListener(v -> listener.onOpen(v, row));
    }

    private static class StopHolder extends RecyclerView.ViewHolder {
        private final ItemStopBinding binding;

        StopHolder(ItemStopBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }

    private static class HeaderHolder extends RecyclerView.ViewHolder {
        private final ItemRouteHeaderBinding binding;

        HeaderHolder(ItemRouteHeaderBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }

    private static class RouteHolder extends RecyclerView.ViewHolder {
        private final ItemRouteBinding binding;

        RouteHolder(ItemRouteBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
