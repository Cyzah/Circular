package com.cyzah.circular.domain.settings

import com.cyzah.circular.core.graphics.BatteryHeader
import com.cyzah.circular.core.graphics.TechnologyText
import com.cyzah.circular.core.graphics.geometry.RingGapPolicy

class SettingsSnapshot private constructor(
    private val mode: Int,
    private val size: Int,
    private val batterySize: Int,
    private val coloured: Boolean,
    private val weight: Int,
    private val signalWeight: Int,
    private val wifiWeight: Int,
    private val technologyWeight: Int,
    private val wifiScale: Int,
    private val technologyScale: Int,
    private val percentScale: Int,
    private val percentWeight: Int,
    private val swapContents: Boolean,
    private val keepMergedShade: Boolean,
    private val stackedShade: Boolean,
    private val groupedDots: Boolean,
    private val capsuleDual: Boolean,
    private val duoDual: Boolean,
    private val chargeColor: Int,
    private val lowColor: Int,
    private val saverColor: Int,
    private val performanceColor: Int,
    private val lowBatteryThreshold: Int,
    private val showPercent: Boolean,
    private val lockscreen: Boolean,
    private val aod: Boolean,
    private val diagnosticRequest: String?,
    private val technologyText: String,
    private val batteryNumberPlacement: BatteryNumberPlacement,
    private val contentOffsets: ContentOffsets,
    private val statusBarIconOffset: StatusBarIconOffset,
    private val statusFont: StatusFontSelection,
    private val showChargeGlyph: Boolean,
    private val fixedBottomOpening: Boolean,
    private val fixedBottomOpeningAngleTenths: Int,
    private val duoSingleDotWeight: Int,
    private val groupedDataOnly: Boolean,
    private val capsuleDataOnly: Boolean,
    private val duoDataOnly: Boolean,
    private val equalRingDual: Boolean,
    private val equalRingDataOnly: Boolean,
    private val equalRingVertical: Boolean,
    private val equalRingDataCardEnd: Boolean,
    private val equalRingSingleGap: Int,
    private val equalRingDualGap: Int,
    private val stackedRingDual: Boolean,
    private val stackedRingDataOnly: Boolean
) {
    fun mode(): Int {
        return mode
    }

    /** Effective icon configuration; diagnostic commands have their own delivery channel.  */
    fun sameAppearanceAs(other: SettingsSnapshot?): Boolean {
        return other != null && mode == other.mode && size == other.size && batterySize == other.batterySize && coloured == other.coloured && weight == other.weight && signalWeight == other.signalWeight && wifiWeight == other.wifiWeight && technologyWeight == other.technologyWeight && wifiScale == other.wifiScale && technologyScale == other.technologyScale && percentScale == other.percentScale && percentWeight == other.percentWeight && swapContents == other.swapContents && keepMergedShade == other.keepMergedShade && stackedShade == other.stackedShade && groupedDots == other.groupedDots && capsuleDual == other.capsuleDual && duoDual == other.duoDual && chargeColor == other.chargeColor && lowColor == other.lowColor && saverColor == other.saverColor && performanceColor == other.performanceColor && lowBatteryThreshold == other.lowBatteryThreshold && showPercent == other.showPercent && lockscreen == other.lockscreen && aod == other.aod && technologyText == other.technologyText
                && batteryNumberPlacement == other.batteryNumberPlacement && contentOffsets.equals(other.contentOffsets)
                && statusBarIconOffset.equals(other.statusBarIconOffset)
                && statusFont == other.statusFont && showChargeGlyph == other.showChargeGlyph
                && fixedBottomOpening == other.fixedBottomOpening
                && fixedBottomOpeningAngleTenths == other.fixedBottomOpeningAngleTenths
                && duoSingleDotWeight == other.duoSingleDotWeight
                && groupedDataOnly == other.groupedDataOnly
                && capsuleDataOnly == other.capsuleDataOnly
                && duoDataOnly == other.duoDataOnly
                && equalRingDual == other.equalRingDual
                && equalRingDataOnly == other.equalRingDataOnly
                && equalRingVertical == other.equalRingVertical
                && equalRingDataCardEnd == other.equalRingDataCardEnd
                && equalRingSingleGap == other.equalRingSingleGap
                && equalRingDualGap == other.equalRingDualGap
                && stackedRingDual == other.stackedRingDual
                && stackedRingDataOnly == other.stackedRingDataOnly
    }

    fun size(): Int {
        return size
    }

    fun batterySize(): Int {
        return batterySize
    }

    fun coloured(): Boolean {
        return coloured
    }

    fun weight(): Int {
        return weight
    }

    fun signalWeight(): Int {
        return signalWeight
    }

    fun duoSingleDotWeight(): Int = duoSingleDotWeight

    fun wifiWeight(): Int {
        return wifiWeight
    }

    fun technologyWeight(): Int {
        return technologyWeight
    }

    fun wifiScale(): Int {
        return wifiScale
    }

    fun technologyScale(): Int {
        return technologyScale
    }

    fun percentScale(): Int {
        return percentScale
    }

    fun percentWeight(): Int {
        return percentWeight
    }

    fun swapContents(): Boolean {
        return swapContents
    }

    fun keepMergedShade(): Boolean {
        return keepMergedShade
    }

    fun stackedShade(): Boolean {
        return stackedShade
    }

    fun groupedDots(): Boolean {
        return groupedDots
    }

    fun capsuleDual(): Boolean {
        return capsuleDual
    }

    fun duoDual(): Boolean {
        return duoDual
    }

    fun equalRingDual(): Boolean {
        return equalRingDual
    }

    fun equalRingDataOnly(): Boolean {
        return equalRingDataOnly
    }

    fun equalRingVertical(): Boolean {
        return equalRingVertical
    }

    fun equalRingDataCardEnd(): Boolean {
        return equalRingDataCardEnd
    }

    fun equalRingSingleGap(): Int {
        return equalRingSingleGap
    }

    fun equalRingDualGap(): Int {
        return equalRingDualGap
    }

    fun stackedRingDual(): Boolean {
        return stackedRingDual
    }

    fun stackedRingDataOnly(): Boolean {
        return stackedRingDataOnly
    }

    fun dualStyle(): DualStyle {
        return DualStyle.Companion.from(groupedDots, capsuleDual, duoDual, equalRingDual, stackedRingDual)
    }

    fun dataOnlyFor(style: DualStyle?): Boolean {
        return when (style) {
            DualStyle.GROUPED -> groupedDataOnly
            DualStyle.CAPSULE -> capsuleDataOnly
            DualStyle.DUO -> duoDataOnly
            DualStyle.EQUAL_RING -> equalRingDataOnly
            DualStyle.STACKED_RING -> stackedRingDataOnly
            else -> false
        }
    }

    /** Whether the active dual-card style shows only the default data SIM in the status bar. */
    fun dataOnly(): Boolean {
        return dataOnlyFor(dualStyle())
    }

    fun chargeColor(): Int {
        return chargeColor
    }

    fun lowColor(): Int {
        return lowColor
    }

    fun saverColor(): Int {
        return saverColor
    }

    fun performanceColor(): Int {
        return performanceColor
    }

    fun lowBatteryThreshold(): Int {
        return lowBatteryThreshold
    }

    fun showPercent(): Boolean {
        return showPercent
    }

    fun showChargeGlyph(): Boolean = showChargeGlyph

    fun fixedBottomOpening(): Boolean = fixedBottomOpening

    fun fixedBottomOpeningAngleTenths(): Int = fixedBottomOpeningAngleTenths

    fun lockscreen(): Boolean {
        return lockscreen
    }

    fun aod(): Boolean {
        return aod
    }

    fun diagnosticRequest(): String? {
        return diagnosticRequest
    }

    fun technologyText(): String {
        return technologyText
    }

    fun batteryNumberPlacement(): BatteryNumberPlacement {
        return batteryNumberPlacement
    }

    fun contentOffsets(): ContentOffsets {
        return contentOffsets
    }

    fun statusBarIconOffset(): StatusBarIconOffset {
        return statusBarIconOffset
    }

    fun statusFont(): StatusFontSelection = statusFont

    companion object {
        @JvmStatic fun from(values: SettingsValues): SettingsSnapshot {
            val hasLegacyWeight = values.contains(SettingsSchema.WEIGHT)
            val legacyWeight = if (hasLegacyWeight)
                DisplayPolicy.weight(values.getInt(SettingsSchema.WEIGHT, 100))
            else
                100
            val weight = if (values.contains(SettingsSchema.WEIGHT_V2))
                DisplayPolicy.weight(values.getInt(SettingsSchema.WEIGHT_V2, 100))
            else
                if (hasLegacyWeight)
                    AppearanceScale.weightFromLegacy(legacyWeight)
                else
                    100
            val signalWeight = if (values.contains(SettingsSchema.SIGNAL_WEIGHT_V2))
                DisplayPolicy.weight(values.getInt(SettingsSchema.SIGNAL_WEIGHT_V2, weight))
            else
                weight
            val wifiWeight = DisplayPolicy.weight(
                values.getInt(
                    SettingsSchema.WIFI_WEIGHT,
                    legacyWeight
                )
            )
            val technologyWeight = if (values.contains(SettingsSchema.TECHNOLOGY_WEIGHT_V2))
                DisplayPolicy.weight(
                    values.getInt(
                        SettingsSchema.TECHNOLOGY_WEIGHT_V2,
                        100
                    )
                )
            else
                if (values.contains(SettingsSchema.TECHNOLOGY_WEIGHT))
                    AppearanceScale.weightFromLegacy(
                        values.getInt(
                            SettingsSchema.TECHNOLOGY_WEIGHT,
                            legacyWeight
                        )
                    )
                else
                    if (hasLegacyWeight)
                        AppearanceScale.weightFromLegacy(legacyWeight)
                    else
                        100
            val wifiScale = DisplayPolicy.centrePercent(
                values.getInt(
                    SettingsSchema.WIFI_SCALE,
                    100
                )
            )
            val technologyScale = if (values.contains(SettingsSchema.TECHNOLOGY_SCALE_V2))
                DisplayPolicy.centrePercent(
                    values.getInt(
                        SettingsSchema.TECHNOLOGY_SCALE_V2,
                        100
                    )
                )
            else
                if (values.contains(SettingsSchema.TECHNOLOGY_SCALE))
                    AppearanceScale.sizeFromLegacy(
                        values.getInt(SettingsSchema.TECHNOLOGY_SCALE, 100)
                    )
                else
                    100
            val percentScale = if (values.contains(SettingsSchema.PERCENT_SCALE_V2))
                BatteryHeader.scale(values.getInt(SettingsSchema.PERCENT_SCALE_V2, 100))
            else
                if (values.contains(SettingsSchema.PERCENT_SCALE))
                    BatteryHeader.fromLegacy(
                        values.getInt(
                            SettingsSchema.PERCENT_SCALE,
                            100
                        )
                    )
                else
                    100
            val percentWeight = if (values.contains(SettingsSchema.PERCENT_WEIGHT_V2))
                BatteryHeader.weight(
                    values.getInt(
                        SettingsSchema.PERCENT_WEIGHT_V2,
                        100
                    )
                )
            else
                if (values.contains(SettingsSchema.PERCENT_WEIGHT))
                    BatteryHeader.weightFromLegacy(
                        values.getInt(SettingsSchema.PERCENT_WEIGHT, 100)
                    )
                else
                    BatteryHeader.weightFromLegacy(legacyWeight)

            val grouped = values.getBoolean(SettingsSchema.GROUPED_DOTS, false)
            val capsule = values.getBoolean(SettingsSchema.CAPSULE_DUAL, false)
            val duo = values.getBoolean(SettingsSchema.DUO_DUAL, false)
            val equalRing = values.getBoolean(SettingsSchema.EQUAL_RING_DUAL, false)
            val stackedRing = values.getBoolean(SettingsSchema.STACKED_RING_DUAL, false)
            val style: DualStyle? = DualStyle.Companion.from(grouped, capsule, duo, equalRing, stackedRing)
            val activeSize = DisplayPolicy.size(values.getInt(SettingsSchema.SIZE, 24))
            val batterySize = if (style == DualStyle.DUO)
                activeSize
            else
                batterySize(values.getString(SettingsSchema.STYLE_PROFILE_DUO, ""))
            var diagnosticRequest = values.getString(
                SettingsSchema.DIAGNOSTIC_REQUEST,
                ""
            )!!
            if (diagnosticRequest.length > 128) {
                diagnosticRequest = ""
            }
            val fixedBottomOpeningAngleTenths =
                RingGapPolicy.clampFixedBottomOpeningTenths(
                    values.getInt(SettingsSchema.FIXED_BOTTOM_OPENING_ANGLE_TENTHS, 0)
                )

            return SettingsSnapshot(
                DisplayPolicy.mode(values.getInt(SettingsSchema.MODE, 0)),
                activeSize,
                batterySize,
                values.getBoolean(SettingsSchema.COLOUR, true),
                weight,
                signalWeight,
                wifiWeight,
                technologyWeight,
                wifiScale,
                technologyScale,
                percentScale,
                percentWeight,
                values.getBoolean(SettingsSchema.SWAP_CONTENTS, false),
                values.getBoolean(SettingsSchema.KEEP_MERGED_SHADE, false),
                values.getBoolean(SettingsSchema.STACKED_SHADE, true),
                style == DualStyle.GROUPED,
                style == DualStyle.CAPSULE,
                style == DualStyle.DUO,
                StatusColors.opaque(
                    values.getInt(
                        SettingsSchema.CHARGE_COLOR,
                        StatusColors.CHARGING
                    )
                ),
                StatusColors.opaque(
                    values.getInt(
                        SettingsSchema.LOW_COLOR,
                        StatusColors.LOW
                    )
                ),
                StatusColors.opaque(
                    values.getInt(
                        SettingsSchema.SAVER_COLOR,
                        StatusColors.SAVER
                    )
                ),
                StatusColors.opaque(
                    values.getInt(
                        SettingsSchema.PERFORMANCE_COLOR,
                        StatusColors.PERFORMANCE
                    )
                ),
                DisplayPolicy.lowBatteryThreshold(
                    values.getInt(
                        SettingsSchema.LOW_BATTERY_THRESHOLD,
                        DisplayPolicy.DEFAULT_LOW_BATTERY_THRESHOLD
                    )
                ),
                values.getBoolean(SettingsSchema.SHOW_PERCENT, false),
                values.getBoolean(SettingsSchema.LOCKSCREEN, true),
                values.getBoolean(SettingsSchema.AOD, true),
                diagnosticRequest,
                TechnologyText.Companion.sanitize(
                    values.getString(
                        SettingsSchema.TECHNOLOGY_TEXT,
                        ""
                    )
                ),
                BatteryNumberPlacement.from(
                    values.getInt(
                        SettingsSchema.BATTERY_NUMBER_PLACEMENT,
                        BatteryNumberPlacement.DEFAULT.value
                    )
                ),
                SettingsRowSerializer.contentOffsets(values),
                SettingsRowSerializer.statusBarIconOffset(values),
                StatusFontSelection.decode(values.getString(SettingsSchema.STATUS_FONT_SOURCE, null)),
                values.getBoolean(SettingsSchema.SHOW_CHARGE_GLYPH, false),
                values.getBoolean(SettingsSchema.FIXED_BOTTOM_OPENING, false),
                fixedBottomOpeningAngleTenths,
                SettingsRowSerializer.duoSingleDotWeight(values),
                values.getBoolean(SettingsSchema.GROUPED_DATA_ONLY, false),
                values.getBoolean(SettingsSchema.CAPSULE_DATA_ONLY, false),
                values.getBoolean(SettingsSchema.DUO_DATA_ONLY, false),
                style == DualStyle.EQUAL_RING,
                values.getBoolean(SettingsSchema.EQUAL_RING_DATA_ONLY, false),
                values.getBoolean(SettingsSchema.EQUAL_RING_VERTICAL, false),
                values.getBoolean(SettingsSchema.EQUAL_RING_DATA_CARD_END, false),
                SettingsRowSerializer.equalRingSingleGap(values),
                SettingsRowSerializer.equalRingDualGap(values),
                style == DualStyle.STACKED_RING,
                values.getBoolean(SettingsSchema.STACKED_RING_DATA_ONLY, false)
            )
        }

        private fun batterySize(duoProfileValue: String?): Int {
            val duoProfile: StyleProfile? = StyleProfile.Companion.decode(duoProfileValue)
            val size = if (duoProfile == null)
                StyleProfile.Companion.defaults(DualStyle.DUO)!!.size
            else
                duoProfile.size
            return SizePolicy.clamp(DualStyle.DUO, size)
        }
    }
}
