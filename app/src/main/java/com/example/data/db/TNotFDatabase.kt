package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        GlobalConfigEntity::class,
        AppEdgeConfigEntity::class,
        AlertEventEntity::class,
        ServiceHealthEntity::class,
    ],
    version = 3,
    exportSchema = false,
)
abstract class TNotFDatabase : RoomDatabase() {
    abstract fun tnotfDao(): TNotFDao

    companion object {
        @Volatile
        private var INSTANCE: TNotFDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE global_config ADD COLUMN gradientMidArgb INTEGER NOT NULL DEFAULT ${0xFF6B5BFFL}")
                db.execSQL("ALTER TABLE global_config ADD COLUMN gradientColorCount INTEGER NOT NULL DEFAULT 2")
                db.execSQL("ALTER TABLE global_config ADD COLUMN transparency REAL NOT NULL DEFAULT 1.0")
                db.execSQL("ALTER TABLE global_config ADD COLUMN colorIntensity REAL NOT NULL DEFAULT 1.0")
                db.execSQL("ALTER TABLE global_config ADD COLUMN gradientDirection TEXT NOT NULL DEFAULT 'CLOCKWISE'")
                db.execSQL("ALTER TABLE global_config ADD COLUMN animationDirection TEXT NOT NULL DEFAULT 'CLOCKWISE'")
                db.execSQL("ALTER TABLE global_config ADD COLUMN screenMarginDp REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE global_config ADD COLUMN lightingPosition TEXT NOT NULL DEFAULT 'FULL_BORDER'")
                db.execSQL("ALTER TABLE global_config ADD COLUMN stackingBehavior TEXT NOT NULL DEFAULT 'REPLACE'")
                db.execSQL("ALTER TABLE global_config ADD COLUMN backgroundMonitoringEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE global_config ADD COLUMN foregroundServiceEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE global_config ADD COLUMN restoreOnBoot INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE global_config ADD COLUMN customPulseRate REAL NOT NULL DEFAULT 1.6")
                db.execSQL("ALTER TABLE global_config ADD COLUMN customDashRatio REAL NOT NULL DEFAULT 0.35")
                db.execSQL("ALTER TABLE global_config ADD COLUMN customShimmerAmount REAL NOT NULL DEFAULT 0.55")

                db.execSQL("ALTER TABLE app_edge_config ADD COLUMN gradientMidArgb INTEGER NOT NULL DEFAULT ${0xFF6B5BFFL}")
                db.execSQL("ALTER TABLE app_edge_config ADD COLUMN gradientColorCount INTEGER NOT NULL DEFAULT 2")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `service_health` (
                        `id` INTEGER NOT NULL,
                        `listenerConnected` INTEGER NOT NULL,
                        `foregroundRunning` INTEGER NOT NULL,
                        `lastNotificationPkg` TEXT,
                        `lastNotificationApp` TEXT,
                        `lastNotificationAtMs` INTEGER NOT NULL,
                        `lastRecoveryAtMs` INTEGER NOT NULL,
                        `recoveryCount` INTEGER NOT NULL,
                        `lastBootRestoreAtMs` INTEGER NOT NULL,
                        `duplicatesSkipped` INTEGER NOT NULL,
                        `lastErrorSummary` TEXT,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE global_config ADD COLUMN appearancePreset TEXT NOT NULL DEFAULT 'CUSTOM_TNOTF'")
                db.execSQL("ALTER TABLE global_config ADD COLUMN popupDesign TEXT NOT NULL DEFAULT 'APP_ICON_FIRST'")
                db.execSQL("ALTER TABLE global_config ADD COLUMN bannerAnimation TEXT NOT NULL DEFAULT 'APP_ICON_FIRST'")
                db.execSQL("ALTER TABLE global_config ADD COLUMN iconAnimation TEXT NOT NULL DEFAULT 'SPRING_POP'")
                db.execSQL("ALTER TABLE global_config ADD COLUMN bannerPosition TEXT NOT NULL DEFAULT 'TOP'")
                db.execSQL("ALTER TABLE global_config ADD COLUMN bannerWidthFraction REAL NOT NULL DEFAULT 0.92")
                db.execSQL("ALTER TABLE global_config ADD COLUMN bannerHeightDp REAL NOT NULL DEFAULT 68.0")
                db.execSQL("ALTER TABLE global_config ADD COLUMN bannerBgColorArgb INTEGER NOT NULL DEFAULT ${0xFF1A1D24L}")
                db.execSQL("ALTER TABLE global_config ADD COLUMN bannerTransparency REAL NOT NULL DEFAULT 0.90")
                db.execSQL("ALTER TABLE global_config ADD COLUMN bannerCornerRadiusDp REAL NOT NULL DEFAULT 24.0")
                db.execSQL("ALTER TABLE global_config ADD COLUMN bannerBorderThicknessDp REAL NOT NULL DEFAULT 1.2")
                db.execSQL("ALTER TABLE global_config ADD COLUMN bannerShadowIntensity REAL NOT NULL DEFAULT 0.55")
                db.execSQL("ALTER TABLE global_config ADD COLUMN bannerBlurEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE global_config ADD COLUMN iconSizeDp REAL NOT NULL DEFAULT 36.0")
                db.execSQL("ALTER TABLE global_config ADD COLUMN iconInitialDelayMs INTEGER NOT NULL DEFAULT 550")
                db.execSQL("ALTER TABLE global_config ADD COLUMN iconExpandSpeedMs INTEGER NOT NULL DEFAULT 420")
                db.execSQL("ALTER TABLE global_config ADD COLUMN bannerDurationMs INTEGER NOT NULL DEFAULT 4500")
                db.execSQL("ALTER TABLE global_config ADD COLUMN showAppIcon INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE global_config ADD COLUMN showAppName INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE global_config ADD COLUMN showTitle INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE global_config ADD COLUMN showMessage INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE global_config ADD COLUMN showTimestamp INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE global_config ADD COLUMN bannerTextSizeSp REAL NOT NULL DEFAULT 13.0")
                db.execSQL("ALTER TABLE global_config ADD COLUMN bannerTextColorArgb INTEGER NOT NULL DEFAULT ${0xFFFFFFFFL}")
                db.execSQL("ALTER TABLE global_config ADD COLUMN groupNotifications INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE global_config ADD COLUMN hideSensitiveContent INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE global_config ADD COLUMN iconOnlyPrivacy INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE global_config ADD COLUMN hidePreviewsOnLockScreen INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE global_config ADD COLUMN preventSystemDuplicates INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE global_config ADD COLUMN replaceSystemPopup INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE global_config ADD COLUMN chargingEdgeEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE global_config ADD COLUMN chargingColorArgb INTEGER NOT NULL DEFAULT ${0xFF30D158L}")
                db.execSQL("ALTER TABLE global_config ADD COLUMN lowBatteryEdgeEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE global_config ADD COLUMN lowBatteryThreshold INTEGER NOT NULL DEFAULT 15")
                db.execSQL("ALTER TABLE global_config ADD COLUMN lowBatteryColorArgb INTEGER NOT NULL DEFAULT ${0xFFFF9F0AL}")
                db.execSQL("ALTER TABLE global_config ADD COLUMN musicReactiveEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE global_config ADD COLUMN incomingCallEdgeEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE global_config ADD COLUMN incomingCallColorArgb INTEGER NOT NULL DEFAULT ${0xFF0A84FFL}")
                db.execSQL("ALTER TABLE global_config ADD COLUMN notificationBubblesEnabled INTEGER NOT NULL DEFAULT 1")

                db.execSQL("ALTER TABLE app_edge_config ADD COLUMN appearancePreset TEXT NOT NULL DEFAULT 'CUSTOM_TNOTF'")
                db.execSQL("ALTER TABLE app_edge_config ADD COLUMN popupDesign TEXT NOT NULL DEFAULT 'APP_ICON_FIRST'")
                db.execSQL("ALTER TABLE app_edge_config ADD COLUMN bannerAnimation TEXT NOT NULL DEFAULT 'APP_ICON_FIRST'")
                db.execSQL("ALTER TABLE app_edge_config ADD COLUMN iconAnimation TEXT NOT NULL DEFAULT 'SPRING_POP'")
                db.execSQL("ALTER TABLE app_edge_config ADD COLUMN bannerBgColorArgb INTEGER NOT NULL DEFAULT ${0xFF1A1D24L}")
                db.execSQL("ALTER TABLE app_edge_config ADD COLUMN bannerTransparency REAL NOT NULL DEFAULT 0.90")
                db.execSQL("ALTER TABLE app_edge_config ADD COLUMN excluded INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE app_edge_config ADD COLUMN replaceSystemPopup INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE app_edge_config ADD COLUMN hideSensitiveContent INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun getInstance(context: Context): TNotFDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    TNotFDatabase::class.java,
                    "tnotf_edge_lighting.db",
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
