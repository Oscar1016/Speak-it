# Speakit (NeoForge 1.21.1)

Mod propio para **Minecraft Java Edition 1.21.1 (NeoForge)** pensado para jugar en servidor con amigos: cada vez que consigues un objeto nuevo de Minecraft vanilla, debes decir su nombre en voz alta en un idioma aleatorio para poder conservarlo.

---

## Archivos disponibles (elige uno)

En este repositorio se incluyen **dos versiones compiladas** listas para colocar en la carpeta `mods/` (tanto del servidor NeoForge 1.21.1 como del cliente):

| Archivo | Qué incluye | Cuándo usarlo |
| :--- | :--- | :--- |
| **[Speakit-NeoForge-1.21.1.jar](./Speakit-NeoForge-1.21.1.jar)** | Solo el mod **Speakit** | Si ya gestionas tus propios mods aparte o solo quieres añadir Speakit |
| **[Speakit + lifeoptimicer.jar](./Speakit%20%2B%20lifeoptimicer.jar)** | **Speakit** + **Borderless Window** + **JEI** + **MezzConfig** en un único `.jar` | Si quieres instalar todo de golpe en un solo archivo |

> [!IMPORTANT]
> Si utilizas **`Speakit + lifeoptimicer.jar`**, **no** pongas otro `.jar` de `JEI`, `Borderless Window` o `MezzConfig` suelto dentro de la carpeta `mods/`, ya que van integrados dentro del mismo archivo y NeoForge detectaría un mod duplicado al arrancar.

---

## Instalación

1. Instala **NeoForge 1.21.1** en el servidor y en el cliente de cada jugador.
2. Elige y descarga uno de los dos archivos:
   - [Speakit-NeoForge-1.21.1.jar](./Speakit-NeoForge-1.21.1.jar) *(solo Speakit)*
   - [Speakit + lifeoptimicer.jar](./Speakit%20%2B%20lifeoptimicer.jar) *(Speakit + Borderless + JEI)*
3. Coloca el archivo elegido dentro de la carpeta `mods/` del servidor y del cliente de cada jugador.

---

## Características principales

1. **Sin menús molestos ni libro al entrar**
   - Al entrar al mundo no pide idioma, dificultad, guía ni configuración previa de micrófono.
   - No entrega libros al entrar ni al reaparecer.

2. **Apagado por defecto + comandos `/speakit on` y `/speakit off`**
   - Al iniciar el servidor el mod permanece **desactivado** hasta que se habilite.
   - Un administrador (`/speakit on` / `/speakit off`) o la consola del servidor (`speakit on` / `speakit off`) puede activarlo o desactivarlo en cualquier momento.

3. **Solo objetos nuevos de Minecraft vanilla (castigo al primer fallo)**
   - Al activar con `speakit on`, guarda el inventario actual de cada jugador y no pregunta por lo que ya tenía.
   - Solo pregunta al obtener un objeto nuevo de Minecraft vanilla (`minecraft:...`).
   - **Sin segundas oportunidades:** si fallas o no respondes a tiempo, **el objeto se elimina inmediatamente en el primer fallo**.
   - Incluye un enfriamiento de **5 minutos** para no volver a preguntar enseguida por el mismo objeto.

4. **Idioma aleatorio + pronunciación automática**
   - Cada reto selecciona un idioma al azar entre los 29 idiomas compatibles con voz.
   - Nada más aparecer el objeto, reproduce automáticamente su pronunciación sin necesidad de instalar paquetes de voz en Windows (reproducción MP3 integrada mediante JLayer con caché local en `config/speakit/tts_cache/`).
   - El temporizador se pausa mientras descarga o carga el modelo de voz y mientras suena el audio inicial.

5. **Ajustes simplificados (`U`) con precisión obligatoria al 75%**
   - Pulsando **`U`** se abre la pantalla de ajustes con:
     - **Detectar micrófono**: lista los micrófonos detectados (OpenAL + JavaSound) con barra de nivel de voz en vivo.
     - **Precisión de la voz fija al `75%` obligatorio** (no modificable ni configurable por jugador).

---

## Controles

| Tecla | Acción |
| :---: | :--- |
| `U` | Abrir Ajustes (**Detectar micrófono** y ver la precisión obligatoria del `75%`) |
| `I` | Volver a escuchar la pronunciación del objeto |
| `K` | Escuchar la pronunciación más despacio |

---

## Comandos de servidor

- `speakit on` / `/speakit on` — Activa las preguntas por objetos nuevos (consola u operador, nivel 2).
- `speakit off` / `/speakit off` — Desactiva las preguntas y cancela cualquier reto activo.

---

## Código fuente

Todo el código fuente completo (`com.speakit`) se encuentra en `src/main/java/` y sus recursos en `src/main/resources/` (`assets/speakit/`, `data/speakit/`, `META-INF/neoforge.mods.toml`, `speakit.mixins.json`).

---

## Licencia

Distribuido bajo licencia MIT ([LICENSE](LICENSE)). Avisos de librerías de terceros incluidos en [THIRD_PARTY_NOTICES.txt](THIRD_PARTY_NOTICES.txt).
