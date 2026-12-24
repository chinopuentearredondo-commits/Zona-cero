# Zona Cero (Android)

Juego horizontal de supervivencia y exploración con mundo 2D, interiores 3D, sistema de audio procedural realista y guardado local offline.

## Cómo publicar actualizaciones sin desinstalar ni perder datos

Para que Android permita instalar una versión nueva **encima** de la anterior conservando las partidas y los ajustes de sonido, todas las versiones deben cumplir tres reglas:

1. **Mismo `applicationId`**: Mantener siempre `com.aistudio.zonacero.qvrkpm` en `app/build.gradle.kts`.
2. **Misma firma (keystore)**: Firmar cada APK release con la misma clave (`upload`).
3. **Subir `versionCode` y `versionName`**: En cada actualización incrementar `versionCode` (por ejemplo `1` → `2` → `3`) y actualizar `versionName` (`1.0` → `1.1`).

## Configurar GitHub Actions (una sola vez)

1. Genera o usa tu keystore de publicación con alias `upload` y conviértelo a Base64:
   ```bash
   base64 -w 0 my-upload-key.jks
   ```
2. En tu repositorio de GitHub ve a **Settings → Secrets and variables → Actions** y crea estos 3 secrets:
   - `KEYSTORE_BASE64`: el texto Base64 de tu keystore.
   - `STORE_PASSWORD`: la contraseña del keystore.
   - `KEY_PASSWORD`: la contraseña del alias `upload`.
3. Para lanzar una nueva versión, sube `versionCode` / `versionName` en `app/build.gradle.kts`, haz commit y crea un tag:
   ```bash
   git tag v1.1
   git push origin v1.1
   ```
4. GitHub Actions compilará el APK firmado y lo publicará en la pestaña **Releases**. Los jugadores solo tienen que descargar e instalar el nuevo APK encima del que ya tienen: no necesitan desinstalar y conservarán su partida (`zona_cero.db`) y sus ajustes de audio (`zona_cero_audio_prefs.xml`).
