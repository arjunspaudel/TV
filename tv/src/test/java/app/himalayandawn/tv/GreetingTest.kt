package app.himalayandawn.tv

import org.junit.Assert.assertEquals
import org.junit.Test

class GreetingTest {
    @Test
    fun greetingChangesThroughTheDay() {
        assertEquals("शुभ रात्रि", greetingFor(4))
        assertEquals("शुभ प्रभात", greetingFor(5))
        assertEquals("शुभ दिन", greetingFor(12))
        assertEquals("शुभ सन्ध्या", greetingFor(17))
        assertEquals("शुभ रात्रि", greetingFor(21))
    }
}
