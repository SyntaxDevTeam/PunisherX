package pl.syntaxdevteam.punisher.compatibility

import org.bukkit.entity.Player
import org.bukkit.inventory.Inventory
import org.bukkit.inventory.InventoryView

/** InventoryView is a class in 1.20.6 and an interface in 1.21+. */
internal object InventoryViewCompat {
    private val topInventory = InventoryView::class.java.getMethod("getTopInventory")

    fun getTopInventory(player: Player): Inventory =
        topInventory.invoke(player.openInventory) as Inventory
}
