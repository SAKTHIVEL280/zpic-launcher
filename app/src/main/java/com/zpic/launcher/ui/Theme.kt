package com.zpic.launcher.ui

import com.zpic.launcher.ZpicApp
import android.os.Build
import android.content.Context
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.core.graphics.ColorUtils
import com.zpic.launcher.data.wallTextHelp
import com.zpic.launcher.data.FontChoice
import com.zpic.launcher.data.MotionLevel
import com.zpic.launcher.data.PageEffect
import com.zpic.launcher.data.DrawerEffect
import com.zpic.launcher.data.Palette
import com.zpic.launcher.data.Settings
import com.zpic.launcher.data.ThemeMode

/**
 * Motion in one place, so the Expressive/Standard/Reduced setting and every motion switch reach each gesture and
 * transition. Every spring here is a critically damped or gently underdamped one: they're interruptible, start from
 * the current velocity, and never run long tails.
 */
@Immutable
class ZpicMotion(
    val level: MotionLevel,
    speed: Float = 1f,
    bounce: Float = .3f,
    /** Home follows the finger on its swipes. */
    val gestures: Boolean = true,
    /** A label says what a swipe on home will do. */
    val hints: Boolean = true,
    /** Things sink under the finger. */
    val press: Boolean = true,
    /** The scale something pressed sinks to. */
    pressDepth: Float = .92f,
    /** Zpic's widgets animate on their own (a turning record, a charging wave). */
    val widgets: Boolean = true,
    /** Home's items settle in each time home comes back. */
    val entrances: Boolean = true,
    /** Home eases back when an app opens and settles in on return. */
    val returns: Boolean = true,
    val pageEffect: PageEffect = PageEffect.Slide,
    val drawerEffect: DrawerEffect = DrawerEffect.Rise,
) {
    val reduced get() = level == MotionLevel.Reduced
    private val speed = speed.coerceIn(com.zpic.launcher.data.SettingBounds.animSpeed)
    /**
     * A spring's duration goes with one over the square root of its stiffness, so speed is squared: at 200% things
     * really take half as long, where before they took 70%.
     */
    private val k = this.speed * this.speed
    /**
     * Bounce as a damping ratio. At 100% it's .5: one clear overshoot that settles well inside a second. It used to
     * reach .38, whose long wobbling tail on the app pages and on every list read as a bug.
     */
    private val damping = when (level) {
        MotionLevel.Expressive -> 1f - bounce.coerceIn(0f, 1f) * .5f
        MotionLevel.Standard -> .92f
        MotionLevel.Reduced -> 1f
    }
    private val snap = 4000f

    /** The scale something pressed sinks to: 1 when press feedback or motion is off. */
    val pressScale: Float = if (!press || reduced) 1f else pressDepth.coerceIn(.8f, 1f)

    /** Zpic's widgets may run their own looping animations. */
    val ambient: Boolean get() = widgets && !reduced

    /** For things that travel: an item lifting, the rail's wave, a bubble. They may overshoot by the bounce setting. */
    fun <T> spatial(): SpringSpec<T> = if (reduced) spring(1f, snap) else spring(damping, 420f * k)

    /** For the home screen and anything whose overshoot would read as a bug: moves and stops. */
    fun <T> settle(): SpringSpec<T> = if (reduced) spring(1f, snap) else spring(Spring.DampingRatioNoBouncy, 700f * k)

    /** For sizes and layout (expanding, collapsing, reflowing): never overshoots, or the content behind it jumps. */
    fun <T> layout(): SpringSpec<T> = if (reduced) spring(1f, snap) else spring(Spring.DampingRatioNoBouncy, 520f * k)

    /** For quick feedback on press: snappy, with at most a little life in it. */
    fun <T> fastSpatial(): FiniteAnimationSpec<T> = if (reduced) spring(1f, snap) else spring(damping.coerceAtLeast(.62f), 1100f * k)

    /** For alpha and colour, which must never overshoot. */
    fun <T> effects(): SpringSpec<T> = if (reduced) spring(1f, snap) else spring(Spring.DampingRatioNoBouncy, 600f * k)

    /**
     * The app pages' sheet. Opening may overshoot a little (the sheet stretches from its base, so no wallpaper shows);
     * closing never does, since going below zero would drop home past where it rests.
     */
    fun <T> sheet(opening: Boolean): SpringSpec<T> = when {
        reduced -> spring(1f, snap)
        opening -> spring(damping.coerceAtLeast(.7f), 380f * k)
        else -> spring(Spring.DampingRatioNoBouncy, 480f * k)
    }

    val stagger: Boolean get() = !reduced && entrances
}

