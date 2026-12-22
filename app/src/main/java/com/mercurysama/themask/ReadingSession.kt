package com.mercurysama.themask

import java.time.Instant
import java.time.ZoneId
import java.time.LocalDate

/** Monotonic active time; wall time is used only to assign the daily buckets. */
class ReadingClock(val limitMs:Long?) {
    var elapsed=0L;private set
    private var since:Long?=null
    val expired get()=limitMs!=null&&elapsed>=limitMs
    fun resume(now:Long){if(since==null&&!expired)since=now}
    fun checkpoint(now:Long):Long {
        val start=since?:return 0
        val delta=(now-start).coerceAtLeast(0).coerceAtMost((limitMs?.minus(elapsed))?:Long.MAX_VALUE)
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
