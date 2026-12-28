package com.novafiles.ai.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.novafiles.ai.ai.AiProvider
import com.novafiles.ai.i18n.AppLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "novafiles_prefs")

enum class ThemeMode(val labelAr: String, val labelEn: String, val swatchHex: Long) {
    DARK("داكن زجاجي", "Glass Dark", 0xFF22D3EE),
    OLED("أسود OLED", "Pure OLED", 0xFF38BDF8),
    LIGHT("فاتح عصري", "Clean Light", 0xFF0284C7),
    DYNAMIC("ألوان النظام", "Material You", 0xFF818CF8),
    OCEAN("أوشن نيون", "Ocean Neon", 0xFF06B6D4),
    CYBER("سايبر بنفسجي", "Cyber Violet", 0xFFD946EF),
    FOREST("غابة إيميرالد", "Forest Dark", 0xFF10B981)
}

enum class SubtitleBgStyle(val labelAr: String, val labelEn: String) {
    OUTLINE("حد أسود", "Outline"),
    SEMI_DARK("خلفية شفافة", "Semi-Dark"),
    SOLID_BLACK("خلفية سوداء", "Solid Black"),
    SHADOW("ظل ناعم", "Drop Shadow"),
    NONE("شفاف تماماً", "None")
}

data class SubtitleStylePrefs(
    val enabled: Boolean = true,
    val sizeSp: Float = 20f,
    val colorHex: Long = 0xFFFFFFFF,
    val bgStyle: SubtitleBgStyle = SubtitleBgStyle.SEMI_DARK,
    val bottomFraction: Float = 0.08f,
    val isBold: Boolean = true
)

data class AppPrefs(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val language: AppLanguage = AppLanguage.AR,
    val showHidden: Boolean = false,
    val gridMode: Boolean = false,
    val useTrash: Boolean = true,
    val favoritePaths: Set<String> = emptySet(),
    val videoAutoResume: Boolean = true,
    val pdfNightModeDefault: Boolean = false,
    val textFontSizeSp: Float = 14f,
    val subStyle: SubtitleStylePrefs = SubtitleStylePrefs(),
    val aiProvider: AiProvider = AiProvider.POLLINATIONS,
    val aiModel: String = AiProvider.POLLINATIONS.defaultModel,
    val aiBaseUrl: String = AiProvider.POLLINATIONS.defaultBaseUrl,
    val aiFreeModelsOnly: Boolean = true
) {
    val isArabic: Boolean get() = language.resolveEffective() == AppLanguage.AR
    val isRtl: Boolean get() = language.resolveEffective().isRtl
}

class SettingsStore(private val context: Context) {

    private val videoPosPrefs = context.getSharedPreferences("video_resume_positions", Context.MODE_PRIVATE)

    private object Keys {
        val THEME = stringPreferencesKey("theme_mode")
        val LANGUAGE = stringPreferencesKey("app_language")
        val ARABIC_LEGACY = booleanPreferencesKey("is_arabic")
        val HIDDEN = booleanPreferencesKey("show_hidden")
        val GRID = booleanPreferencesKey("grid_mode")
        val TRASH = booleanPreferencesKey("use_trash")
        val FAVORITES = stringSetPreferencesKey("favorite_paths")
        val VIDEO_RESUME = booleanPreferencesKey("video_auto_resume")
        val PDF_NIGHT = booleanPreferencesKey("pdf_night_default")
        val TEXT_SIZE = floatPreferencesKey("text_font_size")
        val SUB_ENABLED = booleanPreferencesKey("sub_enabled")
        val SUB_SIZE = floatPreferencesKey("sub_size_sp")
        val SUB_COLOR = longPreferencesKey("sub_color_hex")
        val SUB_BG = stringPreferencesKey("sub_bg_style")
        val SUB_BOTTOM = floatPreferencesKey("sub_bottom_fraction")
        val SUB_BOLD = booleanPreferencesKey("sub_bold")
        val AI_PROVIDER = stringPreferencesKey("ai_provider")
        val AI_MODEL = stringPreferencesKey("ai_model")
        val AI_BASE_URL = stringPreferencesKey("ai_base_url")
        val AI_FREE_ONLY = booleanPreferencesKey("ai_free_models_only")
    }

