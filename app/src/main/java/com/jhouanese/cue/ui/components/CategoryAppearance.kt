package com.jhouanese.cue.ui.components

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.core.graphics.toColorInt
import com.jhouanese.cue.R
import com.jhouanese.cue.data.local.Category

internal enum class CategoryIcon(
    val storedName: String,
    @DrawableRes val drawable: Int,
    @StringRes val label: Int,
) {
    LABEL("label", R.drawable.ic_category_label, R.string.category_icon_label),
    SCHOOL("school", R.drawable.ic_category_school, R.string.category_icon_school),
    GROUPS("groups", R.drawable.ic_category_groups, R.string.category_icon_groups),
    WORK("work", R.drawable.ic_category_work, R.string.category_icon_work),
    HOME("home", R.drawable.ic_category_home, R.string.category_icon_home),
    EVENT("event", R.drawable.ic_category_event, R.string.category_icon_event),
    ;

    companion object {
        fun fromName(name: String): CategoryIcon = entries.firstOrNull { it.storedName == name } ?: LABEL
    }
}

@Composable
internal fun categoryColor(hex: String): Color {
    return remember(hex) { runCatching { Color(hex.toColorInt()) }.getOrNull() }
        ?: MaterialTheme.colorScheme.primary
}

@Composable
internal fun CategoryGlyph(category: Category, modifier: Modifier = Modifier) {
    Icon(
        painter = painterResource(CategoryIcon.fromName(category.iconName).drawable),
        contentDescription = null,
        modifier = modifier,
        tint = categoryColor(category.colorHex),
    )
}
