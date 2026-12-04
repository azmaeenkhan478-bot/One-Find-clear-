package com.example.data

import android.app.AppOpsManager
import android.app.usage.StorageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

class AppAndFileInspector(private val context: Context) {

    private val packageManager: PackageManager = context.packageManager

    fun hasUsageStatsPermission(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    suspend fun loadInstalledApps(): List<InstalledAppEntry> = withContext(Dispatchers.IO) {
        val usageGranted = hasUsageStatsPermission()
        val storageStatsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && usageGranted) {
            context.getSystemService(Context.STORAGE_STATS_SERVICE) as? StorageStatsManager
        } else {
            null
        }

        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolvedList = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.queryIntentActivities(
                launcherIntent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.queryIntentActivities(launcherIntent, 0)
        }

        val uniquePackages = resolvedList
            .mapNotNull { it.activityInfo?.packageName }
            .distinct()
            .filter { it != context.packageName }

        val entries = uniquePackages.mapNotNull { pkg ->
            runCatching {
                val flags = PackageManager.GET_PERMISSIONS
                val pkgInfo: PackageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    packageManager.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(flags.toLong()))
                } else {
                    @Suppress("DEPRECATION")
                    packageManager.getPackageInfo(pkg, flags)
                }
                val appInfo = pkgInfo.applicationInfo ?: return@runCatching null
                val label = packageManager.getApplicationLabel(appInfo).toString()
                val apkBytes = runCatching { File(appInfo.sourceDir).length() }.getOrDefault(0L)

                var cacheBytes = 0L
                var dataBytes = 0L
                var isCacheKnown = false
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && storageStatsManager != null) {
                    runCatching {
                        val stats = storageStatsManager.queryStatsForPackage(
                            appInfo.storageUuid,
                            pkg,
                            Process.myUserHandle()
                        )
                        cacheBytes = stats.cacheBytes
                        dataBytes = stats.dataBytes
                        isCacheKnown = true
                    }
                }

                val sensitivePerms = extractGrantedSensitivePermissions(pkgInfo)
                val groupName = mapAppGroup(appInfo)

