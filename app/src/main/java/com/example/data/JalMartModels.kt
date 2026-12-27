package com.example.data

import androidx.annotation.Keep
import com.example.R
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import java.util.Locale
import kotlin.math.min

enum class ShopCategory(val label: String) {
    AERATORS("Aerators"),
    SMART_METERS("Smart Meters"),
    RAIN_HARVEST("Rain Harvest"),
    BATH_ECO("Eco Bath"),
    HOTEL_SUPPLY("Hotel Supply"),
    KITCHEN_PRO("Kitchen Pro");

    companion object {
        fun fromRaw(raw: String?): ShopCategory =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: AERATORS
    }
}

enum class ShopSort(val label: String) {
    POPULAR("Popular"),
    PRICE_LOW("Price: Low"),
    PRICE_HIGH("Price: High"),
    RATING("Top Rated"),
    DISCOUNT("Big Deals")
}

enum class PaymentMode(val label: String, val subtitle: String) {
    COD("Cash on Delivery", "Pay when your parcel arrives"),
    UPI_ON_DELIVERY("UPI on Delivery", "Scan & pay securely at doorstep")
}

enum class OrderStatus(val label: String) {
    PLACED("Placed"),
    CANCELLED("Cancelled");

    companion object {
        fun fromRaw(raw: String?): OrderStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PLACED
    }
}

enum class AddressLabel(val label: String) {
    HOME("Home"),
    HOTEL("Hotel"),
    WORK("Work");

    companion object {
        fun fromRaw(raw: String?): AddressLabel =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: HOME
    }
}

data class ShopProduct(
    val id: String,
    val title: String,
    val brand: String,
    val category: ShopCategory,
    val mrpInr: Int,
    val priceInr: Int,
    val rating: Float,
    val ratingCount: Int,
    val imageKey: String,
    val deliveryDays: Int,
    val waterSavedLabel: String,
    val highlights: List<String>,
    val description: String,
    val assured: Boolean = true
) {
    val discountPct: Int
        get() = if (mrpInr > priceInr && mrpInr > 0) ((mrpInr - priceInr) * 100) / mrpInr else 0
}

