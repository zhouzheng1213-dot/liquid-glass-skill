// SPDX-License-Identifier: Apache-2.0
// Three-item compact navigation for Kyant Backdrop 2.0.2. Supply your own icon set.
package liquidglass

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.isRenderEffectSupported

/** Place above a sibling with Modifier.layerBackdrop(backdrop). Use three short labels.
 * The icon slot receives index, filled state, tint and a sizing modifier. */
@Composable
fun CompactGlassNav(
    backdrop: Backdrop,
    labels: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    overImage: Boolean = false,
    reduceMotion: Boolean = false,
    icon: @Composable (Int, Boolean, Color, Modifier) -> Unit
) {
    require(labels.size == 3 && selected in labels.indices)
    var preview by remember { mutableStateOf<Int?>(null) }
    val commit by rememberUpdatedState(onSelect)
    val centers = remember { FloatArray(3) }
    val useGlass = isRenderEffectSupported()
    val surface = when {
        !useGlass && overImage -> Color(0xFF203042)
        !useGlass -> Color(0xFFF4F7FA)
        overImage -> Color(0x4D051A2A)
        else -> Color(0x4AECF4FA)
    }
    Row(
        modifier.width(218.dp).height(51.dp)
            .drawBackdrop(
                backdrop = backdrop,
                shape = { RoundedCornerShape(50) },
                effects = {
                    if (useGlass) {
                        vibrancy()
                        blur((if (overImage) 1.68f else 3.1f).dp.toPx())
                        lens(14.dp.toPx(), 14.dp.toPx(), chromaticAberration = true)
                    }
                },
                highlight = { Highlight(alpha = .85f) },
                onDrawSurface = { drawRect(surface) }
            )
            .selectableGroup()
            .pointerInput(Unit) {
                var frozen = centers.copyOf()
                detectHorizontalDragGestures(
                    onDragStart = { frozen = centers.copyOf() },
                    onDragCancel = { preview = null },
                    onDragEnd = { val next = preview; preview = null; if (next != null) commit(next) }
                ) { change, _ ->
                    preview = frozen.indices.minByOrNull { kotlin.math.abs(frozen[it] - change.position.x) }
                }
            },
        verticalAlignment = Alignment.CenterVertically
    ) {
        labels.forEachIndexed { index, label ->
            val active = index == (preview ?: selected)
            val t by animateFloatAsState(
                if (active) 1f else 0f,
                if (reduceMotion) snap() else spring(dampingRatio = .68635f, stiffness = 510f)
            )
            val p = t.coerceIn(0f, 1.08f)
            val color = when {
                active && overImage -> Color.White
                overImage -> Color(0xFFF0F7FF)
                active -> Color(0xFF005EE9)
                else -> Color(0xFF4F5D70)
            }
            Row(
                Modifier.weight(1f + .83f * p).fillMaxHeight()
                    .onPlaced { centers[index] = it.positionInParent().x + it.size.width / 2f }
                    .selectable(selected == index, interactionSource = null, indication = null,
                        role = Role.Tab, onClick = { onSelect(index) })
                    .semantics { contentDescription = label },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                icon(index, p >= .5f, color, Modifier.size((21f + 2f*p).dp))
                val width = (7.5f + 15.3f*label.length) * p
                Box(Modifier.width(width.dp).clipToBounds().clearAndSetSemantics {}) {
                    BasicText(label, Modifier.wrapContentWidth(Alignment.Start, unbounded = true)
                        .graphicsLayer { alpha = ((p-.48f)/.44f).coerceIn(0f, 1f) }
                        .padding(start = 7.5.dp),
                        style = TextStyle(color = color, fontSize = 15.sp, fontWeight = FontWeight.Medium),
                        maxLines = 1, softWrap = false)
                }
            }
        }
    }
}
