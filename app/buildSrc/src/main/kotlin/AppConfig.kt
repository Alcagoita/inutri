import java.io.File
import java.util.Properties

/**
 * Reads build-time settings for the app:
 * - APP_NAME from config/app.properties, the one place that holds the app's name;
 * - SUPABASE_URL and SUPABASE_PUBLISHABLE_KEY from app/local.properties (ignored by git) or environment variables.
 */
object AppConfig {
    fun appName(appDir: File): String {
        val file = File(appDir.parentFile, "config/app.properties")
        val name = load(file).getProperty("APP_NAME")?.trim()
        require(!name.isNullOrEmpty()) { "APP_NAME is missing from ${file.path}" }
        return name
    }

    fun local(appDir: File, key: String): String =
        System.getenv(key)?.trim()?.takeIf { it.isNotEmpty() }
            ?: load(File(appDir, "local.properties")).getProperty(key)?.trim().orEmpty()

    private fun load(file: File) = Properties().apply {
        if (file.isFile) file.reader(Charsets.UTF_8).use { load(it) }
    }
}
