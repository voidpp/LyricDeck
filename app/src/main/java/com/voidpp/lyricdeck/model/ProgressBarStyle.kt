package com.voidpp.lyricdeck.model

enum class ProgressBarStyle(val displayName: String) {
    CLASSIC("Classic"),
    MODERN("Modern");

    companion object {
        val DEFAULT = MODERN

        fun fromName(value: String?): ProgressBarStyle =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: DEFAULT
    }
}
