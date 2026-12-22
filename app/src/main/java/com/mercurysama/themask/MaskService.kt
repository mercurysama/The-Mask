package com.mercurysama.themask

import android.app.*
import android.content.*
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.hardware.input.InputManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.provider.Settings
import android.view.*
import android.widget.FrameLayout

class MaskService : Service() {
    companion object {
        const val SHOW="com.mercurysama.themask.SHOW"
        const val PAUSE="com.mercurysama.themask.PAUSE"
        const val STOP="com.mercurysama.themask.STOP"
        private const val CHANNEL="reading_mask"
        private const val ID=23
        @Volatile var running=false; private set
        @Volatile var active=false; private set
    }
    private lateinit var wm:WindowManager
    private lateinit var prefs:Prefs
    private lateinit var nm:NotificationManager
    private val panels=mutableListOf<View>()
    private val handles=mutableListOf<View>()
    private var dragOwner:View?=null
    private var dragTravel=0
    private var area=Box(0,0,1,1)
    private var center=0.5f
    private var dragStartY=0f
    private var dragStartCenter=0f
    private var foreground=false
    private var registered=false
    private var notificationBlocked=false
    private val lockReceiver=object:BroadcastReceiver(){
        override fun onReceive(context:Context,intent:Intent){if(intent.action==Intent.ACTION_SCREEN_OFF)pause()}
    }
    override fun onBind(intent: Intent?):IBinder?=null
    override fun onCreate(){
        super.onCreate()
        prefs=Prefs(this);wm=getSystemService(WindowManager::class.java);nm=getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL,"Control de la máscara",NotificationManager.IMPORTANCE_LOW))
        val filter=IntentFilter(Intent.ACTION_SCREEN_OFF)
        if(Build.VERSION.SDK_INT>=33)registerReceiver(lockReceiver,filter,Context.RECEIVER_NOT_EXPORTED) else {
            @Suppress("DEPRECATION") registerReceiver(lockReceiver,filter)
        }
        registered=true;running=true
    }
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int{
        when(intent?.action){
            STOP -> {stopSelf();return START_NOT_STICKY}
            PAUSE -> {pause();return START_NOT_STICKY}
            SHOW -> {
                if(!Settings.canDrawOverlays(this)||!nm.areNotificationsEnabled()){
                    notificationBlocked=true;stopSelf();return START_NOT_STICKY
                }
                if(!foreground){
                    try {
                        startForeground(ID,notification())
                        foreground=true
                    } catch(_:RuntimeException){stopSelf();return START_NOT_STICKY}
                }
                val keyguard=getSystemService(KeyguardManager::class.java)
                val power=getSystemService(PowerManager::class.java)
                if(!power.isInteractive||keyguard.isKeyguardLocked){pause();return START_NOT_STICKY}
                show()
            }
            else -> stopSelf()
        }
        return START_NOT_STICKY
    }
    private fun pi(action:String,code:Int):PendingIntent=PendingIntent.getService(this,code,Intent(this,MaskService::class.java).setAction(action),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    private fun notification():Notification{
        val open=PendingIntent.getActivity(this,9,Intent(this,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        return Notification.Builder(this,CHANNEL)
            .setSmallIcon(R.drawable.ic_mask).setContentTitle("The Mask")
            .setContentText(if(active)"Guía visible · toca para configurar" else "Guía pausada")
            .setContentIntent(open).setOngoing(true).setVisibility(Notification.VISIBILITY_PRIVATE)
            .addAction(Notification.Action.Builder(null,if(active)"Pausar" else "Activar",pi(if(active)PAUSE else SHOW,10)).build())
            .addAction(Notification.Action.Builder(null,"Cerrar",pi(STOP,11)).build()).build()
    }
    private fun publish(){if(foreground&&!notificationBlocked)nm.notify(ID,notification())}
    private fun dp(n:Int)=(n*resources.displayMetrics.density+0.5f).toInt().coerceAtLeast(1)
    @Suppress("DEPRECATION")
    private fun displayArea():Box{
        if(Build.VERSION.SDK_INT>=30){
            val m=wm.currentWindowMetrics
            val i=m.windowInsets.getInsetsIgnoringVisibility(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            val b=m.bounds
            return Box(b.left+i.left,b.top+i.top,(b.width()-i.left-i.right).coerceAtLeast(1),(b.height()-i.top-i.bottom).coerceAtLeast(1))
        }
        val d=android.util.DisplayMetrics();wm.defaultDisplay.getRealMetrics(d)
        fun systemDim(name:String):Int{
            val id=resources.getIdentifier(name,"dimen","android")
            return if(id>0)resources.getDimensionPixelSize(id) else 0
        }
        val top=systemDim("status_bar_height")
        val landscape=resources.configuration.orientation==Configuration.ORIENTATION_LANDSCAPE
        val nav=systemDim(if(landscape)"navigation_bar_width" else "navigation_bar_height")
        return Box(0,top,(d.widthPixels-if(landscape)nav else 0).coerceAtLeast(1),(d.heightPixels-top-if(landscape)0 else nav).coerceAtLeast(1))
    }
    private fun show(){
        removeWindows()
        area=displayArea();center=prefs.center
        try{
            repeat(4){panels.add(View(this).apply{setBackgroundColor(prefs.color);importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO})}
            val count=geometry().guides.size
            repeat(count){index->
                val handle=FrameLayout(this).apply{
                    contentDescription="Guía de lectura ${index+1}; arrastra para mover"
                    val dot=View(this@MaskService).apply{
                        background=GradientDrawable().apply{shape=GradientDrawable.OVAL;setColor(0xffff4747.toInt());setStroke(dp(1),Color.WHITE)}
                        importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO
                    }
                    addView(dot,FrameLayout.LayoutParams(dp(23),dp(23),Gravity.CENTER))
                    setOnTouchListener{view,event->
                        when(event.actionMasked){
                            MotionEvent.ACTION_DOWN -> {
                                if(dragOwner==null){
                                    dragOwner=view;dragStartY=event.rawY;dragStartCenter=center;dragTravel=geometry().travel
                                }
                                true
                            }
                            MotionEvent.ACTION_MOVE -> {
                                if(dragOwner===view){center=MaskGeometry.drag(dragStartCenter,event.rawY-dragStartY,dragTravel);render()}
                                true
                            }
                            MotionEvent.ACTION_UP,MotionEvent.ACTION_CANCEL -> {
                                if(dragOwner===view){
                                    val released=event.actionMasked==MotionEvent.ACTION_UP
                                    val delta=event.rawY-dragStartY
                                    if(released)center=MaskGeometry.drag(dragStartCenter,delta,dragTravel)
                                    center=MaskGeometry.finish(center,dragTravel,delta>ViewConfiguration.get(this@MaskService).scaledTouchSlop,released)
                                    prefs.center=center;dragOwner=null;render()
                                    if(released)view.performClick()
                                }
                                true
                            }
                            else -> true
                        }
                    }
                }
                handles.add(handle)
            }
            if(render()){active=true;publish()}
        }catch(_:RuntimeException){pause();stopSelf()}
    }
    private fun layoutParams(b:Box,isHandle:Boolean,alpha:Float):WindowManager.LayoutParams{
        val touchThrough=(!isHandle&&prefs.pass)
        val flags=WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or if(touchThrough) WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE else 0
        return WindowManager.LayoutParams(b.w.coerceAtLeast(1),b.h.coerceAtLeast(1),WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,flags,PixelFormat.TRANSLUCENT).apply{
            gravity=Gravity.TOP or Gravity.LEFT;x=b.x;y=b.y;this.alpha=alpha
            // Neither full screen flags nor layout beyond the display cutout are needed.
            title=if(isHandle)"The Mask - guía" else "The Mask - filtro"
        }
    }
    private fun position(view:View,b:Box,handleWindow:Boolean,alpha:Float){
        val empty=b.w<=0||b.h<=0
        val safeBox=if(empty) Box(area.x,area.y,1,1) else b
        val lp=layoutParams(safeBox,handleWindow,if(empty)0f else alpha)
        if(empty)lp.flags=lp.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        if(view.parent==null)wm.addView(view,lp) else wm.updateViewLayout(view,lp)
    }
    private fun geometry()=MaskGeometry.layout(area,center,prefs.width/100f,dp(prefs.height),dp(40),prefs.points,dp(4))
    private fun render():Boolean{
        if(!Settings.canDrawOverlays(this)){pause();stopSelf();return false}
        val maxAlpha=if(Build.VERSION.SDK_INT>=31)getSystemService(InputManager::class.java).maximumObscuringOpacityForTouch else 1f
        val alpha=MaskGeometry.alpha(prefs.opacity/100f,prefs.pass,maxAlpha)
        val l=geometry()
        try{
            // Non-overlapping rectangles: exactly one mask at any covered point.
            l.panels.forEachIndexed{idx,b->position(panels[idx],b,false,alpha)}
            l.guides.forEachIndexed{index,b->position(handles[index],b,true,1f)}
            return true
        }catch(_:RuntimeException){pause();stopSelf();return false}
    }
    private fun removeWindows(){
        handles.forEach{if(it.parent!=null)runCatching{wm.removeViewImmediate(it)}}
        handles.clear();dragOwner=null
        panels.forEach{if(it.parent!=null)runCatching{wm.removeViewImmediate(it)}}
        panels.clear()
    }
    private fun pause(){removeWindows();active=false;publish()}
    override fun onConfigurationChanged(newConfig:Configuration){
        super.onConfigurationChanged(newConfig)
        if(active)show()
    }
    override fun onDestroy(){
        active=false;running=false;removeWindows()
        if(registered)unregisterReceiver(lockReceiver)
        if(foreground)stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }
}
