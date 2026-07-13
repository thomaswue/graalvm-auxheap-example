package com.example.auxheap;

import io.micronaut.context.event.ApplicationEventListener;
import io.micronaut.context.env.Environment;
import io.micronaut.runtime.server.event.ServerStartupEvent;
import jakarta.inject.Singleton;
import java.time.ZoneId;

@Singleton
public final class TimeZoneSeeder implements ApplicationEventListener<ServerStartupEvent> {
    private final TimeZoneRepository repository;
    private final AuxiliaryHeapSupport auxiliaryHeap;
    private final Environment environment;

    TimeZoneSeeder(
            TimeZoneRepository repository,
            AuxiliaryHeapSupport auxiliaryHeap,
            Environment environment) {
        this.repository = repository;
        this.auxiliaryHeap = auxiliaryHeap;
        this.environment = environment;
    }

    @Override
    public void onApplicationEvent(ServerStartupEvent event) {
        if (environment.getActiveNames().contains("aux")
                || auxiliaryHeap.hasLoadedImage()
                || repository.count() != 0) {
            return;
        }

        repository.saveAll(ZoneId.getAvailableZoneIds().stream()
                .sorted()
                .map(id -> new TimeZoneEntity(id, regionOf(id)))
                .toList());
    }

    private static String regionOf(String zoneId) {
        int separator = zoneId.indexOf('/');
        return separator > 0 ? zoneId.substring(0, separator) : "Other";
    }
}
