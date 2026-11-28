package com.rizmusic.app.ui.components

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rizmusic.app.R
import com.rizmusic.app.data.Song
import com.rizmusic.app.ui.theme.Riz
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.absoluteValue

/** Cache bitmap cover di memori (maks ~48 MB). */
private object CoverCache {
    private val cache = object : LruCache<String, ImageBitmap>(48 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap): Int = value.width * value.height * 4
    }

    fun get(path: String?, size: Int): ImageBitmap? = path?.let { cache.get("$it@$size") }

    /** Decode dengan inSampleSize agar hemat memori. Dipanggil di thread IO. */
    fun load(path: String, size: Int): ImageBitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (minOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= size) sample *= 2
        val bmp = BitmapFactory.decodeFile(
            path, BitmapFactory.Options().apply { inSampleSize = sample }
        )?.asImageBitmap() ?: return null
        cache.put("$path@$size", bmp)
        return bmp
    }
}

/**
 * Cover lagu. Jika tidak ada cover, tampil placeholder vektor dengan rona
 * yang berbeda untuk tiap judul.
 */
@Composable
fun CoverArt(
    song: Song?,
    modifier: Modifier = Modifier,
    sizePx: Int = 400,
    corner: Dp = 6.dp
) {
    val path = song?.coverPath
    // remember(...) dengan kunci: state DIRESET seketika saat lagu berganti.
    // (produceState lama mempertahankan bitmap sebelumnya sehingga cover tidak pernah ikut berganti.)
    var bitmap by remember(path, sizePx) { mutableStateOf(CoverCache.get(path, sizePx)) }
    LaunchedEffect(path, sizePx) {
        if (path != null && bitmap == null) {
            bitmap = withContext(Dispatchers.IO) { CoverCache.load(path, sizePx) }
        }
    }

    Box(modifier.clip(RoundedCornerShape(corner)).background(Riz.SurfaceHigh)) {
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            val hue = (song?.title.orEmpty().hashCode().toLong().absoluteValue % 360).toFloat()
            Image(
                painter = painterResource(R.drawable.ic_placeholder_cover),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            Box(Modifier.fillMaxSize().background(Color.hsv(hue, 0.55f, 0.55f, 0.28f)))
        }
    }
}
