package com.example.mdaproject.presentation.passenger;

import android.graphics.PointF;
import android.graphics.RectF;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.example.mdaproject.MainActivity;
import com.example.mdaproject.R;
import com.example.mdaproject.databinding.FragmentMapBinding;
import com.example.mdaproject.domain.ServiceType;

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
import org.maplibre.android.style.sources.GeoJsonSource;
import org.maplibre.geojson.Feature;
import org.maplibre.geojson.FeatureCollection;
import org.maplibre.geojson.Point;

import java.util.List;

/** Map tab: route lines and stops on an OpenFreeMap map. Buses come with the simulator. */
public class MapFragment extends Fragment {

    private static final String STYLE_URL = "https://tiles.openfreemap.org/styles/dark";
    private static final String LINES = "ravaan-lines";
    private static final String STOPS = "ravaan-stops";
    private static final String ME = "ravaan-me";
    private static final String STOP_LAYER = "ravaan-stop-circles";
    /** OpenFreeMap serves this font; the MapLibre default is not available there. */
    private static final String[] FONT = {"Noto Sans Regular"};
    private static final LatLng KARACHI = new LatLng(24.8800, 67.1000);
    private static final double STOP_ZOOM = 14.5;

    private final LocationAccess locationAccess = new LocationAccess(this);

    private FragmentMapBinding binding;
    private MapViewModel viewModel;
    private LocationViewModel location;
    private MapLibreMap map;
    private Style style;
    /** True after the location button is tapped, until the camera has moved there. */
    private boolean centerOnMe;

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

        viewModel.getSelection().observe(getViewLifecycleOwner(), this::showChips);
        viewModel.getLayers().observe(getViewLifecycleOwner(), layers -> render());
        location.getState().observe(getViewLifecycleOwner(), this::showMe);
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
        map.setStyle(new Style.Builder().fromUri(STYLE_URL), loaded -> {
            if (binding == null) {
                return;
            }
            style = loaded;
            binding.error.setVisibility(View.GONE);
            addLayers(loaded);
            render();
            showMe(location.getState().getValue());
        });
    }

    private void addLayers(Style loaded) {
        loaded.addSource(new GeoJsonSource(LINES));
        loaded.addSource(new GeoJsonSource(STOPS));
        loaded.addSource(new GeoJsonSource(ME));
        Expression color = Expression.toColor(Expression.get("color"));
        int background = ContextCompat.getColor(requireContext(), R.color.map_land);
        int label = ContextCompat.getColor(requireContext(), R.color.map_label);

        loaded.addLayer(new LineLayer("ravaan-route-lines", LINES).withProperties(
                PropertyFactory.lineColor(color),
                PropertyFactory.lineWidth(4.5f),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)));
        loaded.addLayer(new SymbolLayer("ravaan-route-names", LINES).withProperties(
                PropertyFactory.symbolPlacement(Property.SYMBOL_PLACEMENT_LINE),
                PropertyFactory.textField(Expression.get("label")),
                PropertyFactory.textFont(FONT),
                PropertyFactory.textSize(12f),
                PropertyFactory.textOffset(new Float[]{0f, -1f}),
                PropertyFactory.textColor(label),
                PropertyFactory.textHaloColor(background),
                PropertyFactory.textHaloWidth(2f)));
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

    /** Opens the stop under the finger, with some room around it for easy tapping. */
    private boolean openStopAt(LatLng tapped) {
        if (binding == null || style == null) {
            return false;
        }
        PointF at = map.getProjection().toScreenLocation(tapped);
        float reach = dp(20);
        List<Feature> hits = map.queryRenderedFeatures(
                new RectF(at.x - reach, at.y - reach, at.x + reach, at.y + reach), STOP_LAYER);
        if (hits.isEmpty()) {
            return false;
        }
        StopDetailFragment.open(binding.getRoot(), hits.get(0).getStringProperty("stopId"));
        return true;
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
        }
    }

    @Override
    public void onPause() {
        if (binding != null) {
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
        binding.map.onDestroy();
        binding = null;
        map = null;
        style = null;
        centerOnMe = false;
        super.onDestroyView();
    }
}
