package com.danjolabs.goyo.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.toArgb
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/** An area's colour as picked, 0xRRGGBB; saved as "#2563eb". [GoyoColors.area] is the colour it is drawn in. */
@Serializable(with = AreaColorSerializer::class)
@JvmInline
value class AreaColor(val rgb: Int) {
    constructor(color: Color) : this(color.toArgb() and 0xFFFFFF)

    val color: Color get() = Color(0xFF000000L or rgb.toLong())

    override fun toString(): String = "#%06x".format(rgb)

    /** The name of one of the [Choices]; the code of any other colour. */
    val name: String get() = Names[this] ?: toString()

    /**
     * The colour with its lightness held where a small dot stays visible (3:1 or more) on the theme's background. Any
     * colour can be picked, and one colour serves both themes. The hue is kept.
     */
    internal fun shade(dark: Boolean): Color {
        val lab = color.convert(ColorSpaces.Oklab)
        val lightness = if (dark) maxOf(lab.red, DARK_MIN) else minOf(lab.red, LIGHT_MAX)
        return if (lightness == lab.red) {
            color
        } else {
            Color(
                lightness,
                lab.green,
                lab.blue,
                1f,
                ColorSpaces.Oklab,
            ).convert(ColorSpaces.Srgb)
        }
    }

    companion object {
        private const val LIGHT_MAX = 0.62f
        private const val DARK_MIN = 0.7f

        val Blue = AreaColor(0x2563EB)
        val Gray = AreaColor(0x737373)
        val Brown = AreaColor(0x92400E)
        val Green = AreaColor(0x16A34A)
        val Purple = AreaColor(0x9333EA)

        /** The names of [Choices], for screen readers. */
        private val Names = linkedMapOf(
            Blue to "Blue",
            Gray to "Gray",
            Brown to "Brown",
            Green to "Green",
            Purple to "Purple",
            AreaColor(0x0D9488) to "Teal",
            AreaColor(0xEA580C) to "Orange",
            AreaColor(0xDB2777) to "Pink",
            AreaColor(0xCA8A04) to "Yellow",
            AreaColor(0x0891B2) to "Cyan",
        )

        /** Colours to start from. No red: it means today and overdue. */
        val Choices = Names.keys.toList()

        private val HEX = Regex("#?([0-9a-f]{6}|[0-9a-f]{3})")
        private val RGB = Regex("""(?:rgb\()?\s*(\d{1,3})(?:\s*,\s*|\s+)(\d{1,3})(?:\s*,\s*|\s+)(\d{1,3})\s*\)?""")

        /** Reads "#2563eb", "2563eb", "#26e", "rgb(37, 99, 235)" or "37 99 235"; null for anything else. */
        fun parse(text: String): AreaColor? {
            val code = text.trim().lowercase()
            HEX.matchEntire(code)?.let { m ->
                val hex = m.groupValues[1]
                return AreaColor((if (hex.length == 3) hex.map { "$it$it" }.joinToString("") else hex).toInt(16))
            }
            val parts = RGB.matchEntire(code)?.groupValues?.drop(1)?.map { it.toInt() } ?: return null
            return if (parts.any { it > 255 }) null else AreaColor(parts.fold(0) { rgb, part -> rgb * 256 + part })
        }
    }
}

internal object AreaColorSerializer : KSerializer<AreaColor> {
    override val descriptor = PrimitiveSerialDescriptor("goyo.AreaColor", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: AreaColor) = encoder.encodeString(value.toString())

    /** An unreadable colour isn't worth losing the whole file over. */
    override fun deserialize(decoder: Decoder): AreaColor = AreaColor.parse(decoder.decodeString()) ?: AreaColor.Gray
}
