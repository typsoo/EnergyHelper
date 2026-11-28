package dev.typsoo.energyhelper.charger;


import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "chargers")
public class Charger {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 32)
    private String code;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(nullable = false, length = 255)
    private String streetAddress;

    @Column(nullable = false, length = 100)
    private String city;

    @Column(nullable = false)
    private Integer powerKw;

    @Column(nullable = false)
    private Double latitude;

    @Column(nullable = false)
    private Double longitude;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected Charger() {}

    public Charger(
            String code,
            String name,
            String streetAddress,
            String city,
            Integer powerKw,
            Double latitude,
            Double longitude,
            Instant createdAt
    ) {
        this.code = code;
        this.name = name;
        this.streetAddress = streetAddress;
        this.city = city;
        this.powerKw = powerKw;
        this.latitude = latitude;
        this.longitude = longitude;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public String getStreetAddress() {
        return streetAddress;
    }

    public String getCity() {
        return city;
    }

    public Integer getPowerKw() {
        return powerKw;
    }

    public Double getLatitude() {
        return latitude;
    }

    public Double getLongitude() {
        return longitude;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}