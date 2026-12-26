package io.github.johankrs.kiri.core

import kotlin.test.Test
import kotlin.test.assertEquals

class LocalSearchTest {
    @Test fun displayOrderAndAliasesSurviveFiltering() {
        val music = AppEntry("audio", "Home", "Música da sala", "Play Rádio")
        val movies = AppEntry("video", "Watch", "Cinema")
        val apps = LocalSearch.Apps(listOf(movies, music))
        assertEquals(listOf(music), apps.matching("MUSICA"))
        assertEquals(listOf(music), apps.matching("rádio sala"))
        assertEquals(listOf(movies, music), apps.matching("  "))
        assertEquals(emptyList(), apps.matching("aplicativo escondido"))
    }

    @Test fun indexUsesFirstActivityForEachVisibleInitial() {
        val names = listOf("3D", "Água", "Aventura", "Cinema", "🎮", "日本語", "Vídeo")
        assertEquals(mapOf("#" to 0, "A" to 1, "C" to 3, "日" to 5, "V" to 6), LocalSearch.initials(names))
        assertEquals(emptyMap(), LocalSearch.initials(emptyList()))
    }
}
