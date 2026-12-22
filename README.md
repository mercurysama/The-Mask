# The Mask

Máscara de lectura flotante independiente para Android. Iteración 1 — 0.1.1 de prueba.

## Cómo probar

1. Instala la APK de prueba en un teléfono Android 8.0 o superior.
2. Abre The Mask y concede el permiso Mostrar sobre otras aplicaciones. En Android 13+ permite la notificación para disponer de los controles.
3. Configura ancho, altura, color y opacidad. Activa la máscara; The Mask pasa al fondo. Abre un lector PDF/EPUB o navegador.
4. Elige uno, dos o tres puntos, todos a la misma altura y separados de la apertura. Arrastra cualquiera; al alcanzar el final y soltar, la guía vuelve arriba sin pasar página por sí sola. Los gestos en la franja libre se envían por Android directamente al lector.
5. En modo concentrado los paneles bloquean los toques. En modo interactivo los paneles son no táctiles y su opacidad se limita según el sistema (el punto rojo sigue recibiendo su propio gesto).
6. Pausa o cierra desde la notificación; al bloquear la pantalla se pausa y no vuelve a mostrarse hasta activarla manualmente.
7. Comprueba rotación, cambio de app, cierre y reapertura. La aplicación recuerda los ajustes, no el texto ni los documentos del lector.

El sistema o la aplicación que queda debajo puede bloquear las superposiciones o los gestos por seguridad. No se intenta evadir esas protecciones. No se usa captura de pantalla, AccessibilityService, inyección de eventos, root ni acceso a Internet.

## Arquitectura

Kotlin + Android Views, sin Flutter/Python. WindowManager y servicio en primer plano iniciado por el usuario; paneles rectangulares sin solapamiento y una ventana táctil pequeña para la guía. El modo interactivo usa el máximo de opacidad permitido por Android 12+ con margen. El modo concentrado bloquea intencionalmente la zona sombreada. Se usan hasta cuatro paneles (dos laterales solo si el ancho es inferior al 100 %). No se bloquea el sistema de forma global.

La configuración utiliza preferencias locales. El servicio no se inicia al arrancar el dispositivo y ninguna actividad ajena se automatiza. En Android 14+ se declara el tipo de servicio specialUse; no implica aprobación de Google Play.

## Compilar

Proyecto Gradle con AGP 8.7.3, Kotlin 1.9.24, Gradle 8.10.2, JDK 17, SDK 35 (mínimo 26). En Android Studio, abrir project root y ejecutar testDebugUnitTest y assembleDebug. Alternativamente, con Gradle instalado:

    gradle testDebugUnitTest assembleDebug

Si Gradle no puede resolver dependencias, tools/build-local.sh construye la APK de prueba con las herramientas oficiales del SDK 35 (aapt2, d8, zipalign, apksigner), JDK 17 y Kotlin 1.9.24 de Gradle 8.10.2. Definir ANDROID_HOME, KOTLIN_LIB_DIR y THE_MASK_DEBUG_KEYSTORE (clave de pruebas local, nunca incluida en Git). No es una compilación de distribución.

## Verificación

- Pruebas JUnit del cálculo de la franja, límites, distribución sin solapamiento y opacidad permitida.
- Validación en teléfono todavía necesaria: gestos reales, rotación, controles de notificación, revocación de permisos, suspensión por bloqueo, ahorro de batería y compatibilidad de cada lector.
- Fuera de alcance: estadísticas de lectura, Pomodoro, biblioteca, gamificación, captura de textos, arranque automático y gestos de páginas sintetizados.
