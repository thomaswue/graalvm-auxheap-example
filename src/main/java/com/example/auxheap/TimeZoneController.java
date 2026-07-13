package com.example.auxheap;

import io.micronaut.http.HttpResponse;
import io.micronaut.http.annotation.Body;
import io.micronaut.http.annotation.Controller;
import io.micronaut.http.annotation.Get;
import io.micronaut.http.annotation.Post;
import io.micronaut.http.annotation.QueryValue;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

@Controller
public final class TimeZoneController {
    private final TimeZoneCatalogService service;

    TimeZoneController(TimeZoneCatalogService service) {
        this.service = service;
    }

    @Get("/time-zones")
    List<TimeZoneView> list() {
        return service.list();
    }

    @Get("/time-zones/lookup")
    HttpResponse<TimeZoneView> find(@QueryValue String id) {
        return service.find(id).map(HttpResponse::ok).orElseGet(HttpResponse::notFound);
    }

    @Get("/cache/status")
    CacheStatus status() {
        return service.status();
    }

    @Post("/cache/aux-image")
    CacheCreated create(@Body CreateCacheRequest request) throws IOException {
        String path = request.path() == null || request.path().isBlank()
                ? "target/time-zones.aux"
                : request.path();
        return service.createAuxiliaryImage(Path.of(path));
    }
}
