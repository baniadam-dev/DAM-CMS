package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.model.CameraProtocol
import com.example.data.model.StreamQuality

class Converters {
    @TypeConverter
    fun fromProtocol(protocol: CameraProtocol): String = protocol.name

    @TypeConverter
    fun toProtocol(value: String): CameraProtocol =
        CameraProtocol.entries.firstOrNull { it.name == value } ?: CameraProtocol.RTSP

    @TypeConverter
    fun fromStreamQuality(quality: StreamQuality): String = quality.name

    @TypeConverter
    fun toStreamQuality(value: String): StreamQuality =
        StreamQuality.entries.firstOrNull { it.name == value } ?: StreamQuality.HD
}

@Database(
    entities = [CameraEntity::class, RecordingEntity::class],
    version = 2,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun cameraDao(): CameraDao
    abstract fun recordingDao(): RecordingDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE cameras ADD COLUMN streamUrlSd TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE cameras ADD COLUMN streamQuality TEXT NOT NULL DEFAULT 'HD'")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "sentracam_cms.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
