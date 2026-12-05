package com.proyecto.vehiculos.audit;

/** Operaciones administrativas que quedan registradas. */
public enum AuditAction {
    VEHICLE_CREATED,
    VEHICLE_UPDATED,
    VEHICLE_AVAILABILITY_CHANGED,
    VEHICLE_DELETED,
    IMAGE_ADDED,
    IMAGE_DELETED,
    IMAGE_REORDERED,
    IMAGE_PRIMARY_CHANGED
}