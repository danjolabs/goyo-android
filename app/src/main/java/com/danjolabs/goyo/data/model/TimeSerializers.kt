package com.danjolabs.goyo.data.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/** java.time values as ISO-8601 strings ("2026-12-03", "10:00", "2026-12-03T10:00") in the saved JSON. */
internal abstract class IsoSerializer<T : Any>(name: String, private val parse: (String) -> T) : KSerializer<T> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("goyo.$name", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: T) = encoder.encodeString(value.toString())
    override fun deserialize(decoder: Decoder): T = parse(decoder.decodeString())
}

internal object LocalDateSerializer : IsoSerializer<LocalDate>("LocalDate", LocalDate::parse)
internal object LocalTimeSerializer : IsoSerializer<LocalTime>("LocalTime", LocalTime::parse)
internal object LocalDateTimeSerializer : IsoSerializer<LocalDateTime>("LocalDateTime", LocalDateTime::parse)

/** A moment with the zone it happened in: "2026-12-03T10:00+09:00[Asia/Seoul]" ([DateTimeFormatter.ISO_ZONED_DATE_TIME]). */
internal object ZonedDateTimeSerializer : IsoSerializer<ZonedDateTime>("ZonedDateTime", ZonedDateTime::parse)
