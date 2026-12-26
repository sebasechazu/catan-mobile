# Ideas

Lista para anotar ideas y cambios. Nada de lo que está acá se programa hasta que Sebas lo pida.

Para sumar una, alcanza con un renglón en **Para charlar**, con la fecha. No hace falta que esté bien definida.

## Para charlar
Los cuatro primeros salieron de una revisión de la interfaz con la skill [unslop-anything](https://github.com/erkamyaman/unslop-anything).
- **Letra grande más grande** (2026-12-26). La opción "Grande" suma solo 15 % y el juego no usa el tamaño de letra de Android. Es a propósito, para que todo entre sin scroll. Falta decidir si se agranda más y en qué pantallas.
- **Botones verdes con más contraste** (2026-12-26). El texto blanco sobre el verde da 3,8 a 1 y se recomienda 4,5. Alcanza con oscurecer un poco el verde.
- **Botones chicos** (2026-12-26). En un celular, los íconos de la barra de arriba miden unos 44 dp y los "+" y "−" del comercio unos 40. Android recomienda 48.
- **La "C" de los títulos** (2026-12-26). Con la letra pixelada, la de "Configuración" parece una "O".
- **Terminar el turno sin querer** (2026-12-26). El botón "Terminar" cierra el turno con un solo toque, sin confirmar ni poder volver atrás, y está pegado a "Desarrollo". Propuesta: pedir confirmación solo cuando todavía alcanza para construir algo.
- **Cuenta limitada de Google para compartir el APK con amigos** (2026-12-25). Google va a exigir que quien reparte apps por fuera de Play Store esté verificado; fuera de los primeros países está previsto para 2027, sin fecha encontrada para Argentina. La [cuenta limitada](https://support.google.com/android-developer-console/answer/17131204?hl=es-419) es gratis, no pide documento y permite hasta 50 dispositivos autorizados. Pide verificación en dos pasos y un perfil de pagos. Registrar `com.ovejasyladrillos` con la clave de firma de siempre. No saca los avisos comunes al instalar. Si más adelante se reparte a cualquiera o se vende, hace falta otra cuenta, la completa (US$25 por única vez y verificar la identidad), y pasarle la app.

## Decididas
Las que ya están definidas y falta programar.

### Ritmo tranquilo
*Anotada el 2026-12-25, decidida el 2026-12-26.* Las cosas pasan muy rápido y no se alcanzan a seguir.
- En Configuración se elige el ritmo: **Tranquilo** o **Rápido**. Rápido es el de hoy.
- El juego arranca en **Tranquilo** para todos, también para quien ya lo tiene instalado.
- Tranquilo suma cerca de 1 segundo a cada cosa que pasa en la partida: dados, terrenos que se iluminan, cartas que se cobran, ladrón, robo, piezas que se apoyan y jugadas de la compu. Hoy los dados tardan 2,25 s, cada tanda de cartas 0,42 s, el ladrón 0,6 s y la pausa entre jugadas de la compu 1 s.
- Los botones, paneles y ventanas siguen igual de rápidos.
- **A revisar al probarlo:** los pasos van uno atrás del otro, así que la espera entre turnos propios se alarga, sobre todo contra tres rivales. En una partida en vivo, además, el reloj del turno sigue corriendo mientras se ven las animaciones.

### Que se lleguen a leer las frases
*Decidida el 2026-12-26.* Hoy lo que dice un rival dura entre 1,8 y 2,8 segundos, se corta antes si habla otro y la partida sigue mientras tanto.
- En ritmo Tranquilo dura según el largo: de 3,5 segundos las cortas a 5 las largas. En Rápido, como hoy.
- Un toque en el globito lo cierra antes.
- Los rivales no hacen la jugada siguiente hasta que termine la frase, y así ninguna corta a otra. Si es el turno de la persona, puede jugar igual.
- **A revisar al probarlo:** cuánto se alarga la partida, porque hablan seguido.

### Que se note el comercio
*Decidida el 2026-12-26.* Los rivales de la compu ya cambian cartas entre ellos, pero solo se ve un cruce de cartas de 0,42 s y el detalle queda en el panel de jugadas, que empieza cerrado.
- Cuando dos jugadores cierran un cambio, aparece una **escena en el centro**: los dos avatares y las cartas que da cada uno.
- Vale para cualquier cambio entre jugadores: entre rivales, con uno mismo y online.
- Los cambios con la banca o los puertos usan la misma escena, con la banca en lugar del segundo avatar.
- Dura unos 2,5 segundos en ritmo Tranquilo y 1,5 en Rápido. Un toque en cualquier lado la cierra antes.
- Si el cambio es **entre dos rivales de la compu**, conversan dentro de la escena: habla el que ofrece, contesta el otro y recién ahí cruzan las cartas. En Tranquilo dura unos 5 segundos. Alcanzan las frases que ya existen para ofrecer y para cerrar un cambio.
- La partida espera a que termine la escena.

### Inicio tranquilo, con el ranking a la vista
*Anotada el 2026-12-25, decidida el 2026-12-26.* Hoy, sin partidas online abiertas, la app arranca en Crear partida, que son muchos datos juntos. Y el ranking está dentro de Amigos y cuesta encontrarlo.
- La app arranca siempre en la misma pantalla, con **Nueva partida**, **Contra la compu** y **Tutorial**. Las opciones de la partida aparecen recién al tocar **Nueva partida**.
- Con partidas abiertas se ve la lista, como hoy. La guardada contra la compu también cuenta.
- Sin ninguna, en ese lugar va **tu resumen**: avatar, nivel y puesto en el ranking. Al tocar el puesto se abre el ranking.
- Quien juega sin cuenta ve en lugar del puesto "Entrá con Google para jugar con amigos", y quien todavía no sumó puntos, "Jugá con amigos para sumar puntos". Al tocarlo lleva ahí.
- El ranking tiene además un ícono de trofeo en la barra de arriba, al lado de Amigos, siempre en el mismo lugar.
- Mientras se cargan las partidas online tiene que decirlo ("Buscando tus partidas…"), y avisar si no se pudieron traer. Hoy, en los dos casos, el inicio se ve igual que si no hubiera ninguna.
- Al programarla hay que cambiar [pantallas.md](pantallas.md), que hoy dice que sin partidas el inicio es Crear partida.

### Rivales con más personalidad
*Anotada el 2026-12-24, decidida el 2026-12-26.* Yorch, Turco y Gushtavo ya tienen avatar y frases propias, pero juegan los tres igual. Se suman tres cosas:
- **Forma de jugar**, ajustada para que los tres ganen más o menos lo mismo:
  - **Turco:** ofrece más cambios y busca los puertos.
  - **Yorch:** acepta más cambios y no se ensaña con el ladrón.
  - **Gushtavo:** comercia poco, junta caballeros y va contra el que gana.
- **Más frases**, en cuatro momentos nuevos. Al ganar un premio hablan siempre; en los otros tres, solo a veces. Cuando sale un 7 habla un solo rival por vez.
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
- **Gestos en el avatar:** caras distintas, por ejemplo al ganar, perder o robar. Falta generar las imágenes.
- Al programarla hay que cambiar [etapas.md](etapas.md), que hoy dice que todos usan la misma estrategia.

### Bordes de la partida
*Anotada el 2026-12-25, decidida el 2026-12-26.* En la partida, la barra de arriba y los botones de abajo quedan muy justos en un celular de esquinas redondeadas.
- Dejar más aire en las dos barras de la partida. Hoy no tienen en cuenta el redondeo de la pantalla. Medido en un celular con esquinas de 48 dp de radio: los botones quedan a unos 4 dp del borde de arriba y a 5 o 6 del de abajo.
- Todo tiene que seguir entrando sin scroll, también con letra grande y en *Duelo en la isla*.

## Hechas
Las que ya salieron, con su versión.

*Ninguna por ahora.*
