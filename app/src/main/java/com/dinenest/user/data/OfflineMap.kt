package com.dinenest.user.data

import android.content.Context
import org.json.JSONObject
import org.maplibre.android.MapLibre
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.offline.OfflineManager
import org.maplibre.android.offline.OfflineRegion
import org.maplibre.android.offline.OfflineRegionError
import org.maplibre.android.offline.OfflineRegionStatus
import org.maplibre.android.offline.OfflineTilePyramidRegionDefinition

sealed interface OfflineStatus {
    data object Checking : OfflineStatus
    data object NotDownloaded : OfflineStatus
    data class Downloading(val percent: Int) : OfflineStatus
    data class Downloaded(val megabytes: Double) : OfflineStatus
    data class Failed(val message: String) : OfflineStatus
}

// Saves the Mumbai map on the phone. It must use the same style address as the live map
// (TrackingMap), so the saved tiles are used automatically.
object OfflineMap {
    const val STYLE_URL = "https://tiles.openfreemap.org/styles/liberty"
    private const val REGION_NAME = "Mumbai"
    private val SOUTH_WEST = LatLng(18.86, 72.76)
    private val NORTH_EAST = LatLng(19.32, 73.06)

    private fun manager(context: Context): OfflineManager {
        MapLibre.getInstance(context)
        return OfflineManager.getInstance(context)
    }

    private fun nameOf(region: OfflineRegion): String = try {
        JSONObject(String(region.metadata ?: ByteArray(0))).optString("name")
    } catch (e: Exception) {
        ""
    }

    // Looks for an existing Mumbai download. An unfinished one is resumed.
    fun check(context: Context, report: (OfflineStatus) -> Unit) {
        manager(context).listOfflineRegions(object : OfflineManager.ListOfflineRegionsCallback {
            override fun onList(regions: Array<OfflineRegion>?) {
                val region = regions?.firstOrNull { nameOf(it) == REGION_NAME }
                if (region == null) {
                    report(OfflineStatus.NotDownloaded)
                    return
                }
                region.getStatus(object : OfflineRegion.OfflineRegionStatusCallback {
                    override fun onStatus(status: OfflineRegionStatus?) {
                        if (status != null && status.isComplete) {
                            report(OfflineStatus.Downloaded(status.completedResourceSize / 1_048_576.0))
                        } else {
                            watch(region, report)
                            region.setDownloadState(OfflineRegion.STATE_ACTIVE)
                            report(OfflineStatus.Downloading(0))
                        }
                    }

                    override fun onError(error: String?) {
                        report(OfflineStatus.Failed(error ?: "Could not read the saved map"))
                    }
                })
            }

            override fun onError(error: String) {
                report(OfflineStatus.Failed(error))
            }
        })
    }

    fun download(context: Context, report: (OfflineStatus) -> Unit) {
        val bounds = LatLngBounds.Builder().include(SOUTH_WEST).include(NORTH_EAST).build()
        // Zoom 5 to 14 covers the whole range the map shows (14 is the most detailed level
        // the tile server has; the map just magnifies it beyond that).
        val definition = OfflineTilePyramidRegionDefinition(
            STYLE_URL,
            bounds,
            5.0,
            14.0,
            context.resources.displayMetrics.density
        )
        val metadata = JSONObject().put("name", REGION_NAME).toString().toByteArray()

        report(OfflineStatus.Downloading(0))
        manager(context).createOfflineRegion(
            definition,
            metadata,
            object : OfflineManager.CreateOfflineRegionCallback {
                override fun onCreate(offlineRegion: OfflineRegion) {
                    watch(offlineRegion, report)
                    offlineRegion.setDownloadState(OfflineRegion.STATE_ACTIVE)
                }

                override fun onError(error: String) {
                    report(OfflineStatus.Failed(error))
                }
            }
        )
    }

    fun remove(context: Context, report: (OfflineStatus) -> Unit) {
        manager(context).listOfflineRegions(object : OfflineManager.ListOfflineRegionsCallback {
            override fun onList(regions: Array<OfflineRegion>?) {
                val region = regions?.firstOrNull { nameOf(it) == REGION_NAME }
                if (region == null) {
                    report(OfflineStatus.NotDownloaded)
                    return
                }
                region.delete(object : OfflineRegion.OfflineRegionDeleteCallback {
                    override fun onDelete() {
                        report(OfflineStatus.NotDownloaded)
                    }

                    override fun onError(error: String) {
                        report(OfflineStatus.Failed(error))
                    }
                })
            }

            override fun onError(error: String) {
                report(OfflineStatus.Failed(error))
            }
        })
    }

    private fun watch(region: OfflineRegion, report: (OfflineStatus) -> Unit) {
        region.setObserver(object : OfflineRegion.OfflineRegionObserver {
            override fun onStatusChanged(status: OfflineRegionStatus) {
                if (status.isComplete) {
                    region.setDownloadState(OfflineRegion.STATE_INACTIVE)
                    report(OfflineStatus.Downloaded(status.completedResourceSize / 1_048_576.0))
                } else {
                    val required = status.requiredResourceCount
                    val percent = if (required > 0) {
                        (100 * status.completedResourceCount / required).toInt()
                    } else 0
                    report(OfflineStatus.Downloading(percent.coerceIn(0, 99)))
                }
            }

            override fun onError(error: OfflineRegionError) {
                report(OfflineStatus.Failed(error.message ?: "Download error"))
            }

            override fun mapboxTileCountLimitExceeded(limit: Long) {
                report(OfflineStatus.Failed("Too many map tiles ($limit)"))
            }
        })
    }
}