// SPDX-License-Identifier: Apache-2.0
// Android / Compose. Pair with GlassMotion.kt and Backdrop 2.0.2.
package liquidglass

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.*
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.isRenderEffectSupported
import kotlin.math.sqrt

/** Keep this call composed across both directions. Hidden content can unmount at onLanded(false). */
@Composable
fun rememberGlassFlight(expanded: Boolean, motion: Boolean = true, photo: Boolean = false,
                        onLanded: (Boolean) -> Unit = {}): State<Float> {
    val latest by rememberUpdatedState(onLanded)
    val progress = remember { Animatable(0f) }
    LaunchedEffect(expanded,motion,photo) {
        val target = if(expanded) 1f else 0f
        val k = if(photo) 206f else 185f
        val c = if(photo) 25f else 21.7f
        if (!motion) progress.snapTo(target)
        else progress.animateTo(target, spring(c/(2*sqrt(k)),k,.0001f))
        latest(expanded)
    }
    return progress.asState()
}

/** Draw the original decoded bitmap in a viewport-sized overlay. Both rectangles are in local px. */
@Composable
fun GlassPhoto(image: ImageBitmap, source: GlassBox, progress: Float, modifier: Modifier = Modifier,
               focusX: Float=.5f, focusY: Float=.5f, fit: Boolean=false) {
    Canvas(modifier.fillMaxSize()) {
        if (size.isEmpty()) return@Canvas
        val frame=photoFrame(source,GlassBox(0f,0f,size.width,size.height),image.width,image.height,
            progress,focusX,focusY,fit)
        val a=frame.clip
        val b=frame.pixels
        val path=Path().apply { addRoundRect(RoundRect(a.left,a.top,a.left+a.width,a.top+a.height,
            CornerRadius(a.radius,a.radius))) }
        clipPath(path) {
            if(fit) drawRect(Color.Black)
            translate(b.left,b.top) {
                scale(b.width/image.width,b.height/image.height,Offset.Zero) { drawImage(image) }
            }
        }
    }
}

/** Host content is measured at final size on every frame. The moving clip never adds a layout child.
 * Position this in a viewport Box, above the backdrop. Rectangles use local physical px.
 * Put the moving trigger glyph in a separate sibling layer. */
@Composable
fun GlassPanelFlight(backdrop: Backdrop, button: GlassBox, target: GlassBox, progress: Float,
                     modifier: Modifier=Modifier, dark: Boolean=false, content: @Composable ()->Unit) {
    val density=androidx.compose.ui.platform.LocalDensity.current
    val a=toolBounds(button,target,progress.coerceIn(0f,1.025f),density.density)
    val supported=isRenderEffectSupported()
    val tint=if(dark) Color(0xFF15191E) else Color.White
    with(density){
        Box(modifier.absoluteOffset(a.left.toDp(),a.top.toDp())
            .size(a.width.toDp(),a.height.toDp())
            .drawBackdrop(backdrop=backdrop, shape={RoundedCornerShape(a.radius.toDp())},
                effects={ if(supported){ vibrancy(); blur(14.dp.toPx()); lens(10.dp.toPx(),8.dp.toPx()) } },
                onDrawSurface={drawRect(tint.copy(alpha=if(supported) .82f else 1f))})
            .graphicsLayer { clip=true;shape=RoundedCornerShape(a.radius.toDp()) }
        ) {
            Box(Modifier.wrapContentSize(Alignment.TopStart,unbounded=true)
                .requiredSize(target.width.toDp(),target.height.toDp())
                .graphicsLayer {
                    transformOrigin=TransformOrigin(0f,0f)
                    val ratio=(a.width/target.width).coerceAtLeast(.62f)
                    scaleX=ratio;scaleY=ratio
                    val z=((progress-.41f)/.46f).coerceIn(0f,1f)
                    alpha=z*z*(3-2*z)
                }) { content() }
        }
    }
}

