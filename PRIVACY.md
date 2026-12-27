# Política de privacidad · wrbycker OS

Última actualización: 27 de diciembre de 2026

wrbycker OS funciona de forma local y privada, sin anuncios, sin analítica de terceros y sin cuentas obligatorias. Esta política describe lo que hace la versión actual de la app, de acuerdo con `AndroidManifest.xml` y los textos de privacidad dentro de wrbycker studio.

## Almacenamiento local

Tu diseño de escritorio, temas, carpetas, notas, caché de clima y titulares RSS se guardan en el dispositivo mediante DataStore (`wrbycker_os_prefs`).

Si introduces una API Key propia (BYOK) para AI Studio, se cifra con Android Keystore (AES-256-GCM) en un almacén aparte. Esa clave no forma parte del archivo de respaldo `.json` ni de las copias de seguridad de Android.

Puedes exportar o importar tu configuración como archivo `.json` cuando tú lo decides. Ese archivo incluye el diseño del launcher, no la API Key.

## Permisos que declara la app

La app declara únicamente estos permisos:

- **`INTERNET`**: solicitudes HTTPS opcionales de clima, titulares RSS y, si tú lo activas, AI Studio con tu propia llave.
- **`ACCESS_NETWORK_STATE`**: declarado para consultar el estado de la conexión de red del dispositivo.
- **`VIBRATE`**: respuesta háptica al interactuar con el escritorio, el dock y el cajón de apps.
- **`REQUEST_DELETE_PACKAGES`**: abre el diálogo del sistema para desinstalar una app. Android pide tu confirmación; wrbycker OS no desinstala nada por su cuenta.
- **`READ_CALENDAR`**: opcional. Si lo concedes, el widget At a Glance lee en el dispositivo el título y la hora del próximo evento. Esos datos no salen del teléfono.

La selección de fondos e íconos usa Android Photo Picker. La app no pide permisos de almacenamiento ni de fotos.

## Lo que la app no pide

wrbycker OS **no** solicita:

- acceso de lectura de notificaciones (`NotificationListenerService` / `BIND_NOTIFICATION_LISTENER_SERVICE`)
- `QUERY_ALL_PACKAGES`
- ubicación del dispositivo
- lectura de mensajes, avisos o contenido de otras apps

El listado de apps instaladas usa las consultas de visibilidad de paquetes declaradas en el manifiesto (launcher, temas e HTTPS), no un acceso amplio a todos los paquetes.

## Multimedia local

El control multimedia opera en el dispositivo mediante `AudioManager`:

- detecta si hay reproducción de música activa
- envía reproducir, pausar, siguiente y anterior

No lee notificaciones de otras apps, no obtiene carátula, título, artista ni progreso desde esas notificaciones, y nada de ese control sale del teléfono.

## Conexiones HTTPS

Toda red usa HTTPS. El tráfico en claro está desactivado.

Solo se realizan solicitudes cuando usas estas funciones:

- **Clima**: el nombre de ciudad que configures se envía a Open-Meteo para geocodificar y obtener el clima actual. La app no usa GPS.
- **Titulares RSS**: wrbycker pulse descarga feeds de BBC Mundo y Xataka.
- **AI Studio (opcional)**: si guardas tu propia llave, la descripción del tema y, si eliges una foto, esa imagen se envían a Gemini u OpenRouter. wrbycker OS no incluye una clave propia ni crea una cuenta.

Los resultados de clima y RSS se pueden guardar en caché local. Si no hay conexión, la app usa ese respaldo local cuando existe.

## Copias de seguridad de Android

Las reglas de respaldo y de extracción de datos incluyen solo el archivo local de preferencias DataStore:

`datastore/wrbycker_os_prefs.preferences_pb`

La API Key cifrada queda fuera de esas copias. El respaldo no incluye fotos elegidas con Photo Picker ni otros archivos de la app.

## Control del usuario

Puedes:

- eliminar tu API Key desde AI Studio
- exportar o importar tu configuración en `.json`
- revocar el permiso de calendario u otros permisos desde Ajustes de Android
- desinstalar wrbycker OS, lo que borra sus datos locales del dispositivo

## Contacto

Proyecto independiente de Jael · WrBycker. El código y esta política viven en el repositorio [Wrbycker-Os-Launcher](https://github.com/jperezg93-cloud/Wrbycker-Os-Launcher).
