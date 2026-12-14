package app.icenux.wpview.view

import coil3.ComponentRegistry
import coil3.ImageLoader
import coil3.gif.AnimatedImageDecoder
import coil3.key.Keyer
import coil3.map.Mapper
import kotlin.reflect.KClass

/**
 * The host's loader with animated GIF / WebP decoding (F-14). It shares the host's memory and
 * disk caches and keeps all its components (fetchers with authentication, mappers, interceptors).
 *
 * `ImageLoader.Builder.components {}` starts from an empty registry, so the host's components are
 * copied over explicitly, after the animated decoder, which has to come before the platform's
 * still-image decoder.
 */
@Suppress("UNCHECKED_CAST")
internal fun ImageLoader.withAnimatedImages(): ImageLoader {
    val host = components
    if (host.decoderFactories.any { it is AnimatedImageDecoder.Factory }) return this
    val registry = ComponentRegistry.Builder().apply {
        add(AnimatedImageDecoder.Factory())
        host.interceptors.forEach { add(it) }
        host.mappers.forEach { (mapper, type) -> add(mapper as Mapper<Any, *>, type as KClass<Any>) }
        host.keyers.forEach { (keyer, type) -> add(keyer as Keyer<Any>, type as KClass<Any>) }
        addFetcherFactories { host.fetcherFactories }
        addDecoderFactories { host.decoderFactories }
    }.build()
    return newBuilder().components(registry).build()
}
