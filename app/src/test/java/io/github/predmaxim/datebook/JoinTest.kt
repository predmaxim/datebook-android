package io.github.predmaxim.datebook

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Те же случаи, что в tests/omcal_test.py календаря для компьютера. */
class JoinTest {
    @Test fun `ссылка Teams из href`() = assertEquals(
        "https://teams.microsoft.com/l/meetup-join/19%3ameeting_x/0?context=1",
        findJoin("""<a href="https://teams.microsoft.com/l/meetup-join/19%3ameeting_x/0?context=1">Click here to join</a>"""),
    )

    @Test fun `точка в конце не входит в ссылку`() =
        assertEquals("https://acme.zoom.us/j/123456789?pwd=x", findJoin("Join: https://acme.zoom.us/j/123456789?pwd=x."))

    @Test fun `Meet и Телемост`() {
        assertEquals("https://meet.google.com/abc-defg-hij", findJoin(null, "meet https://meet.google.com/abc-defg-hij"))
        assertEquals("https://telemost.yandex.ru/j/12345678901234", findJoin("Встреча: https://telemost.yandex.ru/j/12345678901234"))
        assertEquals("https://telemost.360.yandex.ru/j/5566778899", findJoin("", "https://telemost.360.yandex.ru/j/5566778899"))
    }

    @Test fun `амперсанд из HTML раскрывается`() =
        assertEquals("https://zoom.us/j/1?a=1&b=2", findJoin("https://zoom.us/j/1?a=1&amp;b=2"))

    @Test fun `чужие и незащищённые адреса не годятся`() {
        assertNull(findJoin("http://teams.microsoft.com/l/meetup-join/x"))
        assertNull(findJoin("https://evil.example/zoom.us/j/1"))
        assertNull(findJoin("https://telemost.yandex.ru.evil.example/j/1"))
        assertNull(findJoin(null, ""))
    }
}
