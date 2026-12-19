package com.time.assettracking.entity;

/** AVAILABLE -> REQUESTED -> ASSIGNED -> (returned) AVAILABLE; MAINTENANCE is not lendable. */
public enum AssetStatus { AVAILABLE, REQUESTED, ASSIGNED, MAINTENANCE }
