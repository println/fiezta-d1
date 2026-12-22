package proto.media.hyflex.css

internal object CssVariables {

    fun script(variables: Map<String, String>): String {
        val declarations = variables.entries.joinToString("") { (name, value) -> "$name:$value;" }
        return "(function(){var style=document.createElement('style');" +
            "style.textContent=${quote(":root{$declarations}")};" +
            "(document.head||document.documentElement).appendChild(style);})();"
    }

    private fun quote(text: String): String =
        "'" + text.replace("\\", "\\\\").replace("'", "\\'").replace("\n", "\\n") + "'"
}
