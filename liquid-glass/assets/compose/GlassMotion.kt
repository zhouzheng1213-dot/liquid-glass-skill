// SPDX-License-Identifier: Apache-2.0
// Geometry for a single surface in root coordinates. Keep one unit throughout a transition.
package liquidglass

import kotlin.math.*

data class GlassBox(val left: Float, val top: Float, val width: Float, val height: Float, val radius: Float = 0f) {
    init { require(width > 0 && height > 0 && radius >= 0) }
    val cx get() = left + width/2
    val cy get() = top + height/2
}

private fun blend(a: Float, b: Float, t: Float) = a+(b-a)*t
private fun ramp(x: Float): Float = x.coerceIn(0f,1f).let { it*it*(3-2*it) }

/** Match both endpoints exactly, suppressing residual subpixel movement at rest. */
fun toolBounds(button: GlassBox, panel: GlassBox, progress: Float, density: Float = 1f): GlassBox {
    if (progress <= 0) return button
    if (abs(1-progress) <= .0035f) return panel
    val t = 1+(progress-1)*ramp((abs(1-progress)-.0035f)/.0195f)
    val u = t+.32f*t*(1-t)
    val v = t*t*(1.55f-.55f*t)
    val bend = t*(1-t)
    val w = blend(button.width,panel.width,u)
    val h = blend(button.height,panel.height,v)
    val x = blend(button.cx,panel.cx,u)-18*density*bend
    val y = blend(button.cy,panel.cy,v)+54*density*bend
    val r = blend(button.radius,panel.radius,ramp((t-.46f)/.54f))+15*density*sin(PI.toFloat()*t)
    return GlassBox(x-w/2,y-h/2,w,h,r.coerceIn(0f,min(w,h)/2))
}

data class PhotoFrame(val clip: GlassBox, val pixels: GlassBox)

/** One bitmap. Interpolate its true sampling rectangle and the rounded aperture separately. */
fun photoFrame(source: GlassBox, screen: GlassBox, bitmapW: Int, bitmapH: Int,
               progress: Float, focusX: Float=.5f, focusY: Float=.5f, fit: Boolean=false): PhotoFrame {
    require(bitmapW>0 && bitmapH>0)
    val t = progress.coerceIn(0f,1f)
    fun image(box: GlassBox, contain: Boolean): GlassBox {
        val x = box.width/bitmapW
        val y = box.height/bitmapH
        val k = if (contain) min(x,y) else max(x,y)
        val w = bitmapW*k
        val h = bitmapH*k
        return GlassBox(box.left+(box.width-w)*(if(contain) .5f else focusX.coerceIn(0f,1f)),
            box.top+(box.height-h)*(if(contain) .5f else focusY.coerceIn(0f,1f)), w,h)
    }
    fun between(a: GlassBox, b: GlassBox) = when(t) {
        0f -> a
        1f -> b
        else -> GlassBox(blend(a.left,b.left,t),blend(a.top,b.top,t),
            blend(a.width,b.width,t),blend(a.height,b.height,t),blend(a.radius,b.radius,t))
    }
    return PhotoFrame(between(source,screen),between(image(source,false),image(screen,fit)))
}

/** Unit-mass, retargetable spring. dt is elapsed seconds from a monotonic frame clock. */
class GlassSpring(start: Float) {
    var x = start
        private set
    var velocity = 0f
        private set
    fun snap(target: Float) { x=target; velocity=0f }
    fun advance(target: Float, seconds: Float, stiffness: Float, damping: Float, epsilon: Float=.0001f): Float {
        var dt = seconds.coerceIn(0f,.064f)
        while (dt>0) {
            val h = min(.003f,dt)
            velocity += (stiffness*(target-x)-damping*velocity)*h
            x += velocity*h
            dt -= h
        }
        if (abs(target-x)<epsilon && abs(velocity)<epsilon*18) snap(target)
        return x
    }
}

/** Use dp for the lens. Its forward edge follows the gesture, its tail stores inertia. */
class DockLens(start: Float) {
    private val lead = GlassSpring(start)
    private val tail = GlassSpring(start)
    private val lift = GlassSpring(0f)
    var settled = true
        private set
    fun step(target: Float, down: Boolean, seconds: Float, width: Float=238f,
             motion: Boolean=true, elastic: Boolean=true): GlassBox {
        require(width >= 80)
        val x = target.coerceIn(33f,width-33f)
        val aim = if(down && elastic && motion) 1f else 0f
        if (!motion) { lead.snap(x); tail.snap(x); lift.snap(0f) }
        var dt=seconds.coerceIn(0f,.064f)
        while(dt>0) {
            val h=min(.003f,dt)
            lead.advance(x,h,if(down) 4100f else 600f,if(down) 108f else 37f,.01f)
            tail.advance(lead.x,h,490f,28f,.01f)
            lift.advance(aim,h,600f,31f)
            dt-=h
        }
        settled=lead.x==x && tail.x==x && lift.x==aim && lead.velocity==0f && tail.velocity==0f && lift.velocity==0f
        val pull=if(elastic && motion) 30*tanh((lead.x-tail.x)/29) else 0f
        val reach=35+3*lift.x
        val center=lead.x.coerceIn(28f,width-28f)
        val l=max(3f,center-reach-max(0f,pull))
        val r=min(width-3,center+reach-min(0f,pull))
        val h=((44+5*lift.x)*(2*reach/(r-l)).pow(.88f)).coerceIn(34f,52f)
        return GlassBox(l,28-h/2,r-l,h,h/2)
    }
}
