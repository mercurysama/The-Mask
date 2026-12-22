package com.mercurysama.themask

import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class ReadingSessionTest {
    @Test fun cycleReminderIsOptionalAndOnlyForRecordedCycles(){
        assertEquals(60L,cycleReminderDuration(true,true))
        assertNull(cycleReminderDuration(false,true))
        assertNull(cycleReminderDuration(true,false))
        assertNull(cycleReminderDuration(false,false))
    }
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
    @Test fun timerLabelUsesRemainingActiveTime(){
        assertNull(remainingLabel(null,0))
        assertEquals("60:00",remainingLabel(3_600_000,0))
        assertEquals("15:00",remainingLabel(900_000,1))
        assertEquals("14:59",remainingLabel(900_000,1000))
        assertEquals("00:01",remainingLabel(300_000,299_999))
        assertEquals("00:00",remainingLabel(300_000,300_100))
        val c=ReadingClock(900_000);c.resume(5_000);c.pause(65_000)
        c.checkpoint(200_000)
        assertEquals("14:00",remainingLabel(c.limitMs,c.elapsed))
    }
    @Test fun togglingTimerKeepsReadingTotalsAndRestartsFullDuration(){
        val c=ReadingClock(300_000);c.resume(0)
        assertEquals(120_000L,c.checkpoint(120_000))
        c.toggleTimer(300_000)
        assertNull(c.limitMs)
        assertEquals(600_000L,c.checkpoint(720_000))
        assertEquals(720_000L,c.elapsed);assertFalse(c.expired)
        c.toggleTimer(300_000)
        assertEquals("05:00",remainingLabel(c.limitMs,c.timerElapsed))
        c.pause(780_000);c.resume(900_000)
        assertEquals("04:00",remainingLabel(c.limitMs,c.timerElapsed))
        assertEquals(240_000L,c.checkpoint(1_200_000))
        assertTrue(c.expired);assertEquals(1_020_000L,c.elapsed)
    }
    @Test fun enablesTimerInUntimedReadingWithoutResettingSession(){
        val c=ReadingClock(null);c.resume(0);c.checkpoint(900_000)
        c.toggleTimer(300_000)
        assertEquals(900_000L,c.elapsed)
        assertEquals(0L,c.timerElapsed)
        assertEquals("05:00",remainingLabel(c.limitMs,c.timerElapsed))
    }
    @Test fun dailyLineScaleHandlesZeroAndVariableCounts(){
        assertEquals(CycleAxis(1,1),cycleAxis(List(7){0L}))
        val a=cycleAxis(listOf(0L,2L,9L,0L,30L,11L,2L))
        assertEquals(CycleAxis(8,32),a)
        assertEquals(0f,a.fraction(0),0.0001f)
        assertEquals(0.9375f,a.fraction(30),0.0001f)
        assertEquals(1f,a.fraction(32),0.0001f)
        assertTrue(cycleAxis(listOf(Long.MAX_VALUE)).ceiling>0)
    }
    @Test fun cycleOnlyOnValidRelease(){
        assertTrue(MaskGeometry.completedCycle(1f,100,true,true))
        assertFalse(MaskGeometry.completedCycle(0.9f,100,true,true))
        assertFalse(MaskGeometry.completedCycle(1f,100,false,true))
        assertFalse(MaskGeometry.completedCycle(1f,100,true,false))
        assertFalse(MaskGeometry.completedCycle(1f,0,true,true))
    }
}
