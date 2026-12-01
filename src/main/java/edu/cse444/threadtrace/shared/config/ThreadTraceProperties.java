package edu.cse444.threadtrace.shared.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * Typed, Bean-Validated configuration properties for ThreadTrace (C2 & QA5).
 * Enables config-only addition of certificate types, process loss limits, and emission factors.
 */
@Validated
@ConfigurationProperties(prefix = "threadtrace")
public record ThreadTraceProperties(
        @Valid @NotNull SecurityProperties security,
        @Valid @NotNull StorageProperties storage,
        @Valid @NotNull ComplianceProperties compliance,
        @Valid @NotNull FootprintProperties footprint,
        @Valid @NotNull PassportProperties passport
) {

    public record SecurityProperties(
            @NotBlank String jwtSecret,
            @NotBlank String jwtIssuer,
            @Positive long jwtExpirationSeconds
    ) {}

    public record StorageProperties(
            @NotBlank String mode,
            @NotBlank String localDirectory,
            @NotBlank String minioEndpoint,
            @NotBlank String minioAccessKey,
            @NotBlank String minioSecretKey,
            @NotBlank String minioBucket
    ) {}

    public record ComplianceProperties(
            @NotBlank String massBalanceViolationMode,
            @Min(1) int expiryAlertDays,
            @NotEmpty Map<String, @DecimalMin("0.0") @DecimalMax("100.0") BigDecimal> allowedLossPercent,
            @NotEmpty List<@NotBlank String> certificateTypes
    ) {}

    public record FootprintProperties(
            @NotBlank String allocationStrategy,
            @NotEmpty Map<String, @Valid EmissionFactor> emissionFactors
    ) {}

    public record EmissionFactor(
            @NotNull @DecimalMin("0.0") BigDecimal waterLitersPerUnit,
            @NotNull @DecimalMin("0.0") BigDecimal energyKwhPerUnit,
            @NotNull @DecimalMin("0.0") BigDecimal co2eKgPerUnit
    ) {}

    public record PassportProperties(
            @NotBlank String publicBaseUrl,
            @Positive long cacheTtlSeconds
    ) {}
}
