package com.example.auxheap;

import io.micronaut.data.annotation.Query;
import io.micronaut.data.jdbc.annotation.JdbcRepository;
import io.micronaut.data.model.query.builder.sql.Dialect;
import io.micronaut.data.repository.CrudRepository;
import java.util.List;

@JdbcRepository(dialect = Dialect.ORACLE)
public interface TimeZoneRepository extends CrudRepository<TimeZoneEntity, String> {

    @Query("SELECT zone_id, region FROM time_zone_reference ORDER BY zone_id")
    List<TimeZoneEntity> findAllOrdered();
}
