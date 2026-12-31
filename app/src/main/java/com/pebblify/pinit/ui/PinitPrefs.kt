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

    /** The travelling pill that follows a finger and stretches as it goes (Mochy-Music's bar). */
    MOTION,

    /** The same travelling pill, on a small bar floating above the page. */
    MOTION_FLOATING,

    /** Pebblify's own bar: a tab-wide indicator that stretches along its travel. */
    PEBBLIFY,
    ;

    companion object {
        fun fromName(raw: String?): NavStyle = entries.firstOrNull { it.name == raw } ?: MOTION
    }
}

/** How a pin is drawn in the feed: the usual card, or the creative sticky-note card. */
enum class PinViewStyle {
    NORMAL,
    CREATIVE,
    ;

    companion object {
        fun fromName(raw: String?): PinViewStyle = entries.firstOrNull { it.name == raw } ?: NORMAL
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
        /** Icons only by default — the compact bar, like Mochy-Music's; names are a setting. */
        fun fromName(raw: String?): NavLabels = entries.firstOrNull { it.name == raw } ?: NEVER
    }
}
