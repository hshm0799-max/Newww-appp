package com.example

import com.example.data.BookingType
import com.example.data.ChatListFilter
import com.example.data.ChatRoom
import com.example.data.ChatRoomPrefs
import com.example.data.ChatRoomType
import com.example.data.ChatStatus
import com.example.data.JalChatUtils
import com.example.data.JalMapsEngine
import com.example.data.JalMartCatalog
import com.example.data.JalTubeCatalog
import com.example.data.MapPoint
import com.example.data.RewardsCalculator
import com.example.data.RideVehicleType
import com.example.data.ShopCartItem
import com.example.data.ShopCategory
import com.example.data.ShopSort
import com.example.data.VideoCategory
import com.google.firebase.Timestamp
import java.util.Date
import com.example.security.ActionRateLimiter
import com.example.security.SecurityGuard
import com.example.security.ValidationResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SecurityAndJalTubeTest {

    @Test
    fun `sanitizeSingleLine strips script tags control chars and caps length`() {
        val evil = "  <script>alert(1)</script>Hello\u0000\nWorld   "
        val clean = SecurityGuard.sanitizeSingleLine(evil, 40)
        assertFalse(clean.contains("<script", ignoreCase = true))
        assertFalse(clean.contains("\u0000"))
        assertFalse(clean.contains("\n"))
        assertEquals("alert(1)Hello World", clean)

        val huge = "A".repeat(5000)
        assertEquals(120, SecurityGuard.sanitizeSingleLine(huge, 120).length)
    }

    @Test
    fun `isValidFirestoreId rejects path traversal and special characters`() {
        assertTrue(SecurityGuard.isValidFirestoreId("video_123-abc"))
        assertFalse(SecurityGuard.isValidFirestoreId("../admin"))
        assertFalse(SecurityGuard.isValidFirestoreId("users/bob"))
        assertFalse(SecurityGuard.isValidFirestoreId("bad id"))
        assertFalse(SecurityGuard.isValidFirestoreId(""))
        assertFalse(SecurityGuard.isValidFirestoreId("a".repeat(200)))
    }

    @Test
    fun `isSafeExternalUrl blocks dangerous schemes and private networks`() {
        assertTrue(SecurityGuard.isSafeExternalUrl("https://youtube.com/watch?v=abc"))
        assertTrue(SecurityGuard.isSafeExternalUrl("http://example.org/guide"))
        assertFalse(SecurityGuard.isSafeExternalUrl("javascript:alert(1)"))
        assertFalse(SecurityGuard.isSafeExternalUrl("file:///etc/passwd"))
        assertFalse(SecurityGuard.isSafeExternalUrl("data:text/html,<script>evil()</script>"))
        assertFalse(SecurityGuard.isSafeExternalUrl("intent://scan/#Intent;end"))
        assertFalse(SecurityGuard.isSafeExternalUrl("http://localhost:8080/admin"))
        assertFalse(SecurityGuard.isSafeExternalUrl("http://127.0.0.1/secret"))
        assertFalse(SecurityGuard.isSafeExternalUrl("http://169.254.169.254/latest/meta-data"))
        assertFalse(SecurityGuard.isSafeExternalUrl("http://192.168.1.1/router"))
        assertFalse(SecurityGuard.isSafeExternalUrl("http://10.0.0.5/internal"))
        assertFalse(SecurityGuard.isSafeExternalUrl("http://172.16.0.1/private"))
    }

    @Test
    fun `action rate limiter blocks bot burst spam and recovers after window`() {
        var fakeNow = 10_000L
        val limiter = ActionRateLimiter(clockMs = { fakeNow })
        assertTrue(limiter.allow("comment", maxActions = 3, windowMs = 15_000L))
        assertTrue(limiter.allow("comment", maxActions = 3, windowMs = 15_000L))
        assertTrue(limiter.allow("comment", maxActions = 3, windowMs = 15_000L))
        // 4th rapid request blocked
        assertFalse(limiter.allow("comment", maxActions = 3, windowMs = 15_000L))
        assertTrue(limiter.remainingCooldownSec("comment", 15_000L) > 0)

        // Advance time past window
        fakeNow += 15_001L
        assertTrue(limiter.allow("comment", maxActions = 3, windowMs = 15_000L))
    }

    @Test
    fun `video title and comment validators enforce rules parity`() {
        assertTrue(SecurityGuard.validateVideoTitle("ab") is ValidationResult.Invalid)
        assertTrue(SecurityGuard.validateVideoTitle("Eco Water Saving") is ValidationResult.Valid)
        assertTrue(SecurityGuard.validateCommentText("   ") is ValidationResult.Invalid)
        val ok = SecurityGuard.validateCommentText("Great video! #SaveWater")
        assertTrue(ok is ValidationResult.Valid)
        assertEquals("Great video! #SaveWater", (ok as ValidationResult.Valid).sanitized)
    }

    @Test
    fun `rewards calculator prevents negative pricing and enforces 50 percent cap`() {
        val breakdown = RewardsCalculator.calculateBookingBreakdown(
            bookingType = BookingType.HOTEL_ROOM,
            baseAmountInr = 2000,
            availablePoints = 999999,
            applyPointsDiscount = true
        )
        assertEquals(1000, breakdown.discountInr)
        assertEquals(2000, breakdown.pointsUsed)
        assertEquals(breakdown.discountInr * 2, breakdown.pointsUsed)
        assertEquals((2000 - 1000) + breakdown.gstInr, breakdown.finalAmountInr)

        val neg = RewardsCalculator.calculateBookingBreakdown(
            bookingType = BookingType.RESTAURANT_TABLE,
            baseAmountInr = -500,
            availablePoints = -100,
            applyPointsDiscount = true
        )
        assertEquals(0, neg.baseAmountInr)
        assertEquals(0, neg.discountInr)
        assertEquals(0, neg.finalAmountInr)
    }

    @Test
    fun `jaltube catalog filtering and formatters handle edge cases`() {
        val shorts = JalTubeCatalog.filterVideos(JalTubeCatalog.starterVideos, null, "", shortsOnly = true)
        assertTrue(shorts.isNotEmpty())
        assertTrue(shorts.all { it.isShort })

        val hotelSearch = JalTubeCatalog.filterVideos(
            JalTubeCatalog.starterVideos,
            VideoCategory.HOTEL_TOURS,
            "jaipur",
            shortsOnly = false
        )
        assertEquals(1, hotelSearch.size)

        assertEquals("0:00", JalTubeCatalog.formatDuration(-5))
        assertEquals("3:05", JalTubeCatalog.formatDuration(185))
        assertEquals("1:01:01", JalTubeCatalog.formatDuration(3661))
        assertEquals("12.4K", JalTubeCatalog.formatCount(12400))
        assertEquals("1.2M", JalTubeCatalog.formatCount(1_200_000))
    }

    @Test
    fun `jalmart checkout math enforces delivery threshold 50pct points cap and even points parity`() {
        // Under ₹499 => ₹49 delivery fee; odd available points (101) => floor to 100 pts (₹50 off)
        val smallCart = listOf(ShopCartItem(productId = "prod_aerator_steel", quantity = 1)) // ₹349
        val smallBreakdown = JalMartCatalog.calculateCheckoutBreakdown(smallCart, availablePoints = 101, applyPointsDiscount = true)
        assertEquals(349, smallBreakdown.subtotalInr)
        assertEquals(100, smallBreakdown.pointsUsed)
        assertEquals(50, smallBreakdown.discountInr)
        assertEquals(smallBreakdown.discountInr * 2, smallBreakdown.pointsUsed)
        assertEquals(49, smallBreakdown.deliveryFeeInr)
        assertEquals((349 - 50) * 12 / 100, smallBreakdown.gstInr)
        assertEquals((349 - 50) + 49 + smallBreakdown.gstInr, smallBreakdown.finalTotalInr)

        // Over ₹499 => FREE delivery; huge points => capped at 50% of subtotal
        val bigCart = listOf(ShopCartItem(productId = "prod_smart_meter", quantity = 1)) // ₹2199
        val bigBreakdown = JalMartCatalog.calculateCheckoutBreakdown(bigCart, availablePoints = 999999, applyPointsDiscount = true)
        assertEquals(2199, bigBreakdown.subtotalInr)
        assertEquals(1099, bigBreakdown.discountInr)
        assertEquals(2198, bigBreakdown.pointsUsed)
        assertEquals(bigBreakdown.discountInr * 2, bigBreakdown.pointsUsed)
        assertEquals(0, bigBreakdown.deliveryFeeInr)
        assertEquals((2199 - 1099) + bigBreakdown.gstInr, bigBreakdown.finalTotalInr)

        // Empty cart & negative inputs => zeros
        val empty = JalMartCatalog.calculateCheckoutBreakdown(emptyList(), availablePoints = -50, applyPointsDiscount = true)
        assertEquals(0, empty.finalTotalInr)
        assertEquals(0, empty.pointsUsed)

        // Toggle off points => zero discount
        val noPts = JalMartCatalog.calculateCheckoutBreakdown(bigCart, availablePoints = 500, applyPointsDiscount = false)
        assertEquals(0, noPts.pointsUsed)
        assertEquals(0, noPts.discountInr)
    }

    @Test
    fun `jalmart catalog filter and sort handle categories queries and price order`() {
        val kitchen = JalMartCatalog.filterAndSort(JalMartCatalog.products, ShopCategory.KITCHEN_PRO, "", ShopSort.PRICE_LOW)
        assertTrue(kitchen.size >= 2)
        assertTrue(kitchen.zipWithNext().all { (a, b) -> a.priceInr <= b.priceInr })

        val highToLow = JalMartCatalog.filterAndSort(JalMartCatalog.products, null, "", ShopSort.PRICE_HIGH)
        assertTrue(highToLow.zipWithNext().all { (a, b) -> a.priceInr >= b.priceInr })

        val search = JalMartCatalog.filterAndSort(JalMartCatalog.products, null, "rooftop", ShopSort.RATING)
        assertEquals(1, search.size)
        assertEquals("prod_rain_filter", search.first().id)
    }

    @Test
    fun `jalchat direct room id is deterministic and firestore safe`() {
        val id1 = JalChatUtils.directRoomId("user_b", "user_a")
        val id2 = JalChatUtils.directRoomId("user_a", "user_b")
        assertEquals(id1, id2)
        assertTrue(SecurityGuard.isValidFirestoreId(id1))

        val hugeId = JalChatUtils.directRoomId("a".repeat(90), "b".repeat(90))
        assertTrue(hugeId.length <= 128)
        assertTrue(SecurityGuard.isValidFirestoreId(hugeId))
    }

    @Test
    fun `jalchat sorting puts pinned chats first hides archived and validates status expiry`() {
        val older = Timestamp(Date(1000_000L))
        val newer = Timestamp(Date(2000_000L))
        val r1 = ChatRoom(id = "r1", roomType = ChatRoomType.DIRECT.name, name = "Pinned Old", lastMessageAt = older)
        val r2 = ChatRoom(id = "r2", roomType = ChatRoomType.GROUP.name, name = "Recent Group", lastMessageAt = newer)
        val r3 = ChatRoom(id = "r3", roomType = ChatRoomType.DIRECT.name, name = "Archived Chat", lastMessageAt = newer)

        val prefs = mapOf(
            "r1" to ChatRoomPrefs(roomId = "r1", pinned = true),
            "r3" to ChatRoomPrefs(roomId = "r3", archived = true)
        )
        val all = JalChatUtils.sortAndFilterRooms(listOf(r1, r2, r3), prefs, "", ChatListFilter.ALL)
        assertEquals(listOf("r1", "r2"), all.map { it.id })

        val archived = JalChatUtils.sortAndFilterRooms(listOf(r1, r2, r3), prefs, "", ChatListFilter.ARCHIVED)
        assertEquals(listOf("r3"), archived.map { it.id })

        val groups = JalChatUtils.sortAndFilterRooms(listOf(r1, r2, r3), prefs, "", ChatListFilter.GROUPS)
        assertEquals(listOf("r2"), groups.map { it.id })

        val nowMs = 5_000_000L
        val activeStatus = ChatStatus(id = "s1", expiresAt = Timestamp(Date(nowMs + 10_000L)))
        val expiredStatus = ChatStatus(id = "s2", expiresAt = Timestamp(Date(nowMs - 1_000L)))
        assertTrue(JalChatUtils.isStatusActive(activeStatus, nowMs))
        assertFalse(JalChatUtils.isStatusActive(expiredStatus, nowMs))

        assertEquals("0:05", JalChatUtils.formatDuration(5))
        assertEquals("2:15", JalChatUtils.formatDuration(135))
        assertEquals("AS", JalChatUtils.initials("Aarav Sharma"))
    }

    @Test
    fun `jalmaps fare engine computes road distance enforces 50pct points cap and builds safe google maps urls`() {
        val pickup = MapPoint("MG Road", "Bengaluru", 12.9756, 77.6066)
        val drop = MapPoint("Indiranagar", "Bengaluru", 12.9784, 77.6408)
        val dist = JalMapsEngine.roadDistanceKm(pickup.lat, pickup.lng, drop.lat, drop.lng)
        assertTrue(dist in 3.5..6.5)

        val bikeEst = JalMapsEngine.estimateRide(
            vehicle = RideVehicleType.BIKE,
            pickup = pickup,
            drop = drop,
            availablePoints = 99999,
            applyPointsDiscount = true
        )
        assertEquals(bikeEst.discountInr * 2, bikeEst.pointsUsed)
        assertTrue(bikeEst.discountInr <= bikeEst.baseFareInr / 2)
        assertEquals(bikeEst.baseFareInr - bikeEst.discountInr, bikeEst.finalFareInr)

        val sedanEst = JalMapsEngine.estimateRide(
            vehicle = RideVehicleType.SEDAN,
            pickup = pickup,
            drop = drop,
            availablePoints = 0,
            applyPointsDiscount = false
        )
        assertTrue(sedanEst.baseFareInr > bikeEst.baseFareInr)
        assertEquals(0, sedanEst.pointsUsed)

        val placeUrl = JalMapsEngine.buildGoogleMapsPlaceUrl(drop.lat, drop.lng)
        assertTrue(SecurityGuard.isSafeExternalUrl(placeUrl))
        val dirUrl = JalMapsEngine.buildGoogleMapsDirectionsUrl(pickup, drop, RideVehicleType.BIKE)
        assertTrue(dirUrl.contains("travelmode=two_wheeler"))
        assertTrue(SecurityGuard.isSafeExternalUrl(dirUrl))

        assertFalse(JalMapsEngine.hasValidMapsApiKey(""))
        assertFalse(JalMapsEngine.hasValidMapsApiKey("MAPS_API_KEY_DEFAULT_VALUE"))
        assertTrue(JalMapsEngine.hasValidMapsApiKey("AIzaSyFakeValidLengthExampleKey123456"))
    }

    @Test
    fun oneFlowUtilsHandlesHinglishOfflineSearchUrgencyAndSafeUrls() {
        val bill = com.example.data.OneFlowItem(
            id = "b1",
            title = "Tata Power Bill",
            summary = "Monthly electricity bill Rs 1480",
            category = com.example.data.OneFlowCategory.BILLS.name,
            dueDateIso = "2026-12-20",
            amountInr = 1480,
            refCode = "TP-9988"
        )
        val ticket = com.example.data.OneFlowItem(
            id = "t1",
            title = "Vande Bharat Express",
            summary = "Ranchi to Patna ticket",
            category = com.example.data.OneFlowCategory.TICKETS.name,
            dueDateIso = "2026-12-27",
            amountInr = 960,
            refCode = "4829104512"
        )
        val matchesBijli = com.example.data.OneFlowUtils.searchOffline(listOf(bill, ticket), "bijli bill")
        assertEquals("b1", matchesBijli.first().id)

        val matchesPnr = com.example.data.OneFlowUtils.searchOffline(listOf(bill, ticket), "ranchi train pnr")
        assertEquals("t1", matchesPnr.first().id)

        assertEquals(
            com.example.data.OneFlowReminderUrgency.OVERDUE,
            com.example.data.OneFlowUtils.reminderUrgency("2026-12-20", reminderDone = false, todayIso = "2026-12-27")
        )
        assertEquals(
            com.example.data.OneFlowReminderUrgency.DUE_TODAY,
            com.example.data.OneFlowUtils.reminderUrgency("2026-12-27", reminderDone = false, todayIso = "2026-12-27")
        )
        assertEquals(
            com.example.data.OneFlowReminderUrgency.DONE,
            com.example.data.OneFlowUtils.reminderUrgency("2026-12-20", reminderDone = true, todayIso = "2026-12-27")
        )

        assertEquals("", com.example.data.OneFlowUtils.sanitizeSafeUrl("javascript:alert(1)"))
        assertEquals("https://example.com/a", com.example.data.OneFlowUtils.extractFirstUrl("check https://example.com/a now"))
        assertTrue(com.example.data.OneFlowUtils.isValidIsoDate("2027-01-10"))
        assertFalse(com.example.data.OneFlowUtils.isValidIsoDate("10/01/2027"))
        assertTrue(com.example.data.OneFlowUtils.buildExportText(listOf(bill)).contains("Tata Power Bill"))
    }
}
