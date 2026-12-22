package com.mercurysama.themask

data class Box(val x: Int, val y: Int, val w: Int, val h: Int)
data class MaskLayout(val aperture: Box, val panels: List<Box>, val guide: Box)
object MaskGeometry {
    fun layout(area: Box, center: Float, widthRatio: Float, heightPx: Int, handlePx: Int, guideX: Float = 0.5f): MaskLayout {
        val w = area.w.coerceAtLeast(1); val h = area.h.coerceAtLeast(1)
        val ah = heightPx.coerceIn(1, h); val aw = (w * widthRatio.coerceIn(0.6f, 1f)).toInt().coerceIn(1,w)
        val x = (w-aw)/2; val y = (h * center.coerceIn(0f,1f) - ah/2f).toInt().coerceIn(0,h-ah)
        val d = handlePx.coerceIn(1, minOf(w,h))
        val gx = (w*guideX.coerceIn(0f,1f)-d/2f).toInt().coerceIn(0,w-d)
        val gy = (y+ah-d/2).coerceIn(0,h-d)
        fun box(a:Int,b:Int,c:Int,e:Int)=Box(area.x+a,area.y+b,c,e)
        return MaskLayout(box(x,y,aw,ah), listOf(box(0,0,w,y), box(0,y+ah,w,h-y-ah),
            box(0,y,x,ah),box(x+aw,y,w-x-aw,ah)),box(gx,gy,d,d))
    }
    fun alpha(requested:Float, pass:Boolean, limit:Float):Float =
        if(pass) requested.coerceIn(0f,1f).coerceAtMost((limit-0.01f).coerceIn(0f,1f)) else requested.coerceIn(0f,1f)
}
