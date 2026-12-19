// SPDX-License-Identifier: GPL-3.0-only
// Geometry port of the combined web example, adapted from prism_ui 56c7cde.
// Inputs use dp and seconds. Keep exactly one instance per anchored popup.
package liquidglass

import kotlin.math.*

data class Pane(val x: Double, val y: Double, val w: Double, val h: Double, val r: Double) {
    fun distance(px: Double, py: Double): Double {
        val u = abs(px-x)-w/2+r
        val v = abs(py-y)-h/2+r
        return hypot(max(u,0.0), max(v,0.0)) + min(max(u,v),0.0) - r
    }
}

data class GlassFrame(
    val plate: Pane, val drop: Pane, val blend: Double,
    val dots: Double, val rows: Double, val contentScale: Double,
    val surface: Double, val originalSkin: Double
) {
    // The same function drives coverage, normals and rim light. Negative means inside.
    fun distance(x: Double, y: Double): Double {
        val a = plate.distance(x,y)
        val b = drop.distance(x,y)
        val overlap = max(0.0,blend-abs(a-b))
        return min(a,b) - if (blend <= 0.0) 0.0 else overlap*overlap/(4*blend)
    }
}

class DropMotion(private val a: Pane, private val m: Pane) {
    private val seed = .41*min(a.w,a.h)
    private val base = seed+max(0.0,a.w-a.h)
    init { require(a.w>0 && a.h>0 && m.w>base && m.h>0) }

    private fun mix(x:Double,y:Double,t:Double)=x+(y-x)*t
    private fun mix(x:Pane,y:Pane,t:Double)=Pane(mix(x.x,y.x,t),mix(x.y,y.y,t),
        mix(x.w,y.w,t),mix(x.h,y.h,t),mix(x.r,y.r,t))
    private fun smooth(lo:Double,hi:Double,value:Double):Double {
        val f=((value-lo)/(hi-lo)).coerceIn(0.0,1.0)
        return f*f*(3-2*f)
    }
    private fun spring(t:Double,k:Double,z:Double):Double {
        val w=sqrt(k)
        val d=w*sqrt(1-z*z)
        return 1-exp(-w*z*t)*(cos(d*t)+z*w/d*sin(d*t))
    }
    private fun pulse(t:Double,peak:Double,n:Double)=(t/peak).pow(n)*exp(n*(1-t/peak))
    private fun box(x:Double,y:Double,w:Double,h:Double,r:Double=Double.MAX_VALUE)=
        Pane(x,y,w,h,minOf(w/2,h/2,r).coerceAtLeast(0.0))

    private fun frame(p:Pane,b:Pane):GlassFrame {
        val u=((p.w-base)/(m.w-base)).coerceIn(0.0,1.0)
        val inset=.25*p.w*smooth(.22,.50,p.r/p.w)
        return GlassFrame(p,b,28*smooth(.005,.24,u),1-smooth(.12,.51,u),
            smooth(.27,.91,u),(p.w-inset*.78)/m.w,smooth(0.0,.073,u),1-smooth(.062,.125,u))
    }

    fun opening(seconds:Double, pressed:Pane=a):GlassFrame {
        val t=seconds.coerceIn(0.0,.45)
        val p=if(t>=.45) 1.0 else spring(t,400.0,.754)
        val s=mix(seed/m.w,1.0,p)
        val h=mix(m.w,m.h,p)
        val dy=m.y-a.y
        val dip=sign(dy)*(min(1.0,abs(dy)/30)*23+.124*abs(dy))*pulse(t,.098,3.3)
        val radius=24+.48*m.w*(1-spring(max(0.0,t-.07),324.0,.75))
        val tail=1-p.coerceIn(0.0,1.0)
        val plate=box(mix(a.x,m.x,p),mix(a.y,m.y,p)+dip,m.w*s+max(0.0,a.w-a.h)*tail,
            h*s+max(0.0,a.h-a.w)*tail,min(h/2,radius)*s)
        val pad=max(a.w,a.h)/8+36
        fun target(x:Double,y:Double,w:Double)=if(min(m.w,m.h)<=2*pad) y
            else mix(x,y,.25).coerceIn(y-w/2+pad,y+w/2-pad)
        val anchor=mix(pressed,a,smooth(0.0,.095,t))
        val drop=box(mix(a.x,target(a.x,m.x,m.w),p)+anchor.x-a.x,
            mix(a.y,target(a.y,m.y,m.h),p)+anchor.y-a.y,anchor.w*(1-.75*p),anchor.h*(1-.75*p))
        return frame(mix(plate,m,smooth(.31,.45,t)),drop)
    }

    // Capture "from" once when dismissal starts, including mid-open dismissal.
    fun closing(seconds:Double,from:GlassFrame):GlassFrame {
        if(seconds<=0.0)return from
        val t=min(.5,seconds)
        val f=from.plate
        val b=from.drop
        val ring=1-smooth(.4,.5,t)
        val p=1+(spring(t,165.0,.8)-1)*ring
        val dy=f.y-a.y
        val dip=min(.21*abs(dy),22.0)*pulse(t,.072,2.4)
        val lift=min(.25*abs(dy),19.0)*pulse(t,.176,4.9)
        val s=mix(1.0,seed/max(f.w,f.h),p)
        val plate=box(mix(f.x,a.x,p),mix(f.y,a.y,p)+sign(dy)*dip*ring,
            f.w*s+max(0.0,a.w-a.h)*p.coerceIn(0.0,1.0),
            mix(f.h,f.w,p)*s+max(0.0,a.h-a.w)*p.coerceIn(0.0,1.0),mix(f.r,f.w/2,p)*s)
        val drop=box(mix(b.x,a.x,p),mix(b.y,a.y,p)-sign(dy)*lift*ring,
            mix(b.w,a.w,p),mix(b.h,a.h,p))
        val join=smooth(0.0,.018,t)
        return frame(mix(f,plate,join),mix(b,drop,join))
    }
}
