<p align="center"><img src="./assets/cover-wrbycker-os.png" alt="wrbycker OS. Launcher modular para Android con widgets, media e IA" width="100%"></p>

# Wrbycker OS

<p align="center">
  <a href="#inicio-rápido">Inicio rápido</a> ·
  <a href="#qué-incluye">Qué incluye</a> ·
  <a href="https://jperezg93-cloud.github.io/wrbycker-universe/">Universe</a> ·
  <a href="#english">English</a>
</p>

**El launcher modular para Android de wrbycker: widgets, media e IA, con escritorio, dock, cajón de apps y temas.** Proyecto independiente de Jael · WrBycker. Forma parte de [Universe](https://jperezg93-cloud.github.io/wrbycker-universe/). Está en desarrollo.

Wrbycker OS se construye mirando los dos lados: la arquitectura y las funciones que cuida quien lo crea, y la fluidez, la comodidad y la libertad que busca quien lo usa cada día.

## Inicio rápido

1. Descarga el APK firmado desde [GitHub Releases](https://github.com/jperezg93-cloud/Wrbycker-Os-Launcher/releases). En Android, permite instalar apps desde el navegador o el gestor de archivos que uses, abre el APK e instálalo. Obtainium puede seguir las GitHub Releases de este repositorio para avisarte de actualizaciones.
2. Elige Wrbycker OS como pantalla de inicio predeterminada.
3. Abre wrbycker studio para elegir un tema o ajustar colores, íconos y dock.
4. Desliza para abrir wrbycker pulse o el cajón de apps.

Privacidad: [PRIVACY.md](PRIVACY.md) · Licencia: [LICENSE](LICENSE)

## Qué incluye

- **Escritorio por páginas**: cuadrícula configurable, widgets y ajuste de tamaño y posición.
- **At a Glance**: vista rápida con clima actual, con respaldo local si no hay conexión.
- **Media Bridge**: detecta si hay reproducción activa y envía controles locales (reproducir, pausar, siguiente y anterior) mediante AudioManager, sin leer notificaciones ni pedir permisos extra.
- **wrbycker studio**: temas, fondo propio, colores, tipografía, estilo de íconos, dock, búsqueda y gestos.
- **wrbycker pulse**: panel lateral con búsqueda, titulares RSS, nota rápida y apps frecuentes.
- **Cajón de apps híbrido**: vista agrupada o A–Z con barra alfabética.
- **AI Studio (opcional)**: genera temas a partir de una descripción o una foto. Tu clave se guarda cifrada en el dispositivo.
- **Respaldo en .json**: exporta e importa tu configuración.

## English

Wrbycker OS is the modular Android launcher by WrBycker, part of Universe. It is in development. Customize your home screen with widgets, At a Glance, Media Bridge, the wrbycker studio personalization hub, the wrbycker pulse side panel, a hybrid app drawer and an optional AI Studio.

## Desarrollo

Requiere Java 21 y Android 12 o superior.

```bash
./gradlew testDebugUnitTest
./gradlew assembleRelease
```

---

<p align="center"><img src="./assets/wrbycker-filosofia-footer.png" alt="WrBycker · Filosofía de creación. Creamos desde ambos lados de la experiencia. Una filosofía. Múltiples formas de crear. Created by Jael · WrBycker" width="100%"></p>
