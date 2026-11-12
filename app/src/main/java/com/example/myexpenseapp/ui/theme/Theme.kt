package com.example.myexpenseapp.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.sp

private val LightColorScheme = lightColorScheme(
    primary = ExpensePurple,
    onPrimary = ExpenseWhite,
    primaryContainer = Color(0xFFEAE7FF),
    onPrimaryContainer = ExpenseInk,
    secondary = ExpenseBlue,
    onSecondary = ExpenseWhite,
    secondaryContainer = ExpenseBlueSoft,
    onSecondaryContainer = ExpenseInk,
    tertiary = ExpenseGreen,
    onTertiary = ExpenseWhite,
    tertiaryContainer = ExpenseGreenSoft,
    onTertiaryContainer = ExpenseInk,
    background = ExpenseLavender,
    onBackground = ExpenseInk,
    surface = ExpenseWhite,
    onSurface = ExpenseInk,
    surfaceVariant = Color(0xFFF0EEF7),
    onSurfaceVariant = ExpenseMuted,
    outline = ExpenseBorder,
    outlineVariant = Color(0xFFE2DFEC),
    error = ExpenseRed,
    onError = ExpenseWhite,
    errorContainer = ExpenseRedSoft,
    onErrorContainer = ExpenseInk
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF9D8FFF),
    onPrimary = Color(0xFF1B144D),
    primaryContainer = Color(0xFF2C2460),
    onPrimaryContainer = Color(0xFFE7E3FF),
    secondary = Color(0xFF6B9FFF),
    onSecondary = Color(0xFF0D2866),
    secondaryContainer = Color(0xFF1E3875),
    onSecondaryContainer = Color(0xFFD6E4FF),
    tertiary = Color(0xFF38D9A9),
    onTertiary = Color(0xFF003828),
    tertiaryContainer = Color(0xFF0B4E3A),
    onTertiaryContainer = Color(0xFFA1F8D9),
    background = Color(0xFF0D0E15),
    onBackground = Color(0xFFF0F2FA),
    surface = Color(0xFF161822),
    onSurface = Color(0xFFE7E9F4),
    surfaceVariant = Color(0xFF222534),
    onSurfaceVariant = Color(0xFFA0A5B9),
    outline = Color(0xFF2E3347),
    outlineVariant = Color(0xFF222638),
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF4A000A),
    errorContainer = Color(0xFF661720),
    onErrorContainer = Color(0xFFFFD9DD)
)

@Composable
fun MyExpenseAppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val compactPhone = LocalConfiguration.current.screenWidthDp < 480
    val appTypography = if (compactPhone) {
        Typography.copy(
            displayLarge = Typography.displayLarge.copy(fontSize = 44.sp, lineHeight = 50.sp),
            displayMedium = Typography.displayMedium.copy(fontSize = 36.sp, lineHeight = 42.sp),
            displaySmall = Typography.displaySmall.copy(fontSize = 26.sp, lineHeight = 32.sp),
            headlineLarge = Typography.headlineLarge.copy(fontSize = 24.sp, lineHeight = 30.sp),
            headlineMedium = Typography.headlineMedium.copy(fontSize = 21.sp, lineHeight = 27.sp),
            headlineSmall = Typography.headlineSmall.copy(fontSize = 19.sp, lineHeight = 25.sp),
            titleLarge = Typography.titleLarge.copy(fontSize = 17.sp, lineHeight = 23.sp),
            titleMedium = Typography.titleMedium.copy(fontSize = 14.sp, lineHeight = 20.sp),
            titleSmall = Typography.titleSmall.copy(fontSize = 12.sp, lineHeight = 18.sp),
            bodyLarge = Typography.bodyLarge.copy(fontSize = 14.sp, lineHeight = 21.sp),
            bodyMedium = Typography.bodyMedium.copy(fontSize = 12.sp, lineHeight = 18.sp),
            bodySmall = Typography.bodySmall.copy(fontSize = 11.sp, lineHeight = 16.sp),
            labelLarge = Typography.labelLarge.copy(fontSize = 12.sp, lineHeight = 18.sp),
            labelMedium = Typography.labelMedium.copy(fontSize = 11.sp, lineHeight = 15.sp),
            labelSmall = Typography.labelSmall.copy(fontSize = 9.sp, lineHeight = 13.sp)
        )
    } else {
        Typography
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = appTypography,
        shapes = Shapes,
        content = content
    )
}