    val prefs: Flow<AppPrefs> = context.dataStore.data.map { p ->
        val provider = runCatching {
            AiProvider.valueOf(p[Keys.AI_PROVIDER] ?: AiProvider.POLLINATIONS.name)
        }.getOrDefault(AiProvider.POLLINATIONS)
        val lang = p[Keys.LANGUAGE]?.let { stored ->
            runCatching { AppLanguage.valueOf(stored) }.getOrNull()
        } ?: if (p[Keys.ARABIC_LEGACY] == false) AppLanguage.EN else AppLanguage.AR

        AppPrefs(
            themeMode = runCatching {
                ThemeMode.valueOf(p[Keys.THEME] ?: ThemeMode.DARK.name)
            }.getOrDefault(ThemeMode.DARK),
            language = lang,
            showHidden = p[Keys.HIDDEN] ?: false,
            gridMode = p[Keys.GRID] ?: false,
            useTrash = p[Keys.TRASH] ?: true,
            favoritePaths = p[Keys.FAVORITES] ?: emptySet(),
            videoAutoResume = p[Keys.VIDEO_RESUME] ?: true,
            pdfNightModeDefault = p[Keys.PDF_NIGHT] ?: false,
            textFontSizeSp = (p[Keys.TEXT_SIZE] ?: 14f).coerceIn(10f, 24f),
            subStyle = SubtitleStylePrefs(
                enabled = p[Keys.SUB_ENABLED] ?: true,
                sizeSp = (p[Keys.SUB_SIZE] ?: 20f).coerceIn(12f, 34f),
                colorHex = p[Keys.SUB_COLOR] ?: 0xFFFFFFFF,
                bgStyle = runCatching {
                    SubtitleBgStyle.valueOf(p[Keys.SUB_BG] ?: SubtitleBgStyle.SEMI_DARK.name)
                }.getOrDefault(SubtitleBgStyle.SEMI_DARK),
                bottomFraction = (p[Keys.SUB_BOTTOM] ?: 0.08f).coerceIn(0.02f, 0.30f),
                isBold = p[Keys.SUB_BOLD] ?: true
            ),
            aiProvider = provider,
            aiModel = p[Keys.AI_MODEL] ?: provider.defaultModel,
            aiBaseUrl = p[Keys.AI_BASE_URL] ?: provider.defaultBaseUrl,
            aiFreeModelsOnly = p[Keys.AI_FREE_ONLY] ?: true
        )
    }

    suspend fun setTheme(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME] = mode.name }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit {
            it[Keys.LANGUAGE] = language.name
            it[Keys.ARABIC_LEGACY] = (language.resolveEffective() == AppLanguage.AR)
        }
    }

    suspend fun toggleFavorite(path: String) {
        context.dataStore.edit { p ->
            val current = p[Keys.FAVORITES]?.toMutableSet() ?: mutableSetOf()
            if (!current.add(path)) current.remove(path)
            p[Keys.FAVORITES] = current
        }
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

    suspend fun setVideoAutoResume(enabled: Boolean) {
        context.dataStore.edit { it[Keys.VIDEO_RESUME] = enabled }
    }

    suspend fun setPdfNightModeDefault(enabled: Boolean) {
        context.dataStore.edit { it[Keys.PDF_NIGHT] = enabled }
    }

    suspend fun setTextFontSize(sizeSp: Float) {
        context.dataStore.edit { it[Keys.TEXT_SIZE] = sizeSp.coerceIn(10f, 24f) }
    }

    suspend fun saveSubtitleStyle(style: SubtitleStylePrefs) {
        context.dataStore.edit {
            it[Keys.SUB_ENABLED] = style.enabled
            it[Keys.SUB_SIZE] = style.sizeSp.coerceIn(12f, 34f)
            it[Keys.SUB_COLOR] = style.colorHex
            it[Keys.SUB_BG] = style.bgStyle.name
            it[Keys.SUB_BOTTOM] = style.bottomFraction.coerceIn(0.02f, 0.30f)
            it[Keys.SUB_BOLD] = style.isBold
        }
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
