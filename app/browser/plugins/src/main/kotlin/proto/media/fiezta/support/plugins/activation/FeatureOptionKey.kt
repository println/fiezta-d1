package proto.media.fiezta.support.plugins.activation

object FeatureOptionKey {

    fun of(pluginId: String, pageId: String, featureId: String): String =
        "pref_plugin_${normalize(pluginId)}_${normalize(pageId)}_${normalize(featureId)}"

    private fun normalize(id: String): String = id.replace('.', '_').replace('-', '_').replace('+', '_')
}
