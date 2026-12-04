# Entrega EP4 — lista de verificación

Archivos que deben quedar en esta carpeta antes de entregar:

| Archivo | Cómo se obtiene |
|---|---|
| `MPazPro2-release-mariana.apk` | `.\gradlew clean assembleRelease -Pfirmante=mariana` y copiar ([guía](../docs/GUIA_APK_FIRMADO.md)) |
| `MPazPro2-release-paulina.apk` | `.\gradlew clean assembleRelease -Pfirmante=paulina` y copiar |
| `captura-apk-mariana.png` / `captura-apk-paulina.png` | APK en el explorador + salida de `apksigner verify` de ese APK |
| `captura-jks-mariana.png` / `captura-jks-paulina.png` | Asistente *Generate Signed APK* con la ruta del `.jks` y el alias (contraseña oculta) |
| `captura-cobertura.png` | `.\gradlew jacocoTestReport` → abrir `app/build/reports/jacoco/jacocoTestReport/html/index.html` (total ≥ 80 %) |

Antes de entregar:

- [ ] Backend: `cd backend` → `.\gradlew test` (20 pruebas en verde) y `.\gradlew bootRun` funcionando en el puerto 9090
- [ ] App: `.\gradlew testDebugUnitTest` (121 pruebas en verde) y reporte JaCoCo ≥ 80 %
- [ ] Los dos APK verificados con `apksigner` (cada uno con el nombre de su integrante) y probados en el emulador
- [ ] README: enlace público de Trello
- [ ] Repositorio GitHub público, con acceso al docente y commits de ambos integrantes
- [ ] Tablero Trello con tarjetas asignadas por integrante (ver `docs/trello_tareas_ep4.csv`)
- [ ] Zip subido a AVA grupal + enlace AVA individual activado
- [ ] **Repositorio congelado**: ningún push después de la fecha límite
