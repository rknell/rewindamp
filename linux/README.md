# Mixarr for Linux

Mixarr is a standalone Linux desktop player. It uses the same Mixarr session, music library and podcast archive as Android. The desktop package includes a Java 17 runtime and uses FFmpeg for decoding, PulseAudio or PipeWire for output, the desktop keyring for sessions, and MPRIS for media keys and desktop sound controls.

## Install

Download the x86-64 `.AppImage` from [GitHub Releases](https://github.com/rknell/rewindamp/releases/latest).
Open it in **Gear Lever** and choose **Move to App Menu** to integrate it. Gear Lever reads the
update source from the file and checks the latest stable release of `rknell/rewindamp`.
Enable **Check updates on system startup** in Gear Lever’s preferences for login notifications,
then apply available updates in Gear Lever. If you have the earlier Debian edition, close it
before opening the AppImage so the new copy can open your existing library.

You can also mark the AppImage executable and run it directly. On systems without working
FUSE, pass `--appimage-extract-and-run`. The AppImage includes Java. It uses your system’s
`ffmpeg` for decoding and `pacat` for audio output, via PulseAudio or PipeWire. On Ubuntu and
Linux Mint those commands are provided by `ffmpeg` and `pulseaudio-utils`. Install them once
if missing. `secret-tool` enables keyring sign-in storage, and Python with PyGObject enables
MPRIS media keys. Try **Demo** to verify playback with generated audio.

When signed out, the app opens with **Sign in to Mixarr**. Enter your server address, username and password to open the player, or choose **Try Demo**. A saved Mixarr session opens the player automatically. Signing out returns to the sign-in screen. **Search online** opens track requests with the same session. With no active Secret Service keyring, connections work for the current run and require a new sign-in after exit. Use a session with a trusted keyring to keep your sign-ins.

If Mixarr rejects your saved session with HTTP 401, the Linux player stops sending requests with that session and brings the sign-in screen forward. Sign in to the same account to resume syncing queued history. Desktop copies and saved queues stay on this computer.

The first music download requests up to 10,000 tracks at once and shows **Initial download… please wait**, a progress bar, and the bytes received. If the server provides a response size, progress shows received/total bytes; otherwise it shows bytes received with an indeterminate bar. Larger libraries continue automatically, and cached refreshes use batches of 1,000. Music appears as each batch arrives. Complete saved libraries appear immediately on later launches; refresh keeps them visible until the new collection is ready. Whole-view queue/download actions wait for the complete list, while individual tracks are available immediately.

Use **Queue** for either saved queue. Click a track to append it, use **Select multiple** and the **⋮** menu for bulk operations, and drag the right-hand handle to reorder queue entries and playlist tracks. Context menus and Enter work from the keyboard. Turn the letter wheel with the mouse wheel, a drag, or the Up and Down keys. Use **EQ** to show or hide the equalizer panel. Click the display clock to switch between elapsed and remaining time. Drag the gold title rails to move the window; double-click them to maximize or restore. The skin includes minimize, maximize/restore and close buttons at the top right, and all window edges and corners can be dragged to resize. Minimize the window or use **Settings → Close to system tray** to keep listening. Closing the window normally stops playback.

Desktop copies, metadata and queues are private to the Linux user and account under `${XDG_DATA_HOME:-~/.local/share}/rewindamp`. The AppImage uses the same storage and keyring entries as the earlier Debian package. Removing a desktop copy leaves the server file intact. Podcast downloads default to unmetered networks as reported by NetworkManager. If a setup has no metering information, enable **Allow metered downloads** explicitly to download copies.

## Keyboard shortcuts

| Keys | Action |
| --- | --- |
| Space | Play or pause |
| Left / Right | Seek back or forward 5 seconds in music, or back 15 / forward 30 seconds in podcasts |
| Ctrl+Left / Ctrl+Right | Previous or next track or episode |
| Ctrl+Minus / Ctrl+Equals | Volume down or up |
| Ctrl+F | Focus music search |

Text fields, menus and focused controls retain their usual keyboard behavior. Up and Down
still navigate the library and letter wheel, and Enter opens or queues the selected row.

## Build and test

Run from the checkout root with JDK 17, curl, and the host playback dependencies installed.

```sh
./linux/build.sh --run
./linux/build.sh --package
```

Packaging uses a desktop JDK with `jpackage`, `squashfs-tools` and `zsync`. Run it on an
x86-64 Linux host. The build downloads pinned AppImage tools and writes the AppImage,
update metadata and checksums to `linux/build` using the Android source version.

The integration check uses the same disposable Jellyfin container and Rewindamp podcast fixture as Android, plus generated audio and a disposable PulseAudio or PipeWire sink. It requires Docker, Python 3 and FFmpeg. To run only the self-contained tests without Docker, use `./linux/build.sh --test` with the same sink.

```sh
sink_module=$(pactl load-module module-null-sink sink_name=rewindamp_test)
PULSE_SINK=rewindamp_test ./scripts/integration-test.sh --linux
pactl unload-module "$sink_module"
```

With a graphical desktop available, check signed-out startup, failed sign-in, Demo, sign-out and saved-session restoration after building the tests:

```sh
java -ea -cp 'linux/build/tests:linux/build/input/*' dev.rewindamp.DesktopStartupTest
```

This check uses temporary storage and injected synthetic sessions without accessing the desktop keyring or production services.

See the [parity checklist](../docs/client-parity.md) before changing server contracts, playback behavior or platform adapters.
