package com.mercurysama.themask

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.*

class MainActivity : Activity() {
    private lateinit var prefs: Prefs
    private lateinit var status: TextView
    private lateinit var start: Button
    private lateinit var history:LinearLayout
    private lateinit var store:ReadingStore
    private var pendingSummary=false
    private var exitAfterSummary=false
    private var receiverRegistered=false
    private val summaryReceiver=object:BroadcastReceiver(){
        override fun onReceive(context:Context,intent:Intent){
            refreshHistory()
            if(pendingSummary){pendingSummary=false;showSummary(exitAfterSummary)}
        }
    }
    private fun dp(n:Int)=(n*resources.displayMetrics.density).toInt()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Allow the OS to hide overlays over this app's own configuration and sensitive actions.
        if(Build.VERSION.SDK_INT>=31) window.setHideOverlayWindows(true)
        prefs=Prefs(this);store=ReadingStore(this)
        val root=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL;setPadding(dp(20),dp(20),dp(20),dp(24));setBackgroundColor(0xff171719.toInt()) }
        val scroll=ScrollView(this).apply { addView(root); fitsSystemWindows=true }
        setContentView(scroll)
        fun label(s:String,size:Float=16f)=TextView(this).apply{text=s;textSize=size;setTextColor(Color.WHITE);setPadding(0,dp(8),0,dp(6));root.addView(this)}
        fun button(s:String,action:()->Unit)=Button(this).apply{text=s;setOnClickListener{action()};root.addView(this)}
        label("THE MASK",32f)
        @Suppress("DEPRECATION")
        val info=packageManager.getPackageInfo(packageName,0)
        @Suppress("DEPRECATION")
        val code=if(Build.VERSION.SDK_INT>=28)info.longVersionCode else info.versionCode.toLong()
        label("Versión ${info.versionName} · compilación $code",13f)
        label("Una guía para leer en cualquier lector compatible.",16f)
        status=label("")
        button("Permitir mostrar sobre otras apps") { permission() }
        start=button("Activar botón flotante") { activate() }
        button("Pausar máscara") { command(MaskService.PAUSE) }
        button("Finalizar sesión y ver estadísticas") { finishReading(false) }
        label("Modo de interacción",20f)
        val mode=Switch(this).apply { text="Pantalla interactiva";isChecked=prefs.pass;setTextColor(Color.WHITE);root.addView(this) }
        val explain=label("")
        fun modeLabel(){explain.text=if(prefs.pass) "Los gestos atraviesan los paneles translúcidos. Si tu lector tiene desplazamiento continuo, desliza el texto sin mover la guía. Android limita la opacidad." else "Las zonas oscuras bloquean los toques; la franja despejada los deja pasar."}
        modeLabel()
        mode.setOnCheckedChangeListener{_,checked->prefs.pass=checked;modeLabel()}
        fun slider(title:String,lo:Int,hi:Int,initial:Int,unit:String,change:(Int)->Unit){
            val l=label("$title: $initial$unit")
            val bar=SeekBar(this).apply { max=hi-lo;progress=initial-lo; root.addView(this,LinearLayout.LayoutParams(-1,dp(48)))}
            bar.setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{
                override fun onProgressChanged(s:SeekBar,p:Int,fromUser:Boolean){l.text="$title: ${lo+p}$unit";if(fromUser)change(lo+p)}
                override fun onStartTrackingTouch(s:SeekBar){}
                override fun onStopTrackingTouch(s:SeekBar){}
            })
        }
        slider("Altura de franja",32,240,prefs.height," dp"){prefs.height=it}
        slider("Ancho de franja",60,100,prefs.width,"%"){prefs.width=it}
        slider("Opacidad",0,100,prefs.opacity,"%"){prefs.opacity=it}
        val extend=Switch(this).apply{text="Mostrar últimas líneas";isChecked=prefs.extendBottom;setTextColor(Color.WHITE);root.addView(this)}
        extend.setOnCheckedChangeListener{_,checked->prefs.extendBottom=checked}
        label("Al llevar un punto hasta abajo, amplía la franja hasta el borde inferior mientras lo mantienes pulsado. Al soltar, vuelve arriba con su altura habitual.")
        val reminder=Switch(this).apply{text="Vibrar al completar un ciclo";isChecked=prefs.cycleReminder;setTextColor(Color.WHITE);root.addView(this)}
        reminder.setOnCheckedChangeListener{_,checked->prefs.cycleReminder=checked}
        label("Un pulso breve te recuerda cambiar de página manualmente. No controla el lector ni modifica el temporizador.")
        label("Sesión de lectura",20f)
        val timed=Switch(this).apply{text="Temporizador";isChecked=prefs.timed;setTextColor(Color.WHITE);root.addView(this)}
        timed.setOnCheckedChangeListener{_,checked->prefs.timed=checked}
        slider("Tiempo de lectura",5,60,prefs.minutes," min"){prefs.minutes=it}
        label("El tiempo y los ciclos se registran mientras la máscara está visible, con o sin temporizador. Toca dos veces el botón flotante durante la lectura para apagar el temporizador o reiniciarlo desde el tiempo configurado, sin ocultar la máscara.")
        label("Puntos rojos",20f)
        val choices=RadioGroup(this).apply { orientation=RadioGroup.HORIZONTAL;root.addView(this) }
        for(n in 1..3){
            val item=RadioButton(this).apply{id=View.generateViewId();text=n.toString();tag=n;setTextColor(Color.WHITE)}
            choices.addView(item,RadioGroup.LayoutParams(0,dp(48),1f))
            if(n==prefs.points)choices.check(item.id)
        }
        choices.setOnCheckedChangeListener{group,id->
            val value=group.findViewById<RadioButton>(id)?.tag as? Int
            if(value!=null)prefs.points=value
        }
        label("Arrastra cualquiera. Al llegar abajo y soltar, la guía vuelve arriba; pasa página tú mismo en el lector.")
        label("Color de máscara")
        val colors=intArrayOf(Color.BLACK,0xff191e30.toInt(),0xff342a20.toInt(),0xff183326.toInt(),Color.GRAY)
        val names=arrayOf("Negro","Azul noche","Sepia","Verde","Gris","Personalizado")
        val picker=Spinner(this).apply{
            adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,names)
            setSelection(colors.indexOf(prefs.color).takeIf{it>=0}?:colors.size);root.addView(this)
            onItemSelectedListener=object:AdapterView.OnItemSelectedListener {
                override fun onItemSelected(parent:AdapterView<*>?,view:View?,position:Int,id:Long){if(position<colors.size)prefs.color=colors[position]}
                override fun onNothingSelected(parent:AdapterView<*>?){}
            }
        }
        button("Color personalizado (RGB)") {
            val edit=EditText(this).apply {setSingleLine();setText(String.format("#%06X",prefs.color and 0xffffff))}
            AlertDialog.Builder(this).setTitle("Color #RRGGBB").setView(edit).setNegativeButton("Cancelar",null).setPositiveButton("Aplicar"){_,_->
                try { val raw=edit.text.toString().trim();require(raw.matches(Regex("#[0-9a-fA-F]{6}")));prefs.color=Color.parseColor(raw);picker.setSelection(colors.size);Toast.makeText(this,"Color guardado",Toast.LENGTH_SHORT).show() } catch(_:Exception){Toast.makeText(this,"Usa #RRGGBB",Toast.LENGTH_SHORT).show()}
            }.show()
        }
        button("Centrar guía") {prefs.center=0.48f;Toast.makeText(this,"Posición restablecida",Toast.LENGTH_SHORT).show()}
        label("La máscara no captura la pantalla, ni lee los libros. Para cambiar de aplicación utiliza Inicio o Recientes. No se activa sola después del bloqueo.")
        label("Estadísticas",24f)
        history=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;root.addView(this)}
        refresh();refreshHistory()
    }
    override fun onResume() {
        super.onResume()
        if(MaskService.running) command(MaskService.PAUSE)
        if(::status.isInitialized){refresh();refreshHistory()}
        when(intent.action){
            MaskService.FINISH->{intent.action=null;confirmFinish(false)}
            MaskService.SUMMARY->{intent.action=null;showSummary(false)}
        }
    }
    override fun onStart(){
        super.onStart()
        if(Build.VERSION.SDK_INT>=33)registerReceiver(summaryReceiver,IntentFilter(MaskService.SUMMARY),Context.RECEIVER_NOT_EXPORTED)
        else @Suppress("DEPRECATION") registerReceiver(summaryReceiver,IntentFilter(MaskService.SUMMARY))
        receiverRegistered=true
    }
    override fun onStop(){if(receiverRegistered){unregisterReceiver(summaryReceiver);receiverRegistered=false};super.onStop()}
    override fun onDestroy(){store.close();super.onDestroy()}
    override fun onNewIntent(intent:Intent){super.onNewIntent(intent);setIntent(intent)}
    @Suppress("DEPRECATION")
    override fun onBackPressed(){if(MaskService.running)confirmFinish(true) else showSummary(true)}
    private fun confirmFinish(exit:Boolean){
        AlertDialog.Builder(this).setTitle("Finalizar lectura").setMessage("¿Terminar la sesión y consultar las estadísticas?")
            .setNegativeButton("Cancelar",null).setPositiveButton("Finalizar"){_,_->finishReading(exit)}.show()
    }
    private fun finishReading(exit:Boolean){
        if(MaskService.running){pendingSummary=true;exitAfterSummary=exit;command(MaskService.STOP)}
        else showSummary(exit)
    }
    private fun showSummary(exit:Boolean){
        val days=store.days();val today=days.last();val yesterday=days[days.lastIndex-1]
        val last=store.sessions(1).firstOrNull()
        val session=last?.let{"Última sesión: ${readingDuration(it.elapsed)} · ${it.cycles} ciclos\n\n"}?:"Sin sesiones registradas.\n\n"
        val diff=today.cycles-yesterday.cycles
        val message=session+"Hoy: ${readingDuration(today.elapsed)} · ${today.cycles} ciclos\nAyer: ${yesterday.cycles} ciclos\nDiferencia: ${if(diff>0)"+$diff" else diff.toString()} ciclos"
        refreshHistory()
        AlertDialog.Builder(this).setTitle("Resumen de lectura").setMessage(message)
            .setPositiveButton(if(exit)"Salir" else "Aceptar"){_,_->if(exit)finish()}
            .apply{if(exit)setNegativeButton("Volver",null)}.show()
    }
    private fun refreshHistory(){
        if(!::history.isInitialized)return
        history.removeAllViews()
        fun line(s:String):TextView=TextView(this).apply{text=s;textSize=15f;setTextColor(Color.WHITE);setPadding(0,dp(5),0,dp(5))}
        val days=store.days()
        val today=days.last();val yesterday=days[days.lastIndex-1]
        history.addView(line("Hoy: ${today.cycles} ciclos · ${readingDuration(today.elapsed)}"))
        history.addView(line("Ayer: ${yesterday.cycles} ciclos · ${readingDuration(yesterday.elapsed)}"))
        history.addView(line("Ciclos por día · últimos 7 días"))
        fun barRow(label:String,cycles:Long,max:Long,labelWidth:Int){
            val row=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=android.view.Gravity.CENTER_VERTICAL}
            row.addView(line(label),LinearLayout.LayoutParams(dp(labelWidth),-2))
            val chart=FrameLayout(this).apply{setBackgroundColor(0xff36363a.toInt())}
            val bar=View(this).apply{setBackgroundColor(0xffef5350.toInt())}
            chart.addView(bar,FrameLayout.LayoutParams(0,-1))
            chart.post {bar.layoutParams=FrameLayout.LayoutParams((chart.width*(cycles.toDouble()/max)).toInt(),-1)}
            row.addView(chart,LinearLayout.LayoutParams(0,dp(14),1f))
            row.addView(line("  $cycles"),LinearLayout.LayoutParams(dp(58),-2))
            history.addView(row)
        }
        history.addView(DailyCyclesChart(this,days),LinearLayout.LayoutParams(-1,dp(230)))
        history.addView(line("Ciclos por sesión · últimas 7"))
        val sessions=store.sessions()
        if(sessions.isEmpty())history.addView(line("Todavía no hay sesiones."))
        val recent=sessions.take(7);val maxSession=recent.maxOfOrNull{it.cycles}?.coerceAtLeast(1)?:1
        recent.asReversed().forEach{barRow(it.label.drop(5),it.cycles,maxSession,112)}
        history.addView(line("Historial de sesiones"))
        sessions.forEach{history.addView(line("${it.label} · ${it.cycles} ciclos · ${readingDuration(it.elapsed)}"))}
    }
    private fun permission(){startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:$packageName")))}
    private fun refresh(){status.text=if(!Settings.canDrawOverlays(this))"Permiso de superposición pendiente." else "Permiso concedido. Activa el botón y abre tu lector."}
    private fun command(action:String){if(MaskService.running) startService(Intent(this,MaskService::class.java).setAction(action))}
    private fun activate(){
        if(!Settings.canDrawOverlays(this)){permission();return}
        if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS),4);return
        }
        val nm=getSystemService(android.app.NotificationManager::class.java)
        if(!nm.areNotificationsEnabled()){Toast.makeText(this,"Habilita las notificaciones para poder cerrar la máscara.",Toast.LENGTH_LONG).show();return}
        val i=Intent(this,MaskService::class.java).setAction(MaskService.ARM)
        startForegroundService(i)
        moveTaskToBack(true)
    }
    override fun onRequestPermissionsResult(requestCode:Int,permissions:Array<out String>,grantResults:IntArray){
        super.onRequestPermissionsResult(requestCode,permissions,grantResults)
        if(requestCode==4&&grantResults.firstOrNull()==PackageManager.PERMISSION_GRANTED)activate()
        else if(requestCode==4)Toast.makeText(this,"Se requiere una notificación de control.",Toast.LENGTH_LONG).show()
    }
}
