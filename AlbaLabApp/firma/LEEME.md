# Firma del APK

La pauta del EFT exige entregar el `.jks` y su configuración en el repositorio.

1. Copia aquí tu llave: `firma/albalab-release.jks`
   (la que hoy está en `C:/Users/mauri/albalab-firma/albalab-release.jks`).
2. En la raíz del proyecto, copia `keystore.properties.example` como `keystore.properties`
   y escribe las contraseñas reales.
3. Genera el APK: `gradlew clean test assembleRelease`
4. Copia `app/build/outputs/apk/release/app-release.apk` a `apk/AlbaLab-release.apk` y súbelo al repositorio.

Usa una llave **desechable** creada solo para esta evaluación (quedará pública en GitHub).
