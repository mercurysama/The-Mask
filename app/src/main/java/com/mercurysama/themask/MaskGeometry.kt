package com.mercurysama.themask

data class Box(val x: Int, val y: Int, val w: Int, val h: Int)
data class MaskLayout(val aperture: Box, val panels: List<Box>, val guides: List<Box>, val travel: Int)
object MaskGeometry {
    fun layout(area: Box, center: Float, widthRatio: Float, heightPx: Int, handlePx: Int,
               points: Int = 1, gapPx: Int = 0, extendAtBottom:Boolean = false): MaskLayout {
        val w=area.w.coerceAtLeast(1);val h=area.h.coerceAtLeast(1)
        val n=points.coerceIn(1,minOf(3,w))
        // Leave space below the clear band for the guide, including at the last line.
        val d=handlePx.coerceIn(1,minOf(w/n,(h-1).coerceAtLeast(1)))
        val gap=gapPx.coerceIn(0,(h-d-1).coerceAtLeast(0))
        val below=(d+gap).coerceAtMost((h-1).coerceAtLeast(0))
        val ah=heightPx.coerceIn(1,h-below);val aw=(w*widthRatio.coerceIn(0.6f,1f)).toInt().coerceIn(1,w)
        val x=(w-aw)/2;val travel=h-below-ah
        val y=kotlin.math.round(travel*center.coerceIn(0f,1f)).toInt().coerceIn(0,travel)
        val gy=(y+ah+gap).coerceIn(0,h-d)
        val fractions=when(n){1->listOf(0.5f);2->listOf(0.22f,0.78f);else->listOf(0.18f,0.5f,0.82f)}
        // In very narrow displays, use evenly spaced non-overlapping slots.
        val safeFractions=if(d*n>w*0.75f)List(n){(it+0.5f)/n}else fractions
        fun box(a:Int,b:Int,c:Int,e:Int)=Box(area.x+a,area.y+b,c,e)
        val guides=safeFractions.map{box((w*it-d/2f).toInt().coerceIn(0,w-d),gy,d,d)}
        // Only the aperture extends; drag limits and guide anchors remain unchanged.
        val visibleHeight=if(extendAtBottom&&travel>0&&center>=1f)h-y else ah
        return MaskLayout(box(x,y,aw,visibleHeight),listOf(box(0,0,w,y),box(0,y+visibleHeight,w,h-y-visibleHeight),
            box(0,y,x,visibleHeight),box(x+aw,y,w-x-aw,visibleHeight)),guides,travel)
    }
    fun drag(start:Float,delta:Float,travel:Int):Float =
        if(travel<=0)0f else (start+delta/travel).coerceIn(0f,1f)

    fun completedCycle(position:Float,travel:Int,movedDown:Boolean,released:Boolean):Boolean =
        released&&movedDown&&travel>0&&position>=1f

    fun finish(position:Float,travel:Int,movedDown:Boolean,released:Boolean):Float =
        if(completedCycle(position,travel,movedDown,released))0f else position.coerceIn(0f,1f)

    fun floatingAlpha(reading:Boolean):Float=if(reading)0.45f else 1f

    fun alpha(requested:Float, pass:Boolean, limit:Float):Float =
        if(pass) requested.coerceIn(0f,1f).coerceAtMost((limit-0.01f).coerceIn(0f,1f)) else requested.coerceIn(0f,1f)
}
