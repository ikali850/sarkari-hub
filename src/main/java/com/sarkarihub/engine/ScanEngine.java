package com.sarkarihub.engine;

/**
 * The single entry point the rest of the application uses to run scans.
 * To replace the engine later, provide your own @Primary bean that implements this interface.
 */
public interface ScanEngine {
    /** Scan one organization now. Returns a short message for the admin screen. */
    String scanOrganization(Long organizationId, boolean force);

    /** Scan every organization that is due (all enabled ones when force is true). */
    String scanAllDue(boolean force);

    /** Check one phase now. */
    String trackPhase(Long phaseId);

    /** Check every watched phase that is due (all when force is true). */
    String trackAllDue(boolean force);
}
