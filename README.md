# Dot OS: launcher estilo Nothing para Android TV

![Vista previa de la pantalla de inicio de Dot OS](preview/vista-previa.png)

*Vista previa dibujada en el PC, con datos de ejemplo e iniciales en lugar de los iconos.*

Primera versión. **Compilada, pero todavía sin probar en un televisor.**

Basado en la idea, los scripts de instalación y `HomeButton.java` de [tv-detox](https://github.com/Ansub/tv-detox)
de Ansub Khan (licencia MIT, ver `LICENSE`). La pantalla de inicio es nueva. Fuente Doto (OFL, `assets/OFL-Doto.txt`).

## Instalar con Claude Code

Abre Claude Code en la carpeta del proyecto, en un PC conectado a la misma red que el TV, y pega esto
(cambia `<IP_DEL_TV>`):

```text
Quiero instalar Dot OS en mi Android TV, con IP <IP_DEL_TV>. Sigue el README.
1. Revisa si tengo adb. Si falta, dime cómo lo vas a instalar y hazlo cuando te confirme.
2. Conéctate al TV y guíame en lo que tenga que aceptar en la pantalla.
3. Dime qué modelo es, qué versión de Android tiene y si es Google TV.
4. Si no existe out/tvhome.apk, compílalo con build.sh.
5. Antes de ejecutar install.sh, explícame qué va a cambiar y cómo se revierte con undo.sh.
6. Pregúntame antes de desactivar cualquier app. No desinstales nada ni uses GOOGLE_TV=1.
7. Al terminar, recuérdame apagar la depuración del TV.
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
