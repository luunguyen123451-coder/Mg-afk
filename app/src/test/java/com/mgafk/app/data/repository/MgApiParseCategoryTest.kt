package com.mgafk.app.data.repository

import com.mgafk.app.data.AppJson
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BR-82: a field of an unexpected shape in a MG API catalogue (an empty object where a
 * string was expected) must be skipped, not lose the whole category. Reading it with
 * `.jsonPrimitive` threw, and the category stayed empty for the session: every egg or
 * seed then showed up as a raw id, the new ones included.
 */
class MgApiParseCategoryTest {

    private fun root(body: String) = AppJson.default.parseToJsonElement(body).jsonObject

    @Test fun `an egg with an object rarity keeps the whole eggs category`() {
        val body = root(
            """
            {
              "FrostlightEgg": {"name": "Frostlight Egg", "rarity": {}, "availableFromDate": {}},
              "CommonEgg": {"name": "Common Egg", "rarity": "Common"}
            }
            """.trimIndent()
        )

        val parsed = runCatching { MgApi.parseCategory("eggs", body) }
        assertTrue(
            "parseCategory threw on a non-primitive field: ${parsed.exceptionOrNull()}",
            parsed.isSuccess,
        )
        val eggs = parsed.getOrThrow()

        assertEquals(listOf("FrostlightEgg", "CommonEgg"), eggs.keys.toList())
        assertNull(eggs["FrostlightEgg"]?.rarity)
        assertEquals("Frostlight Egg", eggs["FrostlightEgg"]?.name)
        assertEquals("Common", eggs["CommonEgg"]?.rarity)
    }

    @Test fun `a seed's non-primitive eligible shop is skipped, the others kept`() {
        val body = root(
            """
            {
              "SnowPotato": {
                "seed": {"name": "Snow Potato Seed", "rarity": "Rare", "eligibleShops": ["Snow", {}]},
                "plant": {"name": "Snow Potato"},
                "crop": {"name": "Snow Potato"}
              }
            }
            """.trimIndent()
        )

        val parsed = runCatching { MgApi.parseCategory("plants", body) }
        assertTrue(
            "parseCategory threw on a non-primitive eligible shop: ${parsed.exceptionOrNull()}",
            parsed.isSuccess,
        )
        val plants = parsed.getOrThrow()

        assertEquals(listOf("Snow"), plants["SnowPotato"]?.eligibleShops)
    }
}
