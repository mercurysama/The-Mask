package com.mercurysama.themask

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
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
    private fun dp(n:Int)=(n*resources.displayMetrics.density).toInt()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Allow the OS to hide overlays over this app's own configuration and sensitive actions.
        if(Build.VERSION.SDK_INT>=31) window.setHideOverlayWindows(true)
        prefs=Prefs(this)
        val root=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL;setPadding(dp(20),dp(20),dp(20),dp(24));setBackgroundColor(0xff171719.toInt()) }
        val scroll=ScrollView(this).apply { addView(root); fitsSystemWindows=true }
        setContentView(scroll)
        fun label(s:String,size:Float=16f)=TextView(this).apply{text=s;textSize=size;setTextColor(Color.WHITE);setPadding(0,dp(8),0,dp(6));root.addView(this)}
        fun button(s:String,action:()->Unit)=Button(this).apply{text=s;setOnClickListener{action()};root.addView(this)}
        label("THE MASK",32f)
        label("Una guía para leer en cualquier lector compatible.",16f)
        status=label("")
        button("Permitir mostrar sobre otras apps") { permission() }
        start=button("Activar máscara") { activate() }
        button("Pausar máscara") { command(MaskService.PAUSE) }
        button("Cerrar máscara") { stopService(Intent(this,MaskService::class.java));refresh() }
        label("Modo de interacción",20f)
        val mode=Switch(this).apply { text="Pantalla interactiva";isChecked=prefs.pass;setTextColor(Color.WHITE);root.addView(this) }
        val explain=label("")
        fun modeLabel(){explain.text=if(prefs.pass) "Los gestos atraviesan los paneles translúcidos. Android limita su opacidad." else "Las zonas oscuras bloquean los toques; la franja despejada los deja pasar."}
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
        refresh()
    }
    override fun onResume() {
        super.onResume()
        if(MaskService.active) command(MaskService.PAUSE)
        if(::status.isInitialized) refresh()
    }
    private fun permission(){startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:$packageName")))}
    private fun refresh(){status.text=if(!Settings.canDrawOverlays(this))"Permiso de superposición pendiente." else "Permiso concedido. Activa la guía y abre tu lector."}
    private fun command(action:String){if(MaskService.running) startService(Intent(this,MaskService::class.java).setAction(action))}
    private fun activate(){
        if(!Settings.canDrawOverlays(this)){permission();return}
        if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS),4);return
        }
        val nm=getSystemService(android.app.NotificationManager::class.java)
        if(!nm.areNotificationsEnabled()){Toast.makeText(this,"Habilita las notificaciones para poder cerrar la máscara.",Toast.LENGTH_LONG).show();return}
        val i=Intent(this,MaskService::class.java).setAction(MaskService.SHOW)
        startForegroundService(i)
        moveTaskToBack(true)
    }
    override fun onRequestPermissionsResult(requestCode:Int,permissions:Array<out String>,grantResults:IntArray){
        super.onRequestPermissionsResult(requestCode,permissions,grantResults)
        if(requestCode==4&&grantResults.firstOrNull()==PackageManager.PERMISSION_GRANTED)activate()
        else if(requestCode==4)Toast.makeText(this,"Se requiere una notificación de control.",Toast.LENGTH_LONG).show()
    }
}
