# The Mask

Máscara de lectura flotante independiente para Android. Iteración 2 — 0.2.4 de prueba (compilación 8). Basada en 0.2.3, sin el servicio de accesibilidad experimental.

## Descarga y apoyo

- [The Mask 0.2.4 — APK preliminar (Android 8.0+)](https://github.com/mercurysama/The-Mask/releases/tag/v0.2.4)
- [Apoyar el desarrollo por PayPal](https://paypal.me/mercurysama)

Versión preliminar, no una publicación estable ni una aplicación de Google Play. La APK publicada está firmada con una clave de distribución propia. Android no permite actualizar directamente desde las compilaciones de pruebas con otra firma: no desinstales una instalación anterior si quieres conservar sus estadísticas. No incluye el servicio experimental de Accesibilidad ni simula pulsaciones. El cambio de página sigue siendo manual. No desactives las protecciones de Android para instalarla.

## Cómo probar

1. Instala la APK de prueba en un teléfono Android 8.0 o superior.
2. Abre The Mask y concede el permiso Mostrar sobre otras aplicaciones. En Android 13+ permite la notificación para disponer de los controles.
3. Configura ancho, altura, color y opacidad. Activa el botón flotante; The Mask pasa al fondo sin oscurecer nada. Abre un lector PDF/EPUB o navegador, elige un libro y toca el botón rojo de reproducción. Arrastra el botón para cambiarlo de posición; al tocar pausa se oculta la máscara. El botón de pausa tiene una opacidad del 45 % durante la lectura y vuelve al 100 % al ocultarla. Si la sesión usa temporizador, el control se divide en dos mitades: pausa y cuenta regresiva MM:SS.
4. Elige uno, dos o tres puntos, todos a la misma altura y separados de la apertura. Arrastra cualquiera; al alcanzar el final y soltar, la guía vuelve arriba sin pasar página por sí sola. Los gestos en la franja libre se envían por Android directamente al lector. Activa opcionalmente «Mostrar últimas líneas» para extender la abertura hasta el borde inferior del área útil cuando sostienes la guía en el final. Al soltar, se restablece arriba con su altura normal. La opción está apagada por defecto.
5. El modo interactivo permite deslizar el texto por debajo de la máscara sin desplazarla en lectores con lectura continua; este gesto no cuenta como ciclo de guía. Es predeterminado para instalaciones nuevas; las preferencias explícitas anteriores se conservan. En modo concentrado los paneles bloquean los toques. En modo interactivo los paneles son no táctiles y su opacidad se limita según el sistema (el punto rojo sigue recibiendo su propio gesto).
6. Pausa o finaliza desde la notificación; al bloquear la pantalla se pausa y no vuelve a mostrarse hasta activarla manualmente.
7. Comprueba rotación, cambio de app, cierre y reapertura. La aplicación recuerda los ajustes, las sesiones y los ciclos, no el texto ni los documentos del lector.

El sistema o la aplicación que queda debajo puede bloquear las superposiciones o los gestos por seguridad. No se intenta evadir esas protecciones. No se usa captura de pantalla, AccessibilityService, inyección de eventos, root ni acceso a Internet.

## Sesiones y estadísticas

- «Vibrar al completar un ciclo» es opcional y está apagado por defecto. Al registrar un ciclo válido produce un pulso de 60 ms si Android lo permite; no cambia la página, no activa el temporizador y no vibra con un gesto parcial o cancelado. La configuración se conserva en el dispositivo. La vibración de fin de temporizador (280 ms) es independiente.
- Un ciclo se acredita únicamente al alcanzar el límite inferior y soltar tras un desplazamiento hacia abajo. Los tres puntos comparten contador; cancelar o soltar a media página no suma. No equivale necesariamente a una página.
- La sesión empieza al mostrar la máscara. El reloj monotónico cuenta únicamente el tiempo visible; ocultarla, bloquear el teléfono o entrar en ajustes lo pausa. Volver a mostrarla continúa esa sesión.
- Temporizador opcional (apagado por defecto, 5–60 minutos, inicial 15). Se configura antes de una nueva sesión; doble toque sobre el control mientras lees: apaga el temporizador sin ocultar la máscara; otro doble toque lo reinicia desde el tiempo configurado. El reloj general y los ciclos no se reinician. Al llegar al límite, emite una vibración breve de 280 ms (si el dispositivo lo permite), se cierra la sesión y se muestra el resumen flotante con gráfica; Cerrar deja el botón disponible para una nueva sesión sin temporizador. La notificación permite recuperar el resumen si la superposición no está permitida. No cierra ni modifica el lector.
- Finalizar desde ajustes o la notificación permite consultar el resumen, los totales de hoy y ayer, una gráfica de líneas de siete días (X: día, Y: ciclos) y sesiones recientes. SQLite local conserva cada ciclo y los incrementos de tiempo por segundo; un cierre forzoso no puede mostrar diálogos pero conserva los últimos incrementos confirmados.
- Los tiempos se asignan al día local, incluso al cruzar medianoche. El programa no lee el libro, no intenta identificar el lector y no requiere red.

## Arquitectura

Kotlin + Android Views, sin Flutter/Python. WindowManager y servicio en primer plano iniciado por el usuario; paneles rectangulares sin solapamiento y una ventana táctil pequeña para la guía. El modo interactivo usa el máximo de opacidad permitido por Android 12+ con margen. El modo concentrado bloquea intencionalmente la zona sombreada. Se usan hasta cuatro paneles (dos laterales solo si el ancho es inferior al 100 %). No se bloquea el sistema de forma global.

La configuración utiliza preferencias locales. El servicio no se inicia al arrancar el dispositivo y ninguna actividad ajena se automatiza. En Android 14+ se declara el tipo de servicio specialUse; no implica aprobación de Google Play.

## Compilar

Proyecto Gradle con AGP 8.7.3, Kotlin 1.9.24, Gradle 8.10.2, JDK 17, SDK 35 (mínimo 26). En Android Studio, abrir project root y ejecutar testDebugUnitTest y assembleDebug. Alternativamente, con Gradle instalado:

    gradle testDebugUnitTest assembleDebug

Si Gradle no puede resolver dependencias, tools/build-local.sh construye la APK de prueba con las herramientas oficiales del SDK 35 (aapt2, d8, zipalign, apksigner), JDK 17 y Kotlin 1.9.24 de Gradle 8.10.2. Definir ANDROID_HOME, KOTLIN_LIB_DIR y THE_MASK_DEBUG_KEYSTORE (clave de pruebas local, nunca incluida en Git). No es una compilación de distribución.

## Verificación

- Pruebas JUnit del cálculo de la franja, límites, distribución sin solapamiento, opacidad, ciclos, tiempo activo/pausa, tope temporal y cambio de día.
- Validación en teléfono todavía necesaria: gestos reales, rotación, controles de notificación, revocación de permisos, suspensión por bloqueo, ahorro de batería y compatibilidad de cada lector.
- Fuera de alcance: palabras por minuto o conteo real de páginas, Pomodoro, biblioteca, gamificación, captura de textos, arranque automático y gestos de páginas sintetizados.

## Licencia

El código de The Mask se distribuye bajo [GNU GPL v3](LICENSE) (GPL-3.0-only). Kotlin y otras dependencias conservan sus propias licencias; consulta [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

El proyecto todavía no se ha admitido en F-Droid. La compilación preliminar de GitHub no es una garantía de reproducibilidad con F-Droid.
