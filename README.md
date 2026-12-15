# Next Legend — gestor de fútbol offline (Android, Kotlin + Compose)

Juego de gestión de fútbol que funciona **sin internet**. Lo único que usa conexión es el anuncio,
y aparece **un intersticial cada 6 partidos tuyos**.

## Cómo abrirlo
1. Abre esta carpeta con **Android Studio** (Ladybug o más nuevo). Sincroniza Gradle.
2. Ejecuta el módulo `app` en un emulador o teléfono.

## Qué incluye
- 4 divisiones de 10 equipos, ascensos y descensos, temporada de 18 jornadas + copa de 32 equipos.
- Plantilla, formaciones, estilos de juego, alineación manual y cambios automáticos.
- Mercado: fichajes con contraoferta, agentes libres, ofertas por tus jugadores, renovaciones.
- Finanzas: taquilla (precio de entradas), sueldos, patrocinadores, premios.
- Entrenamiento, cantera (nuevas promesas cada temporada), ojeadores y estadio.
- Objetivos de la directiva: si baja la confianza a 0 te despiden.
- Guardado automático local (`filesDir/career.sav`).
- Todos los nombres de clubes y jugadores son inventados.

## Anuncios (AdMob)
- La lógica vive en `Game.kt` (`matchesSinceAd`, `adEvery = 6`, `acknowledgeAd()`) y se usa en `MainActivity.kt`.
- El contador **solo se reinicia cuando el anuncio realmente se mostró**. Sin internet no hay anuncio,
  el juego sigue normal y se reintenta en el partido siguiente.
- Los IDs que trae el proyecto son los **de prueba de Google**. Antes de publicar cambia:
  - `AndroidManifest.xml` → `com.google.android.gms.ads.APPLICATION_ID`
  - `MainActivity.kt` → `AdManager.AD_UNIT_ID`
- Si publicas en Google Play, declara los anuncios en la ficha y la política de privacidad.

## Estructura
- `engine/` — Kotlin puro (sin Android): simulación, economía, calendario. Se puede probar en cualquier JVM.
  `engine/src/check/kotlin/SimCheck.kt` es el programa de verificación que usé (calibración de partidos,
  regla de anuncios, guardado, fichajes, 20 temporadas).
- `app/` — interfaz Jetpack Compose, ViewModel con guardado y AdMob.

## Compilar el APK sin PC (GitHub Actions)
1. Sube este proyecto a un repositorio de GitHub (rama `main`).
2. Entra a la pestaña **Actions** → **Compilar APK** → si no arrancó sola, **Run workflow**.
3. Cuando termine (unos 5-10 min), abre la ejecución y descarga **NextLegend-apk** (es un zip con `app-release.apk`).
4. En el celular Android: abre `app-release.apk` e instálalo (permite "instalar apps de orígenes desconocidos" si lo pide).

## Eventos y consola (doble XP, etc.)
- `events.json` (raíz del repositorio) lo lee el juego cuando tiene internet; sin conexión usa la última copia guardada.
- `admin/index.html` es la consola: crea, programa y elimina eventos y los publica editando `events.json`.
  Funciona con un token fine-grained de GitHub limitado a este repositorio (permiso *Contents: Read and write*).
- Tipos: `training_xp`, `gate_income`, `prize_money`, `transfer_discount` y `announcement`. Los efectos solo afectan al club del jugador.
