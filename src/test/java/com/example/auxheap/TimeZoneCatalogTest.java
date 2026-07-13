package com.example.auxheap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import org.junit.jupiter.api.Test;

class TimeZoneCatalogTest {

    @Test
    void createsAnImmutableIndexedCatalog() {
        TimeZoneCatalog catalog = TimeZoneCatalog.fromDatabase(List.of(
                new TimeZoneEntity("Europe/Zurich", "Europe"),
                new TimeZoneEntity("UTC", "Other")));

        assertEquals(2, catalog.zones().size());
        assertEquals("Europe", catalog.byId().get("Europe/Zurich").region());
        assertThrows(UnsupportedOperationException.class,
                () -> catalog.zones().add(new TimeZoneView("Etc/Test", "Etc")));
    }
}
