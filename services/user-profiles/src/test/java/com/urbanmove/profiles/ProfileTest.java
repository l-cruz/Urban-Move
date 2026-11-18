package com.urbanmove.profiles;

import com.urbanmove.profiles.domain.model.Profile;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ProfileTest {

    private Profile newProfile() {
        return Profile.fromRegistration(UUID.randomUUID(), "ana@example.com", "USER", "Ana", "+34 600111222");
    }

    @Test
    void updateValidatesAndOnlyChangesGivenFields() {
        Profile p = newProfile();
        p.update(null, null, Profile.VehiclePreference.SCOOTER, false);

        assertEquals("Ana", p.getFullName());
        assertEquals(Profile.VehiclePreference.SCOOTER, p.getPreferredVehicleType());
        assertThrows(IllegalArgumentException.class, () -> p.update(" ", null, null, null));
        assertThrows(IllegalArgumentException.class, () -> p.update(null, "abc", null, null));
    }

    @Test
    void logicalDeleteKeepsTheProfileButBlocksChanges() {
        Profile p = newProfile();
        p.delete();

        assertEquals(Profile.ProfileStatus.DELETED, p.getStatus());
        assertNotNull(p.getDeletedAt());
        assertThrows(IllegalStateException.class, () -> p.update("Otro", null, null, null));
    }
}
