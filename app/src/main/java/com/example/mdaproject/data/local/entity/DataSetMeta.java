package com.example.mdaproject.data.local.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

/** Single-row marker that says which packaged route-data version is imported (spec 10.2). */
@Entity(tableName = "data_set_meta")
public class DataSetMeta {

    public static final int SINGLETON_ID = 1;

    @PrimaryKey
    public final int singletonId;

    @NonNull
    public final String routeDataVersion;

    /** Epoch milliseconds. */
    public final long importedAt;

    @NonNull
    public final String sourceNotes;

    public DataSetMeta(int singletonId, @NonNull String routeDataVersion, long importedAt,
                       @NonNull String sourceNotes) {
        this.singletonId = singletonId;
        this.routeDataVersion = routeDataVersion;
        this.importedAt = importedAt;
        this.sourceNotes = sourceNotes;
    }
}
