package com.example.auxheap;

import io.micronaut.serde.annotation.Serdeable;

@Serdeable
public record CacheCreated(String path, long bytes, int rows) {
}
