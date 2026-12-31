package com.pebblify.pinit.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * What another app shared into Pinit — a link or a picture's URL. The Create tab picks it up,
 * fills the link in, and clears it, so sharing the same thing twice works twice.
 */
object SharedIntoPinit {
    var pending by mutableStateOf<String?>(null)
}
