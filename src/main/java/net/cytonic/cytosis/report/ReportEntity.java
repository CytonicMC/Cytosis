package net.cytonic.cytosis.report;

import java.time.Instant;
import java.util.UUID;

import lombok.Getter;
import lombok.Setter;
import org.jetbrains.annotations.ApiStatus.Internal;

/**
 * DO NOT USE THIS CLASS. THIS CLASS IS TO BE EXCLUSIVELY USED BY THE {@link ReportManager} OR {@link Report} CLASSES.
 */
@Setter
@Getter
@Internal
public class ReportEntity {

    private UUID id;
    private String type;
    private Instant submittedAt;
    private UUID reporter;
    private UUID player;
    private boolean resolved = false;
    private boolean notified = false;
    private String context;
    private String resolutionContext;
}
