package com.example.mdaproject.data.local;

import android.content.Context;

import androidx.room.AutoMigration;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;

import com.example.mdaproject.data.local.dao.DataImportDao;
import com.example.mdaproject.data.local.dao.DataSetMetaDao;
import com.example.mdaproject.data.local.dao.FavouriteDao;
import com.example.mdaproject.data.local.dao.FleetDao;
import com.example.mdaproject.data.local.dao.RouteDao;
import com.example.mdaproject.data.local.dao.StopDao;
import com.example.mdaproject.data.local.entity.DataSetMeta;
import com.example.mdaproject.data.local.entity.FavouriteRoute;
import com.example.mdaproject.data.local.entity.FavouriteStop;
import com.example.mdaproject.data.local.entity.FleetBusConfig;
import com.example.mdaproject.data.local.entity.Route;
import com.example.mdaproject.data.local.entity.RouteDirection;
import com.example.mdaproject.data.local.entity.RoutePoint;
import com.example.mdaproject.data.local.entity.RouteService;
import com.example.mdaproject.data.local.entity.RouteStop;
import com.example.mdaproject.data.local.entity.ServiceCategory;
import com.example.mdaproject.data.local.entity.Stop;

/**
 * Room database (spec section 10). Version 2 added the route, favourite and bus tables;
 * version 3 stores favourite routes per service.
 * For every later change bump the version and add a migration; never use destructive migration.
 */
@Database(
        entities = {DataSetMeta.class, ServiceCategory.class, Route.class, RouteService.class,
                Stop.class, RouteDirection.class, RoutePoint.class, RouteStop.class,
                FavouriteRoute.class, FavouriteStop.class, FleetBusConfig.class},
        version = 3,
        exportSchema = true,
        autoMigrations = {@AutoMigration(from = 1, to = 2)})
public abstract class AppDatabase extends RoomDatabase {

    public static final String DB_NAME = "ravaan.db";

    public abstract DataSetMetaDao dataSetMetaDao();

    public abstract DataImportDao dataImportDao();

    public abstract RouteDao routeDao();

    public abstract StopDao stopDao();

    public abstract FleetDao fleetDao();

    public abstract FavouriteDao favouriteDao();

    public static AppDatabase create(Context context) {
        return Room.databaseBuilder(context.getApplicationContext(), AppDatabase.class, DB_NAME)
                .addMigrations(Migrations.FROM_2_TO_3)
                .build();
    }
}
