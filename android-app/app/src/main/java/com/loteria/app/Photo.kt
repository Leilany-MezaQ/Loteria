package com.loteria.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.Base64
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.min

/**
 * Convierte una foto de la galeria en avatar: recorte cuadrado al centro, 160x160, JPEG.
 * Devuelve un data URL ("data:image/jpeg;base64,...") de ~10-20 KB listo para mandarse por WebSocket.
 */
object PhotoAvatar {
    private const val SIZE = 160

    fun fromUri(ctx: Context, uri: Uri): String? = try {
        decode(ctx, uri)?.let { encode(cropSquare(it)) }
    } catch (e: Exception) {
        null
    }

    private fun decode(ctx: Context, uri: Uri): Bitmap? =
        if (Build.VERSION.SDK_INT >= 28) {
            // ImageDecoder respeta la rotacion EXIF y reduce al decodificar (no carga la foto de 12 MP completa)
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(ctx.contentResolver, uri)) { dec, info, _ ->
                val s = info.size
                val k = max(1, min(s.width, s.height) / (SIZE * 2))
                dec.setTargetSize(s.width / k, s.height / k)
                dec.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (min(bounds.outWidth, bounds.outHeight) / (sample * 2) >= SIZE * 2) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        }

    private fun cropSquare(b: Bitmap): Bitmap {
        val side = min(b.width, b.height)
        val sq = Bitmap.createBitmap(b, (b.width - side) / 2, (b.height - side) / 2, side, side)
        return Bitmap.createScaledBitmap(sq, SIZE, SIZE, true)
    }

    private fun encode(b: Bitmap): String {
        val out = ByteArrayOutputStream()
        b.compress(Bitmap.CompressFormat.JPEG, 82, out)
        return "data:image/jpeg;base64," + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }
}
