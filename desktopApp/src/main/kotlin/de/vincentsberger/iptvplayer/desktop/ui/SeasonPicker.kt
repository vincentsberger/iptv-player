package de.vincentsberger.iptvplayer.desktop.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import de.vincentsberger.iptvplayer.shared.data.Season
import de.vincentsberger.iptvplayer.shared.seasonLabel

/** Staffelwahl: ein Knopf „Staffel N ▾“ mit aufklappender Liste; bei nur einer Staffel ein schlichtes Label. */
@Composable
internal fun SeasonPicker(seasons: List<Season>, index: Int, onSelect: (Int) -> Unit) {
    val current = seasons[index]
    if (seasons.size == 1) {
        Text(seasonLabel(current, withCount = false), color = TextColor, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        return
    }
    var expanded by remember { mutableStateOf(false) }
    Box {
        FilterChip(
            selected = false,
            modifier = Modifier.handCursor(),
            onClick = { expanded = true },
            label = { Text(seasonLabel(current, withCount = false)) },
            trailingIcon = { Icon(Icons.Rounded.ArrowDropDown, null, tint = TextColor) },
            shape = Corner,
            colors = FilterChipDefaults.filterChipColors(labelColor = TextColor),
            border = FilterChipDefaults.filterChipBorder(true, false, borderColor = Line),
        )
        DropdownMenu(expanded, { expanded = false }) {
            seasons.forEachIndexed { i, s ->
                DropdownMenuItem(
                    text = { Text(seasonLabel(s, withCount = true)) },
                    onClick = { expanded = false; onSelect(i) },
                    modifier = Modifier.handCursor(),
                    leadingIcon = { Icon(Icons.Rounded.Check, null, tint = if (i == index) Signal else Color.Transparent) },
                )
            }
        }
    }
}
