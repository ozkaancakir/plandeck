package com.ozkancakir.plandeck.ui.components

import android.text.format.DateUtils
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import java.util.Locale

/** Date and time in the language of the app. */
@Composable
fun formatDate(epochMillis: Long): String = DateUtils.formatDateTime(
    LocalContext.current,
    epochMillis,
    DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_YEAR or DateUtils.FORMAT_SHOW_TIME or
        DateUtils.FORMAT_ABBREV_MONTH
)

/** "Ada Lovelace" becomes "AL". The locale matters: the initial of "ilker" is "İ" in Turkish. */
fun initials(name: String, locale: Locale): String = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    .let { words -> if (words.size > 1) listOf(words.first(), words.last()) else words }
    // A code point can be longer than one Char, for example an emoji.
    .joinToString("") { word -> String(Character.toChars(word.codePointAt(0))) }
    .uppercase(locale)
