package com.pebblify.pinit.ui

/** The app's face: PebbleTube's OneGitSans, or whatever the phone uses. */
enum class FontChoice {
    ONEGIT,
    GOOGLE_SANS,
    CONDENSED,
    SERIF,
    SYSTEM,
    ;

    companion object {
        fun fromName(raw: String?): FontChoice = entries.firstOrNull { it.name == raw } ?: ONEGIT
    }
}

/** PebbleTube's two navigation styles: the standard slab, or the floating toolbar. */
enum class NavStyle {
    STANDARD,
    FLOATING,
    ;

    companion object {
        fun fromName(raw: String?): NavStyle = entries.firstOrNull { it.name == raw } ?: STANDARD
    }
}

/** Whether a tab draws its name. */
enum class NavLabels {
    ALWAYS,
    SELECTED,
    NEVER,
    ;

    fun shows(selected: Boolean): Boolean =
        when (this) {
            ALWAYS -> true
            SELECTED -> selected
            NEVER -> false
        }

    companion object {
        /** Only the chosen tab wears its name by default — the compact bar, like Mochy-Music's. */
        fun fromName(raw: String?): NavLabels = entries.firstOrNull { it.name == raw } ?: SELECTED
    }
}
