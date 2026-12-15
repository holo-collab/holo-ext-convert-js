@file:Suppress("unused")

package uy.kohesive.injekt.api

import java.lang.reflect.Type

interface InjektFactory {
    fun <R : Any> getInstance(forType: Type): R
}

open class InjektScope : InjektFactory {
    @Suppress("UNCHECKED_CAST")
    override fun <R : Any> getInstance(forType: Type): R {
        val name = (forType as? Class<*>)?.name ?: forType.typeName
        return when (name) {
            "eu.kanade.tachiyomi.network.NetworkHelper" -> eu.kanade.tachiyomi.network.NetworkHelper.instance
            "android.app.Application", "android.content.Context" -> android.app.Application.instance
            "kotlinx.serialization.json.Json" -> appJson
            "kotlinx.serialization.protobuf.ProtoBuf" -> appProtoBuf
            else -> throw IllegalStateException("Injekt: nothing registered for $name")
        } as R
    }
}

interface TypeReference<T> {
    val type: Type
}

abstract class FullTypeReference<T> : TypeReference<T> {
    // Generic reflection replaced by a table generated from the extension jar (gen_typetable.py).
    override val type: Type = probe.TypeTable.superTypeArgument(javaClass)
        ?: throw IllegalStateException("no type table entry for ${javaClass.name}")
}

// What the app registers for extensions (Mihon: ignoreUnknownKeys, explicitNulls off).
private val appJson = kotlinx.serialization.json.Json {
    ignoreUnknownKeys = true
    explicitNulls = false
}

// ProtoBuf as the app registers it (MANGA Plus asks for it): defaults, unknown fields ignored by the format itself.
private val appProtoBuf = kotlinx.serialization.protobuf.ProtoBuf
