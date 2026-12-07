package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters

class Converters {
    @TypeConverter
    fun fromCategory(value: DownloadCategory): String = value.name

    @TypeConverter
    fun toCategory(value: String): DownloadCategory =
        runCatching { DownloadCategory.valueOf(value) }.getOrDefault(DownloadCategory.OTHER)

    @TypeConverter
    fun fromStatus(value: DownloadStatus): String = value.name

    @TypeConverter
    fun toStatus(value: String): DownloadStatus =
        runCatching { DownloadStatus.valueOf(value) }.getOrDefault(DownloadStatus.QUEUED)

    @TypeConverter
    fun fromSegmentStatus(value: SegmentStatus): String = value.name

    @TypeConverter
    fun toSegmentStatus(value: String): SegmentStatus =
        runCatching { SegmentStatus.valueOf(value) }.getOrDefault(SegmentStatus.PENDING)
}

@Database(
    entities = [
        DownloadTaskEntity::class,
        DownloadSegmentEntity::class,
        SubtitleFileEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun downloadDao(): DownloadDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "alfa_udm.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
