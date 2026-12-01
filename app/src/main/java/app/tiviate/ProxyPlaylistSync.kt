package app.tiviate

import kotlinx.coroutines.flow.first

suspend fun syncProxyPlaylist(graph: AppGraph, accessToken: String): Long {
    val m3uUrl = SupabaseConfig.m3uProxyUrl(accessToken)
    val epgUrl = SupabaseConfig.epgProxyUrl(accessToken)
    val playlistName = "NexaPlay"

    val existing = graph.playlists.playlists.first().firstOrNull()
    return if (existing != null) {
        graph.playlists.updateM3uUrl(
            id = existing.id,
            name = playlistName,
            url = m3uUrl,
            epgUrl = epgUrl,
            userAgent = null,
        )
        existing.id
    } else {
        graph.playlists.addM3uUrl(
            name = playlistName,
            url = m3uUrl,
            epgUrl = epgUrl,
            userAgent = null,
        )
    }
}
