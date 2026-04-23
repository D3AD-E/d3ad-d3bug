#Requires AutoHotkey v2.0
#SingleInstance Force

clicking := false

~Shift:: {
    global clicking
    clicking := !clicking
    if clicking {
        ToolTip("Auto-clicker ON")
        SetTimer(DoClick, 1000)
    } else {
        SetTimer(DoClick, 0)
        ToolTip("Auto-clicker OFF")
        SetTimer(HideTooltip, 1500)
    }
}

DoClick() {
    Click
}

HideTooltip() {
    ToolTip()
    SetTimer(HideTooltip, 0)
}
