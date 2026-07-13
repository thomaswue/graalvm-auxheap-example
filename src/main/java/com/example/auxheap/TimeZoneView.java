package com.example.auxheap;

import io.micronaut.serde.annotation.Serdeable;

@Serdeable
public record TimeZoneView(String id, String region) {

    static TimeZoneView from(TimeZoneEntity entity) {
        return new TimeZoneView(entity.id(), entity.region());
    }
}
