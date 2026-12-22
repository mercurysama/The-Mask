package com.mercurysama.themask

import org.junit.Assert.*
import org.junit.Test
class MaskGeometryTest {
    @Test fun rectanglesLeaveExactHole(){
        for(area in listOf(Box(0,80,1080,2200),Box(50,0,2200,1000),Box(0,0,1,1)))
            for(c in listOf(-1f,0f,0.5f,1f,2f))for(w in listOf(0.6f,0.8f,1f)){
                val l=MaskGeometry.layout(area,c,w,104,40)
                val a=l.aperture
                assertEquals(area.w*area.h,a.w*a.h+l.panels.sumOf{it.w*it.h})
                val all=l.panels+listOf(a)
                for(b in all){
                    assertTrue(b.x>=area.x && b.y>=area.y && b.x+b.w<=area.x+area.w && b.y+b.h<=area.y+area.h)
                }
                for(i in all.indices)for(j in i+1 until all.size){
                    val p=all[i];val q=all[j]
                    assertTrue(minOf(p.x+p.w,q.x+q.w)<=maxOf(p.x,q.x)||minOf(p.y+p.h,q.y+q.h)<=maxOf(p.y,q.y))
                }
                assertTrue(l.guide.x>=area.x&&l.guide.y>=area.y&&l.guide.x+l.guide.w<=area.x+area.w&&l.guide.y+l.guide.h<=area.y+area.h)
            }
    }
    @Test fun touchOpacityRespectsPlatform(){
        assertEquals(1f,MaskGeometry.alpha(1f,false,0.8f),0.0001f)
        assertTrue(MaskGeometry.alpha(1f,true,0.8f)<0.8f)
        assertEquals(0.5f,MaskGeometry.alpha(0.5f,true,0.8f),0.0001f)
        assertEquals(0f,MaskGeometry.alpha(1f,true,0f),0.0001f)
    }
}
