package com.example.mdaproject.presentation.passenger;

import android.Manifest;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.PointF;
import android.graphics.RectF;
import android.os.Build;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.example.mdaproject.MainActivity;
import com.example.mdaproject.R;
import com.example.mdaproject.RavaanApp;
import com.example.mdaproject.platform.BusWatcher;
import com.example.mdaproject.platform.LanguagePreference;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.example.mdaproject.data.local.entity.MapStop;
import com.example.mdaproject.data.local.entity.RouteRow;
import com.example.mdaproject.data.repository.LiveSnapshot;
import com.example.mdaproject.databinding.FragmentMapBinding;
import com.example.mdaproject.databinding.ItemUpcomingStopBinding;
import com.example.mdaproject.domain.simulation.RouteLine;
import com.example.mdaproject.domain.ServiceType;
import com.example.mdaproject.domain.tracking.Eta;
import com.example.mdaproject.domain.tracking.LiveBus;

import org.maplibre.android.MapLibre;
import org.maplibre.android.camera.CameraPosition;
import org.maplibre.android.camera.CameraUpdateFactory;
import org.maplibre.android.geometry.LatLng;
import org.maplibre.android.geometry.LatLngBounds;
import org.maplibre.android.maps.MapLibreMap;
import org.maplibre.android.maps.Style;
import org.maplibre.android.style.expressions.Expression;
import org.maplibre.android.style.layers.CircleLayer;
import org.maplibre.android.style.layers.LineLayer;
import org.maplibre.android.style.layers.Property;
import org.maplibre.android.style.layers.PropertyFactory;
import org.maplibre.android.style.layers.SymbolLayer;
import org.maplibre.android.style.layers.TransitionOptions;
import org.maplibre.android.style.sources.GeoJsonSource;
import org.maplibre.geojson.Feature;
import org.maplibre.geojson.FeatureCollection;
import org.maplibre.geojson.Point;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Map tab: route lines, stops and the simulated buses on an OpenFreeMap map, light or dark like the
 * app theme.
 */
public class MapFragment extends Fragment {

    private static final String LINES = "ravaan-lines";
    private static final String STOPS = "ravaan-stops";
    private static final String ME = "ravaan-me";
    private static final String SELECTED = "ravaan-selected";
    private static final String STOP_LAYER = "ravaan-stop-circles";
    /** OpenFreeMap serves this font; the MapLibre default is not available there. */
    private static final String[] FONT = {"Noto Sans Regular"};
    private static final LatLng KARACHI = new LatLng(24.8800, 67.1000);
    private static final double STOP_ZOOM = 14.5;
    private static final int ARRIVALS_SHOWN = 6;

