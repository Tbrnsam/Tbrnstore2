package com.example.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.data.model.InstalledAppInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

class InstalledAppsRepository(private val context: Context) {

    private val iconCache = ConcurrentHashMap<String, ImageBitmap>()

    suspend fun loadInstalledApps(): List<InstalledAppInfo> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val selfPkg = context.packageName
        val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }

        val resolveInfos = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(
                    launcherIntent,
                    PackageManager.ResolveInfoFlags.of(0L),
                )
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(launcherIntent, 0)
            }
        } catch (e: RuntimeException) {
            Log.w(TAG, "Unable to query launchable activities", e)
            emptyList()
        }

        val seenPackages = LinkedHashMap<String, InstalledAppInfo>()

        for (info in resolveInfos) {
            val activityInfo = info.activityInfo ?: continue
            val pkg = activityInfo.packageName ?: continue
            if (seenPackages.containsKey(pkg)) continue

            val label = try {
                info.loadLabel(pm)?.toString()?.trim().takeUnless { it.isNullOrEmpty() } ?: pkg
            } catch (e: RuntimeException) {
                Log.w(TAG, "Failed to read label for $pkg", e)
                pkg
            }

            val iconBitmap = iconCache[pkg] ?: try {
                val drawable = info.loadIcon(pm)
                drawableToImageBitmap(drawable, ICON_SIZE_PX)?.also { iconCache[pkg] = it }
            } catch (e: RuntimeException) {
                Log.w(TAG, "Failed to load icon for $pkg", e)
                null
            }

            seenPackages[pkg] = InstalledAppInfo(
                packageName = pkg,
                appLabel = label,
                icon = iconBitmap,
                isSelf = pkg == selfPkg,
            )
        }

        if (!seenPackages.containsKey(selfPkg)) {
            val selfIcon = try {
                drawableToImageBitmap(context.applicationInfo.loadIcon(pm), ICON_SIZE_PX)
            } catch (e: RuntimeException) {
                Log.w(TAG, "Failed to load self app icon", e)
                null
            }
            seenPackages[selfPkg] = InstalledAppInfo(
                packageName = selfPkg,
                appLabel = "T-NotF",
                icon = selfIcon,
                isSelf = true,
            )
        }

        seenPackages.values.sortedWith(
            compareByDescending<InstalledAppInfo> { it.isSelf }
                .thenBy { it.appLabel.lowercase() }
        )
    }

    fun getAppLabel(packageName: String): String {
        return try {
            val pm = context.packageManager
            val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(packageName, 0)
            }
            pm.getApplicationLabel(appInfo).toString()
        } catch (e: PackageManager.NameNotFoundException) {
            Log.d(TAG, "Package $packageName not found; falling back to short name")
            if (packageName == context.packageName) "T-NotF" else packageName.substringAfterLast('.')
        } catch (e: RuntimeException) {
            Log.w(TAG, "Error loading label for $packageName", e)
            if (packageName == context.packageName) "T-NotF" else packageName.substringAfterLast('.')
        }
    }

    fun getAppIcon(packageName: String): ImageBitmap? {
        iconCache[packageName]?.let { return it }
        return try {
            val drawable = context.packageManager.getApplicationIcon(packageName)
            drawableToImageBitmap(drawable, ICON_SIZE_PX)?.also { iconCache[packageName] = it }
        } catch (e: PackageManager.NameNotFoundException) {
            Log.d(TAG, "Icon unavailable for uninstalled package $packageName")
            null
        } catch (e: RuntimeException) {
            Log.w(TAG, "Failed to decode icon for $packageName", e)
            null
        }
    }

    fun getAppIconBitmap(packageName: String): Bitmap? {
        return try {
            val drawable = context.packageManager.getApplicationIcon(packageName)
            drawableToBitmap(drawable, ICON_SIZE_PX)
        } catch (e: PackageManager.NameNotFoundException) {
            null
        } catch (e: RuntimeException) {
            Log.w(TAG, "Failed to decode bitmap icon for $packageName", e)
            null
        }
    }

    private fun drawableToBitmap(drawable: Drawable, sizePx: Int): Bitmap? {
        return try {
            if (drawable is BitmapDrawable && drawable.bitmap != null) {
                return Bitmap.createScaledBitmap(drawable.bitmap, sizePx, sizePx, true)
            }
            val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            drawable.setBounds(0, 0, canvas.width, canvas.height)
            drawable.draw(canvas)
            bitmap
        } catch (e: OutOfMemoryError) {
            Log.w(TAG, "OOM decoding bitmap icon", e)
            iconCache.clear()
            null
        } catch (e: IllegalArgumentException) {
            null
        }
    }

    fun evictPackage(packageName: String) {
        iconCache.remove(packageName)
    }

    private fun drawableToImageBitmap(drawable: Drawable, sizePx: Int): ImageBitmap? {
        return try {
            if (drawable is BitmapDrawable && drawable.bitmap != null) {
                return Bitmap.createScaledBitmap(drawable.bitmap, sizePx, sizePx, true).asImageBitmap()
            }
            val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            drawable.setBounds(0, 0, canvas.width, canvas.height)
            drawable.draw(canvas)
            bitmap.asImageBitmap()
        } catch (e: OutOfMemoryError) {
            Log.w(TAG, "OOM decoding app icon; clearing cache", e)
            iconCache.clear()
            null
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "Invalid drawable dimensions for app icon", e)
            null
        }
    }

    companion object {
        private const val TAG = "InstalledAppsRepo"
        private const val ICON_SIZE_PX = 96

        private val _packageChanges = MutableSharedFlow<String>(extraBufferCapacity = 8)
        val packageChanges: SharedFlow<String> = _packageChanges.asSharedFlow()

        fun notifyPackageChanged(packageName: String) {
            _packageChanges.tryEmit(packageName)
        }
    }
}
