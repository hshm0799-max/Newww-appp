package com.example.data

import androidx.annotation.Keep
import com.example.R
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import java.util.Locale

enum class VideoCategory(val label: String) {
    WATER_SAVING("Water Saving"),
    HOTEL_TOURS("Hotel Tours"),
    KITCHEN_OPS("Kitchen Ops"),
    SHORTS("Shorts"),
    TUTORIALS("Tutorials"),
    ECO_TECH("Eco Tech");

    companion object {
        fun fromRaw(raw: String?): VideoCategory =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: WATER_SAVING
    }
}

enum class VideoReaction {
    LIKE,
    DISLIKE,
    NONE;

    companion object {
        fun fromRaw(raw: String?): VideoReaction =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: NONE
    }
}

@Keep
@IgnoreExtraProperties
data class VideoPost(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val visibility: String = "PUBLIC",
    val channelId: String = "",
    val channelName: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = VideoCategory.WATER_SAVING.name,
    val tags: String = "",
    val durationSec: Int = 60,
    val isShort: Boolean = false,
    val thumbnailKey: String = "thumb_ro",
    val viewsCount: Int = 0,
    val likesCount: Int = 0,
    val dislikesCount: Int = 0,
    val commentsCount: Int = 0,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VideoComment(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val text: String = "",
    val likesCount: Int = 0,
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VideoInteraction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val videoId: String = "",
    val reaction: String = VideoReaction.NONE.name,
    val savedWatchLater: Boolean = false,
    val watchProgressSec: Int = 0,
    val videoTitle: String = "",
    val channelName: String = "",
    val isShort: Boolean = false,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChannelSubscription(
    @DocumentId val id: String = "",
    val userId: String = "",
    val channelId: String = "",
    val channelName: String = "",
    val notificationsOn: Boolean = true,
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VideoPlaylist(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val videoIds: List<String> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

data class VideoChapter(
    val startSec: Int,
    val label: String
)

object JalTubeCatalog {

    fun thumbnailResForKey(key: String): Int = when (key) {
        "thumb_ro" -> R.drawable.thumb_ro_water_reuse_1798382603809
        "thumb_hotel" -> R.drawable.thumb_eco_hotel_tour_1798382604150
        "thumb_kitchen" -> R.drawable.thumb_restaurant_kitchen_1798382604538
        "thumb_monsoon" -> R.drawable.thumb_monsoon_harvest_short_1798382605299
        "thumb_dashboard" -> R.drawable.img_dashboard_banner_1798377600114
        "thumb_tutorial" -> R.drawable.img_tutorial_welcome_1798378938435
        "thumb_ops" -> R.drawable.img_tutorial_ops_1798378936579
        "thumb_viral" -> R.drawable.img_viral_studio_banner_1798378272091
        else -> R.drawable.thumb_ro_water_reuse_1798382603809
    }

    val thumbnailKeys: List<Pair<String, String>> = listOf(
        "thumb_ro" to "Kitchen Water",
        "thumb_hotel" to "Eco Hotel",
        "thumb_kitchen" to "Chef Kitchen",
        "thumb_monsoon" to "Monsoon Rain",
        "thumb_viral" to "Creator Studio"
    )

    fun chaptersFor(video: VideoPost): List<VideoChapter> {
        val total = video.durationSec.coerceAtLeast(15)
        return listOf(
            VideoChapter(0, "Hook & Quick Intro"),
            VideoChapter(total / 4, "Problem Breakdown"),
            VideoChapter(total / 2, "Step-by-Step Demo"),
            VideoChapter((total * 3) / 4, "Cost Savings & Takeaway")
        )
    }

    fun formatDuration(sec: Int): String {
        val safe = sec.coerceAtLeast(0)
        val hours = safe / 3600
        val mins = (safe % 3600) / 60
        val remSec = safe % 60
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, mins, remSec)
        } else {
            String.format(Locale.US, "%d:%02d", mins, remSec)
        }
    }

    fun formatCount(count: Int): String {
        val safe = count.coerceAtLeast(0)
        return when {
            safe >= 1_000_000 -> String.format(Locale.US, "%.1fM", safe / 1_000_000f)
            safe >= 1_000 -> String.format(Locale.US, "%.1fK", safe / 1_000f)
            else -> safe.toString()
        }
    }

    fun filterVideos(
        videos: List<VideoPost>,
        category: VideoCategory?,
        query: String,
        shortsOnly: Boolean? = null
    ): List<VideoPost> {
        val q = query.trim().lowercase(Locale.US)
        return videos.filter { video ->
            val matchesShort = shortsOnly == null || video.isShort == shortsOnly
            val matchesCategory = category == null || VideoCategory.fromRaw(video.category) == category
            val matchesQuery = q.isEmpty() ||
                video.title.lowercase(Locale.US).contains(q) ||
                video.channelName.lowercase(Locale.US).contains(q) ||
                video.tags.lowercase(Locale.US).contains(q) ||
                video.description.lowercase(Locale.US).contains(q)
            matchesShort && matchesCategory && matchesQuery
        }
    }

    /**
     * Built-in starter showcase library so JalTube always opens with crisp,
     * interactive eco & hospitality videos before community uploads arrive.
     */
    val starterVideos: List<VideoPost> = listOf(
        VideoPost(
            id = "jr_demo_ro_kitchen",
            ownerId = "jalraksha_official",
            channelId = "jalraksha_official",
            channelName = "JalRaksha Official",
            title = "RO Waste Water Reuse: Save 40L Daily in Any Indian Kitchen!",
            description = "Learn how to route RO reject water cleanly into a glass carafe or terrace drum for mopping, dishes, and balcony herbs — zero plumbing rework needed.\n\n#SaveWater #ROWater #IndianKitchen #JalRaksha",
            category = VideoCategory.WATER_SAVING.name,
            tags = "#SaveWater #ROWater #EcoHome",
            durationSec = 214,
            isShort = false,
            thumbnailKey = "thumb_ro",
            viewsCount = 12400,
            likesCount = 980,
            dislikesCount = 12,
            commentsCount = 46
        ),
        VideoPost(
            id = "jr_demo_hotel_tour",
            ownerId = "green_stays_india",
            channelId = "green_stays_india",
            channelName = "Green Stays India",
            title = "Inside a Zero-Waste Boutique Courtyard Hotel in Jaipur (Full Tour)",
            description = "Low-flow brass aerators, rainwater courtyard recharge pits, linen reuse reminders, and guest eco-points — see how this 18-room property cut tanker bills by 38%.\n\n#EcoHotel #Hospitality #Jaipur",
            category = VideoCategory.HOTEL_TOURS.name,
            tags = "#EcoHotel #Jaipur #HotelTour",
            durationSec = 385,
            isShort = false,
            thumbnailKey = "thumb_hotel",
            viewsCount = 28900,
            likesCount = 2310,
            dislikesCount = 28,
            commentsCount = 112
        ),
        VideoPost(
            id = "jr_demo_kitchen_ops",
            ownerId = "chef_arjun_ops",
            channelId = "chef_arjun_ops",
            channelName = "Chef Arjun Kitchen Ops",
            title = "Restaurant Grease Trap & Pre-Rinse Setup — FSSAI Ready in 5 Mins",
            description = "Complete walkthrough of daily morning and closing kitchen hygiene checklists, QR digital menu integration, and cutting commercial dishwash water waste.\n\n#FSSAI #RestaurantTips #KitchenOps",
            category = VideoCategory.KITCHEN_OPS.name,
            tags = "#FSSAI #Restaurant #KitchenHacks",
            durationSec = 296,
            isShort = false,
            thumbnailKey = "thumb_kitchen",
            viewsCount = 15200,
            likesCount = 1140,
            dislikesCount = 15,
            commentsCount = 63
        ),
        VideoPost(
            id = "jr_demo_tutorial_app",
            ownerId = "jalraksha_official",
            channelId = "jalraksha_official",
            channelName = "JalRaksha Official",
            title = "JalRaksha Full App Guide: Leaks, QR Menu & Booking Rewards",
            description = "Step-by-step tutorial in Hinglish & English showing how homes, hotels, and restaurants track water, print QR menus, publish Reels, and unlock 50% booking discounts.\n\n#Tutorial #JalRaksha #QRMenu",
            category = VideoCategory.TUTORIALS.name,
            tags = "#Tutorial #JalRaksha #HowTo",
            durationSec = 172,
            isShort = false,
            thumbnailKey = "thumb_tutorial",
            viewsCount = 9400,
            likesCount = 740,
            dislikesCount = 9,
            commentsCount = 34
        ),
        VideoPost(
            id = "jr_short_monsoon",
            ownerId = "eco_shorts_in",
            channelId = "eco_shorts_in",
            channelName = "Eco Shorts India",
            title = "Catch 2,000L From ONE Monsoon Shower! #Shorts",
            description = "Terracotta roof eaves + copper gutter = instant free garden & tank water. Watch till the end!\n#RainwaterHarvesting #Monsoon #Shorts",
            category = VideoCategory.SHORTS.name,
            tags = "#Shorts #Monsoon #Rainwater",
            durationSec = 38,
            isShort = true,
            thumbnailKey = "thumb_monsoon",
            viewsCount = 54100,
            likesCount = 4820,
            dislikesCount = 41,
            commentsCount = 219
        ),
        VideoPost(
            id = "jr_short_aerator",
            ownerId = "jalraksha_official",
            channelId = "jalraksha_official",
            channelName = "JalRaksha Official",
            title = "₹120 Tap Aerator Cuts Flow by 60% Instantly #Shorts",
            description = "The single fastest ROI upgrade for every Indian flat and restaurant sink.\n#WaterHack #EcoTech #Shorts",
            category = VideoCategory.SHORTS.name,
            tags = "#Shorts #Aerator #SaveWater",
            durationSec = 29,
            isShort = true,
            thumbnailKey = "thumb_ro",
            viewsCount = 41800,
            likesCount = 3690,
            dislikesCount = 22,
            commentsCount = 148
        ),
        VideoPost(
            id = "jr_short_viral",
            ownerId = "chef_arjun_ops",
            channelId = "chef_arjun_ops",
            channelName = "Chef Arjun Kitchen Ops",
            title = "How Our Cafe Got 10x Orders with QR Digital Menu #Shorts",
            description = "Zero printing cost, instant price updates, and automatic 5% GST cart checkout.\n#CafeTips #QRMenu #Shorts",
            category = VideoCategory.SHORTS.name,
            tags = "#Shorts #QRMenu #Restaurant",
            durationSec = 42,
            isShort = true,
            thumbnailKey = "thumb_kitchen",
            viewsCount = 33400,
            likesCount = 2810,
            dislikesCount = 19,
            commentsCount = 97
        )
    )
}
