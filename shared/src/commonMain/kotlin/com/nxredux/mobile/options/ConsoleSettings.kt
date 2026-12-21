package com.nxredux.mobile.options

import com.nxredux.mobile.gpudriver.GpuDriver
import com.nxredux.mobile.layout.ScreenClass
import com.nxredux.mobile.runner.CoreRegistry
import com.nxredux.mobile.runner.Res3dConsole

/**
 * App-owned settings that belong to a console: shown on the in-game Options pages (by [OptionGroup]), saved like the
 * Frontend rows (`nx_` keys, per game or console). Static and pure, so a settings screen outside a game
 * can offer them without a core. Keyed by console tag, not core: the DS screen rows follow the console's screens; the
 * controller rows ([PadOptions]) and Bottom screen ([BottomScreenOptions]) are shared.
 */
object ConsoleSettings {
    /**
     * [tag]'s rows; [screen] (null: unknown) shapes the DS and 3DS layout rows (the Wii U's by [wiiuWide]), [displayMax] (null: unknown) the DS and 3DS
     * 3D Resolution scales, [biosFiles] (the ".bin" names in the PS2 BIOS folder) the PS2 BIOS row's choices, [gpuDrivers] (null: the feature is unavailable, no row) the GPU driver row's choices.
     * [autoVulkan]: Graphics API's Auto is Vulkan for this console on this phone ([GraphicsApiOptions.autoIsVulkan]).
     * [mali]: the phone's GPU is a Mali, which the Graphics API row's info speaks to ([GraphicsApiOptions.rowFor]); [adreno]
     * likewise an Adreno, where a custom driver decides PS2's Auto.
     * [wiiuWide]: the window is a wide one ([com.nxredux.mobile.layout.isWideWindow]), which sets the Wii U landscape row's default.
     */
    fun tableFor(tag: String, screen: ScreenClass? = null, displayMax: Int? = null, biosFiles: List<String> = emptyList(), gpuDrivers: List<GpuDriver>? = null, autoVulkan: Boolean = false, mali: Boolean = false, wiiuWide: Boolean = true, adreno: Boolean = false): List<FrontendOption> = when {
        NdsOptions.appliesTo(tag) -> NdsOptions.tableFor(screen, displayMax = displayMax) + NdsOptions.shaderScreensRow + NdsOptions.localWirelessRow
        N3dsOptions.appliesTo(tag) -> N3dsOptions.layoutRowsFor(screen) + N3dsOptions.resolutionRows(displayMax) + NdsOptions.shaderScreensRow + N3dsOptions.newControlsRow + N3dsOptions.localWirelessRow
        PspOptions.appliesTo(tag) -> PspOptions.resolutionRows(displayMax) + PspOptions.localWirelessRow
        WiiOptions.appliesTo(tag) -> WiiOptions.table + DolphinOptions.wiiResolutionRows(displayMax)
        DolphinOptions.appliesTo(tag) -> DolphinOptions.resolutionRows(displayMax)
        Ps1Options.appliesTo(tag) -> Ps1Options.resolutionRows(tag, displayMax)
        DcOptions.appliesTo(tag) -> DcOptions.resolutionRows(displayMax)
        N64Options.appliesTo(tag) -> N64Options.resolutionRows(displayMax)
        SaturnOptions.appliesTo(tag) -> SaturnOptions.resolutionRows(displayMax)
        WiiuOptions.appliesTo(tag) -> WiiuOptions.tableFor(wiiuWide) + WiiuOptions.motionRow + resolutionRows(Res3dConsole.CEMU, displayMax) + WiiuOptions.localOnlineRow
        Ps2Options.appliesTo(tag) -> Ps2Options.rowsFor(biosFiles) + Ps2Options.resolutionRows(displayMax)
        else -> emptyList()
    } + graphicsRows(tag, gpuDrivers, autoVulkan, mali, adreno) + BottomScreenOptions.row + PadOptions.tableFor(tag) + SpeedOptions.table + AudioOptions.rowsFor(tag) + FrameSkipOptions.rowsFor(tag)

    /**
     * The row and the value it shows for [value] (stored, else the row default). Only the 3D Resolution scales differ: a
     * stored scale the display no longer reaches (a smaller window, another phone) is added as a choice, labelled "7x", so
     * it still shows and cycles; the unstored default above the list (Max Scale 4x on a 3x display) is not added, the row
     * shows the list's last scale. An unknown stored 3D Resolution mode shows as the default (Auto), a GPU driver that is no longer installed as the default (Default). Any other row is returned as it is.
     */
    fun fitted(option: FrontendOption, value: String): Pair<FrontendOption, String> = when {
        (option.key in MODE_KEYS || option.key == GpuDriverOptions.KEY) && value !in option.values -> option to option.default
        option.key !in SCALE_KEYS || value in option.values -> option to value
        value == option.default -> option to option.values.last()
        else -> option.copy(values = option.values + value, valueLabels = option.valueLabels + "${value}x") to value
    }

    private val MODE_KEYS = Res3dConsole.entries.map { it.modeKey }.toSet()
    private val SCALE_KEYS = Res3dConsole.entries.flatMap { listOf(it.maxScaleKey, it.scaleKey) }.toSet()

    private fun graphicsRows(tag: String, gpuDrivers: List<GpuDriver>?, autoVulkan: Boolean, mali: Boolean, adreno: Boolean): List<FrontendOption> {
        val switch = CoreRegistry.forTag(tag)?.vulkan ?: return emptyList()
        val drivers = GpuDriverOptions.appliesTo(tag, gpuDrivers != null)
        if (switch.vulkanOnly) return if (drivers) listOf(GpuDriverOptions.row(gpuDrivers.orEmpty(), vulkanOnly = true)) else emptyList()
        // On a Mali (or, for PS2, an Adreno) GPU the driver picked here decides what Auto is: the row stays on Auto, or
        // picking the system driver would hide the row needed to pick a custom one again.
        val adrenoDriver = adreno && switch.adrenoAutoWithCustomDriver
        val driverDecidesAuto = mali && switch.autoOnMali && switch.maliNeedsCustomDriver || adrenoDriver
        return listOf(GraphicsApiOptions.rowFor(autoVulkan, mali, drivers, n64 = CoreRegistry.consoleOf(tag)?.id == "n64", adrenoDriver = adrenoDriver)) +
            (if (drivers) listOf(GpuDriverOptions.row(gpuDrivers.orEmpty(), autoVulkan || driverDecidesAuto)) else emptyList())
    }

    /** Every console's rows (keys are unique across them); built when read, as [NdsOptions.table]. */
    val all: List<FrontendOption> get() =
        NdsOptions.table + NdsOptions.localWirelessRow + N3dsOptions.layoutRows + N3dsOptions.resolutionRows(null) + N3dsOptions.newControlsRow + N3dsOptions.localWirelessRow + PspOptions.localWirelessRow + WiiOptions.table + DolphinOptions.resolutionRows(null) + Ps1Options.allResolutionRows + DcOptions.resolutionRows(null) + N64Options.resolutionRows(null) + SaturnOptions.resolutionRows(null) + WiiuOptions.table + WiiuOptions.motionRow + resolutionRows(Res3dConsole.CEMU, null) + WiiuOptions.localOnlineRow + Ps2Options.biosRow(emptyList()) + Ps2Options.resolutionRows(null) + GraphicsApiOptions.row + GpuDriverOptions.row(emptyList()) + BottomScreenOptions.row + PadOptions.all + SpeedOptions.table + AudioOptions.rows + AudioOptions.micButtonRow + FrameSkipOptions.row
}
