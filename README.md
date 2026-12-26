# Zona Cero (Android)

Juego horizontal de supervivencia y exploración con mundo 2D, interiores 3D, sistema de audio procedural realista y guardado local offline.

## Descargar el APK en tu teléfono

Cada vez que subes cambios a la rama `main`, GitHub Actions compila automáticamente el archivo `.apk` y lo publica en **Releases** (también compatible con **GitHub Store**):

1. Ve a **Releases** en este repositorio (o abre el repositorio en **GitHub Store**).
2. Descarga `ZonaCero-vX.Y.apk` e instálalo en tu teléfono Android.

## Cómo actualizar sin desinstalar ni perder datos

Para que Android instale una nueva versión **encima** de la anterior conservando tu partida (`zona_cero.db`) y tus ajustes de audio (`zona_cero_audio_prefs.xml`):

1. Mantén el mismo `applicationId` (`com.aistudio.zonacero.qvrkpm`) en `app/build.gradle.kts`.
2. Antes de subir una actualización a GitHub, incrementa `versionCode` (por ejemplo `3` → `4`) y `versionName` (`3.0` → `3.1`) en `app/build.gradle.kts`.
3. Para mantener siempre la **misma firma digital** incluso tras meses sin publicar, configura en GitHub **Settings → Secrets and variables → Actions** tus secrets `KEYSTORE_BASE64`, `STORE_PASSWORD` y `KEY_PASSWORD` (o `DEBUG_KEYSTORE_BASE64` con el contenido de `debug.keystore.base64`). Si aún no están configurados, el flujo reutiliza automáticamente una clave en caché (`actions/cache`) para que el APK se genere sin errores.
