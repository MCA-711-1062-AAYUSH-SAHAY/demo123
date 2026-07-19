# controller_keyboard_mouse

Control your PC's mouse and keyboard from your phone, over your local network,
using a Termux Java console app. No GUI, no cloud, no external dependencies -
just two small Java programs talking over your LAN.

```
+----------------------+        LAN (UDP discovery + TCP control)        +-------------------------+
|  PHONE (Termux)       |  -------------------------------------------->  |  PC (Windows/Mac/Linux)  |
|  client/  Client.java |  <--------------------------------------------  |  server/  Server.java    |
|  console app           |                                                |  runs at system startup  |
+------------------------+                                                +---------------------------+
```

## What you get

- **server/** - a Java app that runs on the PC, starts at login, listens for
  the phone, and turns commands into real mouse moves / clicks / keystrokes
  via `java.awt.Robot`.
- **client/** - a Java console app for Termux that scans the LAN, shows
  `Host @ IP` entries, connects to the one you pick, and gives you two
  control regions: **MOUSE** and **KEYBOARD**.

## 1. Set up the server (on the PC)

The server runs the same way everywhere (`java.awt.Robot`), but the
build/run *commands* differ because Windows doesn't have `sh` by default.
You need a **JDK** (not just a JRE) to build - running it afterward only
needs `java`.

On first run it creates a config file with a random **auth token** and
prints it to the console - you'll type this once on the phone. It listens
on UDP `47001` (LAN discovery) and TCP `47002` (control connection).

### Windows

```bat
:: 1. Install a JDK if you don't have one (winget example):
winget install EclipseAdoptium.Temurin.21.JDK

:: 2. Build and run
cd controller_keyboard_mouse\server
build.bat
run.bat
```
Keep the printed token. SmartScreen/your antivirus may flag an unsigned
`java`/`javaw` process doing input automation - that's expected for any tool
that moves the mouse programmatically (same as TeamViewer/Synergy); allow it.

**Autostart**: edit the path in `server\autostart\run_server_hidden.vbs` to
point at your `out` folder, then put a shortcut to that `.vbs` file in
`shell:startup` (Win+R -> type `shell:startup` -> Enter -> drop the
shortcut there). It launches `javaw` with no visible console window.

### macOS

```sh
# 1. Install a JDK if needed (Homebrew example):
brew install openjdk@21

# 2. Build and run
cd controller_keyboard_mouse/server
./build.sh
./run.sh
```
Keep the printed token. The **first time** `Robot` tries to move the mouse,
macOS will prompt for Accessibility permission for `java` - go to
**System Settings -> Privacy & Security -> Accessibility** and enable it,
or the server will run but input control will silently do nothing.

**Autostart**: edit the path in
`server/autostart/com.user.remotecontrolserver.plist`, then:
```sh
cp server/autostart/com.user.remotecontrolserver.plist ~/Library/LaunchAgents/
launchctl load ~/Library/LaunchAgents/com.user.remotecontrolserver.plist
```

### Linux

```sh
# 1. Install a JDK if needed (Debian/Ubuntu example):
sudo apt install default-jdk

# 2. Build and run
cd controller_keyboard_mouse/server
./build.sh
./run.sh
```
Keep the printed token. `Robot` needs an active graphical session
(X11/Wayland `DISPLAY`) - this works automatically once you're logged into
a desktop.

**Autostart**: edit the path in
`server/autostart/remote-control-server.service`, then:
```sh
mkdir -p ~/.config/systemd/user
cp server/autostart/remote-control-server.service ~/.config/systemd/user/
systemctl --user daemon-reload
systemctl --user enable --now remote-control-server.service
loginctl enable-linger $USER   # optional: lets it start before you log in over SSH
```

## 2. Set up the client (in Termux)

```sh
pkg install openjdk-21      # any reasonably recent JDK works
cd controller_keyboard_mouse/client
./activate
```

`./activate` builds on first run, then this is what you'll see:

```
Remote Control - controller_keyboard_mouse
scanning lan for hosts...

    * Host1 @ 192.168.1.12
    * Host3 @ 192.168.1.34
    * Host5 @ 192.168.1.50

Give ip to remote into => 192.168.1.34
(detected OS: Windows)
Enter auth token shown on the PC: 9F3A0C1B2E4D
Connected to Host3 (Windows). Entering control mode.
```

(If the OS couldn't be auto-detected from the scan reply, you'll instead be
asked `any idea (win:0,mac:1,lin:2) :` - this only affects local key-mapping
choices, not the connection itself.)

If the scan finds nothing (some networks block broadcasts), it'll let you
type the PC's IP manually instead.

## 3. Using it - the two regions

Once connected the terminal goes into raw input mode - every key you press
is read instantly, no Enter needed.

```
Ctrl+T  = switch MOUSE <-> KEYBOARD region
Ctrl+G  = show help again
Ctrl+Q  = quit / disconnect

MOUSE region:
  arrows / wasd   move the cursor        (Shift = bigger steps)
  Enter / space / f   left click           r = right click   m = middle click
  , / .           scroll up / down       [ / ]  = decrease/increase mouse speed
  v               toggle left-button drag (move while held, press v again to release)

KEYBOARD region:
  type normally - every character is sent and typed on the PC,
  including Enter, Backspace, Tab, Esc, arrow keys, and Ctrl+<letter>
  shortcuts (Ctrl+C, Ctrl+V, Ctrl+Z, ...).
```

**About caps lock**: there's no special caps-lock code anywhere - Termux's
own keyboard/IME already applies caps lock and shift before your keystroke
reaches the app, so if you type a capital `A`, the app sees the character
`A`, and presses Shift+A on the remote PC. Caps lock "just works" because of
that, no extra wiring needed.

## Protocol (for reference / extending)

Discovery is UDP broadcast on port `47001`:
```
phone -> pc : "RC_DISCOVER_REQUEST"
pc -> phone : "RC_DISCOVER_RESPONSE|<hostname>|<osCode>|<controlPort>"
              osCode: 0=windows, 1=mac, 2=linux
```

Control is plain-text, line-delimited TCP on port `47002`:
```
AUTH:<token>                                         -> OK | AUTH_FAIL | BUSY
MOVE:<dx>:<dy>                                        (relative mouse move)
CLICK:<L|R|M>                                         (click + release)
DOWN:<L|R|M>  /  UP:<L|R|M>                            (press / release - drag support)
SCROLL:<amount>                                        (+ = down, - = up)
KEY:<vkCode>:<shift0|1>:<ctrl0|1>:<alt0|1>:<meta0|1>   (tap a key with modifiers)
PING                                                   -> PONG
BYE                                                    (clean disconnect)
```
`vkCode` values are standard `java.awt.event.KeyEvent.VK_*` integers - see
`client/src/com/remote/client/KeyMapper.java` for the character mapping
table (assumes US QWERTY for symbol keys).

## Security notes

- This deliberately has **no encryption** - it's meant for trusted home/LAN
  use only. Don't expose port `47002`/`47001` to the internet (no port
  forwarding!).
- The random **auth token** in `~/.remote-control-server/config.properties`
  stops other devices on the same LAN/Wi-Fi from connecting and taking over
  your mouse/keyboard without it.
- Only one phone can be "in control" at a time - others get a `BUSY`
  response until the first disconnects.
- If you ever suspect the token leaked, delete the config file and restart
  the server - it'll generate a fresh one.

## Project layout

```
controller_keyboard_mouse/
  server/
    src/com/remote/server/   Server.java, ClientHandler.java, InputController.java,
                              DiscoveryResponder.java, ConfigManager.java, Protocol.java
    build.sh  run.sh          (macOS / Linux)
    build.bat run.bat         (Windows)
    autostart/                per-OS startup configs (see above)
  client/
    src/com/remote/client/   Client.java, LanScanner.java, RawConsole.java,
                              KeyMapper.java, Protocol.java
    build.sh  activate
  README.md
```
