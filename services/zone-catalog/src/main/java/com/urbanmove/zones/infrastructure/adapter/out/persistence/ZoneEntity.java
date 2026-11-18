package com.urbanmove.zones.infrastructure.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Entidad JPA de la tabla zones. */
@Entity
@Table(name = "zones")
public class ZoneEntity {

    @Id
    private String id;

    @Column(nullable = false)
    private String name;

    private String district;

    @Column(nullable = false)
    private double latitude;

    @Column(nullable = false)
    private double longitude;

    @Column(name = "radius_meters", nullable = false)
    private int radiusMeters;

    @Column(name = "parking_allowed", nullable = false)
    private boolean parkingAllowed;

    @Column(name = "max_capacity", nullable = false)
    private int maxCapacity;

    private String restrictions;

    @Column(nullable = false)
    private boolean active;

    protected ZoneEntity() { }

    public ZoneEntity(String id, String name, String district, double latitude, double longitude, int radiusMeters,
                      boolean parkingAllowed, int maxCapacity, String restrictions, boolean active) {
        this.id = id;
        this.name = name;
        this.district = district;
        this.latitude = latitude;
        this.longitude = longitude;
        this.radiusMeters = radiusMeters;
        this.parkingAllowed = parkingAllowed;
        this.maxCapacity = maxCapacity;
        this.restrictions = restrictions;
        this.active = active;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public String getDistrict() { return district; }
    public double getLatitude() { return latitude; }
    public double getLongitude() { return longitude; }
    public int getRadiusMeters() { return radiusMeters; }
    public boolean isParkingAllowed() { return parkingAllowed; }
    public int getMaxCapacity() { return maxCapacity; }
    public String getRestrictions() { return restrictions; }
    public boolean isActive() { return active; }
}
