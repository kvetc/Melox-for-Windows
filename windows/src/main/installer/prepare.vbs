Sub MeloxDetectInstallDir()
    On Error Resume Next
    If Session.Property("Installed") = "" And Session.Property("JP_UPGRADABLE_FOUND") = "" Then Exit Sub

    Dim registry, roots, root, keyPath, keys, key, name, location, bestLocation
    Set registry = GetObject("winmgmts:{impersonationLevel=impersonate}!\\.\root\default:StdRegProv")
    roots = Array(&H80000002, &H80000001)
    bestLocation = ""

    For Each root In roots
        keyPath = "SOFTWARE\Microsoft\Windows\CurrentVersion\Uninstall"
        If registry.EnumKey(root, keyPath, keys) = 0 And IsArray(keys) Then
            For Each key In keys
                name = ""
                location = ""
                registry.GetStringValue root, keyPath & "\" & key, "DisplayName", name
                If name = "Melox for Windows" Then
                    registry.GetStringValue root, keyPath & "\" & key, "InstallLocation", location
                    If location <> "" Then bestLocation = location
                End If
            Next
        End If
    Next

    If bestLocation <> "" Then
        Session.Property("INSTALLDIR") = bestLocation
    End If
End Sub

Sub MeloxCloseRunningApp()
    On Error Resume Next
    Dim processes, process, deadline
    Set processes = RunningMeloxProcesses()
    For Each process In processes
        process.CloseMainWindow()
    Next

    deadline = Now + (5.0 / 86400.0)
    Do While RunningMeloxProcesses().Count > 0 And Now < deadline
        WScript.Sleep 200
    Loop

    If RunningMeloxProcesses().Count > 0 Then
        Dim shell
        Set shell = CreateObject("WScript.Shell")
        shell.Run "taskkill.exe /IM ""Melox for Windows.exe"" /T /F", 0, True
    End If
End Sub

Function RunningMeloxProcesses()
    Dim service
    Set service = GetObject("winmgmts:\\.\root\cimv2")
    Set RunningMeloxProcesses = service.ExecQuery("SELECT ProcessId, ParentProcessId, Name FROM Win32_Process WHERE Name = 'Melox for Windows.exe'")
End Function
