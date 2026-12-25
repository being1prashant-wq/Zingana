package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [WidgetConfigEntity::class],
    version = 2,
    exportSchema = false,
)
abstract class WidgetDatabase : RoomDatabase() {
    abstract fun widgetDao(): WidgetDao

    companion object {
        @Volatile
        private var instance: WidgetDatabase? = null

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE widget_configs ADD COLUMN customName TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE widget_configs ADD COLUMN clickActionType TEXT NOT NULL DEFAULT 'NONE'")
                db.execSQL("ALTER TABLE widget_configs ADD COLUMN clickTargetPackage TEXT")
                db.execSQL("ALTER TABLE widget_configs ADD COLUMN clickTargetClass TEXT")
                db.execSQL("ALTER TABLE widget_configs ADD COLUMN clickTargetLabel TEXT")
                db.execSQL("ALTER TABLE widget_configs ADD COLUMN clickTargetData TEXT")
            }
        }

        fun getInstance(context: Context): WidgetDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    WidgetDatabase::class.java,
                    "invisible_photo_widget.db",
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
