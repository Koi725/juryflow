package pt.ua.juryflow.defence.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

/** Date (yyyy-mm-dd) and time (hh:mm) are UTC, like the client form. */
public record ScheduleDefenceRequest(
        @NotNull @Pattern(regexp = "\\d{4}-\\d{2}-\\d{2}", message = "must look like 2026-06-18") String date,
        @NotNull @Pattern(regexp = "([01]\\d|2[0-3]):[0-5]\\d", message = "must look like 10:00") String time,
        @NotNull @Size(min = 2, max = 60) String room,
        @NotNull @Min(15) @Max(180) Integer durationMin,
        @NotNull @Size(min = 3, max = 3, message = "choose exactly 3 jury members") List<@NotNull Long> juryIds) {
}
