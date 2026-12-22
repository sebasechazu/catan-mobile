# Assets gráficos (v1)

Estilo visual unificado: **3D tipo juguete (vinyl-toy)**, proporciones redondeadas, iluminación suave de estudio, fondo transparente (PNG recortado desde fondo celeste sólido `#0ea5e9`), sin texto, sin marcas de agua ni logos.

## Hechos (13/16)

### Recursos (`assets/recursos/`)
- `oveja.png` (lana)
- `ladrillo.png` (arcilla)
- `madera.png` (madera)
- `cereal.png` (cereal)
- `mineral.png` (mineral)

### Piezas (`assets/piezas/`)
- `ladron.png`
- `poblado.png`
- `ciudad.png`
- `camino.png`
- `dados.png` (dado rojo y dado amarillo)

### Cartas (`assets/cartas/`)
- `carta_desarrollo_dorso.png` (dorso violeta y dorado con brújula)
- `carta_caballero.png`
- `carta_carreteras.png`

### Iconos vectoriales propios (`assets/iconos/`)
Para casos donde las librerías estándar (Material Symbols / Lucide) no tienen un icono adecuado:
- `jugadores_2.svg` (2 siluetas iguales lado a lado)
- `jugadores_3.svg` (3 siluetas en grupo)
- `jugadores_4.svg` (4 siluetas en grupo, coherentes con 2 y 3)

## Para rehacer (2)
- [ ] `assets/cartas/carta_caballero.png`: el recorte del fondo dejó agujeros transparentes en el penacho del casco y en el escudo.
- [ ] `assets/cartas/carta_carreteras.png`: es la ilustración sola y apaisada (259 × 212); le falta el marco de carta vertical que tiene el Caballero.

## Pendientes de generación (3)
Faltan únicamente los frentes de las 3 cartas de desarrollo restantes (mismo estilo, relación de aspecto `3:4`, fondo `#0ea5e9` para recortar a PNG transparente, sin texto):

- [ ] `assets/cartas/carta_abundancia.png` — *Año de abundancia* (cornucopia dorada con madera, arcilla, lana, cereal y mineral).
- [ ] `assets/cartas/carta_monopolio.png` — *Monopolio* (balanza/cofre dorado o pila de recursos con corona/lazo estilo juguete).
- [ ] `assets/cartas/carta_punto_victoria.png` — *Punto de victoria* (trofeo, estrella o corona dorada estilo juguete).
