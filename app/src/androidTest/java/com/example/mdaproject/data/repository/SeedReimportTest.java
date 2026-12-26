package com.example.mdaproject.data.repository;

import static org.junit.Assert.assertEquals;

import android.content.Context;

import androidx.room.Room;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.example.mdaproject.data.local.AppDatabase;
import com.example.mdaproject.data.local.entity.FavouriteRoute;
import com.example.mdaproject.data.local.entity.FavouriteStop;
import com.example.mdaproject.data.local.entity.StaticData;
import com.example.mdaproject.domain.seed.SeedData;
import com.google.gson.Gson;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;

/** Runs on the emulator, against a throw-away in-memory database. */
@RunWith(AndroidJUnit4.class)
public class SeedReimportTest {

    @Test
    public void reimportKeepsFavouritesAndDoesNotDuplicateRows() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        SeedData seed;
        try (Reader reader = new InputStreamReader(context.getAssets().open("route_seed.json"),
                StandardCharsets.UTF_8)) {
            seed = new Gson().fromJson(reader, SeedData.class);
        }
        AppDatabase db = Room.inMemoryDatabaseBuilder(context, AppDatabase.class).build();
        try {
            StaticData first = SeedMapper.toStaticData(seed, 1);
            db.dataImportDao().replaceStaticData(first);

            FavouriteRoute route = new FavouriteRoute();
            route.routeId = "R1";
            route.serviceType = "PINK";
            db.favouriteDao().addRoute(route);
            FavouriteStop stop = new FavouriteStop();
            stop.stopId = "tower";
            db.favouriteDao().addStop(stop);

            db.dataImportDao().replaceStaticData(SeedMapper.toStaticData(seed, 2));

            assertEquals(1, db.favouriteDao().getRoutes().size());
            assertEquals(1, db.favouriteDao().getStops().size());
            assertEquals(6, db.routeDao().getRoutes().size());
            assertEquals(first.stops.size(), db.stopDao().getStops().size());
            assertEquals(32, db.fleetDao().getBuses().size());
        } finally {
            db.close();
        }
    }
}
