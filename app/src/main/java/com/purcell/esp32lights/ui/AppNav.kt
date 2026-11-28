package com.purcell.esp32lights.ui

enum class Route(val path: String) {
    YARD("yard"),
    SCENES("scenes"),
    STUDIO("studio"),
    FENCE("fence"),
    SCHEDULE("schedule"),
    DEVICE("device/{chipId}"),
}
