package dev.vfyjxf.skyprint.neoforge.placement;

import dev.vfyjxf.skyprint.api.material.ElementAvailability;
import dev.vfyjxf.skyprint.api.material.MaterialReservation;
import dev.vfyjxf.skyprint.api.placement.PlacementContext;

public interface NeoForgeElementSourceAccess {
    boolean hasInfiniteElements();

    default NeoForgeElementSourceSnapshot snapshot() {
        return NeoForgeElementSourceSnapshot.empty;
    }

    default boolean restore(NeoForgeElementSourceSnapshot snapshot) {
        return true;
    }

    ElementAvailability availability(
            PlacementContext<NeoForgePlacementTarget> context,
            NeoForgeConstructionRequest request);

    ElementAvailability availability(
            PlacementContext<NeoForgePlacementTarget> context,
            NeoForgeConfigurationRequest request);

    MaterialReservation reserve(
            PlacementContext<NeoForgePlacementTarget> context,
            NeoForgeConstructionRequest request);

    MaterialReservation reserve(
            PlacementContext<NeoForgePlacementTarget> context,
            NeoForgeConfigurationRequest request);

    default void commit(
            PlacementContext<NeoForgePlacementTarget> context,
            NeoForgeConstructionRequest request,
            MaterialReservation reservation) {
    }

    default void commit(
            PlacementContext<NeoForgePlacementTarget> context,
            NeoForgeConfigurationRequest request,
            MaterialReservation reservation) {
    }

    default void release(
            PlacementContext<NeoForgePlacementTarget> context,
            NeoForgeConstructionRequest request,
            MaterialReservation reservation) {
    }

    default void release(
            PlacementContext<NeoForgePlacementTarget> context,
            NeoForgeConfigurationRequest request,
            MaterialReservation reservation) {
    }
}
