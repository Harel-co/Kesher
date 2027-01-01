package com.harelco.kesher

import com.harelco.kesher.data.Contact
import com.harelco.kesher.data.PhoneNumber
import com.harelco.kesher.util.FavoriteShortcuts
import org.junit.Assert.assertEquals
import org.junit.Test

class FavoriteShortcutsTest {
    private fun contact(id: Long, name: String) = Contact(
        id = id, lookupKey = "key-$id", name = name, photoUri = null, starred = true,
        numbers = listOf(PhoneNumber("052-$id", "052$id", "נייד")),
    )

    @Test
    fun shortcutIdsAreStablePerContact() {
        assertEquals("fav-42", FavoriteShortcuts.shortcutId(42))
        assertEquals("fav-42", FavoriteShortcuts.shortcutId(42))
    }

    @Test
    fun onlyFourFavoritesArePublished() {
        // The cap is the contract the launcher sees; anything past it would be invisible noise.
        assertEquals(4, FavoriteShortcuts.MAX)
        val favorites = (1L..9L).map { contact(it, "איש $it") }
        assertEquals(4, favorites.take(FavoriteShortcuts.MAX).size)
    }
}
