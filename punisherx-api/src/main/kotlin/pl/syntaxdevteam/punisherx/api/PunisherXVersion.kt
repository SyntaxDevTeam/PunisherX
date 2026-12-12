package pl.syntaxdevteam.punisherx.api

/**
 * Version of the PunisherX product this API belongs to.
 *
 * Every PunisherX artifact built from the same sources (API and platform plugins) reports the same version.
 */
public object PunisherXVersion {

    /** Product version, for example `2.0.0` or `2.0.0-DEV` for development builds. */
    @JvmStatic
    public val current: String
        get() = PRODUCT_VERSION
}
