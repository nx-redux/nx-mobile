package com.nxredux.mobile.scraper

/** A map safe to read from any thread while one writer changes it, each change without copying the map. */
internal expect fun <K : Any, V : Any> concurrentMap(): MutableMap<K, V>
