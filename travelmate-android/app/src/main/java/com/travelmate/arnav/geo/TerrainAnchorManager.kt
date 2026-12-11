package com.travelmate.arnav.geo

import com.google.ar.core.Anchor
import com.google.ar.core.Earth
import com.google.ar.core.TrackingState
import com.travelmate.arnav.domain.model.GeoPoint
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

data class TerrainAnchorDiagnostics(
    val activeCount: Int = 0,
    val pendingCount: Int = 0,
    val failedCount: Int = 0,
    val lastResolveStateName: String? = null
)

data class ResolvedTerrainAnchor(
    val orderIndex: Int,
    val point: GeoPoint,
    val worldX: Float,
    val worldY: Float,
    val worldZ: Float
)

/**
 * Quản lý chuỗi Terrain Anchors theo cửa sổ 5m–45m phía trước khi Geospatial ở trạng thái LOCALIZED.
 * Giới hạn số anchor hoạt động đồng thời (<= 8) và tự động detach các điểm đã đi qua để tiết kiệm tài nguyên ARCore.
 */
class TerrainAnchorManager(
    private val minSpacingMeters: Double = 6.0,
    private val maxActiveAnchors: Int = 8
) {

    private data class AnchorEntry(
        val key: String,
        val orderIndex: Int,
        val point: GeoPoint,
        val anchor: Anchor
    )

    private val anchors = ConcurrentHashMap<String, AnchorEntry>()
    private val pendingResolves = ConcurrentHashMap.newKeySet<String>()
    private val failedResolveCount = AtomicInteger(0)

    @Volatile
    private var lastResolveStateName: String? = null

    fun syncWindow(earth: Earth, forwardWaypoints: List<GeoPoint>) {
        if (earth.trackingState != TrackingState.TRACKING || forwardWaypoints.isEmpty()) return

        val selectedTargets = selectSparseTargets(forwardWaypoints)
        val targetKeys = selectedTargets.map { keyFor(it) }.toSet()

        // Gỡ bỏ các anchor cũ đã lùi ra sau lưng
        val toRemove = anchors.keys.filter { it !in targetKeys }
        toRemove.forEach { oldKey ->
            anchors.remove(oldKey)?.let { entry ->
                runCatching { entry.anchor.detach() }
            }
        }

        // Đặt thêm TerrainAnchor cho các mốc phía trước chưa neo (giữ đúng thứ tự tuyến)
        for ((idx, pt) in selectedTargets.withIndex()) {
            if (anchors.size + pendingResolves.size >= maxActiveAnchors) break
            val key = keyFor(pt)
            anchors[key]?.let { existingEntry ->
                if (existingEntry.orderIndex != idx) {
                    anchors[key] = existingEntry.copy(orderIndex = idx)
                }
                continue
            }
            if (!pendingResolves.add(key)) continue

            runCatching {
                earth.resolveAnchorOnTerrainAsync(
                    pt.latitude,
                    pt.longitude,
                    0.0,
                    0f,
                    0f,
                    0f,
                    1f
                ) { anchor, state ->
                    pendingResolves.remove(key)
                    lastResolveStateName = state.name
                    if (state == Anchor.TerrainAnchorState.SUCCESS && key in targetKeys) {
                        val existing = anchors.putIfAbsent(key, AnchorEntry(key, idx, pt, anchor))
                        if (existing != null) {
                            runCatching { anchor.detach() }
                        } else {
                            ArDiagnosticsLogger.info(
                                "TerrainAnchor",
                                "state=${state.name}, active=${anchors.size}, pending=${pendingResolves.size}, failed=${failedResolveCount.get()}"
                            )
                        }
                    } else {
                        if (state != Anchor.TerrainAnchorState.SUCCESS) {
                            failedResolveCount.incrementAndGet()
                            ArDiagnosticsLogger.warn(
                                "TerrainAnchor",
                                "resolveFailed state=${state.name}, active=${anchors.size}, pending=${pendingResolves.size}, failed=${failedResolveCount.get()}"
                            )
                        }
                        runCatching { anchor.detach() }
                    }
                }
            }.onFailure { err ->
                pendingResolves.remove(key)
                failedResolveCount.incrementAndGet()
                lastResolveStateName = "ERROR_CALL"
                ArDiagnosticsLogger.error("TerrainAnchor", "resolveAnchorOnTerrainAsync threw", err)
            }
        }
    }

    fun activeWorldPositions(): List<FloatArray> {
        return resolvedAnchors().map { floatArrayOf(it.worldX, it.worldY, it.worldZ) }
    }

    fun resolvedAnchors(): List<ResolvedTerrainAnchor> {
        return anchors.values
            .filter { it.anchor.trackingState == TrackingState.TRACKING }
            .sortedBy { it.orderIndex }
            .map { entry ->
                val pose = entry.anchor.pose
                ResolvedTerrainAnchor(
                    orderIndex = entry.orderIndex,
                    point = entry.point,
                    worldX = pose.tx(),
                    worldY = pose.ty(),
                    worldZ = pose.tz()
                )
            }
    }

    fun activeCount(): Int = anchors.size

    fun diagnostics(): TerrainAnchorDiagnostics = TerrainAnchorDiagnostics(
        activeCount = anchors.size,
        pendingCount = pendingResolves.size,
        failedCount = failedResolveCount.get(),
        lastResolveStateName = lastResolveStateName
    )

    fun clear() {
        anchors.values.forEach { entry ->
            runCatching { entry.anchor.detach() }
        }
        anchors.clear()
        pendingResolves.clear()
        failedResolveCount.set(0)
        lastResolveStateName = null
    }

    private fun selectSparseTargets(waypoints: List<GeoPoint>): List<GeoPoint> {
        val selected = ArrayList<GeoPoint>()
        var lastAdded: GeoPoint? = null
        val origin = waypoints.first()
        for (pt in waypoints) {
            val fromUser = GeoMath.haversineDistanceMeters(origin, pt)
            if (fromUser < 4.0) continue
            val spacingOk = lastAdded == null || GeoMath.haversineDistanceMeters(lastAdded, pt) >= minSpacingMeters
            if (spacingOk) {
                selected += pt
                lastAdded = pt
                if (selected.size >= maxActiveAnchors) break
            }
        }
        return selected
    }

    private fun keyFor(pt: GeoPoint): String {
        val qLat = (pt.latitude * 20_000.0).toLong()
        val qLng = (pt.longitude * 20_000.0).toLong()
        return "$qLat:$qLng"
    }
}
