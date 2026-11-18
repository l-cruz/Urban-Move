package com.urbanmove.profiles.infrastructure.adapter.in.rest;

import com.urbanmove.profiles.domain.model.Profile;
import com.urbanmove.profiles.domain.port.in.ProfileUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** API de perfiles de usuario. */
@RestController
@RequestMapping("/api/v1/profiles")
@Tag(name = "Profiles", description = "Datos de usuario, preferencias y baja lógica")
public class ProfileController {

    private final ProfileUseCase useCase;

    public ProfileController(ProfileUseCase useCase) {
        this.useCase = useCase;
    }

    @GetMapping("/{userId}")
    @Operation(summary = "Consultar un perfil")
    public ProfileResponse get(@PathVariable UUID userId) {
        return ProfileResponse.from(useCase.get(userId));
    }

    @GetMapping
    @Operation(summary = "Listar perfiles (por defecto solo activos)")
    public List<ProfileResponse> list(@RequestParam(defaultValue = "false") boolean includeDeleted) {
        return useCase.list(includeDeleted).stream().map(ProfileResponse::from).toList();
    }

    @PutMapping("/{userId}")
    @Operation(summary = "Actualizar nombre, teléfono y preferencias (los campos omitidos no cambian)")
    public ProfileResponse update(@PathVariable UUID userId, @RequestBody UpdateRequest r) {
        return ProfileResponse.from(useCase.update(userId, r.fullName(), r.phone(), r.preferredVehicleType(),
                r.notificationsEnabled()));
    }

    @DeleteMapping("/{userId}")
    @Operation(summary = "Baja lógica del perfil")
    public ProfileResponse delete(@PathVariable UUID userId) {
        return ProfileResponse.from(useCase.delete(userId));
    }

    public record UpdateRequest(String fullName, String phone, Profile.VehiclePreference preferredVehicleType,
                                Boolean notificationsEnabled) { }

    public record ProfileResponse(UUID userId, String email, String role, String fullName, String phone,
                                  Profile.VehiclePreference preferredVehicleType, boolean notificationsEnabled,
                                  Profile.ProfileStatus status, Instant createdAt, Instant updatedAt,
                                  Instant deletedAt) {
        static ProfileResponse from(Profile p) {
            return new ProfileResponse(p.getUserId(), p.getEmail(), p.getRole(), p.getFullName(), p.getPhone(),
                    p.getPreferredVehicleType(), p.isNotificationsEnabled(), p.getStatus(), p.getCreatedAt(),
                    p.getUpdatedAt(), p.getDeletedAt());
        }
    }
}
