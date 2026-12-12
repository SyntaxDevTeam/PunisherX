package pl.syntaxdevteam.punisherx.core.port

/**
 * Port: the plugin log of the platform.
 *
 * Errors are always logged locally with their stack trace; the adapter may also forward them to telemetry when
 * the administrator allows it (decisions 41, Y-07). Core must not pass addresses, reasons, notes or connection
 * secrets in log text (decision Y-03).
 */
interface CoreLogger {

    /** Logs a normal event. */
    fun info(message: String)

    /** Logs a problem PunisherX handled, for example a degraded mode. */
    fun warn(message: String)

    /** Logs a failure with its [cause], if any. */
    fun error(message: String, cause: Throwable?)
}
