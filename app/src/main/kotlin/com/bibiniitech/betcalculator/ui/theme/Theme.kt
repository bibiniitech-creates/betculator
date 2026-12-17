package com.bibiniitech.betcalculator.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.bibiniitech.betcalculator.data.AppAccentTheme
import com.bibiniitech.betcalculator.data.ThemeMode

@Composable
fun BetculatorTheme(
  themeMode: ThemeMode = ThemeMode.DARK,
  accentTheme: AppAccentTheme = AppAccentTheme.EMERALD,
  content: @Composable () -> Unit,
) {
  val isDark = when (themeMode) {
    ThemeMode.DARK -> true
    ThemeMode.LIGHT -> false
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
  }

  val primary = Color(accentTheme.primaryHex)
  val secondary = Color(accentTheme.secondaryHex)

  val colorScheme = if (isDark) {
    darkColorScheme(
      primary = primary,
      onPrimary = Color(0xFF04130D),
      primaryContainer = primary.copy(alpha = 0.22f),
      onPrimaryContainer = primary,
      secondary = secondary,
      onSecondary = Color(0xFF041524),
      secondaryContainer = secondary.copy(alpha = 0.22f),
      onSecondaryContainer = secondary,
      tertiary = PitchAmber,
      onTertiary = Color(0xFF291400),
      tertiaryContainer = PitchAmberContainer,
      onTertiaryContainer = Color(0xFFFDE68A),
      error = PitchCoral,
      onError = Color.White,
      errorContainer = PitchCoralContainer,
      onErrorContainer = Color(0xFFFECACA),
      background = PitchBackgroundDark,
      onBackground = TextPrimaryDark,
      surface = PitchSurfaceDark,
      onSurface = TextPrimaryDark,
      surfaceVariant = PitchSurfaceVariantDark,
      onSurfaceVariant = TextSecondaryDark,
      outline = PitchOutlineDark,
      outlineVariant = Color(0xFF1F2B37),
    )
  } else {
    lightColorScheme(
      primary = primary,
      onPrimary = Color.White,
      primaryContainer = primary.copy(alpha = 0.14f),
      onPrimaryContainer = primary,
      secondary = secondary,
      onSecondary = Color.White,
      secondaryContainer = secondary.copy(alpha = 0.14f),
      onSecondaryContainer = secondary,
      tertiary = Color(0xFFD97706),
      onTertiary = Color.White,
      tertiaryContainer = Color(0xFFFEF3C7),
      onTertiaryContainer = Color(0xFF78350F),
      error = Color(0xFFDC2626),
      onError = Color.White,
      background = PitchBackgroundLight,
      onBackground = TextPrimaryLight,
      surface = PitchSurfaceLight,
      onSurface = TextPrimaryLight,
      surfaceVariant = PitchSurfaceVariantLight,
      onSurfaceVariant = TextSecondaryLight,
      outline = PitchOutlineLight,
      outlineVariant = Color(0xFFE2E8F0),
    )
  }

  MaterialTheme(
    colorScheme = colorScheme,
    typography = Typography,
    content = content,
  )
}
