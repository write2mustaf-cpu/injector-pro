package com.haqinpro.app.ui.locale

import android.content.Context
import android.content.ContextWrapper
import android.content.res.AssetManager
import android.content.res.Configuration
import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.haqinpro.app.R
import java.util.Locale
import androidx.core.content.edit

/** The languages the studio ships. `tag` is a BCP-47 language tag used for the resources. */
enum class AppLanguage(val tag: String, val isRtl: Boolean, val labelRes: Int) {
    ARABIC("ar", true, R.string.language_arabic),
    ENGLISH("en", false, R.string.language_english),
    RUSSIAN("ru", false, R.string.language_russian),
    TURKISH("tr", false, R.string.language_turkish),
    ;

    companion object {
        val DEFAULT = ARABIC

        fun of(tag: String?): AppLanguage = entries.firstOrNull { it.tag == tag } ?: DEFAULT

        fun tags(): List<String> = entries.map { it.tag }
    }
}

/**
 * Applies the studio language to resources and layout direction.
 *
 * The choice is mirrored into a plain preference file so `MainActivity.attachBaseContext` can read
 * it synchronously before the first composition — DataStore is asynchronous and would leave the
 * first frame in the system language. The composition reads the same value, so switching language
 * recomposes every `stringResource` immediately, with no activity restart.
 */
object AppLocales {

    private const val PREFS = "haqin_locale"
    private const val KEY = "language"

    fun persistedTag(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
            ?: AppLanguage.DEFAULT.tag

    fun persist(context: Context, tag: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putString(KEY, tag) }
    }

    fun configuration(base: Configuration, tag: String): Configuration {
        val locale = Locale.forLanguageTag(tag)
        val updated = Configuration(base)
        updated.setLocale(locale)
        updated.setLayoutDirection(locale)
        return updated
    }

    fun localizedContext(context: Context, tag: String): Context =
        context.createConfigurationContext(configuration(context.resources.configuration, tag))

    fun direction(tag: String): LayoutDirection =
        if (AppLanguage.of(tag).isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
}

/**
 * Publishes the selected language to every Compose resource lookup below it.
 *
 * `stringResource` resolves through the local context and invalidates on the local configuration,
 * so both are overridden here; the layout direction is overridden with them so the whole tree
 * flips between RTL and LTR in the same frame.
 */
@Composable
fun ProvideAppLanguage(tag: String, content: @Composable () -> Unit) {
    val base = LocalContext.current
    val localized = remember(base, tag) { LocalizedContext(base, tag) }
    val configuration = remember(localized) { localized.resources.configuration }
    val direction = remember(tag) { AppLocales.direction(tag) }
    CompositionLocalProvider(
        LocalContext provides localized,
        LocalConfiguration provides configuration,
        LocalLayoutDirection provides direction,
        content = content,
    )
}

/**
 * A context whose resources follow the chosen language but whose base stays the real activity.
 *
 * Swapping the base for a bare configuration context would hide the activity from `hiltViewModel`
 * and from anything that walks the `ContextWrapper` chain, so only resources and assets are
 * redirected here.
 */
private class LocalizedContext(base: Context, tag: String) : ContextWrapper(base) {
    private val localized: Context =
        base.createConfigurationContext(AppLocales.configuration(base.resources.configuration, tag))

    override fun getResources(): Resources = localized.resources

    override fun getAssets(): AssetManager = localized.assets

    override fun getTheme(): Resources.Theme = baseContext.theme
}
