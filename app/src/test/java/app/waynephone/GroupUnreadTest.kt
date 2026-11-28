package app.waynephone

import app.waynephone.data.Unread
import app.waynephone.data.groupUnread
import org.junit.Assert.assertEquals
import org.junit.Test

class GroupUnreadTest {
    private fun u(key: String, pkg: String, from: String, time: Long, missed: Boolean = false) =
        Unread(key, pkg, from, "hi", time, missed, null)

    @Test fun groupsByPersonAppAndKind() {
        val groups = groupUnread(
            listOf(
                u("1", "com.whatsapp", "Linda", 100),
                u("2", "com.whatsapp", "Linda", 300),
                u("3", "sms", "Jen", 200),
                u("4", "dialer", "Mike", 250, missed = true),
                u("5", "dialer", "Mike", 260, missed = true),
                u("6", "sms", "Linda", 50),
            ),
        )
        assertEquals(listOf("Linda" to 2, "Mike" to 2, "Jen" to 1, "Linda" to 1), groups.map { it.from to it.count })
        assertEquals("2", groups.first().latest.key)
    }
}
