package com.raulalvarado.nakama.data

import android.content.Context
import coil.imageLoader
import coil.request.CachePolicy
import coil.request.ImageRequest

/**
 * Descarga las portadas de tarjeta en la caché de disco de Coil. Así la primera
 * visita a una saga o arco ya las encuentra listas y se evita pedirlas de nuevo.
 */
class CoverPreloader(private val context: Context) {
    fun preload(catalog: CatalogDto) {
        if (!CatalogCache.showCovers) return
        val urls = buildList {
            for (saga in catalog.sagas) {
                saga.coverFor(large = false)?.let(::add)
                for (arc in saga.arcs) {
                    arc.coverFor(large = false, saga = saga)?.let(::add)
                }
            }
        }.distinct()

        val loader = context.imageLoader
        urls.forEach { url ->
            val request = ImageRequest.Builder(context)
                .data(url)
                .memoryCachePolicy(CachePolicy.DISABLED)
                .build()
            loader.enqueue(request)
        }
    }
}
