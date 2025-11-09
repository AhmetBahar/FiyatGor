// ImageSettings.kt - Yeni dosya
package com.metis.fg

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.BitmapShader
import android.util.Base64
import android.util.Log
import android.view.View
import android.widget.ImageView
import org.json.JSONObject
import java.io.File

// Image Settings Data Class
data class ImageSettings(
    val imageType: Int = 2, // 0=Disabled, 1=BLOB, 2=Base64, 3=FilePath
    val imageQuality: Int = 85, // 1-100
    val imageMaxSize: Int = 1024, // pixels
    val showImages: Boolean = true
) {
    fun getImageTypeDescription(): String {
        return when (imageType) {
            0 -> "Resim gösterme"
            1 -> "Database BLOB"
            2 -> "Database Base64"
            3 -> "Dosya yolu"
            else -> "Bilinmeyen format"
        }
    }

    fun isImageEnabled(): Boolean = imageType > 0 && showImages

    fun toJson(): JSONObject {
        return JSONObject().apply {
            put("image_type", imageType)
            put("image_quality", imageQuality)
            put("image_max_size", imageMaxSize)
            put("show_images", showImages)
        }
    }

    companion object {
        fun fromJson(json: JSONObject): ImageSettings {
            return ImageSettings(
                imageType = json.optInt("image_type", 0),
                imageQuality = json.optInt("image_quality", 85),
                imageMaxSize = json.optInt("image_max_size", 1024),
                showImages = json.optBoolean("show_images", false)
            )
        }
    }
}

// Image Settings Manager
object ImageSettingsManager {
    private const val SETTINGS_FILE = "image_settings.json"

    fun saveImageSettings(context: Context, settings: ImageSettings) {
        try {
            val file = File(context.filesDir, SETTINGS_FILE)
            file.writeText(settings.toJson().toString(4))
            Log.d("ImageSettings", "✅ Image settings saved")
        } catch (e: Exception) {
            Log.e("ImageSettings", "❌ Save error: ${e.message}")
        }
    }

    fun loadImageSettings(context: Context): ImageSettings {
        return try {
            val file = File(context.filesDir, SETTINGS_FILE)
            if (file.exists()) {
                val json = JSONObject(file.readText())
                ImageSettings.fromJson(json)
            } else {
                ImageSettings() // Default settings
            }
        } catch (e: Exception) {
            Log.e("ImageSettings", "❌ Load error: ${e.message}")
            ImageSettings() // Default settings
        }
    }
}

// Image Utils
object ImageUtils {

    /**
     * Base64 string'i Bitmap'e çevir
     */
    fun base64ToBitmap(base64String: String?): Bitmap? {
        return try {
            if (base64String.isNullOrEmpty()) return null

            val decodedBytes = Base64.decode(base64String, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.size)
        } catch (e: Exception) {
            Log.e("ImageUtils", "Base64 to Bitmap error: ${e.message}")
            null
        }
    }

    /**
     * ImageView'e base64 image yükle
     */
    fun loadBase64ToImageView(imageView: ImageView, base64String: String?, placeholder: Int? = null) {
        try {
            val bitmap = base64ToBitmap(base64String)

            if (bitmap != null) {
                imageView.setImageBitmap(bitmap)
                imageView.visibility = View.VISIBLE
                Log.d("ImageUtils", "✅ Image loaded successfully")
            } else {
                // Placeholder göster veya gizle
                if (placeholder != null) {
                    imageView.setImageResource(placeholder)
                    imageView.visibility = View.VISIBLE
                } else {
                    imageView.visibility = View.GONE
                }
                Log.d("ImageUtils", "⚠️ No image to display")
            }
        } catch (e: Exception) {
            Log.e("ImageUtils", "Load image error: ${e.message}")
            imageView.visibility = View.GONE
        }
    }

    /**
     * Bitmap'i circle şeklinde kırp
     */
    fun getCircularBitmap(bitmap: Bitmap): Bitmap {
        val size = minOf(bitmap.width, bitmap.height)
        val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)

        val canvas = Canvas(output)
        val paint = Paint().apply {
            isAntiAlias = true
            shader = BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        }

        val radius = size / 2f
        canvas.drawCircle(radius, radius, radius, paint)

        return output
    }

    /**
     * ImageView'e circular base64 image yükle
     */
    fun loadCircularBase64ToImageView(imageView: ImageView, base64String: String?, placeholder: Int? = null) {
        try {
            val bitmap = base64ToBitmap(base64String)

            if (bitmap != null) {
                val circularBitmap = getCircularBitmap(bitmap)
                imageView.setImageBitmap(circularBitmap)
                imageView.visibility = View.VISIBLE
                Log.d("ImageUtils", "✅ Circular image loaded successfully")
            } else {
                if (placeholder != null) {
                    imageView.setImageResource(placeholder)
                    imageView.visibility = View.VISIBLE
                } else {
                    imageView.visibility = View.GONE
                }
            }
        } catch (e: Exception) {
            Log.e("ImageUtils", "Load circular image error: ${e.message}")
            imageView.visibility = View.GONE
        }
    }
}