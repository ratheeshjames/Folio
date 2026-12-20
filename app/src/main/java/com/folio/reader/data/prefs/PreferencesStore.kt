package com.folio.reader.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.folio.reader.domain.model.BlockSpacingMode
import com.folio.reader.domain.model.MarginPresetDp
import com.folio.reader.domain.model.ReadingThemeId
import com.folio.reader.domain.model.TypefaceFamily
import com.folio.reader.domain.model.TypographyPreferences
import com.folio.reader.domain.vault.VaultRules
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.folioDataStore: DataStore<Preferences> by preferencesDataStore(name = "folio_prefs")

/**
 * DataStore Preferences wrapper persisting TypographyPreferences immediately
 * and tracking the one-shot starter document seeding flag.
 */
class PreferencesStore(private val context: Context) {

    private object Keys {
        val THEME_ID = stringPreferencesKey("theme_id")
        val FONT_SIZE_SP = floatPreferencesKey("font_size_sp")
        val LINE_SPACING = floatPreferencesKey("line_spacing")
        val BLOCK_SPACING = stringPreferencesKey("block_spacing")
        val TYPEFACE = stringPreferencesKey("typeface")
        val HORIZONTAL_MARGIN_DP = intPreferencesKey("horizontal_margin_dp")
        val FORMULA_ONLY = booleanPreferencesKey("formula_only")
        val VOLUME_KEY_SCROLL = booleanPreferencesKey("volume_key_scroll")
        val READING_RULER = booleanPreferencesKey("reading_ruler")
        val FIRST_LAUNCH_SEEDED = booleanPreferencesKey("first_launch_seeded")
    }

    val typographyPreferences: Flow<TypographyPreferences> =
        context.folioDataStore.data.map { prefs ->
            val themeId = prefs[Keys.THEME_ID]
                ?.let { raw -> ReadingThemeId.entries.find { it.key == raw } }
                ?: ReadingThemeId.PAPER_DAYLIGHT
            val blockSpacing = prefs[Keys.BLOCK_SPACING]
                ?.let { raw -> BlockSpacingMode.entries.find { it.key == raw } }
                ?: BlockSpacingMode.BALANCED
            val typeface = prefs[Keys.TYPEFACE]
                ?.let { raw -> TypefaceFamily.entries.find { it.key == raw } }
                ?: TypefaceFamily.NOTO_SANS

            VaultRules.clampTypographyPreferences(
                fontSizeSp = prefs[Keys.FONT_SIZE_SP] ?: TypographyPreferences.DEFAULT_FONT_SIZE_SP,
                lineSpacing = prefs[Keys.LINE_SPACING] ?: TypographyPreferences.DEFAULT_LINE_SPACING,
                horizontalMarginDp = prefs[Keys.HORIZONTAL_MARGIN_DP] ?: MarginPresetDp.BALANCED.dp,
                base = TypographyPreferences(
                    themeId = themeId,
                    blockSpacing = blockSpacing,
                    typeface = typeface,
                    formulaOnlyMode = prefs[Keys.FORMULA_ONLY] ?: false,
                    volumeKeyScrollEnabled = prefs[Keys.VOLUME_KEY_SCROLL] ?: false,
                    readingRulerEnabled = prefs[Keys.READING_RULER] ?: false,
                ),
            )
        }

    suspend fun saveTypographyPreferences(prefs: TypographyPreferences) {
        val clamped = VaultRules.clampTypographyPreferences(prefs)
        context.folioDataStore.edit { store ->
            store[Keys.THEME_ID] = clamped.themeId.key
            store[Keys.FONT_SIZE_SP] = clamped.fontSizeSp
            store[Keys.LINE_SPACING] = clamped.lineSpacing
            store[Keys.BLOCK_SPACING] = clamped.blockSpacing.key
            store[Keys.TYPEFACE] = clamped.typeface.key
            store[Keys.HORIZONTAL_MARGIN_DP] = clamped.horizontalMarginDp
            store[Keys.FORMULA_ONLY] = clamped.formulaOnlyMode
            store[Keys.VOLUME_KEY_SCROLL] = clamped.volumeKeyScrollEnabled
            store[Keys.READING_RULER] = clamped.readingRulerEnabled
        }
    }

    suspend fun isFirstLaunchSeeded(): Boolean =
        context.folioDataStore.data.first()[Keys.FIRST_LAUNCH_SEEDED] ?: false

    suspend fun markFirstLaunchSeeded() {
        context.folioDataStore.edit { store ->
            store[Keys.FIRST_LAUNCH_SEEDED] = true
        }
    }
}