    private final LocationAccess locationAccess = new LocationAccess(this);
    private final ActivityResultLauncher<String> notificationPermission =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(),
                    granted -> chooseWatchStop());
    private BusWatcher watcher;

    private FragmentMapBinding binding;
    private MapViewModel viewModel;
    private LocationViewModel location;
    private MapLibreMap map;
    private Style style;
    /** True after the location button is tapped, until the camera has moved there. */
    private boolean centerOnMe;
    /** Back closes the stop sheet before it leaves the map. */
    private final OnBackPressedCallback closeOnBack = new OnBackPressedCallback(false) {
        @Override
        public void handleOnBackPressed() {
            closeSheet();
        }
    };
    private BusMarkers markers;
    /** The newest live data, or null before the first. */
    private LiveSnapshot live;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        // Must run before the MapView in the layout is created.
        MapLibre.getInstance(requireContext());
        binding = FragmentMapBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireActivity()).get(MapViewModel.class);
        location = new ViewModelProvider(requireActivity()).get(LocationViewModel.class);
        viewModel.setUrdu(LanguagePreference.isUrdu(requireContext()));
        watcher = ((RavaanApp) requireActivity().getApplication()).getContainer().getBusWatcher();

        markers = new BusMarkers(requireContext());
        binding.map.onCreate(savedInstanceState);
        binding.map.addOnDidFailLoadingMapListener(message -> {
            if (binding != null && style == null) {
                binding.error.setVisibility(View.VISIBLE);
            }
        });
        binding.map.getMapAsync(this::onMapReady);

        binding.chipAll.setOnClickListener(v -> viewModel.showService(null));
        binding.chipRed.setOnClickListener(v -> viewModel.showService(ServiceType.RED));
        binding.chipPink.setOnClickListener(v -> viewModel.showService(ServiceType.PINK));
        binding.chipEv.setOnClickListener(v -> viewModel.showService(ServiceType.EV));
        binding.chipRoute.setOnClickListener(v -> viewModel.showService(null));
        binding.retry.setOnClickListener(v -> loadStyle());
        binding.openRoutes.setOnClickListener(v ->
                ((MainActivity) requireActivity()).openTab(R.id.routesFragment));
        binding.myLocation.setOnClickListener(v -> {
            centerOnMe = true;
            locationAccess.request();
        });

        binding.sheetClose.setOnClickListener(v -> closeSheet());
        binding.busClose.setOnClickListener(v -> closeSheet());
        binding.watch.setOnClickListener(v -> toggleWatch());
        binding.openRibbon.setOnClickListener(v -> {
            LiveBus bus = live == null ? null : live.bus(viewModel.sheetBusId);
            if (bus != null) {
                RouteDetailFragment.open(v, bus.routeId, bus.serviceType,
                        bus.directionId.endsWith("_A"));
            }
        });
        binding.openStop.setOnClickListener(v ->
                StopDetailFragment.open(v, viewModel.sheetStopId));
        requireActivity().getOnBackPressedDispatcher()
                .addCallback(getViewLifecycleOwner(), closeOnBack);

        viewModel.getSelection().observe(getViewLifecycleOwner(), this::showChips);
        viewModel.getLayers().observe(getViewLifecycleOwner(), layers -> {
            render();
            showSheet();
            showLive();
        });
        location.getState().observe(getViewLifecycleOwner(), this::showMe);
        LiveText.tracking(this).observe(getViewLifecycleOwner(), snapshot -> {
            live = snapshot;
            showLive();
        });
    }

    private void showChips(MapViewModel.Selection selection) {
        boolean oneRoute = selection.routeId != null;
        binding.chipRoute.setVisibility(oneRoute ? View.VISIBLE : View.GONE);
        if (oneRoute) {
            binding.chipRoute.setText(getString(R.string.map_only_route, selection.routeId,
                    getString(ServiceStyle.chipName(selection.service))));
        }
        binding.chipAll.setChecked(!oneRoute && selection.service == null);
        binding.chipRed.setChecked(!oneRoute && selection.service == ServiceType.RED);
        binding.chipPink.setChecked(!oneRoute && selection.service == ServiceType.PINK);
        binding.chipEv.setChecked(!oneRoute && selection.service == ServiceType.EV);
    }

    /** Moves the bus markers and refreshes the open bus sheet; runs at most once a second. */
    private void showLive() {
        if (binding == null || live == null) {
            return;
        }
        binding.disclosure.setText(getString(R.string.map_disclosure_live,
                getString(LiveText.title(live.state))));
        MapViewModel.Selection selection = viewModel.getSelection().getValue();
        if (style != null && style.isFullyLoaded() && selection != null) {
            List<LiveBus> visible = new ArrayList<>();
            for (LiveBus bus : live.buses) {
                if ((selection.routeId != null && !selection.routeId.equals(bus.routeId))
                        || (selection.service != null
                        && !selection.service.name().equals(bus.serviceType))) {
                    continue;
                }
                visible.add(bus);
            }
            markers.show(visible, live.isRunning());
        }
        showArrivals();
        showBusSheet();
    }

    private void toggleWatch() {
        if (viewModel.sheetBusId == null) {
            return;
        }
        if (watcher.isWatching(viewModel.sheetBusId)) {
            watcher.stop(viewModel.sheetBusId);
            showLive();
        } else if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(
                requireContext(), Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS);
        } else {
            chooseWatchStop();
        }
    }

    /** Asks which of the coming stops the passenger is waiting at. */
    private void chooseWatchStop() {
        if (binding == null) {
            return;
        }
        if (!NotificationManagerCompat.from(requireContext()).areNotificationsEnabled()) {
            Toast.makeText(requireContext(), R.string.watch_denied, Toast.LENGTH_LONG).show();
            return;
        }
        LiveBus bus = live == null ? null : live.bus(viewModel.sheetBusId);
        RouteLine line = bus == null ? null : live.line(bus.directionId);
        if (line == null) {
            return;
        }
        int next = Eta.indexOfSequence(line, bus.nextStopSequenceNo);
        if (next < 0) {
            Toast.makeText(requireContext(), R.string.watch_no_stop, Toast.LENGTH_LONG).show();
            return;
        }
        String[] names = new String[line.stopCount() - next];
        for (int i = 0; i < names.length; i++) {
            names[i] = LiveText.stopName(requireContext(), live, line.stopId(next + i));
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.watch_choose_stop)
                .setItems(names, (dialog, choice) -> {
                    watcher.watch(bus, line.stopId(next + choice));
                    showLive();
                })
                .show();
    }

    private void showBusSheet() {
        LiveBus bus = live == null ? null : live.bus(viewModel.sheetBusId);
        RouteLine line = bus == null ? null : live.line(bus.directionId);
        binding.busSheet.setVisibility(line == null ? View.GONE : View.VISIBLE);
        showSheetFrame();
        if (line == null) {
            return;
        }
        ServiceType type = ServiceType.valueOf(bus.serviceType);
        boolean running = live.isRunning();
        boolean waiting = !bus.status.equals("MOVING");
        int current = Eta.indexOfSequence(line, bus.currentStopSequenceNo);
        int next = Eta.indexOfSequence(line, bus.nextStopSequenceNo);

        binding.busCode.setText(bus.routeId);
        binding.busCode.getBackground().mutate()
                .setTint(ContextCompat.getColor(requireContext(), ServiceStyle.color(type)));
        binding.busName.setText(getString(R.string.bus_title, bus.label()));
        binding.busRoute.setText(getString(R.string.bus_subtitle,
                getString(ServiceStyle.chipName(type)), LiveText.destination(requireContext(), live, bus.directionId)));
        binding.busState.setText(getString(R.string.meta_two, getString(R.string.simulated),
                getString(LiveText.title(live.state))));

        Eta toNext = running && next >= 0 ? Eta.to(bus, line, next) : null;
        binding.busEta.setText(toNext == null ? "—" : LiveText.eta(requireContext(), toNext));
        if (next >= 0) {
            binding.busNext.setText(
                    LiveText.stopName(requireContext(), live, line.stopId(next)));
            float km = (float) Math.max(0,
                    line.stopMeters(next) - bus.distanceAlongMeters) / 1000;
            binding.busMeta.setText(getString(R.string.bus_meta, km,
                    running && !waiting ? (int) Math.round(bus.cruiseSpeedKmh) : 0,
                    LiveText.age(requireContext(), live.ageSeconds)));
        } else {
            binding.busNext.setText(R.string.turning_around);
            binding.busMeta.setText(getString(R.string.updated_ago,
                    LiveText.age(requireContext(), live.ageSeconds)));
        }

        binding.busStops.removeAllViews();
        int last = line.stopCount() - 1;
        int passed = waiting ? current - 1 : next - 1;
        if (passed >= 0) {
            addStopRow(LiveText.stopName(requireContext(), live, line.stopId(passed)), getString(R.string.passed), 0.5f);
        }
        if (waiting && current >= 0) {
            addStopRow(LiveText.stopName(requireContext(), live, line.stopId(current)), getString(R.string.at_stop), 1f);
        }
        if (next >= 0) {
            // The next three stops, then the end of the line.
            for (int i = next; i <= last; i++) {
                if (i < next + 3 || i == last) {
                    Eta eta = running ? Eta.to(bus, line, i) : null;
                    addStopRow(LiveText.stopName(requireContext(), live, line.stopId(i)),
                            eta == null ? "—" : LiveText.eta(requireContext(), eta), 1f);
                }
            }
        }
        boolean watching = watcher.isWatching(bus.busId);
        binding.watch.setText(watching ? R.string.stop_watching : R.string.watch_bus);
        binding.watchInfo.setVisibility(watching ? View.VISIBLE : View.GONE);
        if (watching) {
            binding.watchInfo.setText(getString(R.string.watching_stop,
                    LiveText.stopName(requireContext(), live, watcher.stopId(bus.busId))));
        }
        // The camera follows a watched bus.
        LatLng drawn = markers.position(bus.busId);
        if (watching && map != null && drawn != null
                && drawn.distanceTo(map.getCameraPosition().target) > 5) {
            map.animateCamera(CameraUpdateFactory.newLatLng(drawn));
        }
    }

    /** The soonest bus of each route and direction at the stop whose sheet is open. */
    private void showArrivals() {
        if (binding == null || viewModel.sheetStopId == null) {
            return;
        }
        binding.sheetArrivals.removeAllViews();
        List<LiveSnapshot.Arrival> arrivals = live == null
                ? new ArrayList<>() : live.arrivalsAt(viewModel.sheetStopId);
        Set<String> shown = new HashSet<>();
        for (LiveSnapshot.Arrival arrival : arrivals) {
            // Arrivals come soonest first, so the first of each kind is the one to show.
            if (shown.size() == ARRIVALS_SHOWN || !shown.add(
                    arrival.bus.serviceType + arrival.bus.directionId)) {
                continue;
            }
            ServiceType type = ServiceType.valueOf(arrival.bus.serviceType);
            ItemUpcomingStopBinding row = ItemUpcomingStopBinding.inflate(
                    getLayoutInflater(), binding.sheetArrivals, true);
            row.name.setMaxLines(2);
            row.name.setText(getString(R.string.arrival_title, arrival.bus.routeId,
                    getString(ServiceStyle.chipName(type)),
                    LiveText.destination(requireContext(), live, arrival.bus.directionId)));
            row.time.setText(LiveText.eta(requireContext(), arrival.eta));
            row.dot.setBackgroundTintList(ColorStateList.valueOf(
                    ContextCompat.getColor(requireContext(), ServiceStyle.color(type))));
        }
        binding.sheetNoArrivals.setVisibility(shown.isEmpty() ? View.VISIBLE : View.GONE);
        if (shown.isEmpty()) {
            binding.sheetNoArrivals.setText(live == null ? getString(R.string.live_loading)
                    : live.isRunning() ? getString(R.string.no_bus_approaching)
                    : LiveText.describe(requireContext(), live));
        }
    }

    private void addStopRow(String name, String time, float alpha) {
        ItemUpcomingStopBinding row = ItemUpcomingStopBinding.inflate(
                getLayoutInflater(), binding.busStops, true);
        row.name.setText(name);
        row.time.setText(time);
        row.getRoot().setAlpha(alpha);
    }

    /** The sheet is visible when it holds a stop or a bus; Back closes it. */
    private void showSheetFrame() {
        boolean open = binding.stopSheet.getVisibility() == View.VISIBLE
                || binding.busSheet.getVisibility() == View.VISIBLE;
        binding.sheet.setVisibility(open ? View.VISIBLE : View.GONE);
        closeOnBack.setEnabled(open);
    }

    /** Fills the bottom sheet for the chosen stop, or hides it. */
    private void showSheet() {
        MapStop stop = viewModel.findStop(viewModel.sheetStopId);
        binding.stopSheet.setVisibility(stop == null ? View.GONE : View.VISIBLE);
        showSheetFrame();
        showArrivals();
        if (style != null && style.isFullyLoaded()) {
            setData(SELECTED, stop == null
                    ? FeatureCollection.fromFeatures(new Feature[0])
                    : FeatureCollection.fromFeature(Feature.fromGeometry(
                            Point.fromLngLat(stop.longitude, stop.latitude))));
        }
        if (stop == null) {
            return;
        }
        binding.sheetName.setText(
                LanguagePreference.name(requireContext(), stop.nameEn, stop.nameUr));
        binding.sheetNameUr.setText(stop.nameUr);
        binding.sheetNameUr.setVisibility(
                LanguagePreference.isUrdu(requireContext()) ? View.GONE : View.VISIBLE);
        binding.sheetRoutes.removeAllViews();
        for (RouteRow route : viewModel.routesAt(stop)) {
            binding.sheetRoutes.addView(
                    StopDetailFragment.routeChip(requireContext(), route));
        }
    }

    private void closeSheet() {
        viewModel.clearSheet();
        showSheet();
        showBusSheet();
    }

    private void onMapReady(MapLibreMap ready) {
        if (binding == null) {
            return;
        }
        map = ready;
        map.getUiSettings().setLogoEnabled(false);
        map.getUiSettings().setTiltGesturesEnabled(false);
        map.moveCamera(CameraUpdateFactory.newLatLngZoom(KARACHI, 10));
        map.addOnMapClickListener(this::openStopAt);
        loadStyle();
    }

    private void loadStyle() {
        binding.error.setVisibility(View.GONE);
        if (map == null) {
            return;
        }
        // The URL is a resource, so values-night picks the dark style.
        map.setStyle(new Style.Builder().fromUri(getString(R.string.map_style_url)), loaded -> {
            if (binding == null) {
                return;
            }
            style = loaded;
            // No cross-fade when the data changes: it makes symbols blink.
            loaded.setTransition(new TransitionOptions(0, 0, false));
            binding.error.setVisibility(View.GONE);
            addLayers(loaded);
            render();
            showSheet();
            showLive();
            showMe(location.getState().getValue());
        });
    }

    private void addLayers(Style loaded) {
        loaded.addSource(new GeoJsonSource(LINES));
        loaded.addSource(new GeoJsonSource(STOPS));
        loaded.addSource(new GeoJsonSource(ME));
        loaded.addSource(new GeoJsonSource(SELECTED));
        Expression color = Expression.toColor(Expression.get("color"));
        int background = ContextCompat.getColor(requireContext(), R.color.map_land);
        int label = ContextCompat.getColor(requireContext(), R.color.map_label);

        loaded.addLayer(new LineLayer("ravaan-route-lines", LINES).withProperties(
                PropertyFactory.lineColor(color),
                PropertyFactory.lineWidth(4.5f),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)));
        LineLayer second = new LineLayer("ravaan-route-second", LINES).withProperties(
                PropertyFactory.lineColor(Expression.toColor(Expression.get("color2"))),
                PropertyFactory.lineWidth(4.5f),
                PropertyFactory.lineDasharray(new Float[]{2f, 2f}));
        second.setFilter(Expression.has("color2"));
        loaded.addLayer(second);
        loaded.addLayer(new SymbolLayer("ravaan-route-names", LINES).withProperties(
                PropertyFactory.symbolPlacement(Property.SYMBOL_PLACEMENT_LINE),
                PropertyFactory.textField(Expression.get("label")),
                PropertyFactory.textFont(FONT),
                PropertyFactory.textSize(12f),
                PropertyFactory.textOffset(new Float[]{0f, -1f}),
                PropertyFactory.textColor(label),
                PropertyFactory.textHaloColor(background),
                PropertyFactory.textHaloWidth(2f)));
        // A halo under the stop whose sheet is open.
        loaded.addLayer(new CircleLayer("ravaan-selected-halo", SELECTED).withProperties(
                PropertyFactory.circleColor(
                        ContextCompat.getColor(requireContext(), R.color.map_label)),
                PropertyFactory.circleRadius(11f),
                PropertyFactory.circleOpacity(0.45f)));
        loaded.addLayer(new CircleLayer(STOP_LAYER, STOPS).withProperties(
                PropertyFactory.circleColor(background),
                PropertyFactory.circleRadius(5f),
                PropertyFactory.circleStrokeColor(color),
                PropertyFactory.circleStrokeWidth(2.5f)));
        SymbolLayer stopNames = new SymbolLayer("ravaan-stop-names", STOPS).withProperties(
                PropertyFactory.textField(Expression.get("name")),
                PropertyFactory.textFont(FONT),
                PropertyFactory.textSize(11f),
                PropertyFactory.textAnchor(Property.TEXT_ANCHOR_TOP),
                PropertyFactory.textOffset(new Float[]{0f, 0.8f}),
                PropertyFactory.textColor(label),
                PropertyFactory.textHaloColor(background),
                PropertyFactory.textHaloWidth(1.5f));
        stopNames.setMinZoom(12f);
        loaded.addLayer(stopNames);
        loaded.addLayer(new CircleLayer("ravaan-me-dot", ME).withProperties(
                PropertyFactory.circleColor(
                        ContextCompat.getColor(requireContext(), R.color.map_me)),
                PropertyFactory.circleRadius(8f),
                PropertyFactory.circleStrokeColor(
                        ContextCompat.getColor(requireContext(), R.color.on_service)),
                PropertyFactory.circleStrokeWidth(3f)));
        markers.addTo(loaded);
    }

    /** Draws the current selection and moves the camera if the selection is new. */
    private void render() {
        MapViewModel.Layers layers = viewModel.getLayers().getValue();
        if (style == null || !style.isFullyLoaded() || layers == null) {
            return;
        }
        setData(LINES, layers.lines);
        setData(STOPS, layers.stops);

        boolean isNew = viewModel.fitted != layers.selection;
        // Take the saved camera now, so a second redraw cannot use it again.
        CameraPosition saved = viewModel.camera;
        viewModel.camera = null;
        viewModel.fitted = layers.selection;
        // Wait until the map view has a size, which fitting to bounds needs.
        binding.map.post(() -> {
            if (binding == null) {
                return;
            }
            if (!isNew && saved != null) {
                map.moveCamera(CameraUpdateFactory.newCameraPosition(saved));
            } else if (isNew && layers.focusStop != null) {
                map.moveCamera(CameraUpdateFactory.newLatLngZoom(layers.focusStop, STOP_ZOOM));
            } else if (isNew && layers.extent.size() > 1) {
                int side = dp(40);
                LatLngBounds bounds =
                        new LatLngBounds.Builder().includes(layers.extent).build();
                map.moveCamera(CameraUpdateFactory.newLatLngBounds(
                        bounds, side, dp(120), side, dp(60)));
            }
        });
    }

    private void setData(String sourceId, FeatureCollection data) {
        GeoJsonSource source = style.getSourceAs(sourceId);
        if (source != null) {
            source.setGeoJson(data);
        }
    }

    private void showMe(LocationViewModel.State state) {
        if (state == null) {
            return;
        }
        if (state.status == LocationViewModel.Status.FOUND) {
            if (style == null || !style.isFullyLoaded()) {
                return;
            }
            setData(ME, FeatureCollection.fromFeature(Feature.fromGeometry(
                    Point.fromLngLat(state.longitude, state.latitude))));
            if (centerOnMe) {
                centerOnMe = false;
                map.animateCamera(CameraUpdateFactory.newLatLngZoom(
                        new LatLng(state.latitude, state.longitude), STOP_ZOOM));
            }
        } else if (centerOnMe && (state.status == LocationViewModel.Status.DENIED
                || state.status == LocationViewModel.Status.UNAVAILABLE)) {
            centerOnMe = false;
            Toast.makeText(requireContext(), state.status == LocationViewModel.Status.DENIED
                    ? R.string.location_denied : R.string.location_unavailable,
                    Toast.LENGTH_LONG).show();
        }
    }

    /** Shows the sheet for the bus or stop under the finger, with some room around it for easy tapping. */
    private boolean openStopAt(LatLng tapped) {
        if (binding == null || style == null) {
            return false;
        }
        PointF at = map.getProjection().toScreenLocation(tapped);
        float reach = dp(20);
        RectF area = new RectF(at.x - reach, at.y - reach, at.x + reach, at.y + reach);
        // A bus is drawn above the stops, so it wins.
        List<Feature> buses = map.queryRenderedFeatures(
                area, BusMarkers.PILL_LAYER, BusMarkers.ARROW_LAYER,
                BusMarkers.DOT_LAYER);
        List<Feature> stops = map.queryRenderedFeatures(area, STOP_LAYER);
        viewModel.clearSheet();
        if (!buses.isEmpty()) {
            viewModel.sheetBusId = buses.get(0).getStringProperty("busId");
        } else if (!stops.isEmpty()) {
            viewModel.sheetStopId = stops.get(0).getStringProperty("stopId");
        }
        showSheet();
        showBusSheet();
        return !buses.isEmpty() || !stops.isEmpty();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    // The MapView must be told about the fragment's lifecycle.
    @Override
    public void onStart() {
        super.onStart();
        if (binding != null) {
            binding.map.onStart();
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        if (binding != null) {
            binding.map.onResume();
            // Restart the gliding from the newest positions.
            showLive();
        }
    }

    @Override
    public void onPause() {
        if (binding != null) {
            markers.pause();
            binding.map.onPause();
        }
        super.onPause();
    }

    @Override
    public void onStop() {
        if (binding != null) {
            binding.map.onStop();
        }
        super.onStop();
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (binding != null) {
            binding.map.onSaveInstanceState(outState);
        }
    }

    @Override
    public void onLowMemory() {
        super.onLowMemory();
        if (binding != null) {
            binding.map.onLowMemory();
        }
    }

    @Override
    public void onDestroyView() {
        if (map != null && style != null) {
            viewModel.camera = map.getCameraPosition();
        }
        markers.clear();
        binding.map.onDestroy();
        binding = null;
        map = null;
        style = null;
        centerOnMe = false;
        super.onDestroyView();
    }
}
