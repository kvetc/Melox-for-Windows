Dim shell, fso

Sub MeloxFinish()
    Dim installDir, target
    Set shell = CreateObject("WScript.Shell")
    Set fso = CreateObject("Scripting.FileSystemObject")
    installDir = Session.Property("INSTALLDIR")
    If Right(installDir, 1) <> "\" Then installDir = installDir & "\"
    target = installDir & "Melox for Windows.exe"

    If Session.Property("MELOX_DESKTOP_SHORTCUT") = "1" Then
        CreateShortcutIfMissing shell.SpecialFolders("Desktop") & "\Melox for Windows.lnk", target, installDir
    End If
    If Session.Property("MELOX_START_MENU_SHORTCUT") = "1" Then
        CreateShortcutIfMissing shell.SpecialFolders("Programs") & "\Melox for Windows.lnk", target, installDir
    End If
    If Session.Property("MELOX_LAUNCH") = "1" And fso.FileExists(target) Then
        shell.Run Chr(34) & target & Chr(34), 1, False
    End If
End Sub

Sub CreateShortcutIfMissing(path, targetPath, workingDirectory)
    If fso.FileExists(path) Then Exit Sub
    Dim link
    Set link = shell.CreateShortcut(path)
    link.TargetPath = targetPath
    link.WorkingDirectory = workingDirectory
    link.IconLocation = targetPath & ",0"
    link.Save
End Sub
