package com.harelco.kesher.ui.components

import androidx.annotation.DrawableRes
import com.harelco.kesher.R

/**
 * The icon set offered for labels. Keys are stored in preferences, so a label keeps its
 * icon across restarts and after a backup restore.
 */
object LabelIcons {

    val options: List<String> = listOf(
        "work", "briefcase", "person", "group", "home", "favorite", "school", "sport",
    )

    @DrawableRes
    fun drawableFor(key: String?): Int? = when (key) {
        "work" -> R.drawable.ic_label_work
        "briefcase" -> R.drawable.ic_label_briefcase
        "person" -> R.drawable.ic_label_person
        "group" -> R.drawable.ic_label_group
        "home" -> R.drawable.ic_label_home
        "favorite" -> R.drawable.ic_label_favorite
        "school" -> R.drawable.ic_label_school
        "sport" -> R.drawable.ic_label_sport
        else -> null
    }
}
