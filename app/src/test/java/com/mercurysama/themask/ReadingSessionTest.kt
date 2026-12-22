package com.mercurysama.themask

import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class ReadingSessionTest {
    @Test fun startsOnlyOnResumeAndExcludesPausedTime(){
        val c=ReadingClock(null)
        assertEquals(0L,c.checkpoint(50_000))
        c.resume(50_000);assertEquals(1_500L,c.checkpoint(51_500))
        assertEquals(500L,c.pause(52_000));assertEquals(0L,c.checkpoint(99_000))
        c.resume(100_000);c.resume(101_000)
        assertEquals(2_000L,c.pause(102_000));assertEquals(4_000L,c.elapsed)
        assertFalse(c.expired)
    }
    @Test fun timerCapsExactlyAndDoesNotRestart(){
        val c=ReadingClock(300_000)
        c.resume(1_000);assertEquals(200_000L,c.pause(201_000))
        c.resume(900_000);assertEquals(100_000L,c.checkpoint(1_100_000))
        assertTrue(c.expired);assertEquals(300_000L,c.elapsed)
        c.pause(1_200_000);c.resume(1_300_000)
        assertEquals(0L,c.checkpoint(2_000_000))
    }
    @Test fun midnightSplitsByLocalDate(){
        val end=Instant.parse("2026-12-22T06:00:02Z").toEpochMilli()
        assertEquals(listOf(DaySlice("2026-12-21",3000),DaySlice("2026-12-22",2000)),dailySlices(end,5000,ZoneId.of("America/Mexico_City")))
        assertTrue(dailySlices(end,0,ZoneId.of("America/Mexico_City")).isEmpty())
    }
    @Test fun cycleOnlyOnValidRelease(){
        assertTrue(MaskGeometry.completedCycle(1f,100,true,true))
        assertFalse(MaskGeometry.completedCycle(0.9f,100,true,true))
        assertFalse(MaskGeometry.completedCycle(1f,100,false,true))
        assertFalse(MaskGeometry.completedCycle(1f,100,true,false))
        assertFalse(MaskGeometry.completedCycle(1f,0,true,true))
    }
}