@Keep
@IgnoreExtraProperties
data class ShopCartItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val productId: String = "",
    val quantity: Int = 1,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ShopWishlistItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val productId: String = "",
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ShopAddress(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val phone: String = "",
    val pincode: String = "",
    val addressLine: String = "",
    val city: String = "",
    val label: String = AddressLabel.HOME.name,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ShopOrder(
    @DocumentId val id: String = "",
    val userId: String = "",
    val orderCode: String = "",
    val itemCount: Int = 1,
    val itemsSummary: String = "",
    val shippingAddress: String = "",
    val paymentMode: String = PaymentMode.COD.name,
    val subtotalInr: Int = 0,
    val pointsUsed: Int = 0,
    val discountInr: Int = 0,
    val deliveryFeeInr: Int = 0,
    val gstInr: Int = 0,
    val finalTotalInr: Int = 0,
    val status: String = OrderStatus.PLACED.name,
    val dayKey: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ShopReview(
    @DocumentId val id: String = "",
    val productId: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val rating: Int = 5,
    val comment: String = "",
    val createdAt: Timestamp? = null
)

data class CartCheckoutBreakdown(
    val subtotalInr: Int,
    val maxUsablePoints: Int,
    val pointsUsed: Int,
    val discountInr: Int,
    val deliveryFeeInr: Int,
    val gstInr: Int,
    val finalTotalInr: Int
)

object JalMartCatalog {

    const val FREE_DELIVERY_THRESHOLD = 499
    const val STANDARD_DELIVERY_FEE = 49
    const val GST_PERCENT = 12

    fun imageResForKey(key: String): Int = when (key) {
        "aerator" -> R.drawable.prod_tap_aerator_1798383201391
        "meter" -> R.drawable.prod_smart_meter_1798383201451
        "rain_filter" -> R.drawable.prod_rain_filter_1798383202065
        "shower" -> R.drawable.prod_eco_showerhead_1798383202773
        "kitchen" -> R.drawable.thumb_ro_water_reuse_1798382603809
        "hotel" -> R.drawable.thumb_eco_hotel_tour_1798382604150
        "chef" -> R.drawable.thumb_restaurant_kitchen_1798382604538
        "monsoon" -> R.drawable.thumb_monsoon_harvest_short_1798382605299
        else -> R.drawable.prod_tap_aerator_1798383201391
    }

    val products: List<ShopProduct> = listOf(
        ShopProduct(
            id = "prod_aerator_steel",
            title = "JalRaksha Pro Steel Tap Aerator (Pack of 2) — 60% Water Saver",
            brand = "JalRaksha Originals",
            category = ShopCategory.AERATORS,
            mrpInr = 799,
            priceInr = 349,
            rating = 4.6f,
            ratingCount = 2480,
            imageKey = "aerator",
            deliveryDays = 2,
            waterSavedLabel = "Saves 180 L/day",
            highlights = listOf("Fits standard 22mm/24mm Indian taps", "Solid stainless steel & brass mesh", "Zero tools — twist on in 15 sec", "2-year replacement warranty"),
            description = "Engineered for Indian kitchens and hotel bathrooms. Converts harsh splashing flow into a soft aerated stream while cutting daily tap consumption by up to 60%."
        ),
        ShopProduct(
            id = "prod_smart_meter",
            title = "AquaSense Wi-Fi Smart Digital Water Flow Meter & Leak Sensor",
            brand = "AquaSense India",
            category = ShopCategory.SMART_METERS,
            mrpInr = 3499,
            priceInr = 2199,
            rating = 4.5f,
            ratingCount = 812,
            imageKey = "meter",
            deliveryDays = 3,
            waterSavedLabel = "Stops hidden leaks",
            highlights = listOf("Real-time L/min LCD flow display", "Brass 3/4-inch BSP pipe fittings", "Instant overnight leak warning chime", "1-year battery + USB-C backup"),
            description = "Track every liter flowing from your overhead tank or restaurant kitchen line. Ideal for apartments, PGs, and boutique hotels looking to slash monthly tanker bills."
        ),
        ShopProduct(
            id = "prod_rain_filter",
            title = "MonsoonGuard Rooftop Rainwater First-Flush Disc Filter",
            brand = "MonsoonGuard",
            category = ShopCategory.RAIN_HARVEST,
            mrpInr = 4999,
            priceInr = 3299,
            rating = 4.7f,
            ratingCount = 540,
            imageKey = "rain_filter",
            deliveryDays = 4,
            waterSavedLabel = "Harvests 40,000 L/yr",
            highlights = listOf("Automatic first-flush dirt bypass", "Copper-trim matte corrosion-proof body", "Easy bottom drain cleaning valve", "Supports up to 2,500 sq.ft rooftop"),
            description = "Keep rooftop leaves, dust, and debris out of your sump tank. Collect crystal-clear monsoon rainwater straight into storage or borewell recharge pits."
        ),
        ShopProduct(
            id = "prod_eco_shower",
            title = "EcoMist High-Pressure Low-Flow Rain Showerhead (Chrome)",
            brand = "HydroLux",
            category = ShopCategory.BATH_ECO,
            mrpInr = 1899,
            priceInr = 999,
            rating = 4.4f,
            ratingCount = 1690,
            imageKey = "shower",
            deliveryDays = 2,
            waterSavedLabel = "Saves 45% per bath",
            highlights = listOf("Micro-air boost keeps strong pressure", "Anti-scale rub-clean silicone nozzles", "Ideal for low-pressure upper floors", "Universal G1/2 connector"),
            description = "Hotel-grade rainfall shower experience using nearly half the water of ordinary showers. Built with hard-water resistant silicone jets for effortless cleaning."
        ),
        ShopProduct(
            id = "prod_ro_kit",
            title = "RO Reject Water Reuse Carafe & Hose Kit (Kitchen Edition)",
            brand = "JalRaksha Originals",
            category = ShopCategory.KITCHEN_PRO,
            mrpInr = 1299,
            priceInr = 649,
            rating = 4.6f,
            ratingCount = 1130,
            imageKey = "kitchen",
            deliveryDays = 3,
            waterSavedLabel = "Reuses 35 L/day",
            highlights = listOf("Food-grade 5L dispenser + 3m hose", "Zero drilling wall-mount clip", "Perfect for mopping, plants & utensil rinse", "Fits all Kent/Aquaguard/Livpure ROs"),
            description = "Stop pouring 3 liters of RO reject water down the drain for every 1 liter purified. Neatly capture and reuse it right on your kitchen countertop."
        ),
        ShopProduct(
            id = "prod_hotel_bundle",
            title = "Hotel & Restaurant Eco Retrofit Kit (10 Aerators + Tank Valve)",
            brand = "GreenStay Pro",
            category = ShopCategory.HOTEL_SUPPLY,
            mrpInr = 6499,
            priceInr = 3899,
            rating = 4.8f,
            ratingCount = 324,
            imageKey = "hotel",
            deliveryDays = 4,
            waterSavedLabel = "Saves ₹15,000/mo",
            highlights = listOf("10 commercial brass tap aerators", "Heavy-duty automatic tank float valve", "Includes 10 laminated Eco Room tags", "GST invoice ready for hotel claims"),
            description = "Everything a small hotel, lodge, or restaurant needs to cut water tanker expenses immediately while impressing eco-conscious guests."
        ),
        ShopProduct(
            id = "prod_chef_spray",
            title = "Commercial Kitchen Pre-Rinse Low-Flow Spray Nozzle",
            brand = "ChefFlow Ops",
            category = ShopCategory.KITCHEN_PRO,
            mrpInr = 2599,
            priceInr = 1499,
            rating = 4.5f,
            ratingCount = 418,
            imageKey = "chef",
            deliveryDays = 3,
            waterSavedLabel = "Saves 420 L/shift",
            highlights = listOf("High-velocity grease cutting jet", "Heat-resistant ergonomic trigger", "Stainless spring-lock handle", "FSSAI hygiene compliant"),
            description = "Cut commercial dishwashing time and water bills simultaneously. Built for high-volume Indian restaurant kitchens and cloud kitchens."
        ),
        ShopProduct(
            id = "prod_gutter_kit",
            title = "Copper-Finish Rain Gutter Connector & Leaf Guard Set",
            brand = "MonsoonGuard",
            category = ShopCategory.RAIN_HARVEST,
            mrpInr = 2299,
            priceInr = 1299,
            rating = 4.3f,
            ratingCount = 290,
            imageKey = "monsoon",
            deliveryDays = 5,
            waterSavedLabel = "Zero overflow loss",
            highlights = listOf("Heavy-gauge weatherproof finish", "Anti-clog sloped mesh grate", "Fits 4-inch downspouts easily", "Includes stainless clamp set"),
            description = "Upgrade terracotta or flat terrace drains into clean rainwater harvesting channels with zero mosquito pooling and instant filtration."
        )
    )

    fun productById(id: String): ShopProduct? = products.firstOrNull { it.id == id }

    fun filterAndSort(
        items: List<ShopProduct>,
        category: ShopCategory?,
        query: String,
        sort: ShopSort
    ): List<ShopProduct> {
        val q = query.trim().lowercase(Locale.US)
        val filtered = items.filter { p ->
            val catOk = category == null || p.category == category
            val qOk = q.isEmpty() ||
                p.title.lowercase(Locale.US).contains(q) ||
                p.brand.lowercase(Locale.US).contains(q) ||
                p.category.label.lowercase(Locale.US).contains(q) ||
                p.waterSavedLabel.lowercase(Locale.US).contains(q)
            catOk && qOk
        }
        return when (sort) {
            ShopSort.POPULAR -> filtered.sortedByDescending { it.ratingCount }
            ShopSort.PRICE_LOW -> filtered.sortedBy { it.priceInr }
            ShopSort.PRICE_HIGH -> filtered.sortedByDescending { it.priceInr }
            ShopSort.RATING -> filtered.sortedByDescending { it.rating }
            ShopSort.DISCOUNT -> filtered.sortedByDescending { it.discountPct }
        }
    }

    fun calculateCheckoutBreakdown(
        cartItems: List<ShopCartItem>,
        availablePoints: Int,
        applyPointsDiscount: Boolean
    ): CartCheckoutBreakdown {
        val subtotal = cartItems.sumOf { item ->
            val p = productById(item.productId) ?: return@sumOf 0
            p.priceInr.coerceAtLeast(0) * item.quantity.coerceIn(0, 20)
        }.coerceAtLeast(0)
        if (subtotal == 0) {
            return CartCheckoutBreakdown(0, 0, 0, 0, 0, 0, 0)
        }
        val maxDiscountInr = subtotal / 2
        val maxPointsByCap = maxDiscountInr * 2
        val usablePts = min(availablePoints.coerceAtLeast(0), maxPointsByCap)
        val evenUsablePts = (usablePts / 2) * 2
        val pointsUsed = if (applyPointsDiscount) evenUsablePts else 0
        val discountInr = pointsUsed / 2
        val afterDiscount = (subtotal - discountInr).coerceAtLeast(0)
        val deliveryFee = if (subtotal >= FREE_DELIVERY_THRESHOLD) 0 else STANDARD_DELIVERY_FEE
        val gstInr = (afterDiscount * GST_PERCENT) / 100
        return CartCheckoutBreakdown(
            subtotalInr = subtotal,
            maxUsablePoints = evenUsablePts,
            pointsUsed = pointsUsed,
            discountInr = discountInr,
            deliveryFeeInr = deliveryFee,
            gstInr = gstInr,
            finalTotalInr = afterDiscount + deliveryFee + gstInr
        )
    }
}
