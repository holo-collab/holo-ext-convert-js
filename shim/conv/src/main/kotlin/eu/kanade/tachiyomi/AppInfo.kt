package eu.kanade.tachiyomi

@Suppress("unused")
object AppInfo {
    fun getVersionCode(): Int = 1
    fun getVersionName(): String = "0.20.1-probe"
    fun getSupportedImageMimeTypes(): List<String> = listOf("image/jpeg", "image/png", "image/gif", "image/webp")
}
