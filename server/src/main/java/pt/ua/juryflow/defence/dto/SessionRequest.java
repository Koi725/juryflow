package pt.ua.juryflow.defence.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import pt.ua.juryflow.defence.ParticipantRole;

public record SessionRequest(
        @NotNull @Size(max = 20) List<@NotNull @Valid Attendance> attendance,
        @NotNull @Size(max = 20) List<@NotNull @Valid Time> times,
        @NotNull @Size(max = 10) List<@NotNull @Valid Behaviour> behaviour) {

    public record Attendance(@NotNull Long personId, @NotNull ParticipantRole role, boolean present) {
    }

    public record Time(
            @NotBlank @Size(max = 200) String party,
            @NotNull @Min(0) @Max(600) Integer plannedMin,
            @NotNull @Min(0) @Max(600) Integer usedMin) {
    }

    public record Behaviour(@NotNull Long studentId, @NotNull @Size(max = 1000) String note) {
    }
}
