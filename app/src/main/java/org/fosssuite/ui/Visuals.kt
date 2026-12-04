package org.fosssuite.ui

import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.VpnLock
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.fosssuite.model.AppEntry

fun categoryIcon(id: String): ImageVector = when (id) {
    "store" -> Icons.Rounded.Storefront
    "keyboard" -> Icons.Rounded.Keyboard
    "browser" -> Icons.Rounded.Public
    "phone" -> Icons.Rounded.Call
    "messages" -> Icons.Rounded.Sms
    "contacts" -> Icons.Rounded.Contacts
    "calendar" -> Icons.Rounded.CalendarMonth
    "clock" -> Icons.Rounded.Alarm
    "camera" -> Icons.Rounded.PhotoCamera
    "gallery" -> Icons.Rounded.PhotoLibrary
    "files" -> Icons.Rounded.Folder
    "maps" -> Icons.Rounded.Map
    "email" -> Icons.Rounded.Email
    "messenger" -> Icons.Rounded.Forum
    "notes" -> Icons.Rounded.EditNote
    "authenticator" -> Icons.Rounded.VerifiedUser
    "passwords" -> Icons.Rounded.Key
    "vpn" -> Icons.Rounded.VpnLock
    "sync" -> Icons.Rounded.Sync
    "video" -> Icons.Rounded.Movie
    "podcasts" -> Icons.Rounded.Podcasts
    "weather" -> Icons.Rounded.WbSunny
    else -> Icons.Rounded.Apps
}

fun bundleIcon(id: String): ImageVector = when (id) {
    "base" -> Icons.Rounded.PhoneAndroid
    "privacy" -> Icons.Rounded.Shield
    "media" -> Icons.Rounded.PlayCircle
    "power" -> Icons.Rounded.Terminal
    else -> Icons.Rounded.Apps
}

fun statusIcon(status: JobStatus): ImageVector = when (status) {
    JobStatus.Queued -> Icons.Rounded.Schedule
    JobStatus.Resolving -> Icons.Rounded.Search
    JobStatus.Downloading -> Icons.Rounded.CloudDownload
    JobStatus.Installing -> Icons.Rounded.TouchApp
    JobStatus.Done -> Icons.Rounded.CheckCircle
    JobStatus.Cancelled -> Icons.Rounded.Cancel
    JobStatus.Failed -> Icons.Rounded.Error
}

/** Small icon in a coloured circle, used as a section marker. */
@Composable
fun IconBadge(icon: ImageVector, container: Color, content: Color, size: Dp = 32.dp, iconSize: Dp = 18.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(container), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(iconSize))
    }
}

/** A small rounded label with an icon, e.g. the licence or "Already installed". */
@Composable
fun MiniChip(icon: ImageVector, text: String, container: Color, content: Color) {
    Surface(shape = CircleShape, color = container, contentColor = content) {
        Row(
            Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(12.dp))
            Text(text, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
    }
}

/**
 * App icon. Installed apps show their real launcher icon. Others get their first letter on one of
 * several expressive shapes, picked from the app id so it stays the same between runs.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppAvatar(app: AppEntry, installed: Boolean, size: Dp = 48.dp) {
    val context = LocalContext.current
    // Loaded off the main thread and cached, so scrolling never waits on PackageManager.
    val iconBitmap by produceState<ImageBitmap?>(IconCache.get(app.packageName), app.packageName, installed) {
        if (installed && value == null) {
            value = withContext(Dispatchers.IO) {
                runCatching { context.packageManager.getApplicationIcon(app.packageName).toBitmapOrNull() }.getOrNull()
            }?.also { IconCache.put(app.packageName, it) }
        }
    }
    val scheme = MaterialTheme.colorScheme
    val palette = listOf(
        scheme.primaryContainer to scheme.onPrimaryContainer,
        scheme.secondaryContainer to scheme.onSecondaryContainer,
        scheme.tertiaryContainer to scheme.onTertiaryContainer,
    )
    val polygons = listOf(
        MaterialShapes.Cookie9Sided,
        MaterialShapes.Clover4Leaf,
        MaterialShapes.Flower,
        MaterialShapes.SoftBurst,
        MaterialShapes.Cookie6Sided,
        MaterialShapes.Pentagon,
    )
    val hash = app.id.hashCode().let { if (it == Int.MIN_VALUE) 0 else kotlin.math.abs(it) }
    val (container, onContainer) = palette[hash % palette.size]
    val icon = iconBitmap
    if (icon != null) {
        Image(
            bitmap = icon,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(size).clip(MaterialTheme.shapes.large),
        )
    } else {
        Box(
            Modifier.size(size).clip(polygons[(hash / palette.size) % polygons.size].toShape()).background(container),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                app.name.firstOrNull()?.uppercase() ?: "?",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = onContainer,
            )
        }
    }
}

private fun Drawable.toBitmapOrNull(px: Int = 144) = runCatching {
    val bitmap = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)
    setBounds(0, 0, px, px)
    draw(canvas)
    bitmap.asImageBitmap()
}.getOrNull()

/** Launcher icons already loaded, so scrolling an item back into view does not decode it again. */
private object IconCache {
    private val cache = android.util.LruCache<String, ImageBitmap>(48)
    fun get(pkg: String): ImageBitmap? = cache.get(pkg)
    fun put(pkg: String, bitmap: ImageBitmap) { cache.put(pkg, bitmap) }
}
