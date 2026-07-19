' run_server_hidden.vbs
' Place a shortcut to this file in:
'   shell:startup
' (Win+R, type shell:startup, Enter, then drop a shortcut to this .vbs there)
'
' It launches the server with no visible console window, so it just runs
' quietly in the background after you log in.
'
' Edit JAR_PATH below to point at your built server (see autostart/README.md).

Set WshShell = CreateObject("WScript.Shell")
' Point this at the "out" folder produced by build.sh (contains com\remote\server\*.class)
CLASSES_DIR = "C:\RemoteControlServer\out"
WshShell.Run "javaw -cp """ & CLASSES_DIR & """ com.remote.server.Server", 0, False
