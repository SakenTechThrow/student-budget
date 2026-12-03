package com.example.studentbudget.data.exchange

import com.google.gson.TypeAdapter
import com.google.gson.annotations.JsonAdapter
import com.google.gson.annotations.SerializedName
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonToken
import com.google.gson.stream.JsonWriter
import java.math.BigDecimal

internal data class FrankfurterRate(
    @SerializedName("base") val base: String?,
    @SerializedName("quote") val quote: String?,
    @SerializedName("rate")
    @JsonAdapter(FrankfurterPriceAdapter::class)
    val rate: BigDecimal?,
    @SerializedName("date") val date: String?
)

internal class FrankfurterPriceAdapter : TypeAdapter<BigDecimal?>() {
    override fun read(reader: JsonReader): BigDecimal? = when (reader.peek()) {
        JsonToken.NUMBER, JsonToken.STRING -> reader.nextString().toBigDecimalOrNull()
        else -> {
            reader.skipValue()
            null
        }
    }

    override fun write(writer: JsonWriter, value: BigDecimal?) {
        writer.value(value)
    }
}
