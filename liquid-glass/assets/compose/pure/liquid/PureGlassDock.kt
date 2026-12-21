// PureMusic integration entry point · see references/pure.md.
package liquidglass.pure.liquid

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.isRenderEffectSupported
import com.kyant.shapes.Capsule

/** Use a decorative icon with null contentDescription. The text supplies the tab name. */
@Composable
fun PureGlassDock(
    backdrop: Backdrop,
    labels: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = Color(0xFFFA233B),
    dark: Boolean = false,
    motion: Boolean = true,
    elastic: Boolean = true,
    icon: @Composable (Int, Boolean, Color, Modifier) -> Unit
) {
    require(labels.size >= 2 && selected in labels.indices)
    val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    val frame = modifier.width((8f + labels.size * 76.67f * scale).dp).selectableGroup()
    val ink = if (dark) Color.White else Color(0xFF18181A)
    val useLens = motion && scale <= 1.35f && isRenderEffectSupported()
    val slots: @Composable RowScope.() -> Unit = {
        labels.forEachIndexed { i, label ->
            val active = selected == i
            val tint = if (active) accent else ink
            val choose = { if (!active) onSelect(i) }
            val item: @Composable ColumnScope.() -> Unit = {
                icon(i, active, tint, Modifier.size(23.dp))
                Text(label, color = tint, fontSize = 11.sp, lineHeight = 14.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (useLens) {
                LiquidBottomTab(choose, Modifier.semantics { this.selected = active }, item)
            } else {
                Column(Modifier.weight(1f).heightIn(min = 56.dp)
                    .selectable(active, role = Role.Tab, onClick = choose),
                    verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally, content = item)
            }
        }
    }
    if (useLens) {
        LiquidBottomTabs({ selected }, onSelect, backdrop, labels.size, frame,
            accent, lightTheme = !dark, elastic = elastic, content = slots)
    } else {
        val base = if (dark) Color(0xFF17171C) else Color.White
        val plate = if (isRenderEffectSupported()) Modifier.drawBackdrop(
            backdrop = backdrop, shape = { Capsule() },
            effects = { blur(5.5.dp.toPx()); lens(26.dp.toPx(), 26.dp.toPx()) },
            onDrawSurface = { drawRect(base.copy(if (dark) 0.54f else 0.22f)) }
        ) else Modifier.clip(Capsule()).background(base)
        Row(frame.then(plate).padding(4.dp), verticalAlignment = Alignment.CenterVertically, content = slots)
    }
}

