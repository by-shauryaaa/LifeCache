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
        LocationSampleEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
abstract class LifeCacheDatabase : RoomDatabase() {
    abstract fun observationDao(): ObservationDao
    abstract fun observationFtsDao(): ObservationFtsDao
    abstract fun knownPlaceDao(): KnownPlaceDao
    abstract fun graphDao(): GraphDao
    abstract fun resolutionDao(): ResolutionDao
    abstract fun syncStateDao(): SyncStateDao
    abstract fun locationSampleDao(): LocationSampleDao

    companion object {
        const val FILE_NAME = "lifecache.db"

        fun create(context: Context): LifeCacheDatabase =
            Room.databaseBuilder(context, LifeCacheDatabase::class.java, FILE_NAME)
                // v1 only ever held seeded demo data, so it may be wiped.
                // From v2 on the phone holds REAL data (GUIDE §8): every schema change needs a
                // real Migration. Without one Room crashes instead of silently deleting data.
                .fallbackToDestructiveMigrationFrom(1)
                .build()
    }
}
