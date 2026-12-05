package proto.media.fiezta.support.plugins.manifest

import proto.media.fiezta.support.plugins.model.PluginManifest

object PluginDomain {

    fun of(manifest: PluginManifest): String? = manifest.domains.singleOrNull()
}
