# Ideas

Lista para anotar ideas y cambios. Nada de lo que está acá se programa hasta que Sebas lo pida.

Para sumar una, alcanza con un renglón en **Para charlar**, con la fecha. No hace falta que esté bien definida.

## Para charlar
- **Cuenta limitada de Google para compartir el APK con amigos** (2026-12-25). Google va a exigir que quien reparte apps por fuera de Play Store esté verificado; fuera de los primeros países está previsto para 2027, sin fecha encontrada para Argentina. La [cuenta limitada](https://support.google.com/android-developer-console/answer/17131204?hl=es-419) es gratis, no pide documento y permite hasta 50 dispositivos autorizados. Pide verificación en dos pasos y un perfil de pagos. Registrar `com.ovejasyladrillos` con la clave de firma de siempre. No saca los avisos comunes al instalar. Si más adelante se reparte a cualquiera o se vende, hace falta otra cuenta, la completa (US$25 por única vez y verificar la identidad), y pasarle la app.

## Decididas
Las que ya están definidas y falta programar.

### Ritmo tranquilo
*Anotada el 2026-12-25, decidida el 2026-12-26.* Las cosas pasan muy rápido y no se alcanzan a seguir.
- En Configuración se elige el ritmo: **Tranquilo** o **Rápido**. Rápido es el de hoy.
- El juego arranca en **Tranquilo** para todos, también para quien ya lo tiene instalado.
- Tranquilo alarga las **pausas de lectura** (cerca de 1 segundo más en lo que pasa en la partida: dados quietos en la bandeja, terrenos iluminados, pausas tras las cartas que se cobran, el ladrón, el robo, cartas de desarrollo jugadas, premios, piezas que se apoyan y jugadas de la compu), sin estirar la física a cámara lenta para que las piezas no pierdan peso ni se desincronicen los sonidos. Hoy los dados tardan 2,25 s, cada tanda de cartas 0,42 s, el ladrón 0,6 s, una carta de desarrollo 1 s y la pausa entre jugadas de la compu 1 s.
- Los tiempos de los efectos de sonido acompañan el ritmo elegido, y el tablero mantiene su fluidez mientras se mueve el ladrón.
- Los botones, paneles y ventanas siguen igual de rápidos.
- En Configuración hay que reacomodar lugar (por ejemplo compactando *Versión instalada* o juntando las acciones de cuenta) para que el ritmo entre sin scroll también con letra grande y sesión iniciada.
- En partidas **en vivo**, si mientras se reproduce la cola de jugadas ya corre un plazo corto para la persona (30 s de una oferta de la compu o 60 s de descarte por un 7), se acorta o salta la cola para no comerse el tiempo de respuesta.
- **A revisar al probarlo:** los pasos van uno atrás del otro, así que la espera entre turnos propios se alarga, sobre todo contra tres rivales y en *Duelo en la isla* (dos tiradas por turno). En una partida en vivo, además, el reloj de 5 minutos del turno sigue corriendo mientras se ven las animaciones.

### Que se lleguen a leer las frases
*Decidida el 2026-12-26.* Hoy lo que dice un rival dura entre 1,8 y 2,8 segundos, se corta antes si habla otro y la partida sigue mientras tanto.
- En ritmo Tranquilo dura según el largo: de 3,5 segundos las cortas a 5 las largas. En Rápido, como hoy.
- Un toque en el globito lo cierra antes (sin pasar el toque al tablero).
- Solo en **Tranquilo**, los rivales no hacen la jugada siguiente hasta que termine la frase, y así ninguna corta a otra (en Rápido sigue sin esperar, como hoy). Si es el turno de la persona, puede jugar igual.
- La frase recién aparece cuando termina la animación que la dispara (dados, salto del ladrón o caída de pieza), para no adelantar el resultado antes de tiempo.
- Si el detalle de un jugador oculta el globito, la espera no frena a los rivales.
- **A revisar al probarlo:** cuánto se alarga la partida, porque hablan seguido.
- Al programarla hay que cambiar [etapas.md](etapas.md), que hoy dice que el globito no frena la partida ni recibe toques.

### Que se note el comercio
*Decidida el 2026-12-26.* Los rivales de la compu ya cambian cartas entre ellos, pero solo se ve un cruce de cartas de 0,42 s y el detalle queda en el panel de jugadas, que empieza cerrado.
- Cuando dos jugadores cierran un cambio, aparece una **escena en el centro**: los dos avatares y las cartas que da cada uno.
- Vale para cualquier cambio común entre jugadores: entre rivales, con uno mismo y online. El comercio forzado de *Duelo en la isla* no la usa: al completarse (después de dar las 2 cartas) muestra un cartel arriba de unos 2 segundos con íconos de lo que se sacó y lo que se dio (y un texto genérico para espectadores o si se reconectó a medias).
- Los cambios de los demás con la banca o los puertos usan la misma escena, con un ícono propio de la banca en lugar del segundo avatar. Los cambios propios con la banca siguen sin escena bloqueante, para no frenar jugadas seguidas.
- Dura unos 2,5 segundos en ritmo Tranquilo y 1,5 en Rápido. Un toque en cualquier lado la cierra antes.
- Si el cambio es **entre dos rivales de la compu** (con nombre propio, no un jugador reemplazado online), en **Tranquilo** conversan dentro de la escena: habla el que ofrece, contesta el otro y recién ahí cruzan las cartas (unos 5 segundos en total). En **Rápido** se saltea la charla y dura los mismos 1,5 segundos.
- En offline, una oferta entre rivales que no incluye a la persona no muestra el globito en la esquina, para no hablar dos veces al cerrarse el cambio en la escena.
- Sumar 1 o 2 frases más de cierre de cambio a Yorch y a Gushtavo (hoy tienen una sola cada uno) para que no se repitan seguido.
- La partida espera a que termine la escena.

### Inicio tranquilo, con el ranking a la vista
*Anotada el 2026-12-25, decidida el 2026-12-26.* Hoy, sin partidas online abiertas, la app arranca en Crear partida, que son muchos datos juntos. Y el ranking está dentro de Amigos y cuesta encontrarlo.
- La app arranca siempre en la misma pantalla, con **Nueva partida**, **Compu rápida** (antes "Contra la compu", para distinguirla de armar una partida a medida) y **Tutorial**. Las opciones de la partida aparecen recién al tocar **Nueva partida**.
- Con partidas abiertas se ve la lista, como hoy. La guardada contra la compu también cuenta.
- Sin ninguna, en ese lugar va **tu resumen**: avatar, nivel y puesto en el ranking. Al tocar el puesto se abre el ranking.
- Quien juega sin cuenta ve en lugar del puesto "Entrá con Google para jugar con amigos" (al tocarlo ofrece entrar), y quien todavía no sumó puntos, "Jugá con amigos para sumar puntos" (al tocarlo lleva a **Nueva partida**). Mientras se carga el ranking o sin conexión muestra ese estado, para no confundirlo con no tener puntos.
- El ranking tiene además un ícono de trofeo en la barra de arriba, al lado de Amigos, siempre en el mismo lugar. Si lo toca alguien sin cuenta, muestra el aviso para entrar con Google (como en Amigos).
- Mientras se cargan las partidas online tiene que decirlo ("Buscando tus partidas…"), y avisar si no se pudieron traer — teniendo en cuenta que el caché local de Firestore devuelve datos sin error cuando no hay internet (usar estado de caché y un tiempo límite, sin ocultar la partida guardada offline ni bloquear los botones). Hoy, en los dos casos, el inicio se ve igual que si no hubiera ninguna.
- Al programarla hay que cambiar [pantallas.md](pantallas.md), que hoy dice que sin partidas el inicio es Crear partida y que el ranking se abre desde Amigos.

### Rivales con más personalidad
*Anotada el 2026-12-24, decidida el 2026-12-26.* Yorch, Turco y Gushtavo ya tienen avatar y frases propias, pero juegan los tres igual. Se suman tres cosas:
- **Forma de jugar**, ajustada en `core` (vale offline y online; un humano reemplazado sigue con el estilo neutro) para que los tres ganen más o menos lo mismo y cada uno siga cumpliendo [RF-21](requisitos.md#comercio-y-compu) (al menos 80 % contra azar y 35 % contra estrategia simple):
  - **Turco:** ofrece más cambios (hasta 2 por turno, dentro de [RF-20](requisitos.md#comercio-y-compu)) y busca los puertos.
  - **Yorch:** acepta más cambios y no se ensaña con el ladrón.
  - **Gushtavo:** comercia poco, junta caballeros y va contra el que gana.
- **Más frases**, en cuatro momentos nuevos. Al ganar un premio hablan siempre; en los otros tres, solo a veces. Cuando sale un 7 habla un solo rival por vez (y ninguno mientras el ladrón todavía no actúa, con *Sin ladrón al principio*). Si un rival le roba a otro, habla uno de los dos al azar (ladrón o víctima). El rechazo se comenta solo cuando nadie aceptó la oferta, no por cada rechazo suelto.
  - **Turco**
    - Le roban: "Eso va a la cuenta, maquinón." · "¡Me vaciaron la caja!" · "Te lo anoto con intereses."
    - Sale un 7: "Uh, cayó la inspección." · "Cierren la persiana." · "Hoy no se factura."
    - Le rechazan una oferta: "Vos te lo perdés, maquinón." · "Mañana sale el doble." · "Andá, compará precios."
    - Gana la Gran Ruta o el Gran Ejército: "Líder del mercado." · "Esto sube el valor de la marca." · "Va directo a la vidriera."
  - **Yorch**
    - Le roban: "Si la necesitabas, me la pedías." · "Todo bien, hermano. Usala bien." · "Bueno, compartir es lindo."
    - Sale un 7: "Uh, qué macana para todos." · "Tranquilos, ya pasa." · "Pobre ladrón, nadie lo quiere."
    - Le rechazan una oferta: "No pasa nada, hermano." · "La próxima será." · "Gracias por escucharme igual."
    - Gana la Gran Ruta o el Gran Ejército: "¿Para mí? No hacía falta." · "Se lo dedico a la mesa." · "Cuando quieran, se los presto."
  - **Gushtavo**
    - Le roban: "Intrusión detectada, pibe." · "Tengo copia de seguridad." · "Ya rastreé tu IP."
    - Sale un 7: "Mi virus favorito." · "Todo según el algoritmo." · "Sistema caído. El tuyo, pibe."
    - Le rechazan una oferta: "Respuesta incorrecta, pibe." · "Te mando a la papelera." · "Guardé tu rechazo en un archivo."
    - Gana la Gran Ruta o el Gran Ejército: "Ahora soy administrador." · "Privilegios elevados, pibe." · "Actualización completa: soy mejor."
- **Gestos en el avatar** (segunda etapa, independiente de la IA y las frases): 3 caras nuevas por rival (**festejo** al ganar o lograr un premio, **pícaro** al robar y **enojado** cuando le roban o pierde; Yorch, que es el bueno, **triste** en lugar de enojado) para mostrar en la esquina, el podio y la escena de comercio. Falta documentarlas en [assets/README.md](../assets/README.md) y generar las 9 imágenes.
- Al programarla hay que cambiar [etapas.md](etapas.md), que hoy dice que todos usan la misma estrategia.

### Bordes de la partida
*Anotada el 2026-12-25, decidida el 2026-12-26.* En la partida, la barra de arriba y los botones de abajo quedan muy justos en un celular de esquinas redondeadas.
- Dejar más aire vertical en las dos barras de la partida (arriba de la barra superior y abajo de los botones), para despegarlos del redondeo y evitar disparar gestos del borde de Android en modo inmersivo. Medido en un celular con esquinas de 48 dp de radio: los botones quedan a unos 4,4 dp del borde de arriba (área táctil a 1,2 dp) y a 5,6 dp del de abajo.
- Tener en cuenta el redondeo real en Android 12+ (`getRoundedCorner`), con un margen mínimo en versiones anteriores, porque hoy el margen lateral solo despeja las esquinas si el celular tiene un recorte de cámara grande.
- Todo tiene que seguir entrando sin scroll, también con letra grande, en la barra de *Construir* y con los 6 botones de *Duelo en la isla*.

### Confirmar al terminar el turno
*Anotada y decidida el 2026-12-26.* El botón "Terminar" cierra el turno con un solo toque, sin poder volver atrás, y está pegado a "Desarrollo".
- Doble toque en el mismo botón, sin ventana modal: el primer toque cambia el botón a "¿Terminar?" durante unos 3 segundos y el segundo cierra el turno (pasado ese tiempo vuelve solo a "Terminar").
- Lo pide solo si todavía se puede construir, comprar una carta de desarrollo o jugar una carta realmente jugable ahora (sin contar Punto de victoria, cartas compradas en este turno, si ya jugó una, Caballero con el ladrón inactivo ni cartas sin jugadas posibles). Si no, termina con un toque. Poder comerciar no cuenta, porque casi siempre se puede.
- Un segundo toque durante el primer medio segundo no cuenta, para que dos toques seguidos sin querer no cierren el turno.
- En el tutorial no pide doble toque.

### Botones verdes con más contraste
*Anotada y decidida el 2026-12-26.* Salió de la revisión con [unslop-anything](https://github.com/erkamyaman/unslop-anything): el texto blanco sobre el verde actual (`#059669`) da 3,77 a 1 y se recomienda 4,5.
- Oscurecer el verde de los botones (`Ui.Green`) a `#047857` (el mismo tono ya usado en la carta de madera), que lleva el contraste a 5,48 a 1 sin cambiar la paleta del juego.

### Botones chicos
*Anotada y decidida el 2026-12-26.* También de la revisión con unslop-anything. En un celular, el dibujo de los íconos de la barra de arriba mide unos 44 dp y el de los "+" y "−" del comercio unos 40 (aunque en 1080p su área táctil en Compose ya ronda los 50 dp sin pisarse). Android recomienda 48.
- Asegurar un área táctil de 48 dp físicos también en celulares más chicos (720p), sin que los botones se pisen entre sí, y revisar controles más chicos (frases rápidas del chat, pestañas *Chat/Jugadas* y la "×" del detalle de jugador).
- Se hace junto con los bordes de la partida, porque la barra de arriba hoy arranca el área táctil a 1,2 dp del techo.

### Letra grande donde se lee
*Anotada y decidida el 2026-12-26.* La opción "Grande" suma solo 15 % y el juego no usa el tamaño de letra de Android, a propósito, para que todo entre sin scroll.
- Crece más en lo que se lee: frases de los rivales, carteles, chat y jugadas, reglamento y resumen de los turnos.
- Los botones y las barras de la partida quedan con el 15 %.
- Ajustar ancho o líneas en globitos y carteles para que no se corten ni pisen las fichas de las esquinas, y en el resumen pasar a 2 turnos por página si con 3 `FitText` los vuelve a achicar (igual que en secciones largas del reglamento).
- Todo tiene que seguir entrando sin scroll. **Falta definir** cuánto crece, probándolo en el celular.

### La "C" de los títulos
*Anotada y decidida el 2026-12-26.* Con la letra pixelada, la de "Configuración" parece una "O".
- Retocar esa letra para que se lea bien, sin cambiar el estilo de los títulos. Como `pixelify_sans.ttf` es variable y la app usa solo *Bold*, instanciar primero ese peso estático antes de editar el glifo (la licencia OFL 1.1 lo permite manteniendo el aviso).

## Hechas
Las que ya salieron, con su versión.

*Ninguna por ahora.*
