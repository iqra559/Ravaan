package com.example.mdaproject.data.local;

import android.content.Context;

import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;

import com.example.mdaproject.data.local.dao.DataSetMetaDao;
import com.example.mdaproject.data.local.entity.DataSetMeta;

/**
 * Room database shell (spec section 10). Phase 1 only has the DataSetMeta table so the
 * database compiles and exports its schema. Route, stop and favourite tables are added
 * in later phases (bump the version and write a migration, never use destructive migration).
 */
@Database(entities = {DataSetMeta.class}, version = 1, exportSchema = true)
public abstract class AppDatabase extends RoomDatabase {

    public static final String DB_NAME = "ravaan.db";

    public abstract DataSetMetaDao dataSetMetaDao();

    public static AppDatabase create(Context context) {
        return Room.databaseBuilder(context.getApplicationContext(), AppDatabase.class, DB_NAME)
                .build();
    }
}
