package com.example.mdaproject.data.local.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.example.mdaproject.data.local.entity.DataSetMeta;

/** Call these methods from a background thread only. */
@Dao
public interface DataSetMetaDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsert(DataSetMeta meta);

    @Query("SELECT * FROM data_set_meta WHERE singletonId = 1")
    DataSetMeta get();
}
