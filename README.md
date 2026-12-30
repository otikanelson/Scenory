<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/logo/scenory-logo-light.svg">
  <img src="docs/logo/scenory-logo-dark.svg" alt="Scenory" height="72">
</picture>

A simple desktop studio for hand-drawn, frame-by-frame animation, made for short-form creators.

**Draw. Animate. Play. Export.**

![The Scenory editor](docs/screenshots/editor.png)

## What it does

- **Draw** with a pencil, eraser, line, rectangle and circle, in any size, colour and opacity
- **See the previous frame** in faint blue while you draw the next one
- **Manage frames**: add, duplicate, delete, and drag them into a new order
- **Undo and redo** everything, across all frames
- **Play** the animation at 6 to 30 frames a second, once or in a loop
- **Export** for TikTok, YouTube, WhatsApp, as a GIF, or as PNG pictures with a see-through background. Choose the shape, size, quality, repeats and frames, and watch the result before you save it
- **Learn it in half a minute** from the animated guide (F1)
- **Choose the wallpaper** on the start screen: sunset, moonlight, or a photo of your own
- **Save** to a single `.scenory` file. There is no database and nothing else to install

![The start screen](docs/screenshots/start.png)

![Exporting a video](docs/screenshots/export.png)

![The animated guide](docs/screenshots/guide.png)

## Download

**[Download Scenory for Windows](https://github.com/otikanelson/Scenory/releases/latest/download/Scenory-Setup.exe)** (64-bit Windows 10 or 11). Java is included.

Windows may say "Windows protected your PC", because the installer isn't signed yet. Choose **More info**, then **Run anyway**.

## Run it from the source

This also works on macOS and Linux. You need [Java 21](https://adoptium.net/temurin/releases/?version=21) or newer. Maven is included.

Windows:

```
.\mvnw.cmd clean javafx:run
```

macOS or Linux:

```
./mvnw clean javafx:run
```

The first start downloads JavaFX and takes a few minutes.

## Keyboard shortcuts

| Key | Does |
| --- | --- |
| P, E, L, R, C | Pencil, eraser, line, rectangle, circle |
| Shift while dragging | Even shapes and straight lines |
| [ and ] | Smaller and larger brush |
| N | New frame |
| Ctrl+D, Delete | Duplicate or delete the frame |
| Left, Right | Previous or next frame |
| Space | Play or stop |
| O | Show or hide the previous frame |
| Ctrl+Z, Ctrl+Y | Undo, redo |
| Ctrl+mouse wheel, Ctrl+0 | Zoom, fit to window |
| Ctrl+S, Ctrl+O, Ctrl+E | Save, open, export |
| F1 | The animated guide |

## How the code is organised

Everything is under `src/main/java/com/example/scenory`:

| Folder | What is in it |
| --- | --- |
| `controller` | The start screen and the editor, and moving between them |
| `drawing` | The page being drawn on, and turning frames into pictures |
| `commands` | Undo and redo |
| `model` | Project, scene and frame |
| `persistence` | `.scenory` files and the list of recent projects |
| `playback` | Playing the animation |
| `export` | MP4, GIF and PNG, including a small H.264 encoder |
| `view` | The canvas, export page, pop-ups, guide and panels |

A `.scenory` file is a zip with a `project.json` and one PNG for each frame.

Run the tests with `.\mvnw.cmd test`.

## Publishing a new version

Push a version number. GitHub then builds the Windows installer, checks that it opens, and publishes it. The download links always give the newest version.

```
git tag v1.0.1
git push origin v1.0.1
```

## Not there yet

- Fill tool
- Selecting and moving part of a drawing
- A signed installer, and versions for macOS and Linux
