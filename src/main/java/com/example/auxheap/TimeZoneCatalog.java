package com.example.auxheap;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

public record TimeZoneCatalog(
        List<TimeZoneView> zones,
        Map<String, TimeZoneView> byId,
        Instant createdAt,
        String source) {

    public TimeZoneCatalog {
        zones = List.copyOf(zones);
        byId = Map.copyOf(byId);
    }

    static TimeZoneCatalog fromDatabase(List<TimeZoneEntity> entities) {
        List<TimeZoneView> zones = entities.stream().map(TimeZoneView::from).toList();
        Map<String, TimeZoneView> byId = zones.stream()
                .collect(Collectors.toMap(TimeZoneView::id, Function.identity()));
        return new TimeZoneCatalog(zones, byId, Instant.now(), "oracle");
    }
}