/**
 * A value that springs once from start to end as it appears. It's a State, to be read where it's drawn (with `by`, in a
 * layer block): read while composing, every frame of the spring rebuilt whatever read it, which for an item lifted on
 * home was the whole home screen.
 */
@Composable
fun entrance(from: Float, to: Float): androidx.compose.runtime.State<Float> {
    val motion = LocalMotion.current
    val value = remember { androidx.compose.animation.core.Animatable(if (motion.reduced) to else from) }
    androidx.compose.runtime.LaunchedEffect(Unit) { value.animateTo(to, motion.settle()) }
    return value.asState()
}

val LocalMotion = staticCompositionLocalOf { ZpicMotion(MotionLevel.Expressive) }

/**
 * Talks to the vibrator directly. View haptics depend on the phone's touch-feedback setting and
 * some phones ignore their tick constants, which leaves a launcher feeling dead.
 */
class Haptics(context: Context, private val enabled: Boolean, private val strength: Float) {
    private val vibrator = if (Build.VERSION.SDK_INT >= 31) context.getSystemService(VibratorManager::class.java).defaultVibrator
    else context.getSystemService(Vibrator::class.java)
    private val rich = Build.VERSION.SDK_INT >= 30 && vibrator.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_CLICK, VibrationEffect.Composition.PRIMITIVE_TICK)

    private fun play(primitive: Int, scale: Float, fallbackMs: Long) {
        if (!enabled || !vibrator.hasVibrator()) return
        val level = (scale * strength).coerceIn(.05f, 1f)
        val effect = if (rich) VibrationEffect.startComposition().addPrimitive(primitive, level).compose()
        else VibrationEffect.createOneShot(fallbackMs, if (vibrator.hasAmplitudeControl()) (level * 255).toInt().coerceAtLeast(1) else VibrationEffect.DEFAULT_AMPLITUDE)
        if (Build.VERSION.SDK_INT >= 33) vibrator.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_HARDWARE_FEEDBACK))
        else vibrator.vibrate(effect)
    }

    fun tick() = play(if (Build.VERSION.SDK_INT >= 30) VibrationEffect.Composition.PRIMITIVE_TICK else 0, .6f, 10)
    fun confirm() = play(if (Build.VERSION.SDK_INT >= 30) VibrationEffect.Composition.PRIMITIVE_CLICK else 0, .8f, 16)
    fun longPress() = play(if (Build.VERSION.SDK_INT >= 30) VibrationEffect.Composition.PRIMITIVE_CLICK else 0, 1f, 26)
}

val LocalHaptics = staticCompositionLocalOf<Haptics?> { null }

private fun tone(hue: Float, sat: Float, l: Float) =
    Color(ColorUtils.HSLToColor(floatArrayOf(hue, sat, l)))

