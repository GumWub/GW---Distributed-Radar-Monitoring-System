package com.example.testapp;

public class RadarDevice {
    final String id;
    final String name;

    public RadarDevice(String id, String name) {
        this.id = id;
        this.name = name;
    }

    @Override
    public String toString() {
        return name;
    }
}
