package com.nxredux.mobile.settings

import com.nxredux.mobile.achievements.RaSortOrder
import com.nxredux.mobile.runner.ContentRef

/**
 * An in-memory [AppSettings]: every setting tests read or write is a plain field; any other interface default drops its
 * writes, so a test that needs one kept overrides it in a subclass.
 */
open class FakeAppSettings(
    override var treeRef: ContentRef? = null,
    override var padSkin: Boolean = true,
    override var menuStyles: Map<MenuCategory, MenuStyle> = emptyMap(),
    override var gameListStyle: MenuStyle = MenuStyles.DEFAULT_GAME_LIST_STYLE,
    override var androidGamesAsked: Boolean = false,
) : AppSettings {
    override var extraFolders: List<ExtraFolder> = emptyList()
    override var defaultTags: Map<String, String> = emptyMap()
    override var padTheme: PadTheme = PadTheme.DEFAULT
    override var menuOrientations: Map<MenuCategory, MenuOrientation> = emptyMap()
    override var gameListOrientation: MenuOrientation = MenuStyles.DEFAULT_ORIENTATION
    override var gameListVerticalAlignment: VerticalListAlignment = VerticalListAlignment.DEFAULT
    override var toolApps: List<String> = emptyList()
    override var hiddenApps: List<String> = emptyList()
    override var hideAppConfirmOff = false
    override var androidConsoleApps: List<String> = emptyList()
    override var androidNames: Map<String, String> = emptyMap()
    override var androidPins: List<String> = emptyList()
    override var raEnabled = false
    override var raUsername = ""
    override var raToken: String? = null
    override var raShowNotifications = true
    override var raNotificationSeconds = 3
    override var raProgressSeconds = 1
    override var raSortOrder = RaSortOrder.DEFAULT
    override var ssUsername = ""
    override var ssPassword: String? = null
    override var sgdbApiKey: String? = null
    override var artReplaceExisting = false
    override var sgdbTipHidden = false
    override var showHomeTab = true
    override var showConsolesTab = true
    override var showCollectionsTab = true
    override var showToolsTab = true
    override var showWidgetsPage = false
    override var lockWidgets = false
    override var widgetList = ""
    override var showNewShelf = true
    override var showPickUpShelf = true
    override var showGameSuggestions = true
    override var showNotStartedShelf = true
    override var showNetplayHint = true
    override var consoleArt = ConsoleArt.DEFAULT
    override var unselectedArt = com.nxredux.mobile.settings.UnselectedArt.DEFAULT
    override var appIconStyle = com.nxredux.mobile.settings.AppIconStyle.DEFAULT
    override var gameListArt = GameListArt.DEFAULT
    override var homeListArt = GameListArt.DEFAULT
    override var homeGridArt = GridArt.DEFAULT
    override var homeCarouselArt = CarouselArt.DEFAULT
    override var homeListBadges = false
    override var homeCarouselBackdrop = true
    override var homeCarouselAlignment: VerticalListAlignment = VerticalListAlignment.DEFAULT
    override var carouselArt = CarouselArt.DEFAULT
    override var gameListGridArt = GridArt.DEFAULT
    override var gameListBackdrop = true
    override var backdropArt = BackdropArt.DEFAULT
    override var menuButtonHints = MenuStyles.DEFAULT_BUTTON_HINTS
    override var menuHomeStats = true
    override var infoHidden: Set<InfoKey> = emptySet()
    override var menuTabWords = MenuStyles.DEFAULT_TAB_WORDS
    override var menuTabName = true
    override var titleHidden: Set<TitleKey> = InfoToggles.DEFAULT_TITLE_HIDDEN
    override var menuRecentIcon = true
    override var menuSearchIcon = true
    override var gameListLayoutOptions = true
    override var gameListAchievementsPanel = true
    override var padVibration = PadVibration.DEFAULT
    override var gameRumble = GameRumble.DEFAULT
    override var accent = AccentPreset.DEFAULT
    override var secondaryAccent: SecondaryAccent = SecondaryAccent.DEFAULT
    override var downloadPlayOff: Set<String> = emptySet()
    override var downloadPlayAsked: Set<String> = emptySet()
}
