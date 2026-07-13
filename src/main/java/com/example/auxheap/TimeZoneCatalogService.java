package com.example.auxheap;

import jakarta.inject.Singleton;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

@Singleton
public final class TimeZoneCatalogService {
    private final TimeZoneRepository repository;
    private final AuxiliaryHeapSupport auxiliaryHeap;
    private final TimeZoneCatalog attachedCatalog;

    TimeZoneCatalogService(TimeZoneRepository repository, AuxiliaryHeapSupport auxiliaryHeap) {
        this.repository = repository;
        this.auxiliaryHeap = auxiliaryHeap;
        this.attachedCatalog = auxiliaryHeap.lookup(TimeZoneCatalog.class).orElse(null);
    }

    public List<TimeZoneView> list() {
        return attachedCatalog != null
                ? attachedCatalog.zones()
                : loadFromDatabase().zones();
    }

    public Optional<TimeZoneView> find(String id) {
        if (attachedCatalog != null) {
            return Optional.ofNullable(attachedCatalog.byId().get(id));
        }
        return repository.findById(id).map(TimeZoneView::from);
    }

    public CacheStatus status() {
        return attachedCatalog == null
                ? new CacheStatus(auxiliaryHeap.isNativeImage(), false, "oracle", null, null)
                : new CacheStatus(true, true, "auxiliary-image-heap",
                        attachedCatalog.zones().size(), attachedCatalog.createdAt().toString());
    }

    public CacheCreated createAuxiliaryImage(Path output) throws IOException {
        TimeZoneCatalog catalog = loadFromDatabase();
        long size = auxiliaryHeap.store(TimeZoneCatalog.class, catalog, output);
        return new CacheCreated(output.toAbsolutePath().normalize().toString(), size, catalog.zones().size());
    }

    private TimeZoneCatalog loadFromDatabase() {
        return TimeZoneCatalog.fromDatabase(repository.findAllOrdered());
    }
}
