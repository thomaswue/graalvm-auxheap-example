CREATE TABLE time_zone_reference (
    zone_id VARCHAR2(100 CHAR) NOT NULL,
    region VARCHAR2(64 CHAR) NOT NULL,
    CONSTRAINT pk_time_zone_reference PRIMARY KEY (zone_id)
)
