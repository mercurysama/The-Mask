package com.mercurysama.themask

import java.time.Instant
import java.time.ZoneId
import java.time.LocalDate

/** Monotonic active time; wall time is used only to assign the daily buckets. */
class ReadingClock(initialLimitMs:Long?) {
    var limitMs:Long?=initialLimitMs;private set
    private var timerStart=0L
    val timerElapsed get()=(elapsed-timerStart).coerceAtLeast(0)
    /** Caller checkpoints first, preserving all reading time before toggling. */
    fun toggleTimer(durationMs:Long){
        require(durationMs>0)
        limitMs=if(limitMs==null)durationMs else null
        timerStart=elapsed
    }
    var elapsed=0L;private set
    private var since:Long?=null
    val expired get()=limitMs?.let{timerElapsed>=it}?:false
    fun resume(now:Long){if(since==null&&!expired)since=now}
    fun checkpoint(now:Long):Long {
        val start=since?:return 0
        val delta=(now-start).coerceAtLeast(0).coerceAtMost((limitMs?.minus(timerElapsed))?:Long.MAX_VALUE)
        elapsed+=delta;since=maxOf(now,start)
        return delta
    }
    fun pause(now:Long):Long=checkpoint(now).also{since=null}
}
data class DaySlice(val date:String,val elapsed:Long)
fun dailySlices(endWallMs:Long,elapsedMs:Long,zone:ZoneId):List<DaySlice>{
    if(elapsedMs<=0)return emptyList()
    val result=mutableListOf<DaySlice>()
    var cursor=endWallMs-elapsedMs
    while(cursor<endWallMs){
        val date=Instant.ofEpochMilli(cursor).atZone(zone).toLocalDate()
        val midnight=date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val next=minOf(endWallMs,midnight)
        result.add(DaySlice(date.toString(),next-cursor));cursor=next
    }
    return result
}

/** Rounded up so the visible counter does not show zero before the limit. */
fun remainingLabel(limitMs:Long?,elapsedMs:Long):String? {
    val limit=limitMs?:return null
    val rest=(limit-elapsedMs.coerceIn(0,limit)).coerceAtLeast(0)
    val seconds=rest/1000+if(rest%1000>0)1 else 0
    return String.format(java.util.Locale.ROOT,"%02d:%02d",seconds/60,seconds%60)
}

/** Integer scale, never zero height; at most four major grid intervals. */
data class CycleAxis(val step:Long,val ceiling:Long){
    fun fraction(value:Long):Float=(value.coerceIn(0,ceiling).toDouble()/ceiling).toFloat()
}
fun cycleAxis(values:List<Long>):CycleAxis{
    val peak=(values.maxOrNull()?:0L).coerceAtLeast(1L)
    val step=peak/4+if(peak%4L>0)1 else 0
    val intervals=peak/step+if(peak%step>0)1 else 0
    val ceiling=if(step>Long.MAX_VALUE/intervals)Long.MAX_VALUE else step*intervals
    return CycleAxis(step,ceiling)
}

// A reminder is issued only for a cycle that was actually recorded.
fun cycleReminderDuration(enabled:Boolean,accepted:Boolean):Long?=if(enabled&&accepted)60L else null
