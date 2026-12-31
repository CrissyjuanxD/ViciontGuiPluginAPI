# ViciontGuiPlugin

Plugin que mueve las guis del mod **ViciontGuis**. Guarda y reparte las guis, las teclas, las variables, las ranuras y los items; los demás plugins ponen el contenido con la API, y lo que se cambia desde la interfaz del mod llega a todos sin reiniciar.

- Paper 1.21.11, Java 21.
- Mod y plugin van juntos: usa la misma versión grande en los dos (2.0.0 con 1.21.11-2.0.0).

**Descargar:** [ViciontGuiPlugin-2.0.0.jar](https://github.com/CrissyjuanxD/ViciontGuiPluginAPI/raw/master/descargas/ViciontGuiPlugin-2.0.0.jar) (plugin) y [viciontguis-1.21.11-2.0.0.jar](https://github.com/CrissyjuanxD/viciontguis/raw/1.21.11/descargas/viciontguis-1.21.11-2.0.0.jar) (mod)

## La interfaz

`/viciontguis` (o `/vguis`) la abre. También hay un botón en el menú de pausa. Solo para op o con el permiso `viciontguis.editor`.

| Pestaña | Para qué |
| --- | --- |
| Guis | Ver todas, las de los plugins y las creadas aquí. Crear, diseñar, abrir, duplicar, apagar y borrar. |
| Teclas | Una tecla, con Ctrl, Shift o Alt, para cada gui o acción. |
| Variables | Valores por jugador o de todo el servidor. |
| Ranuras | Slots que guardan un item de cada jugador (anillo, amuleto...). |
| Items | Items con su nombre, lore, modelo y propiedades. |
| Opciones | Lo que cada plugin deja configurar. |

Al diseñar: `Ctrl+S` guarda, `Ctrl+Z` y `Ctrl+Y` deshacen y rehacen, `Ctrl+G` une objetos, `P` prueba la gui ahí mismo. La cuadrícula y el imán están arriba.

Lo que se cambia de una gui de otro plugin se guarda aparte. **Original** lo deja como venía.

## Comandos

```
/viciontguis                                    abre la interfaz
/viciontguis abrir <gui> [jugadores]
/viciontguis cerrar <gui> [jugadores]
/viciontguis evento <nombre> [jugadores]        saca las guis que esperan ese evento
/viciontguis var <nombre> ver [jugadores]
/viciontguis var <nombre> poner|sumar <valor> [jugadores]
/viciontguis item <id> [cantidad] [jugadores]
/viciontguis texto <jugadores> <id> <tamaño> <animación> <fondo> <segundos> <sitio> <texto>
/viciontguis editartexto                        igual, con "-" en lo que no cambia
/viciontguis quitartexto <jugadores> <id|todos>
/viciontguis recargar
```

## Carpetas

En `plugins/ViciontGuiPlugin`:

- `guis/` las creadas, un archivo por gui. Se pueden pasar de un servidor a otro.
- `cambios/` lo que se cambió de las guis de otros plugins.
- `teclas.json`, `variables.json`, `ranuras.json`, `items.json` y `opciones/` lo de las otras pestañas.
- `inventarios/` lo que cada jugador guardó en los inventarios creados.
- `papelera/` una copia de lo que se borra.

Si se editan a mano, `/viciontguis recargar` las vuelve a leer.

## API

Se compila con `ViciontGuiPlugin.jar` como dependencia `provided` y se agrega `depend: [ViciontGuiPlugin]` en el `plugin.yml`. Todo entra por `ViciontGuiAPI`.

### Una pantalla

```java
GuiBuilder gui = GuiBuilder.create("mi_menu")
        .target(GuiTarget.SCREEN)
        .background("miplugin:textures/gui/fondo.png", 200, 140)
        .enter(GuiAnim.of("pop").duration(300))
        .element(GuiElementBuilder.text("titulo", "§lMi menú", "#FFFFFF", 1.4f, false)
                .position(0, -50).letterStyle("glow").effects("rainbow"))
        .element(GuiElementBuilder.button("jugar", "miplugin:textures/gui/boton.png", "jugar")
                .size(90, 22).position(0, 20)
                .hover(GuiAnim.of("grow")).press(GuiAnim.of("shrink")));

ViciontGuiAPI.openScreen(player, gui);
ViciontGuiAPI.onAction("jugar", (p, id, accion) -> p.sendMessage("¡A jugar!"));
```

`updateScreen` cambia una pantalla abierta, `closeScreen` la cierra y `setOverlay` / `removeOverlay` ponen y quitan las del HUD o las que van encima de otra pantalla.

`GuiTarget`:

- `SCREEN`: una pantalla propia.
- `HUD`: siempre a la vista.
- `INVENTORY`: encima del inventario.
- `OVER`: encima de las pantallas de `.over("anvil", "chest_small", "pause", ...)`.
- `CONTAINER`: un inventario de verdad con tu diseño. Se abre con `openInventory(player, gui, inventario, titulo)`.

### Que salga en la interfaz

```java
ViciontGuiAPI.register(plugin, "mi_menu")
        .name("Mi menú").about("El menú principal")
        .opener(p -> abrir(p))      // el botón Abrir
        .sample(p -> crear(p));     // lo que se ve al diseñarla
```

Desde ahí se puede mover, cambiarle el tamaño, la opacidad, las animaciones, la letra, etc., y se aplica encima de lo que mande el plugin.

### Variables

Un valor que cambia no necesita mandar la gui otra vez: se pone `{variable}` en el texto, el color, la textura o la barra.

```java
ViciontGuiAPI.variable(plugin, "mana", "Maná del jugador", 10, p -> String.valueOf(mana(p)));
ViciontGuiAPI.globalVariable(plugin, "ronda", "Ronda del evento", 20, () -> String.valueOf(ronda));

ViciontGuiAPI.setVar(player, "monedas", "15");
String m = ViciontGuiAPI.getVar(player, "monedas");
```

El número es cada cuántos ticks se revisa; al cliente solo se manda si cambió. El mod ya trae otras, como `{jugador}`, `{vida}`, `{nivel}`, `{mundo}`, `{ping}`, `{hora}` y `{bossbar_vida}`: salen todas al elegir una variable.

`.showIf("{vida} < 6")` muestra algo solo cuando se cumple.

### Textos en pantalla

```java
GuiText.of("mision").text("&d&l¡Misión lista!\n&fAbre el menú {item:minecraft:book~12}")
        .position("topright").animation("derecha").background("#2b0047").seconds(8).send(player);

ViciontGuiAPI.editText(player, "mision", false, t -> t.text("&a¡Entregada!"));
ViciontGuiAPI.removeText(player, "mision");
```

Dentro del texto:

- `&a`, `&l`, `&#RRGGBB` colores y estilos.
- `&<rainbow+wave> ... &<>` efectos o borde de letra en una sola parte. Admite `fuerza=2`, `velocidad=0.5`, `repetir=3000` y `fuente=minecraft:alt`.
- `{img:textura~alto}` una imagen en medio del texto, animada si tiene `.mcmeta`. Dentro de un efecto también se mueve.
- `{item:id~alto}` un item.
- `50%palabra` más grande, `-30%palabra` más pequeña, `0%` normal.
- `[left]`, `[center]`, `[right]`, `[justify]` al empezar una línea.
- `{lang:clave~reserva|dato}` traducido al idioma del jugador.

`ViciontText.escape` deja como texto normal lo que escriba un jugador.

### Barras

```java
GuiElementBuilder.progressBar("mana", null, null, "{mana}", ProgressDirection.BOTTOM_TO_TOP)
        .size(8, 60).valueColors("#FF3355", "#55CCFF")
        .ghost("#80FFFFFF", 400).segments(5, 1, false)
        .low(0.2, GuiAnim.of("blink"));

GuiElementBuilder.ringBar("poder", "{poder}", "#B36BFF", 40, 5);
```

`.drag("volumen", 0, 100, 5)` deja que el jugador la arrastre y guarda el valor en esa variable. `ViciontBossBar` maneja una bossbar completa, con su lista de jugadores y su progreso.

### Rankings con cambio de puesto

```java
String filas = GuiRanking.create()
        .row("uuid1", "Ana").value(20).done()
        .row("uuid2", "Luis").value(12).me(true).done()
        .build();
ViciontGuiAPI.setGlobalVar("mi_top", filas);

GuiRanking.element("tabla", "{mi_top}", 120, 14, 16, 10,
        GuiElementBuilder.text("n", "{puesto}. {nombre}", "#FFFFFF", 1f, false),
        GuiElementBuilder.text("v", "{valor}", "#FFD76B", 1f, false));
```

El mod compara los ids y mueve cada fila a su puesto. Las formas de moverse son `slide`, `arc`, `jump`, `fade`, `flip`, `step` y `none`, y se eligen en la interfaz o con `.set("change", ...)`.

### Zonas con rueda

```java
GuiElementBuilder.scrollArea("lista", 160, 90).scrollBar(true);
GuiElementBuilder.text("linea1", "...", "#FFFFFF", 1f, false).inside("lista");
```

Con `.scrollBar(false)` baja igual con la rueda, sin barra. `.sideways()` la hace horizontal.

### Inventarios y ranuras

```java
GuiElementBuilder.slots("propios", "container", 0, 9, 3);  // los del inventario que se abre
GuiElementBuilder.slots("mochila", "player", 0, 9, 3);     // los del jugador
GuiElementBuilder.slots("barra", "hotbar", 0, 9, 1);

ViciontGuiAPI.slot(plugin, "anillo").name("Anillo").max(1).keepOnDeath(true).accepts(i -> esAnillo(i));
ItemStack anillo = ViciontGuiAPI.getSlot(player, "anillo");
GuiElementBuilder.customSlot("anillo", "anillo");
```

Cada grupo de slots es un objeto suelto: va donde quieras, con su textura o sin fondo. Lo que no se ponga, no se ve.

### Lo que hace un botón

```java
boton.onClick(GuiStep.sound("minecraft:ui.button.click"),
              GuiStep.var("pagina", "add", "1"),
              GuiStep.console("give {jugador} diamond"),
              GuiStep.open("otra_gui"));
```

`GuiStep.console` y los demás pasos del servidor no viajan al cliente. También se puede usar `action` con `onAction`, o el evento `GuiClickEvent`.

### Eventos: cuándo sale una gui

```java
ViciontGuiAPI.registerEvent(plugin, "boss_derrotado", "Cuando muere un boss");
ViciontGuiAPI.event(player, "boss_derrotado", Map.of("boss", "Reina Abeja"));
```

En la interfaz, **Cuándo sale** deja elegirlo. También puede salir siempre, al entrar, al morir, al reaparecer, al cambiar de mundo o con un comando, con espera, duración, mundos y permiso.

### Opciones del plugin

```java
GuiOptions op = ViciontGuiAPI.options(plugin).of("mi_menu")
        .addFlag("mostrar_boton", "Mostrar el botón", true, "En el inventario")
        .addNumber("filas", "Filas del top", 10, 3, 15, "")
        .addColor("color", "Color del título", "#B36BFF", "")
        .onChange(clave -> actualizar());

boolean boton = op.flag("mostrar_boton");
int filas = op.integer("filas");
```

Salen en la pestaña **Opciones** y se aplican al guardar.

### Items

```java
ViciontGuiAPI.items("Items de Mi Plugin", () -> misItems);   // Map<String, ItemStack>
ItemStack creado = ViciontGuiAPI.item("espada_viciont");      // uno creado en la interfaz
```

### Eventos de Bukkit

`GuiClickEvent`, `GuiCloseEvent`, `GuiKeyEvent`, `GuiSlotChangeEvent`, `GuiVariableChangeEvent`, `GuiOptionChangeEvent` y `GuiEditEvent`. Los de tecla y ranura se pueden cancelar.

## Nombres

**Al aparecer y desaparecer:** fade, zoom, grow, shrink, pop, slide_up, slide_down, slide_left, slide_right, edge_up, edge_down, edge_left, edge_right, drop, spin, swing, flip, unfold, stretch, shake, blink, flash.

**Todo el rato:** float, sway, pulse, heart, spin, swing, blink, breathe, shake, bounce, orbit, jelly, glow.

**Al pasar el cursor o pulsar:** grow, shrink, lift, push, right, tilt, shake, glow, fade, pulse.

**Bordes de letra:** normal, plain, xp, thick, glow, long, block.

**Efectos de letra:** rainbow, rainbow_full, gradient, gradient_move, color_pulse, shine, glimmer, fire, ice, neon, pulse, grow, size_wave, wave, bounce, shake, swing, spin, blink, breathe, typewriter, fade_in, drop_in, decode, glitch.

**Tamaño** (`scaleMode`): `game` sigue la escala de interfaz del jugador, `fixed` se ve igual en toda pantalla, `fit` se ajusta a la ventana, `pixel` usa píxeles exactos.

## Texturas animadas

Igual que los items del texture pack: la imagen con los cuadros uno debajo de otro y su `.png.mcmeta` al lado, con `frametime`, `frames` e `interpolate`.