/** Option B. Three equal hit areas, independently deforming glass, one selection commit. */
@Composable
fun SlidingGlassNav(backdrop: Backdrop,labels: List<String>,selected: Int,onSelect:(Int)->Unit,
                    modifier: Modifier=Modifier,accent: Color=Color(0xFF1268E9),
                    dark: Boolean=false,overImage: Boolean=false,motion:Boolean=true,
                    elastic:Boolean=true,icon:@Composable (Int,Boolean,Color,Modifier)->Unit) {
    require(labels.size==3 && selected in labels.indices)
    val width=238f
    val rtl=LocalLayoutDirection.current==LayoutDirection.Rtl
    fun physical(i:Int)=if(rtl) 2-i else i
    val center=width*(physical(selected)+.5f)/3
    val engine=remember(rtl){DockLens(center)}
    var lensBox by remember(engine){mutableStateOf(engine.step(center,false,0f,motion=false))}
    var finger by remember(rtl){mutableStateOf<Float?>(null)}
    val commit by rememberUpdatedState(onSelect)
    val target=finger?:center
    val held=finger!=null
    val currentTarget by rememberUpdatedState(target)
    val pressed by rememberUpdatedState(held)
    val supported=isRenderEffectSupported()
    val bright=dark||overImage
    val plate=if(bright) Color(0xFF142434) else Color(0xFFF4F8FC)
    val selectedColor=if(bright) lerp(accent,Color.White,.72f) else accent
    val preview=physical((target*3/width).toInt().coerceIn(0,2))
    LaunchedEffect(engine,motion,elastic,held,selected) {
        if(!motion) return@LaunchedEffect
        var last=withFrameNanos { it }
        do {
            val now=withFrameNanos { it }
            lensBox=engine.step(currentTarget,pressed,(now-last)/1e9f,width,true,elastic)
            last=now
        } while(pressed || !engine.settled)
    }
    val a=if(motion) lensBox else engine.step(target,held,0f,width,false)
    Box(modifier.width(width.dp).height(56.dp).selectableGroup()
        .pointerInput(rtl) {
            fun position(x:Float)=(x/size.width*width).coerceIn(0f,width)
            detectHorizontalDragGestures(
                onDragStart={finger=position(it.x)},onDragCancel={finger=null},
                onDragEnd={
                    val end=finger
                    finger=null
                    if(end!=null) commit(physical((end*3/width).toInt().coerceIn(0,2)))
                }
            ){change,_->finger=position(change.position.x)}
        }) {
        Box(Modifier.matchParentSize().drawBackdrop(backdrop=backdrop,
            shape={RoundedCornerShape(50)},effects={
                if(supported){vibrancy();blur(2.dp.toPx());lens(14.dp.toPx(),14.dp.toPx(),chromaticAberration=true)}
            },onDrawSurface={drawRect(plate.copy(alpha=if(supported) .38f else 1f))}))
        Box(Modifier.absoluteOffset(a.left.dp,a.top.dp).size(a.width.dp,a.height.dp)
            .drawBackdrop(backdrop=backdrop,shape={RoundedCornerShape(50)},effects={
                if(supported){vibrancy();lens(11.dp.toPx(),11.dp.toPx(),chromaticAberration=true)}
            },highlight={Highlight(alpha=.62f)},onDrawSurface={
                drawRect(if(bright) Color.White.copy(alpha=.17f) else accent.copy(alpha=.105f))
            }))
        Row(Modifier.matchParentSize()) {
            labels.forEachIndexed { i,label ->
                val active=i==preview
                val tint=if(active)selectedColor else if(bright)Color.White else Color(0xFF425169)
                Box(Modifier.weight(1f).fillMaxHeight().selectable(selected==i,interactionSource=null,
                    indication=null,role=Role.Tab,onClick={commit(i)}).semantics{contentDescription=label},
                    contentAlignment=Alignment.Center) {
                    icon(i,active,tint,Modifier.size(if(active)23.dp else 21.dp))
                }
            }
        }
    }
}
