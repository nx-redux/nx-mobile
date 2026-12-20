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

enum class TitleElement(val label: String) { CONSOLE("Console"), NAME("Name"), COUNT("Count") }

/**
 * A page with a Page title group and the parts it offers: a tab's selected item's name and count; GAMES covers every
 * game list (the selected game's name, the place) and the Games tab's console over the game, it listing every console.
 */
enum class TitlePage(val elements: List<TitleElement>) {
    // Home's selected row's name and its game's console; no count (its rows are shelves, not a list counted through).
    HOME(listOf(TitleElement.CONSOLE, TitleElement.NAME)),
    GAMES(listOf(TitleElement.CONSOLE, TitleElement.NAME, TitleElement.COUNT)),
    CONSOLES(listOf(TitleElement.NAME, TitleElement.COUNT)),
    COLLECTIONS(listOf(TitleElement.NAME, TitleElement.COUNT)),
    TOOLS(listOf(TitleElement.NAME, TitleElement.COUNT)),
}

data class TitleKey(val page: TitlePage, val element: TitleElement) {
    val stored: String get() = "${page.name}.${element.name}"

    companion object {
        fun fromStored(s: String): TitleKey? {
            val page = TitlePage.entries.firstOrNull { s.startsWith("${it.name}.") } ?: return null
            val element = page.elements.firstOrNull { it.name == s.substringAfter('.') } ?: return null
            return TitleKey(page, element)
        }
    }
}

object InfoToggles {
    /**
     * What a player's old Extra info and Game info leave hidden, so their menus look the same: with Extra info off,
     * every page's every element; with Game info on Details ([achievements] false), every page's achievements.
     */
    fun hiddenAfterExtraInfo(extraInfo: Boolean, achievements: Boolean = true): Set<InfoKey> =
        if (!extraInfo) InfoPage.entries.flatMapTo(LinkedHashSet()) { p -> p.elements.map { InfoKey(p, it) } }
        else if (!achievements) InfoPage.entries.mapTo(LinkedHashSet()) { InfoKey(it, InfoElement.ACHIEVEMENTS) }
        else emptySet()

    /** Every page's Count is off by default; names and console titles stay on. */
    val DEFAULT_TITLE_HIDDEN: Set<TitleKey> =
        TitlePage.entries.filter { TitleElement.COUNT in it.elements }.mapTo(LinkedHashSet()) { TitleKey(it, TitleElement.COUNT) }

    /**
     * What a player's old Page title leaves hidden: with it on, only the default-off counts ([DEFAULT_TITLE_HIDDEN]);
     * with it off, the tabs' names and counts and the game lists' place (never a game's name or console).
     */
    fun titleHiddenAfterPageTitle(pageTitle: Boolean): Set<TitleKey> =
        if (pageTitle) DEFAULT_TITLE_HIDDEN
        else TitlePage.entries.flatMapTo(LinkedHashSet()) { p -> p.elements.map { TitleKey(p, it) } } -
            setOf(TitleKey(TitlePage.GAMES, TitleElement.NAME), TitleKey(TitlePage.GAMES, TitleElement.CONSOLE)) -
            TitlePage.HOME.elements.map { TitleKey(TitlePage.HOME, it) }.toSet()

    /** [hidden] with the onboarding's title row set to [pageTitle]: toggles only the page titles without turning default-off counts on. */
    fun titleHiddenWithPageTitle(hidden: Set<TitleKey>, pageTitle: Boolean): Set<TitleKey> =
        if (pageTitle) hidden - (titleHiddenAfterPageTitle(false) - DEFAULT_TITLE_HIDDEN) else hidden + titleHiddenAfterPageTitle(false)
}

fun AppSettings.infoShown(key: InfoKey): Boolean = key !in infoHidden

fun AppSettings.setInfoShown(key: InfoKey, on: Boolean) {
    infoHidden = if (on) infoHidden - key else infoHidden + key
}

fun AppSettings.titleShown(key: TitleKey): Boolean = key !in titleHidden

fun AppSettings.setTitleShown(key: TitleKey, on: Boolean) {
    titleHidden = if (on) titleHidden - key else titleHidden + key
}

/** A tab's Page title group: every game list's is the Games page's. */
fun titlePageOf(c: MenuCategory): TitlePage? = when (c) {
    MenuCategory.HOME -> TitlePage.HOME
    MenuCategory.GAMES -> TitlePage.GAMES
    MenuCategory.CONSOLES -> TitlePage.CONSOLES
    MenuCategory.COLLECTIONS -> TitlePage.COLLECTIONS
    MenuCategory.TOOLS -> TitlePage.TOOLS
    else -> null
}
