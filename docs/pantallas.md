# Pantallas y flujo (v1, celular horizontal)

Todas las pantallas están pensadas para **celular en horizontal** (poca altura útil). Durante la partida, el tablero 3D ocupa el centro y los paneles de **cartas** y **chat** son retráctiles a los costados.

> **Maqueta interactiva de referencia:** [maqueta-ovejas-y-ladrillos.html](maqueta-ovejas-y-ladrillos.html) (abrir en cualquier navegador para ver las 8 pantallas, el tablero 3D, el modal unificado de comercio y los controles de accesibilidad). Es ilustrativa: si no coincide con este documento o con [diseno.md](diseno.md), mandan los documentos. Por ejemplo, en la maqueta se puede girar el tablero arrastrando, y en el juego la cámara es fija. La fila **Momentos**, arriba del celular, lleva directo al descarte por un 7, a abandonar, a la actualización obligatoria y a una partida de *Duelo en la isla*.
>
> Para verse bien necesita internet, porque carga los estilos (Tailwind) desde afuera.

## Flujo principal

```text
Inicio / Login (Google o Invitado local)
  └── Chequeo silencioso de latest.json (aviso opcional/obligatorio de actualización)
  └── Pantalla principal (Partidas abiertas — primero las que te toca jugar)
        ├── Crear partida (2–4J, modo, tablero, dados, reglas caseras)
        │     └── Lobby / invitar amigos (app, push, link WhatsApp, bots)
        │           └── Partida (Tablero 3D y turno)
        ├── Reanudar partida abierta (en vivo / asincrónica)
        │     └── Si es asincrónica: overlay "Resumen desde tu último turno"
        ├── Perfil (avatar, color preferido, nivel/XP, logros, cosméticos)
        ├── Amigos y Ranking (puntos por posición, buscar usuario, link invitación)
        ├── Tutorial interactivo (partida corta guiada paso a paso)
        ├── Reglamento (consulta rápida del base + Duelo en la isla)
        └── Configuración (paleta estándar/daltónica, letra grande, sonido, cuenta)
```

## Detalle por pantalla

1. **Inicio / Login**
   - Botón principal **Entrar con Google** (Credential Manager).
   - Botón secundario **Jugar sin cuenta (solo compu offline)** si no hay conexión la primera vez o si Google falla.
   - Si `latest.json` tiene una versión más nueva: banner o modal con notas de cambios y botón **Actualizar** (abre el navegador). Si cambió `protocolVersion`, no se puede crear ni entrar a partidas nuevas hasta actualizar; las abiertas se pueden seguir hasta la fecha que muestra el aviso (7 días). Después se bloquea todo lo online: un modal muestra cuánto tiempo le queda a tu turno, que sigue corriendo, y contra la compu se puede seguir jugando.
   - La primera vez con Google, después de entrar: **elegir nombre de usuario** (avisa al momento si ya está usado).

2. **Pantalla principal**
   - Lista de partidas abiertas, ordenadas con **"Es tu turno"** arriba de todo, luego en vivo pausadas/activas, luego esperando a otros. Las en vivo pausadas tienen un botón **Reanudar**, que avisa a los demás y abre la sala de reanudación, y muestran cuántos días quedan antes de que se cierren solas (30 días). En la **sala de reanudación** se ve quién llegó y quién falta; cuando pasaron los 7 días de pausa y las 48 h de aviso, aparece **Seguir sin los que faltan**; antes, se muestra cuánto falta.
   - Botón destacado **Nueva partida** y acceso rápido a **Compu rápida** (offline). Hay una sola partida contra la compu guardada: empezar otra pide confirmar que se descarta.
   - Barra superior compacta: Perfil (nivel/avatar), Amigos/Ranking, Tutorial/Reglas, Configuración.

   - En la lista van de a 3, con flechas para ver el resto. También están las salas por turnos que se dejaron abiertas y, al final, la guardada contra la compu. Sin ninguna partida online abierta, el inicio es directamente **Crear partida**.
   - Con una partida en vivo en marcha, no se puede reanudar otra ni empezar una nueva en vivo: por turnos, sí.
   - De una sala por turnos se puede volver al inicio sin salir de ella. Si empieza mientras tanto, no interrumpe: aparece en la lista.
   - Si alguien propone seguir una partida en pausa, se avisa con una ventana.

