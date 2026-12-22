package com.mercurysama.themask

import org.junit.Assert.*
import org.junit.Test
class MaskGeometryTest {
    @Test fun rectanglesLeaveExactHole(){
        for(area in listOf(Box(0,80,1080,2200),Box(50,0,2200,1000),Box(0,0,1,1)))
            for(c in listOf(-1f,0f,0.5f,1f,2f))for(w in listOf(0.6f,0.8f,1f))for(n in 1..3){
                val l=MaskGeometry.layout(area,c,w,104,40,n,4)
                val a=l.aperture
                assertEquals(area.w*area.h,a.w*a.h+l.panels.sumOf{it.w*it.h})
                val all=l.panels+listOf(a)
                for(b in all)assertTrue(b.x>=area.x && b.y>=area.y && b.x+b.w<=area.x+area.w && b.y+b.h<=area.y+area.h)
                for(i in all.indices)for(j in i+1 until all.size){
                    val p=all[i];val q=all[j]
                    assertTrue(minOf(p.x+p.w,q.x+q.w)<=maxOf(p.x,q.x)||minOf(p.y+p.h,q.y+q.h)<=maxOf(p.y,q.y))
                }
                assertEquals(n.coerceAtMost(area.w),l.guides.size)
                for(g in l.guides){
                    assertTrue(g.x>=area.x&&g.y>=area.y&&g.x+g.w<=area.x+area.w&&g.y+g.h<=area.y+area.h)
                    if(area.h>1)assertTrue(g.y>=a.y+a.h)
                }
                assertTrue(l.guides.zipWithNext().all{(p,q)->p.x+p.w<=q.x&&p.y==q.y})
            }
    }
    @Test fun guidesSeparateAndWrapOnlyAtEnd(){
        val a=Box(0,24,400,800)
        for(n in 1..3){
            val top=MaskGeometry.layout(a,0f,1f,80,40,n,4)
            val mid=MaskGeometry.layout(a,0.5f,1f,80,40,n,4)
            val bottom=MaskGeometry.layout(a,1f,1f,80,40,n,4)
            assertEquals(a.y,top.aperture.y)
            assertEquals(a.y+a.h,bottom.guides[0].y+bottom.guides[0].h)
            assertEquals(4,bottom.guides[0].y-(bottom.aperture.y+bottom.aperture.h))
            assertEquals(top.guides.map{it.x},mid.guides.map{it.x})
            assertEquals(mid.guides.map{it.x},bottom.guides.map{it.x})
            assertEquals(1f,MaskGeometry.drag(0.5f,mid.travel*0.5f,mid.travel),0.0001f)
            assertEquals(0f,MaskGeometry.finish(1f,mid.travel,true,true),0.0001f)
            assertEquals(1f,MaskGeometry.finish(1f,mid.travel,true,false),0.0001f)
            assertEquals(1f,MaskGeometry.finish(1f,mid.travel,false,true),0.0001f)
            assertEquals(0.6f,MaskGeometry.finish(0.6f,mid.travel,true,true),0.0001f)
            assertEquals(1f,MaskGeometry.finish(1f,0,true,true),0.0001f)
        }
    }
    @Test fun bottomExtensionPreservesGuidesAndTravel(){
        for(area in listOf(Box(0,24,400,800),Box(25,18,800,400)))
            for(n in 1..3)for(w in listOf(0.6f,1f)){
                val normal=MaskGeometry.layout(area,1f,w,80,40,n,4)
                val expanded=MaskGeometry.layout(area,1f,w,80,40,n,4,true)
                assertEquals(normal.guides,expanded.guides)
                assertEquals(normal.travel,expanded.travel)
                assertEquals(normal.aperture.y,expanded.aperture.y)
                assertEquals(normal.aperture.w,expanded.aperture.w)
                assertEquals(area.y+area.h,expanded.aperture.y+expanded.aperture.h)
                assertEquals(0,expanded.panels[1].h)
                assertEquals(area.w*area.h,expanded.aperture.w*expanded.aperture.h+expanded.panels.sumOf{it.w*it.h})
                val all=expanded.panels+expanded.aperture
                for(a in all.indices)for(b in a+1 until all.size){
                    val p=all[a];val q=all[b]
                    assertTrue(minOf(p.x+p.w,q.x+q.w)<=maxOf(p.x,q.x)||minOf(p.y+p.h,q.y+q.h)<=maxOf(p.y,q.y))
                }
                val reset=MaskGeometry.finish(1f,normal.travel,true,true)
                assertTrue(MaskGeometry.completedCycle(1f,normal.travel,true,true))
                assertEquals(0f,reset,0.0001f)
                val top=MaskGeometry.layout(area,reset,w,80,40,n,4)
                assertEquals(normal.aperture.h,top.aperture.h)
                assertEquals(area.y,top.aperture.y)
                assertEquals(MaskGeometry.layout(area,0.5f,w,80,40,n,4),
                    MaskGeometry.layout(area,0.5f,w,80,40,n,4,true))
            }
    }
    @Test fun floatingPauseOpacity(){
        assertEquals(1f,MaskGeometry.floatingAlpha(false),0.0001f)
        assertEquals(0.45f,MaskGeometry.floatingAlpha(true),0.0001f)
    }
    @Test fun touchOpacityRespectsPlatform(){
        assertEquals(1f,MaskGeometry.alpha(1f,false,0.8f),0.0001f)
        assertTrue(MaskGeometry.alpha(1f,true,0.8f)<0.8f)
        assertEquals(0.5f,MaskGeometry.alpha(0.5f,true,0.8f),0.0001f)
        assertEquals(0f,MaskGeometry.alpha(1f,true,0f),0.0001f)
    }
}
