/*
 * Copyright 2024-2026 Leonard Lemke
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package de.lemke.commonutils.ui.widget

import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.min

/** The place and the size of one light on the page, in pixels. */
internal data class LightSpot(
    val x: Float,
    val y: Float,
    val halfWidth: Float,
    val halfHeight: Float,
)

/** Where the lights are at one moment. */
internal data class LightSpots(
    val main: LightSpot,
    val warmer: LightSpot,
    val cooler: LightSpot,
)

/**
 * The page of [width] x [height] pixels that the lights move on. They take their place and size from the whole page, but
 * their ways grow only up to the size of a large phone. So they are as slow on a tablet or a monitor as on a phone.
 */
internal class LightPage(
    private val width: Int,
    private val height: Int,
    private val density: Float,
) {
    private val shorterSide = min(width, height)
    private val shareOfWayX = shareOfWay(PHONE_WIDTH_DP * density, width)
    private val shareOfWayY = shareOfWay(PHONE_HEIGHT_DP * density, height)
    private val shareOfOrbit = shareOfWay(PHONE_WIDTH_DP * density, shorterSide)

    /** The time of a glide to another time of day. Its way grows with the page, so a larger page needs more time. */
    val glideMillis: Float
        get() {
            val longerThanOnPhone = longestGlide(width / density, height / density) / longestGlide(PHONE_WIDTH_DP, PHONE_HEIGHT_DP)
            return (GLIDE_MILLIS * longerThanOnPhone).coerceIn(GLIDE_MILLIS, LONGEST_GLIDE_MILLIS)
        }

    /** The lights around [anchor] at [millis]. The radius of the main one is [size] times the shorter side of the page. */
    fun spotsAt(
        millis: Long,
        anchor: PageShare,
        size: Float,
    ): LightSpots {
        val angle = millis * 2 * PI / ROUND_MILLIS
        val x = width * (anchor.x + MAIN_DRIFT.x.at(angle) * shareOfWayX + SLOW_DRIFT.x.at(angle) * shareOfWayX)
        val y = height * (anchor.y + MAIN_DRIFT.y.at(angle) * shareOfWayY + SLOW_DRIFT.y.at(angle) * shareOfWayY)
        val radius = shorterSide * size * (1 + PULSE.at(angle))

        fun sideSpot(light: SideLight) =
            LightSpot(
                x = x + radius * light.orbit.x.near(ORBIT_CENTER_ANGLE, angle),
                y = y + radius * light.orbit.y.near(ORBIT_CENTER_ANGLE, angle),
                halfWidth = radius * light.radius,
                halfHeight = radius * light.radius,
            )
        return LightSpots(
            main = LightSpot(x, y, halfWidth = radius * MAIN_WIDTH, halfHeight = radius * MAIN_HEIGHT),
            warmer = sideSpot(SideLight.Warmer),
            cooler = sideSpot(SideLight.Cooler),
        )
    }

    /** The wave at [angle], drawn towards its place at [center] by the part of the way that this page leaves out. */
    private fun Wave.near(
        center: Double,
        angle: Double,
    ): Float = at(angle) * shareOfOrbit + at(center) * (1 - shareOfOrbit)
}

private fun shareOfWay(
    longest: Float,
    side: Int,
): Float = min(1f, longest / side)

/** The longest way between the anchors of two times of day on a page of [width] x [height]. */
private fun longestGlide(
    width: Float,
    height: Float,
): Float {
    val anchors = DayLight.entries.map { it.anchor }
    val ways = anchors.flatMap { from -> anchors.map { to -> hypot((to.x - from.x) * width, (to.y - from.y) * height) } }
    return ways.max()
}

/** The size of a large phone. */
private const val PHONE_WIDTH_DP = 480f
private const val PHONE_HEIGHT_DP = 1040f

/** Up to a page of 3840 x 2160 dp, a glide of this time is still slower than the movement of the main light. */
private const val LONGEST_GLIDE_MILLIS = 200_000f

/** At this angle the side lights are to the left and to the right below the main one, apart from each other. */
private const val ORBIT_CENTER_ANGLE = 13.77
