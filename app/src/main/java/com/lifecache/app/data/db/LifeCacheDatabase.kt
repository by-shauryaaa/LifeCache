package com.lifecache.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ObservationEntity::class,
        ObservationFtsEntity::class,
        KnownPlaceEntity::class,
        EventEntity::class,
        InferenceEntity::class,
        ContradictionEntity::class,
        EdgeEntity::class,
        ContradictionResolutionEntity::class,
        SyncStateEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class LifeCacheDatabase : RoomDatabase() {
    abstract fun observationDao(): ObservationDao
    abstract fun observationFtsDao(): ObservationFtsDao
    abstract fun knownPlaceDao(): KnownPlaceDao
    abstract fun graphDao(): GraphDao
    abstract fun resolutionDao(): ResolutionDao
    abstract fun syncStateDao(): SyncStateDao

    companion object {
        const val FILE_NAME = "lifecache.db"

        fun create(context: Context): LifeCacheDatabase =
            Room.databaseBuilder(context, LifeCacheDatabase::class.java, FILE_NAME)
                // OK ONLY until Thursday Dec 3 (GUIDE §8). After real demo data exists,
                // remove this and write a real Migration for every schema change.
                .fallbackToDestructiveMigration()
                .build()
    }
}
