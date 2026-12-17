# Dot OS: launcher estilo Nothing para Android TV

![Vista previa de la pantalla de inicio de Dot OS](preview/vista-previa.png)

*Vista previa dibujada en el PC, con datos de ejemplo e iniciales en lugar de los iconos.*

Primera versión. **Compilada, pero todavía sin probar en un televisor.**

Basado en la idea, los scripts de instalación y `HomeButton.java` de [tv-detox](https://github.com/Ansub/tv-detox)
de Ansub Khan (licencia MIT, ver `LICENSE`). La pantalla de inicio es nueva. Fuente Doto (OFL, `assets/OFL-Doto.txt`).

## Instalar con Claude Code

**1. En el TV**, activa el modo desarrollador: Ajustes > Información (o Preferencias del dispositivo >
Información) y pulsa 7 veces sobre "Compilación". Luego, en Opciones para desarrolladores, activa la
depuración USB, de red o inalámbrica (el nombre cambia según el TV).

**2. En tu PC**, conectado a la misma red y sin VPN, abre Claude Code y pega esto:

```text
Instala el launcher Dot OS en mi Android TV. Ya activé el modo desarrollador.
Usa el repo https://github.com/DavidRedz10/dot-tv-launcher (clónalo y lee el README).
Haz tú los pasos técnicos y explícame en palabras sencillas lo que deba hacer en el TV.
1. Si me falta git, adb o una terminal sh, instálalos (pídeme confirmación antes).
2. Pídeme la IP del TV, conéctate y dime modelo, versión de Android y si es Google TV.
3. Antes de instalar, explícame qué va a cambiar y cómo se revierte.
4. Ejecuta install.sh. Usa el APK de dist/, no hace falta compilar.
5. Pregúntame antes de desactivar cualquier app. No desinstales nada ni uses GOOGLE_TV=1.
6. Si es Google TV, guíame para activar "Home button" en Accesibilidad.
7. Verifica que el botón Home abra Dot OS y recuérdame apagar la depuración.
```

## Instalar a mano

1. En el TV: activa Opciones de desarrollador y la depuración USB o de red. Anota la IP.
2. En el PC instala `adb` (platform-tools).
3. Desde esta carpeta (en Windows, con Git Bash): `sh install.sh <IP_DEL_TV>`
4. Para volver atrás: `sh undo.sh <IP_DEL_TV>`

En **Google TV** el script deja el inicio original activo. Para que el botón Home abra Dot OS, activa
"Home button" en Ajustes > Accesibilidad. Mantener Atrás abre el inicio de Google TV.

## Personalizar

    adb shell am start -n com.davidredz.dotos/.MainActivity --es name David \
      --es city_lat 4.711 --es city_lon -74.072 --es hero "NOCHE DE CINE"

Las apps se eligen con el botón **+**. El diseño está en `src/com/davidredz/dotos/Ui.java`.

## Compilar y previsualizar

    sh build.sh
    javac -d out/preview -encoding UTF-8 src/com/davidredz/dotos/G.java src/com/davidredz/dotos/Ui.java preview/Preview.java
    java -cp out/preview Preview   # genera preview/vista-previa.png

`key.jks` firma las actualizaciones. Guárdalo y no lo subas a GitHub.

## Limitaciones

- "Reproducir" abre la primera app de la fila.
- La vista previa usa iniciales y datos de ejemplo. En el TV salen los iconos reales en blanco y negro.
