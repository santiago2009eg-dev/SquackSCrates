# SquackSCrates — SQUACKS STUDIO

Sistema de crates, llaves y recompensas para Minecraft (Bukkit/Spigot/Paper **1.20 en adelante**, probado en el código contra la API 1.20.1; usa claves de sonido por texto y nombres de partículas con alias para funcionar también en 1.21.x).

## 1. Cómo convertir el ZIP en .jar con GitHub (sin instalar nada)

1. Descomprime este ZIP en tu PC. Verás las carpetas `src`, `.github`, el archivo `pom.xml`, etc.
   - Importante: la carpeta **`.github`** es oculta en algunos sistemas. Tiene que subirse también.
2. Crea un repositorio nuevo en GitHub (puede ser privado).
3. Sube **todo el contenido** de la carpeta descomprimida (arrastrar y soltar en *Add file → Upload files*). Asegúrate de que `pom.xml` quede en la raíz del repositorio y que exista `.github/workflows/build.yml`.
4. Ve a la pestaña **Actions** → *Build SquackSCrates*. Se ejecuta solo al subir; si no, pulsa *Run workflow*.
5. Cuando termine (≈1-2 min), entra en la ejecución y descarga el artefacto **SquackSCrates-jar**. Dentro está `SquackSCrates.jar`.
6. Copia `SquackSCrates.jar` a la carpeta `plugins/` del servidor y reinicia.

Si la compilación falla, copia el error del paso *Compilar con Maven* y envíalo para corregirlo.

Alternativa local: con Java 17 y Maven instalados, `mvn clean package` genera `target/SquackSCrates.jar`.

## 2. Primeros pasos en el servidor

1. `/sq menu` abre el panel administrativo (permiso `squackscrates.admin`).
2. Mira el bloque que será la crate y usa `/sq setcrate <crate>` (o el botón brújula del editor).
3. `/sq start <crate>` te da una llave. Clic derecho sobre la crate con la llave en la mano para abrirla; clic izquierdo = vista previa.
4. Las 6 crates de ejemplo (`comun`, `elite`, `legendaria`, `mitica`, `evento`, `navidad`) ya traen llaves y recompensas.

## 3. Comandos (prefijo `/sq`, alias `/squackscrates`, `/sqc`)

| Comando | Descripción |
|---|---|
| `/sq help` | Muestra los comandos |
| `/sq menu` | Panel administrativo GUI |
| `/sq start [crate]` | Llave personal (crate y cantidad por defecto en `config.yml` → `general.start`) |
| `/sq give <jugador> <crate> <cantidad>` | Entrega llaves |
| `/sq keys [jugador]` | Consulta llaves |
| `/sq claim` | Reclama llaves pendientes (inventario lleno) |
| `/sq keyall` | KeyAll en este servidor (usa `keyall.yml`) |
| `/sq keyall global` | KeyAll en toda la network (Redis) |
| `/sq keyall personal <jugador>` | KeyAll a un jugador |
| `/sq keyall reload` | Recarga `keyall.yml` |
| `/sq create <crate>` · `delete` · `edit` | Gestión de crates |
| `/sq setcrate <crate>` | Ubicación (bloque al que miras) |
| `/sq preview <crate>` | Vista previa |
| `/sq stars <crate> <1-5>` | Estrellas |
| `/sq rewards <crate>` | Editor de recompensas |
| `/sq hologram <crate>` | Editor de holograma |
| `/sq reload` · `/sq save` | Recargar / guardar con respaldo en `backups/` |

Todos tienen autocompletado. El permiso que exige cada subcomando se puede cambiar en `permissions.yml`.

## 4. Permisos (todos independientes, sin herencia)

`squackscrates.admin`, `.give`, `.keyall`, `.reload`, `.create`, `.delete`, `.preview` (por defecto: todos), `.open` (por defecto: todos), `.skipanimation`, `.stars`, `.rewards`.
Extras que añadí: `.start`, `.keys` (por defecto: todos), `.edit`, `.setcrate`, `.hologram`.

## 5. Archivos de configuración

`config.yml`, `crates.yml`, `keys.yml`, `rewards.yml`, `animations.yml`, `sounds.yml`, `messages.yml`, `permissions.yml`, `keyall.yml`, `holograms.yml`, y `data.yml` (llaves pendientes, historial, estadísticas; lo gestiona el plugin).
Todo lo editable desde el menú se guarda solo en estos archivos y se aplica sin reiniciar. También puedes editarlos a mano y usar `/sq reload`.

