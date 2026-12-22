package com.mercurysama.themask

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.view.View

/** A chronological line plot: dates horizontally, cycle counts vertically. */
class DailyCyclesChart(context:Context,private val days:List<ReadingTotal>):View(context){
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private val scale=cycleAxis(days.map{it.cycles})
    private fun dp(v:Float)=v*resources.displayMetrics.density
    init{
        contentDescription="Gráfica de ciclos por día. "+days.joinToString("; "){it.label+": "+it.cycles+" ciclos"}
        importantForAccessibility=IMPORTANT_FOR_ACCESSIBILITY_YES
    }
    override fun onDraw(c:Canvas){
        super.onDraw(c)
        if(days.isEmpty())return
        p.textSize=dp(11f);p.strokeWidth=dp(1f);p.style=Paint.Style.FILL
        val left=maxOf(dp(34f),p.measureText(scale.ceiling.toString())+dp(12f))
        val right=width-dp(17f);val top=dp(22f);val bottom=height-dp(42f)
        if(right<=left||bottom<=top)return
        fun y(value:Long)=bottom-(bottom-top)*scale.fraction(value)
        fun x(index:Int)=left+(right-left)*index/(days.size-1).coerceAtLeast(1)
        p.color=Color.LTGRAY;c.drawText("Ciclos",dp(3f),dp(12f),p)
        var v=0L
        while(true){
            val yy=y(v)
            p.color=0xff444449.toInt();c.drawLine(left,yy,right,yy,p)
            p.color=Color.LTGRAY;p.textAlign=Paint.Align.RIGHT
            c.drawText(v.toString(),left-dp(5f),yy+dp(4f),p)
            if(v>=scale.ceiling)break
            v=if(scale.ceiling-v<scale.step)scale.ceiling else v+scale.step
        }
        p.color=Color.LTGRAY;p.strokeWidth=dp(1.3f);c.drawLine(left,top,left,bottom,p);c.drawLine(left,bottom,right,bottom,p)
        p.textAlign=Paint.Align.CENTER
        val labelSpace=(right-left)/(days.size-1).coerceAtLeast(1)
        val every=if(labelSpace<dp(30f))2 else 1
        days.forEachIndexed{index,d->
            if(index%every==0||index==days.lastIndex)c.drawText(d.label.takeLast(5),x(index),bottom+dp(15f),p)
        }
        c.drawText("Día",(left+right)/2,bottom+dp(33f),p)
        val line=Path()
        days.forEachIndexed{index,d->if(index==0)line.moveTo(x(index),y(d.cycles)) else line.lineTo(x(index),y(d.cycles))}
        p.style=Paint.Style.STROKE;p.strokeWidth=dp(2.5f);p.color=0xffef5350.toInt()
        c.drawPath(line,p);p.style=Paint.Style.FILL
        days.forEachIndexed{index,d->
            c.drawCircle(x(index),y(d.cycles),dp(3.5f),p)
        }
        p.textAlign=Paint.Align.LEFT
    }
}
