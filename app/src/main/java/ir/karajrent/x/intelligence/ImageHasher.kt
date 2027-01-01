package ir.karajrent.x.intelligence

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import ir.karajrent.x.providers.core.ProviderHttp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request

/** 64-bit difference hash (dHash) of a listing photo, used as one duplicate signal. */
object ImageHasher {
    suspend fun hashUrl(url: String): Long? = withContext(Dispatchers.IO) {
        runCatching {
            val bytes = ProviderHttp.client.newCall(Request.Builder().url(url).build()).execute().use { r ->
                if (!r.isSuccessful) return@runCatching null
                r.body?.bytes()?.takeIf { it.size < 4_000_000 }
            } ?: return@runCatching null
            val opts = BitmapFactory.Options().apply { inSampleSize = 8 }
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return@runCatching null
            dHash(bmp)
        }.getOrNull()
    }

    fun dHash(src: Bitmap): Long {
        val s = Bitmap.createScaledBitmap(src, 9, 8, true)
        var hash = 0L; var bit = 0
        for (y in 0 until 8) for (x in 0 until 8) {
            fun lum(px: Int) = ((px shr 16 and 0xff) * 299 + (px shr 8 and 0xff) * 587 + (px and 0xff) * 114) / 1000
            if (lum(s.getPixel(x, y)) > lum(s.getPixel(x + 1, y))) hash = hash or (1L shl bit)
            bit++
        }
        return hash
    }
}