/** A compact tonal palette from a hue, for users who choose a fixed accent over wallpaper colour. */
private fun presetScheme(hue: Float, chroma: Float, dark: Boolean): ColorScheme {
    val n = chroma * 0.18f
    val p = { l: Float -> tone(hue, chroma, l) }
    val s = { l: Float -> tone(hue, chroma * 0.4f, l) }
    val t = { l: Float -> tone((hue + 60f) % 360f, chroma * 0.6f, l) }
    val g = { l: Float -> tone(hue, n, l) }
    return if (dark) darkColorScheme(
        primary = p(.80f), onPrimary = p(.20f), primaryContainer = p(.30f), onPrimaryContainer = p(.90f),
        secondary = s(.80f), onSecondary = s(.20f), secondaryContainer = s(.30f), onSecondaryContainer = s(.90f),
        tertiary = t(.80f), onTertiary = t(.20f), tertiaryContainer = t(.30f), onTertiaryContainer = t(.90f),
        background = g(.06f), onBackground = g(.90f), surface = g(.06f), onSurface = g(.90f),
        surfaceVariant = g(.28f), onSurfaceVariant = g(.80f), outline = g(.60f), outlineVariant = g(.30f),
        surfaceContainerLowest = g(.04f), surfaceContainerLow = g(.10f), surfaceContainer = g(.12f),
        surfaceContainerHigh = g(.17f), surfaceContainerHighest = g(.22f),
    ) else lightColorScheme(
        primary = p(.38f), onPrimary = Color.White, primaryContainer = p(.90f), onPrimaryContainer = p(.12f),
        secondary = s(.38f), onSecondary = Color.White, secondaryContainer = s(.90f), onSecondaryContainer = s(.12f),
        tertiary = t(.38f), onTertiary = Color.White, tertiaryContainer = t(.90f), onTertiaryContainer = t(.12f),
        background = g(.98f), onBackground = g(.10f), surface = g(.98f), onSurface = g(.10f),
        surfaceVariant = g(.90f), onSurfaceVariant = g(.30f), outline = g(.50f), outlineVariant = g(.80f),
        surfaceContainerLowest = Color.White, surfaceContainerLow = g(.96f), surfaceContainer = g(.94f),
        surfaceContainerHigh = g(.92f), surfaceContainerHighest = g(.90f),
    )
}

/** Whether Zpic is in its dark theme now. Pure black is a dark theme by definition, so it wins over a light system. */
@Composable
fun isZpicDark(settings: Settings): Boolean = settings.pureBlack || when (settings.themeMode) {
    ThemeMode.System -> isSystemInDarkTheme()
    ThemeMode.Light -> false
    ThemeMode.Dark -> true
}

/**
 * Zpic's colour scheme as the settings make it now, for anything drawn outside Zpic's own screens (the dynamic
 * island) that should still look like Zpic.
 */
@Composable
fun rememberZpicScheme(settings: Settings, dark: Boolean = isZpicDark(settings)): ColorScheme {
    val context = LocalContext.current
    // The phone's own report wins; the colour Zpic noted when it set the wallpaper is the fallback.
    val seed = rememberWallpaper().accent ?: settings.wallpaperSeed
    // Built only when something it depends on changes. Settings change on every app launch, and a new scheme
    // each time would redraw every screen that reads a colour. The configuration key covers system colours.
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    return remember(settings.palette, settings.customHue, settings.customChroma, settings.pureBlack, dark, seed, configuration) {
        buildScheme(context, settings, dark, seed)
    }
}

@Composable
fun ZpicTheme(settings: Settings, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val seed = rememberWallpaper().accent ?: settings.wallpaperSeed
    val scheme = rememberZpicScheme(settings)
    val type = remember(settings.font) { typographyFor(settings.font) }
    val motion = remember(
        settings.motion, settings.animSpeed, settings.animBounce, settings.motionGestures, settings.gestureHints, settings.motionPress,
        settings.pressDepth, settings.motionWidgets, settings.motionEntrance, settings.motionReturn, settings.pageEffect, settings.drawerEffect,
    ) {
        ZpicMotion(
            settings.motion, settings.animSpeed, settings.animBounce, settings.motionGestures, settings.gestureHints, settings.motionPress,
            settings.pressDepth, settings.motionWidgets, settings.motionEntrance, settings.motionReturn, settings.pageEffect, settings.drawerEffect,
        )
    }
    val motionScheme = remember(settings.motion) { if (settings.motion == MotionLevel.Expressive) MotionScheme.expressive() else MotionScheme.standard() }
    MaterialExpressiveTheme(colorScheme = scheme, typography = type, motionScheme = motionScheme) {
        val haptics = remember(settings.haptics, settings.hapticStrength) { Haptics(context.applicationContext, settings.haptics, settings.hapticStrength) }
        CompositionLocalProvider(LocalMotion provides motion, LocalHaptics provides haptics, LocalWidgetBaseLook provides settings.baseWidgetLook(), LocalGlowStrength provides settings.glowStrength.coerceIn(.2f, 1f), LocalWallpaperSeed provides seed, LocalHomeShadow provides settings.wallTextHelp, content = content)
    }
}

