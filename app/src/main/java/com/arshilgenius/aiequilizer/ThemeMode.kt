package com.arshilgenius.aiequilizer

enum class ThemeMode(
    val value: Int,
    val label: String,
    val isDark: Boolean,
    val backgroundArgb: Long,
    val surfaceArgb: Long,
    val primaryArgb: Long
) {
    FOLLOW_SYSTEM(0, "Follow System", true, 0xFF101418, 0xFF1A2028, 0xFF4FD1C5),
    LIGHT(1, "Light", false, 0xFFF5F7FA, 0xFFFFFFFF, 0xFF1E88E5),
    DARK(2, "Dark", true, 0xFF121212, 0xFF1E1E1E, 0xFF90CAF9),
    MATTE_BLACK(3, "Matte Black", true, 0xFF0C0C0C, 0xFF181818, 0xFFB0BEC5),
    MIDNIGHT_BLUE(4, "Midnight Blue", true, 0xFF0A1428, 0xFF14213D, 0xFF3D8BFF),
    DEEP_PURPLE(5, "Deep Purple", true, 0xFF140B24, 0xFF22143A, 0xFFAB7CFF),
    OLED_BLACK(6, "OLED Black", true, 0xFF000000, 0xFF0D0D0D, 0xFF4FD1C5),
    FOREST_GREEN(7, "Forest Green", true, 0xFF0A1F14, 0xFF122D1E, 0xFF4CAF50),
    DEEP_RED(8, "Deep Red", true, 0xFF240A0A, 0xFF3A1212, 0xFFE57373),
    BURNT_ORANGE(9, "Burnt Orange", true, 0xFF24140A, 0xFF3A2112, 0xFFFF8A65),
    ROYAL_PURPLE(10, "Royal Purple", true, 0xFF1A0B2E, 0xFF2A1447, 0xFF9C64FF),
    DEEP_TEAL(11, "Deep Teal", true, 0xFF071F20, 0xFF0F3335, 0xFF26A69A),
    BRUTAL_GRAY(12, "Brutal Gray", true, 0xFF1C1C1C, 0xFF2A2A2A, 0xFF9E9E9E),
    CHERRY_RED(13, "Cherry Red", true, 0xFF2A0A12, 0xFF3E1220, 0xFFFF5C7A),
    TROPICAL_BLUE(14, "Tropical Blue", true, 0xFF072033, 0xFF0F3550, 0xFF29B6F6),
    EMERALD_GREEN(15, "Emerald Green", true, 0xFF062019, 0xFF0E362B, 0xFF00C853),
    DEEP_AMBER(16, "Deep Amber", true, 0xFF241A05, 0xFF3A2A0A, 0xFFFFC107),
    NEON_PINK(17, "Neon Pink", true, 0xFF240A1E, 0xFF3A1230, 0xFFFF4081),
    CYBER_BLUE(18, "Cyber Blue", true, 0xFF06122A, 0xFF0C2147, 0xFF00E5FF),
    CUSTOM(19, "Custom", true, 0xFF101418, 0xFF1A2028, 0xFF4FD1C5),
    MINT_OLED(20, "Mint OLED", true, 0xFF000000, 0xFF071A14, 0xFF69F0AE);

    companion object {
        fun fromValue(value: Int): ThemeMode = entries.firstOrNull { it.value == value } ?: OLED_BLACK
    }
}
