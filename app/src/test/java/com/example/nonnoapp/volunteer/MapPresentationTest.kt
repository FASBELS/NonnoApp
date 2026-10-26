package com.example.nonnoapp.volunteer

import com.example.nonnoapp.maps.MapPoint
import org.junit.Assert.*
import org.junit.Test

class MapPresentationTest {
    @Test fun selectedPointKeepsPrecisionAcrossTheMapBoundary() {
        val point = MapPoint(-12.046412345, -77.042812345)
        assertEquals(point, point.toSearchArea().toMapPoint())
    }

    @Test fun markerKeepsTheVisibleLocationAndIdentityWithoutPrivateDescription() {
        val request = VolunteerRequest("request-id", "compras", -12.05, -77.04,
            description = "Private text is not part of a marker")
        val marker = request.toMapMarker()
        assertEquals(request.id, marker.id)
        assertEquals("compras", marker.title)
        assertEquals(MapPoint(-12.05, -77.04), marker.point)
    }

    @Test fun searchRadiusPreservesTheExistingCameraBehavior() {
        assertEquals(14.0, SearchArea(0.0, 0.0, 3.0).toMapCamera().zoom, 0.0)
        assertEquals(12.0, SearchArea(0.0, 0.0, 10.0).toMapCamera().zoom, 0.0)
        assertEquals(10.0, SearchArea(0.0, 0.0, 100.0).toMapCamera().zoom, 0.0)
    }
}