private fun buildScheme(context: Context, settings: Settings, dark: Boolean, seed: Int?): ColorScheme {
    var scheme = when (settings.palette) {
        Palette.Wallpaper -> if (Build.VERSION.SDK_INT >= 31) systemScheme(context, dark) else presetScheme(225f, .35f, dark)
        Palette.Extracted -> when {
            seed != null -> extracted(seed, dark)
            Build.VERSION.SDK_INT >= 31 -> systemScheme(context, dark)
            else -> presetScheme(225f, .35f, dark)
        }
        Palette.Custom -> presetScheme(settings.customHue, settings.customChroma, dark)
        Palette.Slate -> presetScheme(225f, .35f, dark)
        Palette.Sage -> presetScheme(140f, .25f, dark)
        Palette.Clay -> presetScheme(20f, .45f, dark)
        Palette.Rose -> presetScheme(340f, .45f, dark)
        Palette.Iris -> presetScheme(265f, .50f, dark)
        Palette.Graphite -> presetScheme(220f, .05f, dark)
    }
    // Without these the builders leave Material's default purple, which tints every settings row.
    scheme = scheme.copy(
        surfaceBright = if (dark) scheme.surfaceContainerHighest else scheme.surfaceContainerLowest,
        surfaceDim = if (dark) scheme.surfaceContainerLowest else scheme.surfaceContainerHigh,
        surfaceTint = scheme.primary,
    )
    if (dark && settings.pureBlack) scheme = scheme.copy(
        background = Color.Black, surface = Color.Black, surfaceDim = Color.Black, surfaceContainerLowest = Color.Black,
        surfaceContainerLow = Color(0xFF0A0A0B), surfaceContainer = Color.Black, surfaceContainerHigh = Color(0xFF141416),
        surfaceContainerHighest = Color(0xFF1C1C1F), surfaceBright = Color(0xFF111113), surfaceVariant = Color(0xFF141416),
    )
    return scheme
}

/** The font family for a typeface choice, from the phone's own fonts. */
fun FontChoice.fontFamily(): FontFamily = when (this) {
    FontChoice.System -> FontFamily.Default
    FontChoice.Serif -> FontFamily.Serif
    FontChoice.Mono -> FontFamily.Monospace
    else -> FontFamily(android.graphics.Typeface.create(family, android.graphics.Typeface.NORMAL))
}

private fun typographyFor(font: FontChoice): Typography {
    val family = font.fontFamily()
    val base = Typography()
    fun TextStyle.f() = copy(fontFamily = family)
    return base.copy(
        displayLarge = base.displayLarge.f(), displayMedium = base.displayMedium.f(), displaySmall = base.displaySmall.f(),
        headlineLarge = base.headlineLarge.f(), headlineMedium = base.headlineMedium.f(), headlineSmall = base.headlineSmall.f(),
        titleLarge = base.titleLarge.f(), titleMedium = base.titleMedium.f(), titleSmall = base.titleSmall.f(),
        bodyLarge = base.bodyLarge.f(), bodyMedium = base.bodyMedium.f(), bodySmall = base.bodySmall.f(),
        labelLarge = base.labelLarge.f(), labelMedium = base.labelMedium.f(), labelSmall = base.labelSmall.f(),
    )
}

/**
 * Reads the accent palettes rather than Compose's dynamic scheme. That scheme uses Android 14's
 * colour-role resources, which colour tools such as ColorBlendr may leave alone, so the launcher
 * ignored them. The palettes are what those tools write, and what Material You derives roles from.
 */