### Recompensas a mano (rewards.yml)
Formato simple: `material`, `amount`, `name`, `lore`, `enchants`, `weight`, `rarity`, `commands`, `give-item`, `message`, `broadcast`.
La probabilidad real es `peso / suma de pesos` y es la que muestran la vista previa y el editor.
Recompensas por comando (dinero, rangos, etc.): `give-item: false` + `commands: ["eco give %player% 1000"]` (el comando depende de tus plugins; usa `%player%`).

### Colores
Admite `&a`, `&#RRGGBB` y degradados `<gradient:#00C6FF:#0072FF>&lTEXTO</gradient>`.

## 6. Qué incluye

- Crates ilimitadas con nombre HEX/degradado, material, descripción, estrellas 1–5, rareza, llave, animación, efectos propios, sonidos propios, holograma, ubicación, estado.
- Llaves firmadas con HMAC (secreto único generado en `config.yml → security.secret`) guardadas en datos persistentes, no por nombre/lore. Modo opcional de llaves únicas (`security.unique-keys`) que registra cada llave usada, y de llaves ligadas al jugador.
- Panel GUI completo (13 apartados), con formularios por chat, paginación, confirmaciones y guardado automático.
- Añadir objeto como recompensa desde el inventario (mano, cursor o Shift+clic en tu inventario) conservando todo el ItemStack.
- Selección ponderada con `SecureRandom`; el premio se decide **antes** de la animación.
- 8 animaciones: ruleta, selector giratorio, energía, ascenso, rayos de luz, explosión, presentación y mítica; con duración, velocidad, títulos, barra de progreso, partículas y opción de saltar (agacharse o botón).
- 11 formas de partículas (círculo, hélice, esfera, anillos, tornado, estrella, lluvia, cúpula, vórtice, ráfaga, rayo) con cualquier tipo de partícula del servidor, más fuegos artificiales, rayos, pociones y efectos por rareza. Presupuesto de partículas por tick y efectos permanentes solo si hay jugadores cerca (anti-lag).
- 6 rarezas con color, partícula, sonido, anuncios globales y efectos propios.
- KeyAll local / global / personal con cuenta regresiva, anuncio, sonido, historial, entregas pendientes si el inventario está lleno, programación automática y control anti-duplicados por ID de evento y por jugador.
- Hologramas propios (armor stands) y soporte opcional de DecentHolograms (se detecta solo; si no está, no pasa nada).
- Protecciones: aperturas simultáneas, desconexión durante la animación (el premio se entrega igual), cierre del servidor (se entregan los premios en curso), menús que no se pueden vaciar, items de presentación que nadie puede recoger, crates a prueba de explosiones y de rotura.

## 7. Limitaciones y notas honestas

- **No pude compilar ni probar este plugin en un servidor real** dentro de mi entorno (sin acceso al repositorio de la API de Spigot). Revisé la sintaxis y la lógica, pero es posible que la primera compilación en GitHub muestre algún error de tipos o que haya detalles por pulir al probarlo en vivo. Si algo falla, envíame el error o el log y lo corrijo.
- **KeyAll global** funciona con **Redis** (cliente propio incluido, sin librerías extra): actívalo en `config.yml → network` y usa el mismo canal en todos los servidores, cada uno con su `server-name`. No implementé BungeeCord/Velocity plugin messaging ni una API HTTP.
- En el holograma compartido no se puede mostrar un dato distinto por jugador: la línea "Llaves del jugador" se muestra en la **action bar** de cada jugador al acercarse a la crate.
- Los sonidos se configuran con la clave con puntos (`entity.player.levelup`) para funcionar en todas las versiones.
- Los nombres de partículas cambiaron entre 1.20.x y 1.21; el plugin traduce los alias más comunes (`TOTEM`↔`TOTEM_OF_UNDYING`, `ENCHANTMENT_TABLE`↔`ENCHANT`, etc.).
- Las recompensas creadas desde el GUI se guardan como ItemStack serializado; si migras entre versiones muy distintas del juego, revisa que los items sigan existiendo.
- Las llaves apilables se protegen con firma (no se pueden falsificar), pero la duplicación por bugs de otros plugins o del servidor solo se puede detectar al usarse en el modo `unique-keys: true`.

SQUACKS STUDIO
