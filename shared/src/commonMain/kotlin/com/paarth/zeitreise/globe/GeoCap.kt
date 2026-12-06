package com.paarth.zeitreise.globe

import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.sin
import kotlin.math.sqrt

/** Below this length the average of a ring's vectors has no usable direction. */
private const val DEGENERATE_LENGTH = 1e-9

/** Radius at which a region covers the whole visible hemisphere. */
private const val HEMISPHERE_DEGREES = 90.0

/**
 * A circular region on the sphere, used to frame a country on screen.
 *
 * @property center the point the region is centred on.
 * @property radiusDegrees the angle from [center] to the region's farthest point.
 */
internal data class GeoCap(val center: GeoPoint, val radiusDegrees: Double) {
    /** The zoom at which this region spans [fill] of the globe's radius at zoom one. */
    fun framingZoom(fill: Double): Double {
        val reach = sin(radiusDegrees.toRadians())
        return when {
            radiusDegrees >= HEMISPHERE_DEGREES -> MIN_ZOOM
            reach <= 0.0 -> MAX_ZOOM
            else -> (fill / reach).coerceIn(MIN_ZOOM, MAX_ZOOM)
        }
    }
}

/** The cap that holds every vertex of packed `x, y, z` unit-sphere triples. */
internal fun boundingCap(sphere: DoubleArray): GeoCap {
    require(sphere.size >= SPHERE_STRIDE) { "A cap needs at least one vertex, got ${sphere.size} values" }

    var sumX = 0.0
    var sumY = 0.0
    var sumZ = 0.0
    var index = 0
    while (index < sphere.size) {
        sumX += sphere[index]
        sumY += sphere[index + 1]
        sumZ += sphere[index + 2]
        index += SPHERE_STRIDE
    }
    val length = sqrt(sumX * sumX + sumY * sumY + sumZ * sumZ)
    val center = if (length > DEGENERATE_LENGTH) {
        SpherePoint(sumX / length, sumY / length, sumZ / length)
    } else {
        SpherePoint(sphere[0], sphere[1], sphere[2])
    }

    var widest = 0.0
    index = 0
    while (index < sphere.size) {
        val dot = center.x * sphere[index] + center.y * sphere[index + 1] + center.z * sphere[index + 2]
        widest = maxOf(widest, acos(dot.coerceIn(-1.0, 1.0)))
        index += SPHERE_STRIDE
    }
    return GeoCap(center = center.toGeoPoint(), radiusDegrees = widest.toDegrees())
}

/** The cap that holds all [points], but at least [minRadiusDegrees] wide, or `null` if there are none. */
internal fun capAround(points: List<GeoPoint>, minRadiusDegrees: Double): GeoCap? {
    if (points.isEmpty()) return null
    val sphere = DoubleArray(points.size * SPHERE_STRIDE)
    points.forEachIndexed { index, point ->
        val vector = point.toSpherePoint()
        sphere[index * SPHERE_STRIDE] = vector.x
        sphere[index * SPHERE_STRIDE + 1] = vector.y
        sphere[index * SPHERE_STRIDE + 2] = vector.z
    }
    val cap = boundingCap(sphere)
    return cap.copy(radiusDegrees = maxOf(cap.radiusDegrees, minRadiusDegrees))
}

/** The smallest cap that holds both this cap and [other], used to frame two regions at once. */
internal infix fun GeoCap.union(other: GeoCap): GeoCap {
    val apart = center.angleTo(other.center)
    return when {
        apart + other.radiusDegrees <= radiusDegrees -> this
        apart + radiusDegrees <= other.radiusDegrees -> other
        else -> {
            val radius = (apart + radiusDegrees + other.radiusDegrees) / 2
            GeoCap(
                center = center.towards(other.center, fraction = (radius - radiusDegrees) / apart),
                radiusDegrees = radius.coerceAtMost(DEGREES_PER_HALF_TURN),
            )
        }
    }
}

/**
 * This cap together with [other] when both fit in a cap at most [maxRadiusDegrees] wide, or this cap
 * alone when they lie too far apart, since a region far from the centre ends up small near the rim.
 */
internal fun GeoCap.unionWithin(other: GeoCap, maxRadiusDegrees: Double): GeoCap =
    (this union other).takeIf { it.radiusDegrees <= maxRadiusDegrees } ?: this

/** The point [fraction] of the way along the great circle to [other]. */
private fun GeoPoint.towards(other: GeoPoint, fraction: Double): GeoPoint {
    val from = toSpherePoint()
    val to = other.toSpherePoint()
    val angle = angleTo(other).toRadians()
    val sinAngle = sin(angle)
    if (sinAngle < DEGENERATE_LENGTH) return this
    val fromWeight = sin((1 - fraction) * angle) / sinAngle
    val toWeight = sin(fraction * angle) / sinAngle
    return SpherePoint(
        x = from.x * fromWeight + to.x * toWeight,
        y = from.y * fromWeight + to.y * toWeight,
        z = from.z * fromWeight + to.z * toWeight,
    ).toGeoPoint()
}

/** Converts a unit-sphere vector back to latitude and longitude. */
internal fun SpherePoint.toGeoPoint(): GeoPoint = GeoPoint(
    latitude = asin(y.coerceIn(-1.0, 1.0)).toDegrees(),
    longitude = atan2(x, z).toDegrees(),
)
