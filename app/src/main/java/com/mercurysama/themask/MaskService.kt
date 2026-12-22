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
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import java.util.UUID
import android.widget.TextView
import android.widget.LinearLayout
import android.widget.Button
import android.widget.ScrollView
import android.widget.Toast
import android.os.PowerManager
import android.provider.Settings
import android.view.*
import android.widget.FrameLayout

class MaskService : Service() {
    companion object {
        const val ARM="com.mercurysama.themask.ARM"
        const val SUMMARY="com.mercurysama.themask.SUMMARY"
        const val FINISH="com.mercurysama.themask.FINISH"
        const val SHOW="com.mercurysama.themask.SHOW"
        const val PAUSE="com.mercurysama.themask.PAUSE"
        const val STOP="com.mercurysama.themask.STOP"
        private const val CHANNEL="reading_mask"
        private const val ID=23
        private const val RESULT_ID=24
        private const val RESULT_CHANNEL="reading_results_silent"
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
    private var floating:View?=null
    private var countdown:TextView?=null
    private var pendingTap:Runnable?=null
    private var resultWindow:View?=null
    private data class Result(val elapsed:Long,val cycles:Long,val days:List<ReadingTotal>)
    private var result:Result?=null
    private var continueUntimed=false
    private lateinit var store:ReadingStore
    private var sessionId:String?=null
    private var clock:ReadingClock?=null
    private var cycles=0L
    private var ending=false
    private val handler=Handler(Looper.getMainLooper())
    private val ticker=object:Runnable{
        override fun run(){
            if(!active||ending)return
            checkpoint()
            updateCountdown()
            if(clock?.expired==true){finishSession(true);return}
            handler.postDelayed(this,1000)
        }
    }
    private fun checkpoint(cycle:Boolean=false,paused:Boolean=false){
        val c=clock?:return
        val id=sessionId?:return
        val now=SystemClock.elapsedRealtime()
        val delta=if(paused)c.pause(now) else c.checkpoint(now)
        val accepted=cycle&&!c.expired
        if(accepted)cycles++
        store.record(id,System.currentTimeMillis(),delta,accepted)
        cycleReminderDuration(prefs.cycleReminder,accepted)?.let{vibratePulse(it)}
    }
    private fun startReading(){
        if(sessionId==null){
            sessionId=UUID.randomUUID().toString()
            clock=ReadingClock(if(prefs.timed&&!continueUntimed)prefs.minutes*60_000L else null)
            continueUntimed=false
            cycles=0
            store.start(sessionId!!,System.currentTimeMillis())
        }
        clock?.resume(SystemClock.elapsedRealtime())
        handler.removeCallbacks(ticker);handler.postDelayed(ticker,1000)
    }
    private fun finishSession(timed:Boolean){
        if(ending)return
        ending=true
        checkpoint(paused=true);handler.removeCallbacks(ticker)
        removeWindows();active=false
        if(sessionId!=null){
            val days=store.days()
            val summary=Result(clock?.elapsed?:0,cycles,days)
            val text="${readingDuration(summary.elapsed)} · $cycles ciclos · Hoy: ${days.last().cycles}"
            val open=PendingIntent.getActivity(this,12,Intent(this,MainActivity::class.java).setAction(SUMMARY).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            if(timed){
                vibratePulse(280)
                nm.notify(RESULT_ID,Notification.Builder(this,RESULT_CHANNEL).setSmallIcon(R.drawable.ic_mask).setContentTitle("Tiempo de lectura cumplido").setContentText(text).setStyle(Notification.BigTextStyle().bigText(text)).setContentIntent(open).setAutoCancel(true).setVisibility(Notification.VISIBILITY_PRIVATE).build())
                // End this session, then leave an explicit result on top of the reader.
                sessionId=null;clock=null;cycles=0;continueUntimed=true;ending=false
                val power=getSystemService(PowerManager::class.java)
                val keyguard=getSystemService(KeyguardManager::class.java)
                if(power.isInteractive&&!keyguard.isKeyguardLocked&&Settings.canDrawOverlays(this)){
                    result=summary
                    if(showResult(summary)){publish();return}
                }
            }
        }
        sendBroadcast(Intent(SUMMARY).setPackage(packageName));stopSelf()
    }
    @Suppress("DEPRECATION")
    private fun vibratePulse(durationMs:Long){
        runCatching{
            val vibrator=if(Build.VERSION.SDK_INT>=31)getSystemService(VibratorManager::class.java).defaultVibrator
                else getSystemService(Vibrator::class.java)
            if(vibrator.hasVibrator())vibrator.vibrate(VibrationEffect.createOneShot(durationMs,VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }
    private fun showResult(summary:Result):Boolean{
        return try{
            area=displayArea()
            val w=(area.w-dp(24)).coerceAtLeast(1).coerceAtMost(dp(420))
            val h=(area.h-dp(24)).coerceAtLeast(1).coerceAtMost(dp(410))
            val body=LinearLayout(this).apply{
                orientation=LinearLayout.VERTICAL;setPadding(dp(16),dp(12),dp(16),dp(12))
                background=GradientDrawable().apply{setColor(0xff202023.toInt());cornerRadius=dp(16).toFloat();setStroke(dp(1),0xffef5350.toInt())}
            }
            fun label(t:String,size:Float){body.addView(TextView(this).apply{text=t;textSize=size;setTextColor(Color.WHITE);setPadding(0,dp(4),0,dp(4));gravity=Gravity.CENTER})}
            label("Tiempo cumplido",22f)
            label("${summary.cycles} ciclos · ${readingDuration(summary.elapsed)}",18f)
            label("Hoy: ${summary.days.last().cycles} ciclos · últimos 7 días",14f)
            body.addView(DailyCyclesChart(this,summary.days),LinearLayout.LayoutParams(-1,dp(220)))
            body.addView(Button(this).apply{text="Cerrar";setOnClickListener{
                nm.cancel(RESULT_ID);removeWindows();result=null;arm()
            }},LinearLayout.LayoutParams(-1,dp(48)))
            val scroll=ScrollView(this).apply{setBackgroundColor(0xff202023.toInt());addView(body)}
            resultWindow=scroll
            position(scroll,Box(area.x+(area.w-w)/2,area.y+(area.h-h)/2,w,h),true,1f)
            true
        }catch(_:RuntimeException){removeWindows();result=null;false}
    }
    private val lockReceiver=object:BroadcastReceiver(){
        override fun onReceive(context:Context,intent:Intent){if(intent.action==Intent.ACTION_SCREEN_OFF)pause()}
    }
    override fun onBind(intent: Intent?):IBinder?=null
    override fun onCreate(){
        super.onCreate()
        prefs=Prefs(this);store=ReadingStore(this);wm=getSystemService(WindowManager::class.java);nm=getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL,"Control de la máscara",NotificationManager.IMPORTANCE_LOW))
        nm.createNotificationChannel(NotificationChannel(RESULT_CHANNEL,"Fin de sesión de lectura",NotificationManager.IMPORTANCE_LOW).apply{setSound(null,null);enableVibration(false)})
        val filter=IntentFilter(Intent.ACTION_SCREEN_OFF)
        if(Build.VERSION.SDK_INT>=33)registerReceiver(lockReceiver,filter,Context.RECEIVER_NOT_EXPORTED) else {
            @Suppress("DEPRECATION") registerReceiver(lockReceiver,filter)
        }
        registered=true;running=true
    }
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int{
        when(intent?.action){
            STOP -> {finishSession(false);return START_NOT_STICKY}
            PAUSE -> {pause();return START_NOT_STICKY}
            ARM,SHOW -> {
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
                if(intent.action==ARM)arm() else show()
            }
            else -> stopSelf()
        }
        return START_NOT_STICKY
    }
    private fun pi(action:String,code:Int):PendingIntent=PendingIntent.getService(this,code,Intent(this,MaskService::class.java).setAction(action),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    private fun notification():Notification{
        val close=PendingIntent.getActivity(this,13,Intent(this,MainActivity::class.java).setAction(FINISH).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val open=PendingIntent.getActivity(this,9,Intent(this,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        return Notification.Builder(this,CHANNEL)
            .setSmallIcon(R.drawable.ic_mask).setContentTitle("The Mask")
            .setContentText(if(active)"Guía visible · toca para configurar" else if(resultWindow!=null)"Tiempo cumplido · consulta el resumen" else if(floating!=null)"Abre tu libro y toca el botón flotante" else "Guía pausada")
            .setContentIntent(open).setOngoing(true).setVisibility(Notification.VISIBILITY_PRIVATE)
            .addAction(Notification.Action.Builder(null,if(active||floating!=null||resultWindow!=null)"Pausar" else "Activar botón",pi(if(active||floating!=null||resultWindow!=null)PAUSE else ARM,10)).build())
            .addAction(Notification.Action.Builder(null,"Cerrar",close).build()).build()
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
    private fun timerVisible()=active&&clock?.limitMs!=null
    private fun floatingBox():Box {
        val h=minOf(dp(44),area.w,area.h)
        val w=if(timerVisible())minOf(dp(104),area.w) else h
        return Box(area.x+((area.w-w)*prefs.floatX).toInt(),area.y+((area.h-h)*prefs.floatY).toInt(),w,h)
    }
    private fun updateCountdown(){
        val c=clock?:return
        val label=remainingLabel(c.limitMs,c.timerElapsed)?:return
        countdown?.text=label
        floating?.contentDescription="Ocultar máscara. Tiempo restante $label"
    }
    private fun cancelTap(){pendingTap?.let{handler.removeCallbacks(it)};pendingTap=null}
    private fun toggleTimer(){
        if(!active||ending)return
        val c=clock?:return
        checkpoint()
        if(c.expired){finishSession(true);return}
        c.toggleTimer(prefs.minutes*60_000L)
        floating?.let{if(it.parent!=null)runCatching{wm.removeViewImmediate(it)}};floating=null;countdown=null
        try{
            attachFloating()
            Toast.makeText(this,if(c.limitMs==null)"Temporizador desactivado" else "Temporizador reiniciado",Toast.LENGTH_SHORT).show()
        }catch(_:RuntimeException){pause();stopSelf()}
    }
    private fun attachFloating(){
        val timed=timerVisible()
        val button=LinearLayout(this).apply{
            orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER
            background=GradientDrawable().apply{
                if(timed){shape=GradientDrawable.RECTANGLE;cornerRadius=dp(22).toFloat()}else shape=GradientDrawable.OVAL
                setColor(0xffa92d37.toInt());setStroke(dp(1),Color.WHITE)
            }
            contentDescription=if(active)"Ocultar máscara" else "Mostrar máscara"
            val icon=TextView(this@MaskService).apply{
                text=if(active)"Ⅱ" else "▶";textSize=21f;gravity=Gravity.CENTER;setTextColor(Color.WHITE)
                importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
            addView(icon,LinearLayout.LayoutParams(0,-1,1f))
            if(timed){
                val timer=TextView(this@MaskService).apply{
                    setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP,13f)
                    typeface=android.graphics.Typeface.MONOSPACE;gravity=Gravity.CENTER
                    setTextColor(Color.WHITE);setSingleLine(true)
                    importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO
                }
                addView(timer,LinearLayout.LayoutParams(0,-1,1f));countdown=timer
            }
            var startX=0f;var startY=0f;var baseX=0f;var baseY=0f;var moved=false;var secondTap=false
            setOnClickListener{if(active)arm() else show()}
            setOnTouchListener{v,e->
                when(e.actionMasked){
                    MotionEvent.ACTION_DOWN->{secondTap=pendingTap!=null;cancelTap();startX=e.rawX;startY=e.rawY;baseX=prefs.floatX;baseY=prefs.floatY;moved=false;true}
                    MotionEvent.ACTION_MOVE->{
                        val dx=e.rawX-startX;val dy=e.rawY-startY
                        if(kotlin.math.abs(dx)+kotlin.math.abs(dy)>ViewConfiguration.get(this@MaskService).scaledTouchSlop)moved=true
                        if(moved){
                            val box=floatingBox()
                            prefs.floatX=(baseX+dx/(area.w-box.w).coerceAtLeast(1)).coerceIn(0f,1f)
                            prefs.floatY=(baseY+dy/(area.h-box.h).coerceAtLeast(1)).coerceIn(0f,1f)
                            try{position(v,floatingBox(),true,MaskGeometry.floatingAlpha(active))}catch(_:RuntimeException){pause();stopSelf()}
                        };true
                    }
                    MotionEvent.ACTION_UP->{
                        if(!moved){
                            if(secondTap){if(active)toggleTimer() else v.performClick()}
                            else{
                                val action=Runnable{pendingTap=null;if(floating===v)v.performClick()}
                                pendingTap=action;handler.postDelayed(action,ViewConfiguration.getDoubleTapTimeout().toLong())
                            }
                        };true
                    }
                    MotionEvent.ACTION_CANCEL->{cancelTap();true}
                    else->true
                }
            }
        }
        floating=button;position(button,floatingBox(),true,MaskGeometry.floatingAlpha(active));if(timed)updateCountdown()
    }
    private fun arm(){
        if(ending)return
        checkpoint(paused=true);handler.removeCallbacks(ticker)
        removeWindows();result=null;active=false;area=displayArea()
        if(clock?.expired==true){finishSession(true);return}
        try{attachFloating();publish()}catch(_:RuntimeException){pause();stopSelf()}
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
                                    val down=delta>ViewConfiguration.get(this@MaskService).scaledTouchSlop
                                    val completed=MaskGeometry.completedCycle(center,dragTravel,down,released)
                                    center=MaskGeometry.finish(center,dragTravel,down,released)
                                    if(completed)checkpoint(cycle=true)
                                    prefs.center=center;dragOwner=null;render()
                                    if(released)view.performClick()
                                    if(clock?.expired==true)finishSession(true)
                                }
                                true
                            }
                            else -> true
                        }
                    }
                }
                handles.add(handle)
            }
            if(render()){active=true;startReading();attachFloating();publish()}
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
    private fun geometry()=MaskGeometry.layout(area,center,prefs.width/100f,dp(prefs.height),dp(40),prefs.points,dp(4),extendAtBottom=prefs.extendBottom&&dragOwner!=null)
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
        cancelTap();resultWindow?.let{if(it.parent!=null)runCatching{wm.removeViewImmediate(it)}};resultWindow=null
        floating?.let{if(it.parent!=null)runCatching{wm.removeViewImmediate(it)}};floating=null;countdown=null
        handles.forEach{if(it.parent!=null)runCatching{wm.removeViewImmediate(it)}}
        handles.clear();dragOwner=null
        panels.forEach{if(it.parent!=null)runCatching{wm.removeViewImmediate(it)}}
        panels.clear()
    }
    private fun pause(){checkpoint(paused=true);handler.removeCallbacks(ticker);removeWindows();result=null;active=false;publish();if(!ending&&clock?.expired==true)finishSession(true)}
    override fun onConfigurationChanged(newConfig:Configuration){
        super.onConfigurationChanged(newConfig)
        if(active)show() else if(floating!=null)arm() else if(resultWindow!=null){val old=result;removeWindows();if(old!=null&&!showResult(old))stopSelf()}
    }
    override fun onDestroy(){
        handler.removeCallbacks(ticker);checkpoint(paused=true);active=false;running=false;removeWindows();store.close()
        if(registered)unregisterReceiver(lockReceiver)
        if(foreground)stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }
}
