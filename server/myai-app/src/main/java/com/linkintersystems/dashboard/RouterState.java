package com.linkintersystems.dashboard;

import jakarta.validation.constraints.NotNull;

/** Whether the router classifies requests; when disabled every request goes to the default route. */
public record RouterState(@NotNull Boolean enabled) {
}
