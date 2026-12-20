package com.example

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.view.View
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.InstalledAppsRepository
import com.example.data.TNotFRepository
import com.example.data.db.AppEdgeConfigEntity
import com.example.data.db.GlobalConfigEntity
import com.example.data.db.TNotFDatabase
import com.example.data.model.AnimationDirection
import com.example.data.model.BannerAnimation
import com.example.data.model.BannerPosition
import com.example.data.model.ColorMode
import com.example.data.model.GradientDirection
import com.example.data.model.IconAnimation
import com.example.data.model.LightingPosition
import com.example.data.model.LightingStyle
import com.example.data.model.LockScreenBehavior
import com.example.data.model.NotificationPreset
import com.example.data.model.PopupDesign
import com.example.data.model.SoundEffect
import com.example.data.model.StackingBehavior
import com.example.data.model.WakeResultStatus
import com.example.service.BootAndPackageReceiver
import com.example.service.EdgeLightingOverlayView
import com.example.service.NotificationDeduplicator
import com.example.service.ServiceHealthStore
import com.example.service.SystemPopupBannerView
import com.example.sound.SoundEffectsPlayer
import com.example.wake.ScreenWakeEngine
import com.example.wake.SystemDuplicateGuard
import com.example.wake.SystemPermissionHelper
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TNotFRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: TNotFDatabase
    private lateinit var appsRepo: InstalledAppsRepository
    private lateinit var repository: TNotFRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, TNotFDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        appsRepo = InstalledAppsRepository(context)
        repository = TNotFRepository(db.tnotfDao(), appsRepo)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `global defaults and per-app overrides persist and resolve accurately`() = runTest {
        repository.ensureDefaultsInitialized()
        repository.updateGlobalConfig {
            it.copy(
                lightingStyle = LightingStyle.AURORA.name,
                colorMode = ColorMode.GRADIENT.name,
                gradientColorCount = 3,
                gradientStartArgb = 0xFF112233,
                gradientMidArgb = 0xFF445566,
                gradientEndArgb = 0xFF778899,
                screenMarginDp = 8f,
                transparency = 0.75f,
            )
        }

        val globalResolved = repository.resolveConfigForApp("com.unknown.app")
        assertFalse(globalResolved.isCustomOverride)
        assertEquals(LightingStyle.AURORA, globalResolved.style)
        assertEquals(3, globalResolved.resolvedColorArgbs().size)
        assertEquals(8f, globalResolved.screenMarginDp, 0.01f)
        assertEquals(0.75f, globalResolved.transparency, 0.01f)

        repository.saveAppConfig(
            AppEdgeConfigEntity(
                packageName = "com.custom.messenger",
                appLabel = "Messenger",
                useCustomOverride = true,
                enabled = true,
                colorMode = ColorMode.SOLID.name,
                solidColorArgb = 0xFFFF4DA6,
                lightingStyle = LightingStyle.ELECTRIC_GLOW.name,
                durationMs = 9000,
                brightness = 0.65f,
                screenWakeEnabled = false,
                soundEffect = SoundEffect.CRYSTAL.name,
            )
        )

        val appResolved = repository.resolveConfigForApp("com.custom.messenger")
        assertTrue(appResolved.isCustomOverride)
        assertEquals(LightingStyle.ELECTRIC_GLOW, appResolved.style)
        assertEquals(ColorMode.SOLID, appResolved.colorMode)
        assertEquals(0xFFFF4DA6, appResolved.solidColorArgb)
        assertEquals(9000, appResolved.durationMs)
        assertEquals(0.65f, appResolved.brightness, 0.01f)
        assertFalse(appResolved.screenWakeEnabled)
        assertEquals(SoundEffect.CRYSTAL, appResolved.soundEffect)

        repository.resetAppConfig("com.custom.messenger")
        assertFalse(repository.resolveConfigForApp("com.custom.messenger").isCustomOverride)
    }

    @Test
    fun `service health store persists notifications duplicates and recovery counts`() = runTest {
        repository.ensureDefaultsInitialized()
        ServiceHealthStore.resetStatus(repository)

        ServiceHealthStore.recordNotificationDetected(repository, "com.chat.app", "ChatApp", 123456L)
        ServiceHealthStore.recordDuplicateSkipped(repository)
        ServiceHealthStore.recordRecovery(repository, "Test recovery", isBootRestore = true, nowMs = 999999L)

        val saved = repository.getServiceHealthOnce()
        assertEquals("com.chat.app", saved.lastNotificationPkg)
        assertEquals("ChatApp", saved.lastNotificationApp)
        assertEquals(123456L, saved.lastNotificationAtMs)
        assertEquals(1, saved.duplicatesSkipped)
        assertEquals(1, saved.recoveryCount)
        assertEquals(999999L, saved.lastBootRestoreAtMs)
    }

    @Test
    fun `all 20 lighting effects render safely across positions and gradient directions`() = runTest {
        repository.ensureDefaultsInitialized()
        val view = EdgeLightingOverlayView(context)
        view.measure(
            View.MeasureSpec.makeMeasureSpec(360, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(760, View.MeasureSpec.EXACTLY),
        )
        view.layout(0, 0, 360, 760)
        val bitmap = Bitmap.createBitmap(360, 760, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val base = repository.resolveConfigForApp(context.packageName)
        LightingStyle.entries.forEachIndexed { idx, style ->
            val pos = LightingPosition.entries[idx % LightingPosition.entries.size]
            val gradDir = GradientDirection.entries[idx % GradientDirection.entries.size]
            val animDir = AnimationDirection.entries[idx % AnimationDirection.entries.size]
            val cfg = base.copy(
                style = style,
                lightingPosition = pos,
                gradientDirection = gradDir,
                animationDirection = animDir,
                colorMode = if (idx % 3 == 0) ColorMode.RAINBOW else if (idx % 2 == 0) ColorMode.GRADIENT else ColorMode.SOLID,
                gradientColorCount = (idx % 3) + 1,
                enabled = true,
            )
            view.updateConfig(cfg, scaleFactor = 1f, cornerRadiusScale = 1f, isActive = true)
            view.renderAtPhaseForTest(canvas, testPhase = (idx * 0.05f) % 1f)
        }
        view.stopAndReset()
        bitmap.recycle()
    }

    @Test
    fun `screen wake engine respects disabled config and propagates all v2 extras`() = runTest {
        repository.ensureDefaultsInitialized()
        val engine = ScreenWakeEngine(context, repository, SoundEffectsPlayer(context))

        repository.updateGlobalConfig { it.copy(edgeLightingEnabled = false) }
        val disabledResult = engine.dispatchAlert(context.packageName, "Title", "Body")
        assertEquals(WakeResultStatus.SKIPPED_DISABLED, disabledResult.status)

        repository.updateGlobalConfig {
            it.copy(
                edgeLightingEnabled = true,
                lightingStyle = LightingStyle.TRIPLE_GRADIENT.name,
                gradientColorCount = 3,
                gradientMidArgb = 0xFF00FFAA,
                screenMarginDp = 12f,
                transparency = 0.8f,
                colorIntensity = 1.2f,
                stackingBehavior = StackingBehavior.QUEUE.name,
                lockScreenBehavior = LockScreenBehavior.ICON_ONLY_ON_LOCK.name,
            )
        }
        val resolved = repository.resolveConfigForApp(context.packageName)
        val wakeIntent = engine.buildWakeIntent(resolved, "Hello", "World", isLockPreview = true)
        assertEquals(LightingStyle.TRIPLE_GRADIENT.name, wakeIntent.getStringExtra(ScreenWakeEngine.EXTRA_STYLE))
        assertEquals(3, wakeIntent.getIntExtra(ScreenWakeEngine.EXTRA_GRADIENT_COUNT, 0))
        assertEquals(0xFF00FFAA, wakeIntent.getLongExtra(ScreenWakeEngine.EXTRA_GRADIENT_MID, 0L))
        assertEquals(12f, wakeIntent.getFloatExtra(ScreenWakeEngine.EXTRA_SCREEN_MARGIN_DP, 0f), 0.01f)
        assertEquals(0.8f, wakeIntent.getFloatExtra(ScreenWakeEngine.EXTRA_TRANSPARENCY, 0f), 0.01f)
        assertEquals(StackingBehavior.QUEUE.name, wakeIntent.getStringExtra(ScreenWakeEngine.EXTRA_STACKING_BEHAVIOR))
    }

    @Test
    fun `readiness inspector and manufacturer battery guidance return valid state`() {
        val state = SystemPermissionHelper.inspectReadiness(context)
        assertTrue(state.androidVersionLabel.isNotBlank())
        assertTrue(SystemPermissionHelper.manufacturerBatteryGuidance().isNotBlank())
    }

    @Test
    fun `migration 1 to 2 preserves existing global config and app override rows`() {
        val dbName = "migration_test.db"
        context.deleteDatabase(dbName)
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `global_config` (
                            `id` INTEGER NOT NULL,
                            `edgeLightingEnabled` INTEGER NOT NULL,
                            `lightingStyle` TEXT NOT NULL,
                            `colorMode` TEXT NOT NULL,
                            `solidColorArgb` INTEGER NOT NULL,
                            `gradientStartArgb` INTEGER NOT NULL,
                            `gradientEndArgb` INTEGER NOT NULL,
                            `speedFactor` REAL NOT NULL,
                            `durationMs` INTEGER NOT NULL,
                            `thicknessDp` REAL NOT NULL,
                            `glowIntensity` REAL NOT NULL,
                            `brightness` REAL NOT NULL,
                            `screenWakeEnabled` INTEGER NOT NULL,
                            `lockScreenBehavior` TEXT NOT NULL,
                            `soundEffect` TEXT NOT NULL,
                            `vibrateEnabled` INTEGER NOT NULL,
                            `showBriefPopup` INTEGER NOT NULL,
                            `cornerRadiusDp` REAL NOT NULL,
                            `themePreference` TEXT NOT NULL,
                            `onboardingDismissed` INTEGER NOT NULL,
                            PRIMARY KEY(`id`)
                        )
                        """.trimIndent()
                    )
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `app_edge_config` (
                            `packageName` TEXT NOT NULL,
                            `appLabel` TEXT NOT NULL,
                            `useCustomOverride` INTEGER NOT NULL,
                            `enabled` INTEGER NOT NULL,
                            `colorMode` TEXT NOT NULL,
                            `solidColorArgb` INTEGER NOT NULL,
                            `gradientStartArgb` INTEGER NOT NULL,
                            `gradientEndArgb` INTEGER NOT NULL,
                            `lightingStyle` TEXT NOT NULL,
                            `durationMs` INTEGER NOT NULL,
                            `brightness` REAL NOT NULL,
                            `screenWakeEnabled` INTEGER NOT NULL,
                            `soundEffect` TEXT NOT NULL,
                            `updatedAtMs` INTEGER NOT NULL,
                            PRIMARY KEY(`packageName`)
                        )
                        """.trimIndent()
                    )
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `alert_events` (
                            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            `packageName` TEXT NOT NULL,
                            `appLabel` TEXT NOT NULL,
                            `colorMode` TEXT NOT NULL,
                            `primaryColorArgb` INTEGER NOT NULL,
                            `styleName` TEXT NOT NULL,
                            `wasScreenOn` INTEGER NOT NULL,
                            `wakeStatus` TEXT NOT NULL,
                            `message` TEXT NOT NULL,
                            `timestampMs` INTEGER NOT NULL
                        )
                        """.trimIndent()
                    )
                    db.execSQL(
                        "INSERT INTO global_config VALUES (1, 1, 'WAVE', 'SOLID', ${0xFF00FF00L}, ${0xFF3E91FFL}, ${0xFF00E5FFL}, 1.2, 6000, 6.0, 0.9, 0.85, 1, 'SHOW_OVER_LOCK_SCREEN', 'CHIME', 1, 1, 36.0, 'DARK', 0)"
                    )
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()

        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        val rawDb = helper.writableDatabase
        rawDb.close()
        helper.close()

        val migrated = Room.databaseBuilder(context, TNotFDatabase::class.java, dbName)
            .addMigrations(TNotFDatabase.MIGRATION_1_2, TNotFDatabase.MIGRATION_2_3)
            .allowMainThreadQueries()
            .build()

        val global = kotlinx.coroutines.runBlocking { migrated.tnotfDao().observeGlobalConfig().first() }
        assertNotNull(global)
        assertEquals("WAVE", global?.lightingStyle)
        assertEquals(6000, global?.durationMs)
        assertEquals(2, global?.gradientColorCount)
        assertEquals(LightingPosition.FULL_BORDER.name, global?.lightingPosition)
        assertEquals(NotificationPreset.CUSTOM_TNOTF.name, global?.appearancePreset)
        assertEquals(PopupDesign.APP_ICON_FIRST.name, global?.popupDesign)
        assertEquals(BannerAnimation.APP_ICON_FIRST.name, global?.bannerAnimation)
        assertEquals(true, global?.chargingEdgeEnabled)
        assertEquals(15, global?.lowBatteryThreshold)
        migrated.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `appearance presets, app duplication, and exclusion resolve properly`() = runTest {
        repository.ensureDefaultsInitialized()
        assertEquals(11, NotificationPreset.entries.size)
        assertEquals(9, PopupDesign.entries.size)
        assertEquals(12, BannerAnimation.entries.size)
        assertEquals(6, IconAnimation.entries.size)

        val source = AppEdgeConfigEntity(
            packageName = "com.source.chat",
            appLabel = "Source Chat",
            useCustomOverride = true,
            enabled = true,
            colorMode = ColorMode.SOLID.name,
            solidColorArgb = 0xFF00E5FF,
            appearancePreset = NotificationPreset.XIAOMI_HYPEROS.name,
            popupDesign = PopupDesign.EXPANDING.name,
            bannerAnimation = BannerAnimation.EXPAND.name,
            iconAnimation = IconAnimation.SPIN_IN.name,
            bannerBgColorArgb = 0xFF121214,
            bannerTransparency = 0.88f,
            hideSensitiveContent = true,
            replaceSystemPopup = true,
        )
        repository.saveAppConfig(source)
        repository.duplicateAppProfile(source, "com.target.mail", "Target Mail")

        val resolvedTarget = repository.resolveConfigForApp("com.target.mail")
        assertTrue(resolvedTarget.isCustomOverride)
        assertEquals("Target Mail", resolvedTarget.appLabel)
        assertEquals(NotificationPreset.XIAOMI_HYPEROS, resolvedTarget.appearance.preset)
        assertEquals(PopupDesign.EXPANDING, resolvedTarget.appearance.popupDesign)
        assertEquals(BannerAnimation.EXPAND, resolvedTarget.appearance.bannerAnimation)
        assertEquals(IconAnimation.SPIN_IN, resolvedTarget.appearance.iconAnimation)
        assertTrue(resolvedTarget.appearance.hideSensitiveContent)
        assertTrue(resolvedTarget.appearance.replaceSystemPopup)

        // Excluded app must resolve enabled = false and isExcluded = true
        repository.saveAppConfig(source.copy(packageName = "com.muted.app", excluded = true))
        val excluded = repository.resolveConfigForApp("com.muted.app")
        assertTrue(excluded.isExcluded)
        assertFalse(excluded.enabled)
    }

    @Test
    fun `system popup banner view renders across positions and privacy modes safely`() = runTest {
        repository.ensureDefaultsInitialized()
        val view = SystemPopupBannerView(context)
        val base = repository.resolveConfigForApp(context.packageName)

        BannerPosition.entries.forEach { pos ->
            val cfg = base.copy(
                appearance = base.appearance.copy(
                    position = pos,
                    popupDesign = PopupDesign.APP_ICON_FIRST,
                    bannerAnimation = BannerAnimation.APP_ICON_FIRST,
                    hidePreviewsOnLockScreen = true,
                )
            )
            view.showNotification(
                config = cfg,
                title = "New Message",
                message = "Sensitive content",
                iconBitmap = null,
                isLocked = true,
                groupCount = 3,
            )
            view.measure(
                View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2400, View.MeasureSpec.EXACTLY),
            )
            view.layout(0, 0, 1080, 2400)
            assertEquals(View.VISIBLE, view.visibility)
        }
        view.hideAndReset()
        assertEquals(View.GONE, view.visibility)
    }

    @Test
    fun `wake intent propagates appearance studio extras`() = runTest {
        repository.ensureDefaultsInitialized()
        val engine = ScreenWakeEngine(context, repository, SoundEffectsPlayer(context))
        repository.updateGlobalConfig {
            it.copy(
                appearancePreset = NotificationPreset.APPLE_IOS.name,
                popupDesign = PopupDesign.GLASS.name,
                bannerAnimation = BannerAnimation.IOS_BANNER.name,
                iconAnimation = IconAnimation.SPRING_POP.name,
                bannerPosition = BannerPosition.FLOATING.name,
                iconSizeDp = 42f,
                iconInitialDelayMs = 700,
                hideSensitiveContent = true,
            )
        }
        val resolved = repository.resolveConfigForApp(context.packageName)
        val intent = engine.buildWakeIntent(resolved, "Hello", "World", isLockPreview = true)
        assertEquals(NotificationPreset.APPLE_IOS.name, intent.getStringExtra(ScreenWakeEngine.EXTRA_APPEARANCE_PRESET))
        assertEquals(PopupDesign.GLASS.name, intent.getStringExtra(ScreenWakeEngine.EXTRA_POPUP_DESIGN))
        assertEquals(BannerAnimation.IOS_BANNER.name, intent.getStringExtra(ScreenWakeEngine.EXTRA_BANNER_ANIMATION))
        assertEquals(BannerPosition.FLOATING.name, intent.getStringExtra(ScreenWakeEngine.EXTRA_BANNER_POSITION))
        assertEquals(42f, intent.getFloatExtra(ScreenWakeEngine.EXTRA_ICON_SIZE_DP, 0f), 0.01f)
        assertEquals(700, intent.getIntExtra(ScreenWakeEngine.EXTRA_ICON_DELAY_MS, 0))
        assertTrue(intent.getBooleanExtra(ScreenWakeEngine.EXTRA_HIDE_SENSITIVE, false))
    }

    @Test
    fun `system duplicate guard suppresses peek only and keeps all alert categories`() {
        val policy = SystemDuplicateGuard.buildPeekOnlyPolicy(null)
        assertTrue((policy.priorityCategories and android.app.NotificationManager.Policy.PRIORITY_CATEGORY_CALLS) != 0)
        assertTrue((policy.priorityCategories and android.app.NotificationManager.Policy.PRIORITY_CATEGORY_MESSAGES) != 0)
        assertTrue((policy.priorityCategories and android.app.NotificationManager.Policy.PRIORITY_CATEGORY_EVENTS) != 0)
        assertTrue((policy.priorityCategories and android.app.NotificationManager.Policy.PRIORITY_CATEGORY_ALARMS) != 0)
        assertTrue((policy.priorityCategories and android.app.NotificationManager.Policy.PRIORITY_CATEGORY_MEDIA) != 0)
        assertTrue((policy.priorityCategories and android.app.NotificationManager.Policy.PRIORITY_CATEGORY_CONVERSATIONS) != 0)
        assertTrue((policy.suppressedVisualEffects and android.app.NotificationManager.Policy.SUPPRESSED_EFFECT_PEEK) != 0)
        assertEquals(
            SystemDuplicateGuard.GuardStatus.DISABLED,
            SystemDuplicateGuard.inspectStatus(context, featureEnabled = false),
        )
        assertTrue(SystemDuplicateGuard.oemPopupGuidance().isNotBlank())
    }

    @Test
    fun `notification deduplicator suppresses silent FLAG_ONLY_ALERT_ONCE re-posts`() {
        val dedup = NotificationDeduplicator(windowMs = 2_000L)
        assertTrue(dedup.shouldProcess("k1", "com.chat.app", "Alice", "Hey", onlyAlertOnce = false, nowMs = 1_000L))
        // Different text on same key with onlyAlertOnce=true inside extended window is skipped
        assertFalse(dedup.shouldProcess("k1", "com.chat.app", "Alice", "Hey (edited)", onlyAlertOnce = true, nowMs = 4_500L))
        // Distinct key still processes
        assertTrue(dedup.shouldProcess("k2", "com.chat.app", "Bob", "Yo", onlyAlertOnce = false, nowMs = 4_600L))
    }

    @Test
    fun `wake engine skips duplicate shade fallback when allowShadeFallback is false`() = runTest {
        repository.ensureDefaultsInitialized()
        repository.updateGlobalConfig {
            it.copy(
                edgeLightingEnabled = true,
                lockScreenBehavior = LockScreenBehavior.NOTIFICATION_ONLY.name,
            )
        }
        val engine = ScreenWakeEngine(context, repository, SoundEffectsPlayer(context))
        val result = engine.dispatchAlert(
            packageName = context.packageName,
            title = "Msg",
            message = "Body",
            preferInAppOverlay = false,
            playAudio = false,
            allowShadeFallback = false,
        )
        assertEquals(WakeResultStatus.SKIPPED_DISABLED, result.status)
    }

    @Test
    fun `package added broadcast handles safely without crashing`() {
        val receiver = BootAndPackageReceiver()
        val intent = Intent(Intent.ACTION_PACKAGE_ADDED).apply {
            data = Uri.parse("package:com.example.newlyinstalled")
        }
        receiver.onReceive(context, intent)
    }
}
