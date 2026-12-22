package com.office212.liveglobe.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.office212.liveglobe.data.Groups
import com.office212.liveglobe.data.Station

/** "רשימה | קטגוריות": one choice for the country sheet and the list pages, remembered. */
@Composable
fun GroupSwitch(byCategory: Boolean, onChange: (Boolean) -> Unit) =
    Seg(listOf(tr("רשימה", "List"), tr("קטגוריות", "Categories")), if (byCategory) 1 else 0) { onChange(it == 1) }

/** Categories one under the other; a tap opens one in place. What plays from a category keeps to it with next and previous. */
fun LazyListScope.categorySections(sections: List<Groups.Section>, open: MutableList<String>, row: @Composable (Station, List<Station>) -> Unit) {
    for (sec in sections) {
        val on = sec.key in open
        item(key = "cat-" + sec.key) { CategoryHead(sec, on) { if (on) open.remove(sec.key) else open.add(sec.key) } }
        if (on) items(sec.items, key = { "in-" + sec.key + it.id }) { row(it, sec.items) }
    }
}

@Composable
private fun CategoryHead(sec: Groups.Section, open: Boolean, onClick: () -> Unit) {
    val he = LocalHebrew.current
    val name = Groups.name(sec.key, he)
    val state = if (open) tr("פתוח", "Expanded") else tr("סגור", "Collapsed")
    Row(Modifier.fillMaxWidth().semantics { stateDescription = state }.press(onClick, "$name, ${sec.items.size}", RoundedCornerShape(LG.Radius), 0.985f)
        .heightIn(min = 60.dp).padding(horizontal = LG.Gutter, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(name, style = T.NameBold.copy(color = if (open) LG.Accent else LG.Text), maxLines = 1, overflow = TextOverflow.Ellipsis)
            // a taste of what is inside, while it is closed
            if (!open) { val first = sec.items.take(4).map { nameOf(it) }; Text(first.joinToString(", "), style = T.Sub, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
        Spacer(Modifier.width(12.dp))
        Text(num(sec.items.size), style = T.Small)
        Spacer(Modifier.width(8.dp))
        Box(Modifier.graphicsLayer { rotationZ = if (open) 180f else 0f }) { Ico(Icon.Down, LG.Muted, 20.dp) }
    }
}