@RequiresApi(31)
private fun systemScheme(context: Context, dark: Boolean): ColorScheme {
    fun c(id: Int) = Color(context.getColor(id))
    val p = mapOf(100 to android.R.color.system_accent1_0, 95 to android.R.color.system_accent1_50, 90 to android.R.color.system_accent1_100, 80 to android.R.color.system_accent1_200, 40 to android.R.color.system_accent1_600, 30 to android.R.color.system_accent1_700, 20 to android.R.color.system_accent1_800, 10 to android.R.color.system_accent1_900).mapValues { c(it.value) }
    val s = mapOf(90 to android.R.color.system_accent2_100, 80 to android.R.color.system_accent2_200, 40 to android.R.color.system_accent2_600, 30 to android.R.color.system_accent2_700, 20 to android.R.color.system_accent2_800, 10 to android.R.color.system_accent2_900).mapValues { c(it.value) }
    val t = mapOf(90 to android.R.color.system_accent3_100, 80 to android.R.color.system_accent3_200, 40 to android.R.color.system_accent3_600, 30 to android.R.color.system_accent3_700, 20 to android.R.color.system_accent3_800, 10 to android.R.color.system_accent3_900).mapValues { c(it.value) }
    val n = mapOf(99 to android.R.color.system_neutral1_10, 95 to android.R.color.system_neutral1_50, 90 to android.R.color.system_neutral1_100, 80 to android.R.color.system_neutral1_200, 20 to android.R.color.system_neutral1_800, 10 to android.R.color.system_neutral1_900, 0 to android.R.color.system_neutral1_1000).mapValues { c(it.value) }
    val v = mapOf(90 to android.R.color.system_neutral2_100, 80 to android.R.color.system_neutral2_200, 60 to android.R.color.system_neutral2_400, 50 to android.R.color.system_neutral2_500, 30 to android.R.color.system_neutral2_700).mapValues { c(it.value) }
    fun mix(a: Color, b: Color, f: Float) = lerp(a, b, f)
    return if (dark) darkColorScheme(
        primary = p[80]!!, onPrimary = p[20]!!, primaryContainer = p[30]!!, onPrimaryContainer = p[90]!!, inversePrimary = p[40]!!,
        secondary = s[80]!!, onSecondary = s[20]!!, secondaryContainer = s[30]!!, onSecondaryContainer = s[90]!!,
        tertiary = t[80]!!, onTertiary = t[20]!!, tertiaryContainer = t[30]!!, onTertiaryContainer = t[90]!!,
        background = mix(n[10]!!, n[0]!!, .4f), onBackground = n[90]!!, surface = mix(n[10]!!, n[0]!!, .4f), onSurface = n[90]!!,
        surfaceVariant = v[30]!!, onSurfaceVariant = v[80]!!, outline = v[60]!!, outlineVariant = v[30]!!,
        surfaceContainerLowest = mix(n[10]!!, n[0]!!, .7f), surfaceContainerLow = n[10]!!, surfaceContainer = mix(n[10]!!, n[20]!!, .2f),
        surfaceContainerHigh = mix(n[10]!!, n[20]!!, .55f), surfaceContainerHighest = n[20]!!,
    ) else lightColorScheme(
        primary = p[40]!!, onPrimary = p[100]!!, primaryContainer = p[90]!!, onPrimaryContainer = p[10]!!, inversePrimary = p[80]!!,
        secondary = s[40]!!, onSecondary = Color.White, secondaryContainer = s[90]!!, onSecondaryContainer = s[10]!!,
        tertiary = t[40]!!, onTertiary = Color.White, tertiaryContainer = t[90]!!, onTertiaryContainer = t[10]!!,
        background = mix(n[99]!!, n[95]!!, .3f), onBackground = n[10]!!, surface = mix(n[99]!!, n[95]!!, .3f), onSurface = n[10]!!,
        surfaceVariant = v[90]!!, onSurfaceVariant = v[30]!!, outline = v[50]!!, outlineVariant = v[80]!!,
        surfaceContainerLowest = Color.White, surfaceContainerLow = n[95]!!, surfaceContainer = mix(n[95]!!, n[90]!!, .3f),
        surfaceContainerHigh = mix(n[95]!!, n[90]!!, .6f), surfaceContainerHighest = n[90]!!,
    )
}

private fun extracted(argb: Int, dark: Boolean): ColorScheme {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(argb, hsl)
    // A grey wallpaper gets a near-neutral theme rather than one pushed into the red its grey reads as.
    return presetScheme(hsl[0], if (hsl[1] < .12f) .04f else hsl[1].coerceIn(.18f, .6f), dark)
}

/** The wallpaper's accent colour, or null if neither the phone nor Zpic knows it. */
val LocalWallpaperSeed = staticCompositionLocalOf<Int?> { null }

/** What's known about the wallpaper on screen, kept current for the whole app by WallpaperState. */
@Composable
fun rememberWallpaper(): com.zpic.launcher.system.WallpaperFacts {
    val app = LocalContext.current.applicationContext as ZpicApp
    return app.wallpaperState.facts.collectAsState().value
}
