# GraalVM auxiliary heap example

This sample shows how a Java 25 [Micronaut](https://micronaut.io/) application can read rarely changing reference data from Oracle, persist the resulting Java object graph as a GraalVM auxiliary image heap, and attach that heap on later starts without contacting the database.

The reference data is the JDK time-zone catalog: **604 rows** in the toolchain used for this example. In the measured native startup benchmark, attaching the auxiliary heap reduced median startup-to-full-response time from **155.7 ms to 40.1 ms**—about **3.9× faster**.

> [!WARNING]
> Arbitrary application-object auxiliary heap creation currently uses internal Oracle GraalVM classes from `svm-enterprise.jar`. This is an experimental demonstration, not a supported public application API. See [GraalVM requirement and limitations](#graalvm-requirement-and-limitations).

## Architecture

```mermaid
flowchart LR
    DB[(Oracle Free)] -->|Micronaut Data JDBC| APP[Native Micronaut application]
    APP -->|build immutable object graph| CAT[TimeZoneCatalog]
    CAT -->|persist once| AUX[(time-zones.aux)]
    AUX -->|attach before main| NEXT[Same native executable]
    NEXT -->|serve without Oracle| API[HTTP API]
```

The application has two execution modes:

1. **Oracle mode** applies the Flyway migration, seeds the catalog when necessary, and queries it through a Micronaut Data repository.
2. **Auxiliary-heap mode** maps `time-zones.aux` into the native isolate before `main`, looks up the immutable `TimeZoneCatalog`, skips seeding and Flyway, and serves that object graph directly.

There is no JSON or protobuf decoding on the auxiliary path. GraalVM restores Java records, immutable lists, the lookup map, and their reachable objects in Native Image heap format.

## Technology

- Java 25 and Maven Wrapper
- Micronaut 5.0.4
- Micronaut Data JDBC with the Oracle dialect
- Flyway database migrations
- Oracle AI Database Free 23.26.2
- Oracle GraalVM Native Image and its auxiliary image heap implementation

## Prerequisites

- Docker or a Docker-compatible runtime
- **Oracle GraalVM for JDK 25** with `native-image`
- `curl`

Select Oracle GraalVM before invoking Maven and verify it:

```shell
java -version
native-image --version
```

Both commands must report Oracle GraalVM 25. The Maven build reads the internal API from `${java.home}/lib/svm/builder/svm-enterprise.jar` and deliberately fails early when that JAR is unavailable.

## Run the example

### 1. Start Oracle

```shell
docker compose up -d --wait
```

The Compose configuration uses the multi-architecture image:

```text
ghcr.io/gvenzl/oracle-free:23.26.2-slim
```

This is the smallest current slim variant rather than the larger pre-initialized `slim-faststart` image. First-time initialization is consequently slower, but subsequent starts reuse the `oracle-data` volume.

The application defaults match the Compose configuration:

| Setting | Value |
|---|---|
| JDBC URL | `jdbc:oracle:thin:@localhost:1521/FREEPDB1` |
| Username | `app` |
| Password | `app` |

Override them with `JDBC_URL`, `JDBC_USER`, and `JDBC_PASSWORD`.

### 2. Optionally run on the JVM

```shell
./mvnw mn:run
```

On the first run, Flyway creates `time_zone_reference` and the startup listener inserts the time zones returned by `ZoneId.getAvailableZoneIds()`.

```shell
curl -s http://localhost:8080/cache/status
curl -s 'http://localhost:8080/time-zones/lookup?id=Europe%2FZurich'
```

The status reports `"source":"oracle"`. Auxiliary heap creation is intentionally restricted to the native executable.

### 3. Build the native executable

Stop the JVM application, then run:

```shell
./mvnw package -Dpackaging=native-image -DskipTests
```

The executable is `target/auxheap`. Its Native Image configuration:

- reserves 16 MiB of virtual address space for an auxiliary heap;
- enables Oracle GraalVM's auxiliary image heap feature;
- makes the internal builder and loader reachable at run time;
- enables shared foreign-memory arenas required by Netty on Java 25;
- uses quick-build optimization (`-Ob`) to keep the sample build practical.

The reserved 16 MiB is address space, not 16 MiB of committed memory. The auxiliary file produced in the verified run was about 103 KiB.

### 4. Create an auxiliary heap from Oracle

Run the native executable while Oracle is available:

```shell
target/auxheap
```

In another terminal, tell it to read all rows from Oracle and persist the resulting `TimeZoneCatalog`:

```shell
curl -s \
  -H 'Content-Type: application/json' \
  -d '{"path":"target/time-zones.aux"}' \
  http://localhost:8080/cache/aux-image
```

Example response:

```json
{
  "path": "/path/to/graalvm-auxheap-example/target/time-zones.aux",
  "bytes": 105896,
  "rows": 604
}
```

Stop the application after the request completes.

### 5. Stop Oracle and attach the heap

Keep the database volume, but stop the database itself:

```shell
docker compose stop oracle
```

Start the **exact same executable** with the generated auxiliary image and the `aux` Micronaut environment:

```shell
target/auxheap \
  -XX:AuxiliaryImagePath=target/time-zones.aux \
  -Dmicronaut.environments=aux
```

Now query the application while Oracle is stopped:

```shell
curl -s http://localhost:8080/cache/status
curl -s 'http://localhost:8080/time-zones/lookup?id=Europe%2FZurich'
```

Expected status:

```json
{
  "nativeImage": true,
  "auxiliaryImageLoaded": true,
  "source": "auxiliary-image-heap",
  "rows": 604,
  "createdAt": "..."
}
```

The lookup still returns:

```json
{"id":"Europe/Zurich","region":"Europe"}
```

## Startup benchmark

![Native startup benchmark comparing Oracle with the auxiliary heap](docs/benchmark.svg)

| Measurement | Oracle median | Auxiliary heap median | Reduction | Speedup |
|---|---:|---:|---:|---:|
| Process start → `/cache/status` response | 147.4 ms | 39.3 ms | 73.3% | 3.75× |
| Process start → complete `/time-zones` response | 155.7 ms | 40.1 ms | 74.3% | 3.88× |

Mean and population standard deviation across the same launches:

| Measurement | Oracle | Auxiliary heap |
|---|---:|---:|
| Readiness | 150.0 ± 14.5 ms | 40.8 ± 4.5 ms |
| Full 604-row catalog | 158.1 ± 9.0 ms | 44.1 ± 7.7 ms |

### Benchmark methodology

- Apple Silicon host running Oracle GraalVM 25
- the same native executable and 103 KiB auxiliary image for both modes
- local, healthy Oracle Free 23.26 container with an initialized schema
- 3 warmups, followed by 20 measured launches per mode
- Oracle and auxiliary launches alternated to reduce temporal bias
- external wall-clock timing from process launch until the HTTP response completed
- shutdown time excluded
- response bodies fully received; `curl` discarded them only after transfer

The readiness test includes Oracle connection setup, Flyway schema validation, and the seeder's database count query in Oracle mode. The full-catalog test additionally executes the ordered 604-row query and serializes its response. Auxiliary mode disables Flyway, avoids an Oracle connection, and reads the already attached object graph.

These are warm-restart results intended to compare the two application paths. They exclude Docker startup, initial database creation, migration, and seeding. Absolute timings will vary by machine; the relative result is the useful part.

## HTTP API

| Method | Path | Purpose |
|---|---|---|
| `GET` | `/time-zones` | Return all zones from the active source |
| `GET` | `/time-zones/lookup?id=UTC` | Find one zone |
| `GET` | `/cache/status` | Report Oracle or auxiliary-heap mode |
| `POST` | `/cache/aux-image` | Create an auxiliary heap from Oracle; native only |

The snapshot endpoint accepts an arbitrary local output path for demonstration purposes. Do not expose it in production without authentication and strict path controls.

## Project map

| Path | Purpose |
|---|---|
| [`TimeZoneRepository.java`](src/main/java/com/example/auxheap/TimeZoneRepository.java) | Micronaut Data repository using the Oracle dialect |
| [`TimeZoneSeeder.java`](src/main/java/com/example/auxheap/TimeZoneSeeder.java) | One-time reference-data seeding |
| [`TimeZoneCatalog.java`](src/main/java/com/example/auxheap/TimeZoneCatalog.java) | Immutable object graph stored in the auxiliary heap |
| [`AuxiliaryHeapSupport.java`](src/main/java/com/example/auxheap/AuxiliaryHeapSupport.java) | Store, attach, and lookup adapter |
| [`AuxiliaryHeapNativeFeature.java`](src/main/java/com/example/auxheap/AuxiliaryHeapNativeFeature.java) | Native reachability registration for the internal API |
| [`TimeZoneCatalogService.java`](src/main/java/com/example/auxheap/TimeZoneCatalogService.java) | Oracle fallback and attached-heap selection |
| [`V1__create_time_zone_reference.sql`](src/main/resources/db/migration/V1__create_time_zone_reference.sql) | Flyway schema migration |
| [`compose.yaml`](compose.yaml) | Local Oracle Free database |

## GraalVM requirement and limitations

The public Native Image SDK exposes auxiliary-image loading primitives for isolates, but arbitrary partial-heap creation is currently implemented by internal Oracle GraalVM classes. This project imports `com.oracle.svm.enterprise.core.auximage.*` from Oracle GraalVM's `svm-enterprise.jar`.

Consequences:

- use Oracle GraalVM for JDK 25, not GraalVM Community Edition or a regular JDK;
- the internal API and Native Image options can change without notice;
- this project was verified with Oracle GraalVM `25+37.1`; Oracle GraalVM 25.0.2 contains the same implementation;
- the `.aux` file is platform-, executable-, and build-specific;
- rebuilding `target/auxheap` invalidates previously generated auxiliary images;
- only one auxiliary image can be attached to an isolate.

The unsupported code is deliberately isolated behind `AuxiliaryHeapSupport` and `AuxiliaryHeapNativeFeature`, so it can be replaced if GraalVM publishes a supported application API.

For portable or long-lived caches, use an ordinary serialized format. The auxiliary heap is interesting when direct object restoration and very low startup overhead justify its tight coupling to one native executable.

## Diagnostics

Add these Oracle GraalVM runtime options when inspecting auxiliary heap behavior:

```text
-XX:+TraceAuxiliaryImageOperations
-XX:+TraceAuxiliaryImageClassHistogram
-XX:+TraceAuxiliaryImageReferenceTree
```

## Test and clean up

Run the unit tests:

```shell
./mvnw test
```

Remove containers while retaining the Oracle volume:

```shell
docker compose down
```

Remove the database volume as well:

```shell
docker compose down -v
```

## Further reading

- [Micronaut Data JDBC repository guide](https://guides.micronaut.io/latest/micronaut-data-jdbc-repository-maven-java.html)
- [GraalVM Native Image basics](https://www.graalvm.org/jdk25/reference-manual/native-image/basics/)
- [Oracle Free container image](https://github.com/gvenzl/oci-oracle-free)
