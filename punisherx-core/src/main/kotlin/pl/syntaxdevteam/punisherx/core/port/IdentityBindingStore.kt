package pl.syntaxdevteam.punisherx.core.port

import pl.syntaxdevteam.punisherx.core.identity.IdentityBinding

/**
 * Port: the identity domain stored with the data (TZ-02, TZ-09). One binding per database, shared by every node
 * that uses it; it is written once and never replaced by a node (changing it is a migration, decision 38).
 * The same behaviour is checked for every implementation by the `IdentityBindingStoreContract` suite.
 */
interface IdentityBindingStore {

    /** Returns the stored binding, or `null` when the data has none yet. */
    suspend fun load(): ReadResult<IdentityBinding?>

    /**
     * Stores [binding] when the data has none. [WriteResult.Written] means this call stored it;
     * [WriteResult.AlreadyWritten] carries the binding stored earlier (possibly by another node in a race),
     * which always wins over [binding].
     */
    suspend fun bindIfAbsent(binding: IdentityBinding): WriteResult<IdentityBinding>
}