3. **Crear partida**
   - Cantidad de jugadores: **2, 3 o 4** (con 2 muestra aviso breve de *Duelo en la isla*, el modo de a dos).
   - Modo: **Contra compu** (siempre en el celular, sin internet), **En vivo (5 min/turno)** o **Por turnos (24 h/turno)**. Al elegir por turnos, aviso breve de que la partida puede durar semanas. En la app, los dos modos online se eligen en una ventana al tocar **Con amigos**.
   - Rivales, si es contra la compu: un lugar por cada rival que falta. Al tocarlo se elige entre **Yorch**, **Turco** y **Gushtavo**; el que ya está en otro lugar no aparece. Se puede empezar cuando están todos los lugares ocupados.
   - Tablero: **Al azar** o **Principiantes**.
   - Números: **Dados al azar** o **Mazo de dados (36)**.
   - Reglas caseras (switches combinables): **Ladrón amigable** y **Sin ladrón al principio**.

4. **Lobby / invitar amigos**
   - Ranuras para cada asiento (humano o bot). Para sumar un bot se elige entre los de la compu que quedan libres, igual que al crear partida. Muestra el **color asignado** (el símbolo `● ▲ ■ ◆` va con el orden de juego, que se sortea recién al empezar); si dos amigos chocan en color preferido, permite cambiarlo ahí.
   - Botón **Invitar amigo** (notificación en app o push) y **Compartir link** (WhatsApp).
   - La primera vez que se entra a una sala, o a Amigos, Android pide permiso para las notificaciones. Sin él se juega igual.
   - Solo el creador ve **Empezar** y **Sacar** a un jugador. Se muestra cuánto falta para que el lobby se cierre (24 h).
   - Botón **Empezar** (cuando todos los humanos aceptaron o se llenó con bots, con al menos 2 humanos). Si nadie aceptó, botón **Jugar contra la compu**, que pasa la partida al celular con la misma configuración.

