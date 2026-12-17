# Everything OS: launcher estilo Nothing para Android TV

![Vista previa de la pantalla de inicio de Everything OS](preview/vista-previa.png)

![Vista previa en modo claro](preview/vista-previa-claro.png)

*Vista previa dibujada en el PC, con datos de ejemplo e iniciales en lugar de los iconos.*

Primera versión. **Compilada, pero todavía sin probar en un televisor.**

Basado en la idea, los scripts de instalación y `HomeButton.java` de [tv-detox](https://github.com/Ansub/tv-detox)
de Ansub Khan (licencia MIT, ver `LICENSE`). La pantalla de inicio es nueva. Fuente Doto (OFL, `assets/OFL-Doto.txt`).

## Instalar en 3 pasos

1. Activa el modo desarrollador en el TV: Ajustes → Preferencias del dispositivo → Información → pulsa
   "Compilación" 7 veces. Luego activa la depuración USB en Opciones para desarrolladores.
   [¿Atascado?](#ayuda) Antes, lee las [notas y advertencias](#notas-y-advertencias).
2. Abre [Claude Code](https://claude.com/claude-code) en tu portátil. El portátil y el TV deben estar en
   la misma red Wi-Fi.
3. Pega esto, cambiando solo `<IP_DEL_TV>` por la IP de tu TV (Ajustes → Red e Internet → tu red →
   Dirección IP).

```text
Ayúdame a limpiar mi Android TV, hacerlo más rápido y ponerle la pantalla de inicio Everything OS.
La IP de mi TV es <IP_DEL_TV>. Averigua tú la marca, el modelo y la versión de Android.

1. Antes de cambiar nada, dime en palabras sencillas: esto apaga apps del sistema y eso tiene
   riesgo. Algunos TV se quedaron en el logo o reiniciando, y eres una IA, así que puedes
   equivocarte. undo.sh y tu lista de cambios vuelven a encender todo. Pídeme confirmar.
2. Conéctate a mi TV por Wi-Fi. Si me falta git, adb o una terminal sh, instálalos. Guíame en
   lo que deba tocar en el TV.
3. Antes de cambiar algo, lista todas las apps en lenguaje claro: cuáles se pueden apagar,
   cuáles necesita el TV y cuáles uso. Revisa la memoria libre.
4. Pregúntame antes de cada cambio. Apaga las apps en vez de borrarlas. Lleva una lista de lo
   que cambiaste y cómo deshacerlo, y agrega cada paquete apagado al archivo del TV
   /data/local/tmp/dotos-disabled.txt para que undo.sh también lo encienda.
5. Nunca apagues: Google Play services (com.google.android.gms), Google Play, Ajustes, System
   UI, apps de configuración inicial, el teclado, Bluetooth, mis entradas HDMI, el sistema de
   entradas y sintonizador del TV, ni nada que el TV necesite para arrancar. En Google TV o
   Chromecast, tampoco apagues la pantalla de inicio de Google TV
   (com.google.android.apps.tv.launcherx). Si tienes dudas, déjalo encendido.
6. Instala la pantalla de inicio: descarga https://github.com/DavidRedz10/dot-tv-launcher y
   ejecuta su install.sh con mi TV. Muéstrame las apps instaladas, pregúntame cuáles quiero en
   la pantalla (máximo 8) y pásaselas. Pregúntame también cómo quiero que me salude y pásale
   ese nombre. Pregúntame además en qué ciudad vivo, para el clima, y pásala también
   (sh install.sh IP "apps" "nombre" "ciudad"). Usa el APK de dist/, sin compilar.
   Si el script quiere apagar la pantalla de inicio del TV, pregúntame; solo si acepto, repite
   con YES=1. No uses GOOGLE_TV=1. Si es Google TV, guíame para activar "Home button" en
   Accesibilidad.
7. Apaga las animaciones. install.sh pone el reloj de Everything OS como protector de pantalla:
   haz que aparezca a los 5 minutos y déjalo activo. Revisa el modelo y pregúntame si es OLED.
8. Espera 30 segundos tras el último cambio, reinicia el TV una vez y comprueba que arranca
   bien antes de decir que terminaste. Muéstrame la memoria libre antes y después.
9. Cuando todo esté revisado, recuérdame apagar la depuración USB, de red e inalámbrica (o las
   Opciones para desarrolladores). Si queda encendida, otros equipos de mi red pueden pedir
   controlar el TV. Solo la vuelvo a activar para undo.sh o para actualizar.
```

## Ponle nombre a tus entradas HDMI

1. En la pantalla de inicio, baja hasta la entrada (por ejemplo, HDMI 3).
2. Mantén **OK** medio segundo y suelta.
3. Escribe el nombre (hasta 16 caracteres), como "Nintendo", y pulsa **Guardar**.

El nombre aparece debajo de "HDMI 3". Para quitarlo, borra el texto y guarda. Un OK corto cambia a esa
entrada.

## Ayuda

- **No veo Opciones para desarrolladores:** pulsa "Compilación" 7 veces seguidas. En algunos TV está en
  Ajustes → Sistema → Información.
- **No conecta:** confirma que ambos están en la misma red, apaga la VPN y acepta el aviso "¿Permitir
  depuración?" en el TV.
- **Quiero volver atrás:** `sh undo.sh <IP_DEL_TV>`.

## Notas y advertencias

- Todavía no está probado en un televisor real.
- Apagar apps del sistema puede dejar un TV sin arrancar. Úsalo bajo tu propio riesgo.
- Las entradas HDMI aparecen solo en televisores, no en cajas como Chromecast. Si una no abre, usa el
  botón de entrada del control.
- En Google TV, deja activa su pantalla de inicio original.

## Instalar a mano

1. En el TV: activa Opciones de desarrollador y la depuración USB o de red. Anota la IP.
2. En el PC instala `adb` (platform-tools).
3. Desde esta carpeta (en Windows, con Git Bash): `sh install.sh <IP_DEL_TV>`
4. Para volver atrás: `sh undo.sh <IP_DEL_TV>`

En **Google TV** el script deja el inicio original activo. Para que el botón Home abra Everything OS, activa
"Home button" en Ajustes > Accesibilidad. Mantener Atrás abre el inicio de Google TV.

## Personalizar

El saludo usa el nombre que des al instalar. Sin nombre dice solo "Buenos días", "Buenas tardes" o
"Buenas noches". Para cambiarlo después:

    adb shell am start -n com.davidredz.dotos/.MainActivity --es name "Ana"

El clima es el de la ciudad que des al instalar (sin ciudad, Bogotá). Para cambiarla, vuelve a ejecutar
`sh install.sh <IP_DEL_TV> "" "" "Medellin"`. Si hay varias ciudades con ese nombre, agrega el código del
país: `"Cartagena, CO"`. Si no encuentra la ciudad, muestra `--°C`.

Las apps se eligen con el botón **+** y se ordenan manteniendo OK sobre una (flechas para moverla, OK para
soltarla). Arriba a la derecha están **Tema** (automático, claro u oscuro; el automático es claro de 6:00 a
18:00), **Ajustes** y **Apagar** (30 o 60 minutos). También sirve `--es theme claro`.

Los iconos se muestran en un solo color, sin su fondo. Para verlos como matriz de 44×44 puntos:
`adb shell am start -n com.davidredz.dotos/.MainActivity --es icons puntos` (con `lisos` vuelven). Si
prefieres tus propios dibujos, crea una carpeta `icons/` junto a `install.sh` con `youtube.png`, `spotify.png`,
`netflix.png`, `prime.png` o `disney.png` (figura clara sobre fondo liso) y vuelve a ejecutar el script. Esa
carpeta no se sube al repo.

Abajo a la derecha, el mini reproductor muestra lo que suena en la app de Spotify del TV, con anterior,
pausa y siguiente. Para verlo, install.sh le da a Everything OS **acceso a notificaciones**, que es lo que Android
exige. La app no lee ni guarda notificaciones (`Media.java` está vacío). Si la música suena en el celular sin
transmitirse al TV, no aparece.

El temporizador usa el permiso de administrador del dispositivo, solo para apagar la pantalla. Muchos TV no lo
permiten y entonces el botón no aparece. Para desinstalar usa `undo.sh`, que quita ese permiso primero. El diseño está en `src/com/davidredz/dotos/Ui.java`.

## Compilar y previsualizar

    sh build.sh
    javac -d out/preview -encoding UTF-8 src/com/davidredz/dotos/G.java src/com/davidredz/dotos/Ui.java preview/Preview.java
    java -cp out/preview Preview   # genera preview/vista-previa.png

`key.jks` firma las actualizaciones. Guárdalo y no lo subas a GitHub.

## Limitaciones

- La vista previa usa iniciales y datos de ejemplo. En el TV salen los iconos reales en blanco y negro.
