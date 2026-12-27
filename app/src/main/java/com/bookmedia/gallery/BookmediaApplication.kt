package com.bookmedia.gallery

import android.app.Application
import android.os.Build
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.decode.VideoFrameDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.bookmedia.gallery.data.OriginAuth
import com.bookmedia.gallery.data.ProfilePreferences
import okhttp3.Cache
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit

class BookmediaApplication : Application(), ImageLoaderFactory {

    val profilePrefs: ProfilePreferences by lazy {
        ProfilePreferences(this)
    }

    val sharedHttpClient: OkHttpClient by lazy {
        val httpCacheDir = File(cacheDir, "http_cache")
        OkHttpClient.Builder()
            .cache(Cache(httpCacheDir, 30L * 1024L * 1024L))
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val original = chain.request()
                val existingAuth = original.header("Authorization")
                val activeProfile = profilePrefs.getActiveProfile()
                val token = activeProfile.token.trim()
                val req = if (
                    existingAuth.isNullOrBlank() &&
                    token.isNotBlank() &&
                    OriginAuth.isSameOrigin(original.url.toString(), activeProfile.url)
                ) {
                    original.newBuilder()
                        .header("Authorization", "Bearer $token")
                        .build()
                } else {
                    original
                }
                chain.proceed(req)
            }
            .build()
    }

    val sharedMemoryCache: MemoryCache by lazy {
        MemoryCache.Builder(this)
            .maxSizePercent(0.22)
            .build()
    }

    val sharedDiskCache: DiskCache by lazy {
        DiskCache.Builder()
            .directory(cacheDir.resolve("image_cache"))
            .maxSizeBytes(200L * 1024L * 1024L)
            .build()
    }

    val animatedImageLoader: ImageLoader by lazy {
        ImageLoader.Builder(this)
            .okHttpClient(sharedHttpClient)
            .memoryCache { sharedMemoryCache }
            .diskCache { sharedDiskCache }
            .respectCacheHeaders(true)
            .components {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    add(ImageDecoderDecoder.Factory())
                } else {
                    add(GifDecoder.Factory())
                }
                add(VideoFrameDecoder.Factory())
            }
            .crossfade(true)
            .build()
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .okHttpClient(sharedHttpClient)
            .memoryCache { sharedMemoryCache }
            .diskCache { sharedDiskCache }
            .respectCacheHeaders(true)
            .components {
                add(VideoFrameDecoder.Factory())
            }
            .crossfade(true)
            .build()
    }
}
