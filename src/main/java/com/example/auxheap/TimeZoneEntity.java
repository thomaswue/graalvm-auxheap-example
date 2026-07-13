package com.example.auxheap;

import io.micronaut.data.annotation.Id;
import io.micronaut.data.annotation.MappedEntity;
import io.micronaut.data.annotation.MappedProperty;

@MappedEntity("time_zone_reference")
public record TimeZoneEntity(
        @Id @MappedProperty("zone_id") String id,
        String region) {
}
