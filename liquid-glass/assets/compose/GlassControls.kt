// SPDX-License-Identifier: GPL-3.0-only
// Switch travel and rubber band adapted from FlClash / prism_ui 56c7cde.
package liquidglass

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.interaction.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.*
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.*
import com.kyant.backdrop.isRenderEffectSupported
import kotlin.math.*

/** Use an accessible label even when the row also shows a visible title. */
@Composable
fun GlassSwitch(label:String, checked:Boolean, onCheckedChange:(Boolean)->Unit, backdrop:Backdrop,
                accent:Color, modifier:Modifier=Modifier, enabled:Boolean=true, motion:Boolean=true) {
    val interactions=remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val rtl=LocalLayoutDirection.current==LayoutDirection.Rtl
    val track=rememberLayerBackdrop()
    val scene=rememberCombinedBackdrop(backdrop,track)
    var drag by remember(checked,enabled,rtl){mutableStateOf<Float?>(null)}
    val change by rememberUpdatedState(onCheckedChange)
    val value=if(checked) 1f else 0f
    val position by animateFloatAsState(drag?:value,
        if(!motion || drag!=null) snap() else spring(.63f,540f))
    val lift by animateFloatAsState(if(motion && (pressed || drag!=null)) 1f else 0f,
        if(motion) spring(.84f,775f) else snap())
    val t=position.coerceIn(0f,1f)
    val stretch=if(motion) sin(PI.toFloat()*t) else 0f
    val w=24+16*lift+10*stretch
    val h=24+16*lift-2*stretch
    Box(modifier.size(64.dp,48.dp).semantics{contentDescription=label}
        .toggleable(checked,interactionSource=interactions,indication=null,enabled=enabled,
            role=Role.Switch,onValueChange=onCheckedChange)
        .pointerInput(checked,enabled,rtl) {
            if(enabled) detectHorizontalDragGestures(
                onDragStart={drag=value},onDragCancel={drag=null},
                onDragEnd={val end=drag;drag=null;if(end!=null && (end>=.5f)!=checked) change(end>=.5f)}
            ){_,dx->drag=((drag?:value)+(if(rtl) -dx else dx)/20.dp.toPx()).coerceIn(0f,1f)}
        },contentAlignment=Alignment.Center) {
        Box(Modifier.size(52.dp,32.dp).layerBackdrop(track)
            .background(lerp(Color(0x55787880),accent,t),RoundedCornerShape(50)))
        Box(Modifier.offset(x=((position-.5f)*20).dp).size(w.dp,h.dp)
            .drawBackdrop(backdrop=scene,shape={RoundedCornerShape(50)},effects={
                if(isRenderEffectSupported()){vibrancy();blur(1.dp.toPx());lens(8.dp.toPx(),9.dp.toPx())}
            },onDrawSurface={drawRect(Color.White.copy(alpha=1f-.78f*lift.coerceIn(0f,1f)))}))
    }
}

/** Prefer horizontalOnly for a card inside a vertical LazyColumn. Attach before clickable. */
fun Modifier.glassElastic(enabled:Boolean=true, horizontalOnly:Boolean=true, limit:Dp=56.dp):Modifier = composed {
    if(!enabled || limit.value<=0f) return@composed this
    var x by remember { mutableFloatStateOf(0f) }
    var y by remember { mutableFloatStateOf(0f) }
    var held by remember { mutableStateOf(false) }
    val spec:AnimationSpec<Float> = if(held) snap() else spring(.593f,311f)
    val dx by animateFloatAsState(x,spec)
    val dy by animateFloatAsState(y,spec)
    graphicsLayer { translationX=dx;translationY=dy }.pointerInput(horizontalOnly,limit) {
        val edge=limit.toPx()
        fun rubber(d:Float)=sign(d)*edge*(1-1/(1+.55f*abs(d)/edge))
        var rawX=0f;var rawY=0f
        fun reset(){held=false;x=0f;y=0f;rawX=0f;rawY=0f}
        try {
            if(horizontalOnly) detectHorizontalDragGestures(onDragEnd=::reset,onDragCancel=::reset){_,d->
                held=true;rawX+=d;x=rubber(rawX)
            }
            else detectDragGestures(onDragEnd=::reset,onDragCancel=::reset){_,d->
                held=true;rawX+=d.x;rawY+=d.y;x=rubber(rawX);y=rubber(rawY)
            }
        } finally {reset()}
    }
}
