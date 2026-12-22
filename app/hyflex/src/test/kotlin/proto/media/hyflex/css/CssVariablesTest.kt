package proto.media.hyflex.css

import org.junit.Assert.assertEquals
import org.junit.Test

class CssVariablesTest {

    @Test
    fun declaresEveryVariableInARootStyleSheet() {
        val script = CssVariables.script(linkedMapOf("--brand" to "#FA089D", "--gradient" to "linear-gradient(90deg, #FA089D, #02CCFE)"))
        assertEquals(
            "(function(){var style=document.createElement('style');" +
                "style.textContent=':root{--brand:#FA089D;--gradient:linear-gradient(90deg, #FA089D, #02CCFE);}';" +
                "(document.head||document.documentElement).appendChild(style);})();",
            script
        )
    }

    @Test
    fun escapesQuotesAndBackslashesSoAValueCannotBreakOutOfTheString() {
        val script = CssVariables.script(mapOf("--font" to """'Inter', sans\serif"""))
        assertEquals(
            """(function(){var style=document.createElement('style');style.textContent=':root{--font:\'Inter\', sans\\serif;}';(document.head||document.documentElement).appendChild(style);})();""",
            script
        )
    }
}
