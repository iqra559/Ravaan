package com.example.mdaproject.data.local;

import androidx.annotation.NonNull;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;

/** Hand-written database upgrades. */
final class Migrations {

    /** Favourite routes are now stored per service. A saved route keeps all its services. */
    static final Migration FROM_2_TO_3 = new Migration(2, 3) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("CREATE TABLE `favourite_route_new` (`routeId` TEXT NOT NULL, "
                    + "`serviceType` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, "
                    + "PRIMARY KEY(`routeId`, `serviceType`), FOREIGN KEY(`routeId`) "
                    + "REFERENCES `route`(`routeId`) ON UPDATE NO ACTION ON DELETE NO ACTION )");
            db.execSQL("INSERT INTO favourite_route_new (routeId, serviceType, createdAt) "
                    + "SELECT f.routeId, s.serviceType, f.createdAt FROM favourite_route f "
                    + "JOIN route_service s ON s.routeId = f.routeId");
            db.execSQL("DROP TABLE favourite_route");
            db.execSQL("ALTER TABLE favourite_route_new RENAME TO favourite_route");
        }
    };

    private Migrations() {
    }
}
