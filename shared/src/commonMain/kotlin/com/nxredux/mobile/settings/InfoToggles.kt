package com.nxredux.mobile.settings

/** One piece of a game's info that a Layouts page's Info group shows or hides. Home's reason always shows. */
enum class InfoElement(val label: String) {
    DETAILS("Details"), DESCRIPTION("Description"), ACHIEVEMENTS("Achievements"), PLAY_TIME("Play time"),
}

/** A page with an Info group and the elements it offers. GAMES covers the Games tab and every console's and collection's game list. */
enum class InfoPage(val elements: List<InfoElement>) {
    HOME(listOf(InfoElement.DETAILS, InfoElement.DESCRIPTION, InfoElement.ACHIEVEMENTS, InfoElement.PLAY_TIME)),
    GAMES(listOf(InfoElement.DETAILS, InfoElement.DESCRIPTION, InfoElement.ACHIEVEMENTS, InfoElement.PLAY_TIME)),
    SWITCHER(listOf(InfoElement.DETAILS, InfoElement.ACHIEVEMENTS, InfoElement.PLAY_TIME)),
}

data class InfoKey(val page: InfoPage, val element: InfoElement) {
    val stored: String get() = "${page.name}.${element.name}"

    companion object {
        /** Null for anything that is not one of a page's own elements, so a stale or foreign entry is dropped. */
        fun fromStored(s: String): InfoKey? {
            val page = InfoPage.entries.firstOrNull { s.startsWith("${it.name}.") } ?: return null
            val element = page.elements.firstOrNull { it.name == s.substringAfter('.') } ?: return null
            return InfoKey(page, element)
        }
    }
}

object InfoToggles {
    /** What a player's old Extra info leaves hidden: with it off, every page's every element, so their menus look the same. */
    fun hiddenAfterExtraInfo(extraInfo: Boolean): Set<InfoKey> =
        if (extraInfo) emptySet() else InfoPage.entries.flatMapTo(LinkedHashSet()) { p -> p.elements.map { InfoKey(p, it) } }
}

fun AppSettings.infoShown(key: InfoKey): Boolean = key !in infoHidden

fun AppSettings.setInfoShown(key: InfoKey, on: Boolean) {
    infoHidden = if (on) infoHidden - key else infoHidden + key
}
