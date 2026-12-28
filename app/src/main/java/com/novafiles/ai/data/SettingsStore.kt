package com.novafiles.ai.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.novafiles.ai.ai.AiProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "novafiles_prefs")

enum class ThemeMode(val labelAr: String, val labelEn: String) {
    DARK("داكن زجاجي", "Glass Dark"),
    OLED("أسود OLED", "Pure OLED"),
    LIGHT("فاتح عصري", "Clean Light")
}

data class AppPrefs(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val isArabic: Boolean = true,
    val showHidden: Boolean = false,
    val gridMode: Boolean = false,
    val useTrash: Boolean = true,
    val aiProvider: AiProvider = AiProvider.POLLINATIONS,
    val aiModel: String = AiProvider.POLLINATIONS.defaultModel,
    val aiBaseUrl: String = AiProvider.POLLINATIONS.defaultBaseUrl,
    val aiFreeModelsOnly: Boolean = true
)

class SettingsStore(private val context: Context) {

    private val videoPosPrefs = context.getSharedPreferences("video_resume_positions", Context.MODE_PRIVATE)

    private object Keys {
        val THEME = stringPreferencesKey("theme_mode")
        val ARABIC = booleanPreferencesKey("is_arabic")
        val HIDDEN = booleanPreferencesKey("show_hidden")
        val GRID = booleanPreferencesKey("grid_mode")
        val TRASH = booleanPreferencesKey("use_trash")
        val AI_PROVIDER = stringPreferencesKey("ai_provider")
        val AI_MODEL = stringPreferencesKey("ai_model")
        val AI_BASE_URL = stringPreferencesKey("ai_base_url")
        val AI_FREE_ONLY = booleanPreferencesKey("ai_free_models_only")
    }

    val prefs: Flow<AppPrefs> = context.dataStore.data.map { p ->
        val provider = runCatching {
            AiProvider.valueOf(p[Keys.AI_PROVIDER] ?: AiProvider.POLLINATIONS.name)
        }.getOrDefault(AiProvider.POLLINATIONS)
        AppPrefs(
            themeMode = runCatching {
                ThemeMode.valueOf(p[Keys.THEME] ?: ThemeMode.DARK.name)
            }.getOrDefault(ThemeMode.DARK),
            isArabic = p[Keys.ARABIC] ?: true,
            showHidden = p[Keys.HIDDEN] ?: false,
            gridMode = p[Keys.GRID] ?: false,
            useTrash = p[Keys.TRASH] ?: true,
            aiProvider = provider,
            aiModel = p[Keys.AI_MODEL] ?: provider.defaultModel,
            aiBaseUrl = p[Keys.AI_BASE_URL] ?: provider.defaultBaseUrl,
            aiFreeModelsOnly = p[Keys.AI_FREE_ONLY] ?: true
        )
    }

    suspend fun setTheme(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME] = mode.name }
    }

    suspend fun setArabic(enabled: Boolean) {
        context.dataStore.edit { it[Keys.ARABIC] = enabled }
    }

    suspend fun setShowHidden(enabled: Boolean) {
        context.dataStore.edit { it[Keys.HIDDEN] = enabled }
    }

    suspend fun setGridMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.GRID] = enabled }
    }

    suspend fun setUseTrash(enabled: Boolean) {
        context.dataStore.edit { it[Keys.TRASH] = enabled }
    }

    suspend fun setAiConfig(provider: AiProvider, model: String, baseUrl: String) {
        context.dataStore.edit {
            it[Keys.AI_PROVIDER] = provider.name
            it[Keys.AI_MODEL] = model.ifBlank { provider.defaultModel }
            it[Keys.AI_BASE_URL] = baseUrl.ifBlank { provider.defaultBaseUrl }
        }
    }

    suspend fun setAiFreeOnly(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AI_FREE_ONLY] = enabled }
    }

    fun getVideoPosition(path: String): Long = videoPosPrefs.getLong(path, 0L)

    fun saveVideoPositionSync(path: String, positionMs: Long) {
        videoPosPrefs.edit().putLong(path, positionMs).commit()
    }
}
