package com.markali.space.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.markali.space.data.local.dao.ApplicationDao
import com.markali.space.data.local.dao.EnvironmentDao
import com.markali.space.data.local.dao.ProfileDao
import com.markali.space.data.local.dao.ProxyDao
import com.markali.space.data.local.dao.SessionDao
import com.markali.space.data.local.dao.SettingsDao
import com.markali.space.data.local.dao.VpnDao
import com.markali.space.data.local.entities.ApplicationEntity
import com.markali.space.data.local.entities.EnvironmentEntity
import com.markali.space.data.local.entities.ProfileEntity
import com.markali.space.data.local.entities.ProxyConfigurationEntity
import com.markali.space.data.local.entities.SessionEntity
import com.markali.space.data.local.entities.SettingsEntity
import com.markali.space.data.local.entities.VpnConfigurationEntity

@Database(
    entities = [
        ApplicationEntity::class,
        EnvironmentEntity::class,
        ProfileEntity::class,
        ProxyConfigurationEntity::class,
        VpnConfigurationEntity::class,
        SessionEntity::class,
        SettingsEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class MarkaliDatabase : RoomDatabase() {
    abstract fun applicationDao(): ApplicationDao
    abstract fun environmentDao(): EnvironmentDao
    abstract fun profileDao(): ProfileDao
    abstract fun proxyDao(): ProxyDao
    abstract fun vpnDao(): VpnDao
    abstract fun sessionDao(): SessionDao
    abstract fun settingsDao(): SettingsDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE applications ADD COLUMN notes TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE environments ADD COLUMN notes TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE profiles ADD COLUMN lastInspectedAt INTEGER NOT NULL DEFAULT 0")
            }
        }

        @Volatile
        private var INSTANCE: MarkaliDatabase? = null

        fun getInstance(context: Context): MarkaliDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MarkaliDatabase::class.java,
                    "markali_space.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