5. **Tablero y turno**
   - **Centro:** tablero 3D con cámara fija. Doble toque acerca ~2×; pellizcar con dos dedos acerca de a poco, hasta 3×; arrastrar mueve la cámara dentro de límites; doble toque o el botón de zoom vuelve atrás.
   - **Arriba (barra fina):** jugador activo, reloj de turno, botón de **Pausa** (en vivo), **Reglas**, **Configuración**, **Sonido**, **Abandonar** (pide confirmación) y menú.
   - **Izquierda (panel retráctil):** mano propia (recursos + cartas de desarrollo). Empieza cerrado.
   - **Jugadores en las esquinas del tablero:** vos abajo a la izquierda y los rivales en las otras. Cada ficha muestra avatar, nombre, puntos visibles y cantidad de cartas, y se destaca la de quien juega. Al tocarla se abre el detalle: caballeros jugados, caminos, cartas de desarrollo y premios. Ubicación con 2, 3 y 4 jugadores en la [etapa 1.5](etapas.md#1-jugadores-alrededor-del-tablero).
   - **Derecha (panel retráctil):** **Chat** (frases rápidas y emojis en 1 toque, y texto libre), con una pestaña para ver las **jugadas**. Escondido, la pestaña del borde cuenta los mensajes sin leer y lo que dice cada uno se ve un rato en su esquina. Contra la compu no hay con quién chatear: muestra las últimas jugadas y empieza escondido.
   - **Sin scroll:** todo entra en la pantalla. Los paneles retráctiles ocupan todo el alto y se abren por encima, sin mover el tablero, las fichas ni las barras.
   - **Abajo (acciones rápidas):** Tirar dados, Construir (su borde late suave cuando te alcanza para algo; resalta en el tablero qué te alcanza y dónde podés ponerlo), Comerciar, Jugar carta de desarrollo, Terminar turno.
   - **Poner una pieza o mover al ladrón:** un cartelito arriba muestra la pieza que toca y los lugares válidos laten en el tablero. Al tocar uno se ve la pieza translúcida, y recién se juega con **Poner acá** (o **Mover acá**); **Cancelar** la saca.
   - **Robo:** el ladrón va a los saltitos, la carta vuela de la esquina del robado a la de quien roba y un aviso arriba lo cuenta. Qué carta era solo lo ve quien participó.
   - **Descarte por un 7:** modal para elegir qué cartas descartar, con la cuenta regresiva y el reloj de quien juega marcado como frenado.
   - **Pausa:** el botón de arriba pide confirmar. La votación tapa la mesa, con lo que queda para contestar. En pausa, una ventana muestra quién llegó y quién falta, y cuándo se cierra sola; desde ahí se propone seguir, se vuelve al inicio o se abandona.
   - **Espectador** (abandonó o fue reemplazado): en lugar de la mano y las acciones, un aviso de que está mirando y un botón para salir. El chat sigue disponible para leer y escribir.
   - En *Duelo en la isla*: resultado de la **tirada doble**, indicador de **fichas de comercio** y botón rápido para acciones de ficha (comercio forzado / mover ladrón al desierto), disponible también antes de tirar.
   - En **asincrónico**, al abrir la partida se muestra primero un modal corto con el **resumen desde tu último turno**: un renglón por turno, con lo que salió, lo que cobraste, lo que te hicieron y lo que se construyó. No se repite si ya lo viste, y se vuelve a abrir con un botón de la barra de arriba (en *Duelo en la isla* no está, por lugar). Un turno tuyo que se venció también se cuenta. Si la app estuvo guardada más de un minuto, al volver aparece otra vez en lugar de mostrar cada jugada.

6. **Comercio (modal superpuesto compactado)**
   - Pestañas: **Con jugadores** (elegir a todos o específicos, dar/pedir, enviar oferta, retirar la oferta, aceptar/rechazar/contraoferta hasta 2 veces; las ofertas de la compu en vivo muestran una cuenta regresiva de 30 s) y **Con la banca** (4:1 / 3:1 / 2:1 según puertos propios).

7. **Fin de partida**
   - Podio con posiciones, puntos finales (revelando cartas de PV ocultas), **XP ganada**, **puntos de ranking** (si aplica) y **logros desbloqueados**.
   - **Datos curiosos:** gráfico simple de dados que salieron, recursos más producidos, quién robó más, camino más largo.
   - Botones **Revancha** (misma configuración; en online abre un lobby nuevo e invita al mismo grupo) y **Volver al inicio**.

8. **Perfil, amigos, ranking, tutorial, reglamento y configuración**
   - Perfil: avatar, nombre de usuario (se puede cambiar), color preferido, nivel y XP (con lo pendiente de acreditar), estadísticas, logros y cosméticos desbloqueados.
   - Amigos: lista, solicitudes recibidas (aceptar o rechazar), búsqueda por nombre de usuario, link de invitación y eliminar amigo.
   - Ranking: se abre desde Amigos. Podio con los tres primeros, el resto en una lista por páginas, y cómo se suma. Puntos entre amigos, solo de partidas 100% humanas ([diseño §10](diseno.md#10-progreso-estadísticas-ranking-y-logros)).
   - Configuración: **Paleta** (Estándar / Daltónica Okabe-Ito), **Tamaño de letra** (Normal / Grande), **Efectos de sonido** (on/off + volumen), **Cuenta** (vincular Google / cerrar sesión / eliminar cuenta).
   - Tutorial: partida corta prearmada guiando colocación, tirada, 7/ladrón, comercio y construcción. Una flecha señala lo que toca en cada paso.
   - Reglamento: buscador y secciones cortas reutilizando `base.md`, las secciones 1 y 4 de `mercaderes-y-barbaros.md` (*Duelo en la isla* y *Ladrón amigable*), *Sin ladrón al principio* y el *Mazo de dados* (en la app, *Ovejas y Ladrillos* y *Duelo en la isla*, sin marcas de terceros).
