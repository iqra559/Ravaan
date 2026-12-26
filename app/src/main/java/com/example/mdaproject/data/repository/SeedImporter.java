package com.example.mdaproject.data.repository;

import android.content.Context;
import android.util.Log;

import com.example.mdaproject.data.local.AppDatabase;
import com.example.mdaproject.data.local.entity.DataSetMeta;
import com.example.mdaproject.data.local.entity.StaticData;
import com.example.mdaproject.domain.seed.SeedData;
import com.example.mdaproject.domain.seed.SeedValidator;
import com.google.gson.Gson;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Loads assets/route_seed.json into Room on first launch, and again whenever the packaged
 * data version changes. Runs on a background thread only.
 */
public class SeedImporter {

    private static final String TAG = "SeedImporter";
    private static final String ASSET = "route_seed.json";

    private final Context context;
    private final AppDatabase database;

    public SeedImporter(Context context, AppDatabase database) {
        this.context = context.getApplicationContext();
        this.database = database;
    }

    public void importIfNeeded() {
        try (Reader reader = new InputStreamReader(context.getAssets().open(ASSET),
                StandardCharsets.UTF_8)) {
            SeedData seed = new Gson().fromJson(reader, SeedData.class);
            DataSetMeta current = database.dataSetMetaDao().get();
            if (seed != null && current != null
                    && current.routeDataVersion.equals(seed.routeDataVersion)) {
                return;
            }
            List<String> errors = SeedValidator.validate(seed);
            if (!errors.isEmpty()) {
                Log.e(TAG, "Route data rejected: " + errors);
                return;
            }
            StaticData data = SeedMapper.toStaticData(seed, System.currentTimeMillis());
            database.dataImportDao().replaceStaticData(data);
            Log.i(TAG, "Imported " + data.routes.size() + " routes, " + data.stops.size()
                    + " stops, " + data.buses.size() + " buses (version " + seed.routeDataVersion + ")");
        } catch (IOException | RuntimeException e) {
            // The transaction rolls back, so the previous data stays as it was.
            Log.e(TAG, "Route data import failed", e);
        }
    }
}
