package pl.syntaxdevteam.punisherx.core.port

class InMemoryIdentityBindingStoreTest : IdentityBindingStoreContract() {

    override fun newStore(): IdentityBindingStore = InMemoryIdentityBindingStore()
}
