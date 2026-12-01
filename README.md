# Speakit (NeoForge 1.21.1)

**Speakit es un remake de SayIt, del creador SpicesFire**, adaptado para jugar en servidor con amigos en **Minecraft Java Edition 1.21.1 (NeoForge)**.

---

## Archivo listo para jugar

- **`Speakit-NeoForge-1.21.1.jar`** — Colócalo en la carpeta `mods/` del **servidor NeoForge 1.21.1** y en el **cliente** de cada jugador.

---

## Características principales

1. **Sin menús ni libro al entrar o reaparecer**
   - Al entrar al mundo no pregunta idioma, dificultad, guía ni micrófono.
   - No entrega ningún libro al entrar ni al reaparecer.

2. **Apagado por defecto + comandos `/speakit on` y `/speakit off`**
   - Al iniciar el servidor, el mod empieza **apagado** (no pregunta nada).
   - Un administrador (`/speakit on` / `/speakit off`) o la **consola/terminal del servidor** (`speakit on` / `speakit off`) puede activarlo o desactivarlo en cualquier momento.

3. **Solo objetos nuevos de Minecraft vanilla (enfriamiento de 5 minutos)**
   - Al activar el mod con `speakit on`, guarda una instantánea del inventario actual de cada jugador: **no** pregunta por los objetos que ya tenían.
   - Solo pregunta al recoger un **ítem nuevo de Minecraft vanilla** (`minecraft:...`), ignorando objetos añadidos por otros mods.
   - Si ya te preguntó por un objeto (por ejemplo, una mesa de crafteo), coger otro igual no hace nada durante **5 minutos**; pasados 5 minutos, si vuelves a cogerlo, te preguntará de nuevo.
   - Eliminados el modo examen periódico, las preguntas tipo test, los biomas, las criaturas, comercios, frases aleatorias y charlas automáticas.

4. **Idioma aleatorio + pronunciación automática sin instalar nada en Windows**
   - Cada reto elige automáticamente un idioma al azar entre los 29 idiomas compatibles con voz.
   - Nada más aparecer el objeto, reproduce automáticamente su pronunciación en ese idioma sin instalar paquetes de voz en Windows (reproducción MP3 integrada con **JLayer** y caché local en `config/speakit/tts_cache/`, con respaldo al sistema).
   - El temporizador se pausa mientras descarga o carga el modelo de voz y mientras suena la pronunciación inicial.
   - Lectura en **Pinyin** por defecto para chino, comparación tolerante para chino/cantonés, umbral mejorado para micrófonos bajos en Whisper y precarga automática de japonés.

5. **Ajustes simplificados (`U`) y por jugador**
   - Pulsando **`U`** se abre la pantalla de ajustes con únicamente:
     - **Detectar micrófono**: lista todos los micrófonos detectados (OpenAL + JavaSound) con barra de sonido en vivo y botón para volver a detectar.
     - **Precisión de la voz (`30%` – `100%`)**: deslizador independiente para cada jugador sin necesitar permisos de operador.
     - **Idioma aleatorio (`SÍ` / `NO`)**.
   - Incluye en pantalla el crédito: *"Speakit es un remake de SayIt, del creador SpicesFire"*.

---

## Controles

| Tecla | Acción |
|---|---|
| `U` | Abrir Ajustes (**Detectar micrófono**, **Precisión de la voz**, **Idioma aleatorio**) |
| `I` | Volver a escuchar la pronunciación del objeto |
| `K` | Escuchar la pronunciación más despacio |

*(Se han eliminado las teclas `Y` y `B`.)*

---

## Comandos de servidor

- `speakit on` / `/speakit on` — Activa las preguntas por objetos nuevos (consola u operador, nivel 2).
- `speakit off` / `/speakit off` — Desactiva las preguntas y cancela cualquier reto activo.

---

## Código fuente

Todo el código fuente completo del mod (`com.speakit`) está en `src/main/java/` y sus recursos en `src/main/resources/` (`assets/speakit/`, `data/speakit/`, `META-INF/neoforge.mods.toml`, `speakit.mixins.json`).

---

## Licencia y créditos

- **Speakit es un remake de SayIt**, creado originalmente por **SpicesFire** ([github.com/SpicesFire/SayIt](https://github.com/SpicesFire/SayIt)), bajo licencia **MIT** (`LICENSE`).
- Avisos de librerías de terceros en `THIRD_PARTY_NOTICES.txt` (`Vosk`, `whisper-jni` / `whisper.cpp`, `Kuromoji`, `JLayer`, Unicode Unihan y CMUdict).