                InstalledAppEntry(
                    packageName = pkg,
                    appName = label,
                    versionName = pkgInfo.versionName ?: "1.0",
                    apkSizeBytes = apkBytes,
                    cacheBytes = cacheBytes,
                    dataBytes = dataBytes,
                    isCacheKnown = isCacheKnown,
                    appGroup = groupName,
                    grantedSensitivePermissions = sensitivePerms,
                    lastUpdatedMillis = pkgInfo.lastUpdateTime,
                    isSelected = cacheBytes > 0L
                )
            }.getOrNull()
        }

        if (usageGranted) {
            entries.sortedByDescending { it.cacheBytes }
        } else {
            entries.sortedByDescending { it.apkSizeBytes }
        }
    }

    suspend fun loadDefaultHandlers(): List<DefaultHandlerEntry> = withContext(Dispatchers.IO) {
        val queries = listOf(
            "Web Browser" to Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")),
            "Phone Dialer" to Intent(Intent.ACTION_DIAL),
            "SMS Messaging" to Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")),
            "Home Launcher" to Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
            "Camera App" to Intent(MediaStore.ACTION_IMAGE_CAPTURE)
        )

        queries.map { (role, intent) ->
            val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.resolveActivity(
                    intent,
                    PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
            }

            val pkg = resolved?.activityInfo?.packageName ?: "none"
            val isChooser = pkg == "android" || pkg == "none" ||
                resolved?.activityInfo?.name?.contains("ResolverActivity", ignoreCase = true) == true
            val label = when {
                pkg == "none" -> "Not Set"
                isChooser -> "System Chooser (Always Ask)"
                else -> runCatching {
                    resolved?.loadLabel(packageManager)?.toString()
                }.getOrNull() ?: pkg
            }

            DefaultHandlerEntry(
                roleName = role,
                packageName = pkg,
                appLabel = label,
                isSystemChooser = isChooser
            )
        }
    }

    suspend fun findDuplicateGroups(files: List<SafScannedFile>): List<DuplicateGroup> =
        withContext(Dispatchers.IO) {
            val sizeBuckets = files
                .filter { it.sizeBytes > 0L }
                .groupBy { it.sizeBytes }
                .filterValues { it.size >= 2 }

            val groups = mutableListOf<DuplicateGroup>()
            for ((size, candidates) in sizeBuckets) {
                val hashBuckets = mutableMapOf<String, MutableList<SafScannedFile>>()
                for (file in candidates) {
                    val hash = computeSha256(Uri.parse(file.uriString)) ?: continue
                    hashBuckets.getOrPut(hash) { mutableListOf() }.add(file)
                }
                for ((hash, matched) in hashBuckets) {
                    if (matched.size >= 2) {
                        groups += DuplicateGroup(
                            sha256 = hash,
                            fileSizeBytes = size,
                            files = matched
                        )
                    }
                }
            }
            groups.sortedByDescending { it.wastedBytes }
        }

    suspend fun inspectPhotosFromSaf(files: List<SafScannedFile>): List<PhotoEntry> =
        withContext(Dispatchers.IO) {
            files.filter {
                it.mimeType.startsWith("image/", ignoreCase = true) ||
                    it.name.endsWith(".jpg", true) ||
                    it.name.endsWith(".jpeg", true) ||
                    it.name.endsWith(".png", true) ||
                    it.name.endsWith(".webp", true)
            }.map { file ->
                val (w, h) = decodeImageBounds(Uri.parse(file.uriString))
                PhotoEntry(
                    uriString = file.uriString,
                    name = file.name,
                    sizeBytes = file.sizeBytes,
                    width = w,
                    height = h,
                    isLargePhoto = file.sizeBytes >= 2L * 1024L * 1024L || (w * h >= 12_000_000)
                )
            }.sortedByDescending { it.sizeBytes }
        }

    suspend fun inspectPickedPhotos(uris: List<Uri>): List<PhotoEntry> =
        withContext(Dispatchers.IO) {
            uris.map { uri ->
                var name = "Photo"
                var size = 0L
                runCatching {
                    context.contentResolver.query(
                        uri,
                        arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                        null,
                        null,
                        null
                    )?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                            if (nameIdx >= 0) name = cursor.getString(nameIdx) ?: "Photo"
                            if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) size = cursor.getLong(sizeIdx)
                        }
                    }
                }
                val (w, h) = decodeImageBounds(uri)
                PhotoEntry(
                    uriString = uri.toString(),
                    name = name,
                    sizeBytes = size,
                    width = w,
                    height = h,
                    isLargePhoto = size >= 2L * 1024L * 1024L || (w * h >= 12_000_000)
                )
            }.sortedByDescending { it.sizeBytes }
        }

    private fun decodeImageBounds(uri: Uri): Pair<Int, Int> {
        return runCatching {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, opts)
            }
            opts.outWidth.coerceAtLeast(0) to opts.outHeight.coerceAtLeast(0)
        }.getOrDefault(0 to 0)
    }

    private fun computeSha256(uri: Uri): String? {
        return runCatching {
            val digest = MessageDigest.getInstance("SHA-256")
            context.contentResolver.openInputStream(uri)?.use { input ->
                val buffer = ByteArray(16 * 1024)
                var totalRead = 0L
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    digest.update(buffer, 0, read)
                    totalRead += read
                    // Cap hashing at 50 MB per file to keep UI snappy
                    if (totalRead >= 50L * 1024L * 1024L) break
                }
            } ?: return null
            digest.digest().joinToString("") { "%02x".format(it) }
        }.getOrNull()
    }

    private fun extractGrantedSensitivePermissions(pkgInfo: PackageInfo): List<String> {
        val perms = pkgInfo.requestedPermissions ?: return emptyList()
        val flags = pkgInfo.requestedPermissionsFlags ?: return emptyList()
        val tracked = mapOf(
            "android.permission.CAMERA" to "Camera",
            "android.permission.RECORD_AUDIO" to "Microphone",
            "android.permission.ACCESS_FINE_LOCATION" to "Precise Location",
            "android.permission.ACCESS_COARSE_LOCATION" to "Location",
            "android.permission.READ_CONTACTS" to "Contacts",
            "android.permission.READ_SMS" to "SMS",
            "android.permission.READ_CALL_LOG" to "Call Log"
        )
        val granted = mutableListOf<String>()
        for (i in perms.indices) {
            val label = tracked[perms[i]] ?: continue
            val isGranted = (flags.getOrNull(i) ?: 0) and PackageInfo.REQUESTED_PERMISSION_GRANTED != 0
            if (isGranted && label !in granted) {
                granted += label
            }
        }
        return granted
    }

    private fun mapAppGroup(appInfo: ApplicationInfo): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            return when (appInfo.category) {
                ApplicationInfo.CATEGORY_GAME -> "Games"
                ApplicationInfo.CATEGORY_AUDIO,
                ApplicationInfo.CATEGORY_VIDEO,
                ApplicationInfo.CATEGORY_IMAGE -> "Media & Audio"
                ApplicationInfo.CATEGORY_SOCIAL -> "Social"
                ApplicationInfo.CATEGORY_PRODUCTIVITY -> "Productivity"
                ApplicationInfo.CATEGORY_MAPS -> "Maps & Travel"
                ApplicationInfo.CATEGORY_NEWS -> "News & Reading"
                ApplicationInfo.CATEGORY_ACCESSIBILITY -> "Tools & Utilities"
                else -> if ((appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0) {
                    "System Apps"
                } else {
                    "Tools & Apps"
                }
            }
        }
        return if ((appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0) {
            "System Apps"
        } else {
            "Tools & Apps"
        }
    }
}
