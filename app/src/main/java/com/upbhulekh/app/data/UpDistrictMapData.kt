package com.upbhulekh.app.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * Pure GeoJSON parser and ray-casting hit-tester for the offline
 * simplified 75-district Uttar Pradesh boundary map (`res/raw/up_districts.geojson`).
 */
object UpDistrictMapData {
    data class GeoPoint(val lon: Double, val lat: Double)

    data class DistrictShape(
        val code: String,
        val dtCode: String,
        val nameEn: String,
        val nameHi: String,
        val polygons: List<List<GeoPoint>>, // outer rings
        val minLon: Double,
        val maxLon: Double,
        val minLat: Double,
        val maxLat: Double,
        val centerLon: Double,
        val centerLat: Double
    )

    data class MapDataset(
        val districts: List<DistrictShape>,
        val minLon: Double,
        val maxLon: Double,
        val minLat: Double,
        val maxLat: Double
    )

    fun parseGeoJson(rawJson: String): MapDataset {
        val root = JSONObject(rawJson)
        val features = root.getJSONArray("features")
        val shapes = mutableListOf<DistrictShape>()
        var gMinLon = Double.MAX_VALUE
        var gMaxLon = -Double.MAX_VALUE
        var gMinLat = Double.MAX_VALUE
        var gMaxLat = -Double.MAX_VALUE

        for (i in 0 until features.length()) {
            val feat = features.optJSONObject(i) ?: continue
            val props = feat.optJSONObject("properties") ?: continue
            val geom = feat.optJSONObject("geometry") ?: continue
            val type = geom.optString("type")
            val coords = geom.optJSONArray("coordinates") ?: continue

            val outerRings = mutableListOf<List<GeoPoint>>()
            if (type == "Polygon") {
                if (coords.length() > 0) {
                    outerRings.add(parseRing(coords.getJSONArray(0)))
                }
            } else if (type == "MultiPolygon") {
                for (p in 0 until coords.length()) {
                    val poly = coords.optJSONArray(p) ?: continue
                    if (poly.length() > 0) {
                        outerRings.add(parseRing(poly.getJSONArray(0)))
                    }
                }
            }
            val validRings = outerRings.filter { it.size >= 3 }
            if (validRings.isEmpty()) continue

            var minLon = Double.MAX_VALUE
            var maxLon = -Double.MAX_VALUE
            var minLat = Double.MAX_VALUE
            var maxLat = -Double.MAX_VALUE
            for (ring in validRings) {
                for (pt in ring) {
                    if (pt.lon < minLon) minLon = pt.lon
                    if (pt.lon > maxLon) maxLon = pt.lon
                    if (pt.lat < minLat) minLat = pt.lat
                    if (pt.lat > maxLat) maxLat = pt.lat
                }
            }
            if (minLon < gMinLon) gMinLon = minLon
            if (maxLon > gMaxLon) gMaxLon = maxLon
            if (minLat < gMinLat) gMinLat = minLat
            if (maxLat > gMaxLat) gMaxLat = maxLat

            // Use largest outer ring bounding box center for clean label placement
            val mainRing = validRings.maxByOrNull { it.size }!!
            val cLon = (mainRing.minOf { it.lon } + mainRing.maxOf { it.lon }) / 2.0
            val cLat = (mainRing.minOf { it.lat } + mainRing.maxOf { it.lat }) / 2.0

            shapes.add(
                DistrictShape(
                    code = props.optString("code"),
                    dtCode = props.optString("dt_code"),
                    nameEn = props.optString("name_en"),
                    nameHi = props.optString("name_hi"),
                    polygons = validRings,
                    minLon = minLon,
                    maxLon = maxLon,
                    minLat = minLat,
                    maxLat = maxLat,
                    centerLon = cLon,
                    centerLat = cLat
                )
            )
        }
        return MapDataset(
            districts = shapes.sortedBy { it.nameHi },
            minLon = if (gMinLon == Double.MAX_VALUE) 77.0 else gMinLon,
            maxLon = if (gMaxLon == -Double.MAX_VALUE) 85.0 else gMaxLon,
            minLat = if (gMinLat == Double.MAX_VALUE) 23.5 else gMinLat,
            maxLat = if (gMaxLat == -Double.MAX_VALUE) 30.5 else gMaxLat
        )
    }

    private fun parseRing(arr: JSONArray): List<GeoPoint> = buildList(arr.length()) {
        for (i in 0 until arr.length()) {
            val pair = arr.optJSONArray(i) ?: continue
            if (pair.length() >= 2) {
                add(GeoPoint(pair.optDouble(0), pair.optDouble(1)))
            }
        }
    }

    /** Finds the district polygon containing (lon, lat), or null if outside UP. */
    fun hitTest(dataset: MapDataset, lon: Double, lat: Double): DistrictShape? {
        for (d in dataset.districts) {
            if (lon < d.minLon || lon > d.maxLon || lat < d.minLat || lat > d.maxLat) continue
            for (ring in d.polygons) {
                if (pointInPolygon(lon, lat, ring)) return d
            }
        }
        return null
    }

    private fun pointInPolygon(x: Double, y: Double, ring: List<GeoPoint>): Boolean {
        var inside = false
        var j = ring.size - 1
        for (i in ring.indices) {
            val xi = ring[i].lon
            val yi = ring[i].lat
            val xj = ring[j].lon
            val yj = ring[j].lat
            val intersects = ((yi > y) != (yj > y)) &&
                (x < (xj - xi) * (y - yi) / ((yj - yi).takeIf { it != 0.0 } ?: 1e-12) + xi)
            if (intersects) inside = !inside
            j = i
        }
        return inside
    }
}
