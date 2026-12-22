package com.mercurysama.themask
import android.content.Context
import android.graphics.Color
class Prefs(context: Context) {
    private val p=context.getSharedPreferences("mask",Context.MODE_PRIVATE)
    var points:Int
        get()=p.getInt("points",1).coerceIn(1,3)
        set(v){p.edit().putInt("points",v.coerceIn(1,3)).apply()}
    var center:Float
        get()=p.getFloat("center",0.48f).coerceIn(0f,1f)
        set(v){p.edit().putFloat("center",v.coerceIn(0f,1f)).apply()}
    var width:Int
        get()=p.getInt("width",100).coerceIn(60,100)
        set(v){p.edit().putInt("width",v).apply()}
    var height:Int
        get()=p.getInt("height",76).coerceIn(32,240)
        set(v){p.edit().putInt("height",v).apply()}
    var opacity:Int
        get()=p.getInt("opacity",100).coerceIn(0,100)
        set(v){p.edit().putInt("opacity",v).apply()}
    var pass:Boolean
        get()=p.getBoolean("pass",false)
        set(v){p.edit().putBoolean("pass",v).apply()}
    var color:Int
        get()=p.getInt("color",Color.BLACK) or 0xff000000.toInt()
        set(v){p.edit().putInt("color",v or 0xff000000.toInt()).apply()}
}
