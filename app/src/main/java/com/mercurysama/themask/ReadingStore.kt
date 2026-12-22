package com.mercurysama.themask

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class ReadingTotal(val label:String,val elapsed:Long,val cycles:Long)
class ReadingStore(context:Context):SQLiteOpenHelper(context,"reading.db",null,1){
    override fun onCreate(db:SQLiteDatabase){
        db.execSQL("CREATE TABLE sessions (id TEXT PRIMARY KEY, started INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE progress (session TEXT NOT NULL, day TEXT NOT NULL, ms INTEGER NOT NULL DEFAULT 0, cycles INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(session, day))")
    }
    override fun onUpgrade(db:SQLiteDatabase,oldVersion:Int,newVersion:Int){}
    fun start(id:String,wall:Long){writableDatabase.execSQL("INSERT INTO sessions(id,started) VALUES(?,?)",arrayOf(id,wall))}
    fun record(id:String,wall:Long,delta:Long,cycle:Boolean){
        val zone=ZoneId.systemDefault()
        val day=Instant.ofEpochMilli(wall).atZone(zone).toLocalDate().toString()
        val slices=dailySlices(wall,delta,zone)
        if(slices.isEmpty()&&!cycle)return
        val db=writableDatabase;db.beginTransaction()
        try{
            fun add(date:String,ms:Long,cycles:Int){
                db.execSQL("INSERT OR IGNORE INTO progress(session,day,ms,cycles) VALUES(?,?,0,0)",arrayOf(id,date))
                db.execSQL("UPDATE progress SET ms=ms+?,cycles=cycles+? WHERE session=? AND day=?",arrayOf(ms,cycles,id,date))
            }
            for(s in slices)add(s.date,s.elapsed,0)
            if(cycle)add(day,0,1)
            db.setTransactionSuccessful()
        }finally{db.endTransaction()}
    }
    fun days(count:Int=7):List<ReadingTotal>{
        val today=LocalDate.now()
        return (count-1 downTo 0).map{i->
            val day=today.minusDays(i.toLong()).toString()
            readableDatabase.rawQuery("SELECT COALESCE(SUM(ms),0),COALESCE(SUM(cycles),0) FROM progress WHERE day=?",arrayOf(day)).use{it.moveToFirst();ReadingTotal(day,it.getLong(0),it.getLong(1))}
        }
    }
    fun sessions(limit:Int=20):List<ReadingTotal>{
        return readableDatabase.rawQuery("SELECT s.started,SUM(p.ms),SUM(p.cycles) FROM sessions s JOIN progress p ON p.session=s.id GROUP BY s.id ORDER BY s.started DESC LIMIT ?",arrayOf(limit.toString())).use{c->
            buildList {while(c.moveToNext())add(ReadingTotal(Instant.ofEpochMilli(c.getLong(0)).atZone(ZoneId.systemDefault()).toLocalDateTime().toString().replace('T',' ').take(16),c.getLong(1),c.getLong(2)))}
        }
    }
}
fun readingDuration(ms:Long):String {
    val secs=(ms/1000).coerceAtLeast(0)
    return "%02d:%02d:%02d".format(secs/3600,(secs/60)%60,secs%60)
}
