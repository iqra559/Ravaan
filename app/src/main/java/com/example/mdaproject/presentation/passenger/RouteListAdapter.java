package com.example.mdaproject.presentation.passenger;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.mdaproject.R;
import com.example.mdaproject.data.local.entity.RouteRow;
import com.example.mdaproject.databinding.ItemRouteBinding;
import com.example.mdaproject.databinding.ItemRouteHeaderBinding;
import com.example.mdaproject.domain.ServiceType;

import java.util.ArrayList;
import java.util.List;

/** Route cards grouped under a heading per service. */
class RouteListAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    interface Listener {
        void onOpen(android.view.View view, RouteRow row);

        void onToggleSaved(RouteRow row);
    }

    private static final int TYPE_HEADER = 0;
    private static final int TYPE_ROUTE = 1;

    /** A {@link ServiceType} is a heading, a {@link RouteRow} is a card. */
    private final List<Object> items = new ArrayList<>();
    private final Listener listener;

    RouteListAdapter(Listener listener) {
        this.listener = listener;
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
        return items.get(position) instanceof RouteRow ? TYPE_ROUTE : TYPE_HEADER;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == TYPE_HEADER) {
            return new HeaderHolder(ItemRouteHeaderBinding.inflate(inflater, parent, false));
        }
        return new RouteHolder(ItemRouteBinding.inflate(inflater, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        Context context = holder.itemView.getContext();
        if (holder instanceof HeaderHolder) {
            ServiceType type = (ServiceType) items.get(position);
            HeaderHolder header = (HeaderHolder) holder;
            header.binding.title.setText(ServiceStyle.groupTitle(type));
            header.binding.title.setTextColor(
                    ContextCompat.getColor(context, ServiceStyle.color(type)));
            return;
        }

        RouteRow row = (RouteRow) items.get(position);
        ServiceType type = ServiceType.valueOf(row.serviceType);
        int color = ContextCompat.getColor(context, ServiceStyle.color(type));
        ItemRouteBinding binding = ((RouteHolder) holder).binding;

        binding.stripe.getBackground().mutate().setTint(color);
        binding.code.setText(row.routeCode);
        binding.code.setTextColor(color);
        binding.name.setText(context.getString(R.string.route_name, row.fromName, row.toName));
        String stops = context.getResources()
                .getQuantityString(R.plurals.stop_count, row.stopCount, row.stopCount);
        binding.meta.setText(type == ServiceType.PINK
                ? context.getString(R.string.women_only_meta, stops) : stops);
        binding.buses.setText(context.getResources()
                .getQuantityString(R.plurals.bus_count, row.busCount, row.busCount));

        binding.save.setImageResource(row.saved
                ? R.drawable.ic_bookmark_filled : R.drawable.ic_bookmark);
        ImageViewCompat.setImageTintList(binding.save, ColorStateList.valueOf(row.saved
                ? color : ContextCompat.getColor(context, R.color.ravaan_text_muted)));
        binding.save.setContentDescription(context.getString(row.saved
                ? R.string.remove_saved_route : R.string.save_route, row.routeCode));
        binding.save.setOnClickListener(v -> listener.onToggleSaved(row));
        binding.getRoot().setOnClickListener(v -> listener.onOpen(v, row));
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
