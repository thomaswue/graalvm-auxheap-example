package com.example.auxheap;

import io.micronaut.serde.annotation.Serdeable;

@Serdeable
public record CreateCacheRequest(String path) {
}
