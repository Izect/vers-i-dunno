package com.module.notelycompose.material

import androidx.compose.runtime.Immutable
import kotlinx.datetime.Clock

@Immutable
data class MaterialItem(
    val id: Long = 0,
    val materialName: String,
    val length: Float,
    val width: Float,
    val height: Float = 0f,
    val thickness: Float = 0f,
    val timestamp: Long = Clock.System.now().toEpochMilliseconds()
) {
    val effectiveHeightOrThickness: Float
        get() = if (height > 0f) height else thickness

    val volume: Float
        get() = length * width * effectiveHeightOrThickness

    fun toFormattedString(): String {
        val lines = mutableListOf<String>()
        lines.add("Material: $materialName")
        lines.add("Length: $length")
        lines.add("Width: $width")
        if (height > 0f) {
            lines.add("Height: $height")
        }
        if (thickness > 0f) {
            lines.add("Thickness: $thickness")
        }
        if (volume > 0f) {
            lines.add("Volume: $volume")
        }
        return lines.joinToString("\n")
    }
}
