package pl.syntaxdevteam.punisher.compatibility

import org.bukkit.entity.Player
import org.bukkit.inventory.Inventory
import org.bukkit.inventory.InventoryView
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import kotlin.test.Test
import kotlin.test.assertSame

class InventoryViewCompatTest {
    @Test
    fun `returns the current top inventory without caching a previous view`() {
        val player = mock<Player>()
        val firstView = mock<InventoryView>()
        val secondView = mock<InventoryView>()
        val firstInventory = mock<Inventory>()
        val secondInventory = mock<Inventory>()
        whenever(firstView.topInventory).thenReturn(firstInventory)
        whenever(secondView.topInventory).thenReturn(secondInventory)
        whenever(player.openInventory).thenReturn(firstView, secondView)

        assertSame(firstInventory, InventoryViewCompat.getTopInventory(player))
        assertSame(secondInventory, InventoryViewCompat.getTopInventory(player))
    }
}
