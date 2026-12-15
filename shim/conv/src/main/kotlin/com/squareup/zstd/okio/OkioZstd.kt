@file:JvmName("OkioZstd")

package com.squareup.zstd.okio

import okio.Sink
import okio.Source

// The real library is native code. Callers only use it for an on-disk cache of filter data, and the
// module has no disk, so reading or writing it fails like an unreadable cache file.
fun Source.zstdDecompress(): Source = throw java.io.IOException("zstd is not available in this module")
fun Sink.zstdCompress(): Sink = throw java.io.IOException("zstd is not available in this module")
