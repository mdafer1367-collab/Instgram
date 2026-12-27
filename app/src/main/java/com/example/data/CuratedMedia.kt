package com.example.data

import android.content.Context
import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import java.io.File
import java.util.UUID

data class MediaPreset(
    val key: String,
    val label: String,
    @DrawableRes val resId: Int
)

object CuratedMedia {
    val presets: List<MediaPreset> = listOf(
        MediaPreset("preset_sunset", "Amalfi Coast", R.drawable.img_post_sunset_1798380347577),
        MediaPreset("preset_coffee", "Morning Brew", R.drawable.img_post_coffee_1798380347604),
        MediaPreset("preset_city", "Kyoto Dusk", R.drawable.img_post_city_1798380348407),
        MediaPreset("preset_studio", "Glasshouse", R.drawable.img_post_studio_1798380348789)
    )

    val filterNames: List<String> = listOf(
        "Original", "Warm", "Film", "Vivid", "Mono", "Sunset"
    )

    @DrawableRes
    fun drawableForKey(key: String): Int =
        presets.firstOrNull { it.key == key }?.resId ?: R.drawable.img_post_sunset_1798380347577

    fun colorFilterFor(name: String): ColorFilter? = when (name) {
        "Warm" -> ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    1.08f, 0f, 0f, 0f, 12f,
                    0f, 1.02f, 0f, 0f, 4f,
                    0f, 0f, 0.90f, 0f, -6f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
        "Film" -> ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    0.96f, 0.04f, 0.02f, 0f, 14f,
                    0.02f, 0.95f, 0.03f, 0f, 12f,
                    0.03f, 0.04f, 0.92f, 0f, 10f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
        "Vivid" -> ColorFilter.colorMatrix(
            ColorMatrix().apply { setToSaturation(1.38f) }
        )
        "Mono" -> ColorFilter.colorMatrix(
            ColorMatrix().apply { setToSaturation(0f) }
        )
        "Sunset" -> ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    1.14f, 0.05f, 0f, 0f, 10f,
                    0f, 0.94f, 0.04f, 0f, 2f,
                    0f, 0f, 0.88f, 0f, 14f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
        else -> null
    }

    /** Copies a Photo Picker URI into private app storage so it persists without storage permissions. */
    fun copyPickedPhoto(context: Context, uri: Uri): String? {
        return try {
            val dir = File(context.filesDir, "posts").apply { mkdirs() }
            val filename = "post_${UUID.randomUUID().toString().replace("-", "").take(16)}.jpg"
            val target = File(dir, filename)
            context.contentResolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            } ?: return null
            filename
        } catch (_: Exception) {
            null
        }
    }

    fun localFile(context: Context, filename: String): File =
        File(File(context.filesDir, "posts"), filename)
}

@Composable
fun LumigramPhoto(
    mediaType: String,
    mediaRef: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    filterName: String = "Original",
    contentScale: ContentScale = ContentScale.Crop
) {
    val context = LocalContext.current
    val isPreview = LocalInspectionMode.current
    val colorFilter = remember(filterName) { CuratedMedia.colorFilterFor(filterName) }

    val model: Any? = remember(mediaType, mediaRef, context) {
        when (mediaType) {
            "preset" -> CuratedMedia.drawableForKey(mediaRef)
            "local" -> {
                val file = CuratedMedia.localFile(context, mediaRef)
                if (file.exists()) file else null
            }
            "url" -> mediaRef.takeIf { it.startsWith("https://") || it.startsWith("http://") }
            else -> CuratedMedia.drawableForKey(mediaRef)
        }
    }

    val previewPainter = if (isPreview && mediaType == "preset") {
        painterResource(CuratedMedia.drawableForKey(mediaRef))
    } else {
        null
    }

    if (model == null) {
        Box(
            modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.BrokenImage,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(32.dp)
            )
        }
    } else {
        AsyncImage(
            model = model,
            contentDescription = contentDescription,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = contentScale,
            colorFilter = colorFilter,
            modifier = modifier
        )
    }
}

@Composable
fun AvatarPhoto(
    avatarKey: String,
    avatarUrl: String,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    val model: Any = remember(avatarKey, avatarUrl) {
        if (avatarUrl.startsWith("https://")) avatarUrl
        else CuratedMedia.drawableForKey(avatarKey)
    }
    val isPreview = LocalInspectionMode.current
    val previewPainter = if (isPreview) painterResource(CuratedMedia.drawableForKey(avatarKey)) else null
    AsyncImage(
        model = model,
        contentDescription = contentDescription,
        placeholder = previewPainter,
        error = previewPainter,
        contentScale = ContentScale.Crop,
        modifier = modifier.fillMaxSize()
    )
}
