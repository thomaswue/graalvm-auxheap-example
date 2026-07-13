package com.example.auxheap;

import io.micronaut.serde.annotation.Serdeable;

@Serdeable
public record CacheStatus(
        boolean nativeImage,
        boolean auxiliaryImageLoaded,
        String source,
        Integer rows,
        String createdAt) {
}
