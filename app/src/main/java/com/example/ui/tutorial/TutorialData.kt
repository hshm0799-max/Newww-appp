package com.example.ui.tutorial

import com.example.R

enum class TutorialTarget {
    HOME,
    LEAKS,
    COMMUNITY,
    HOSPITALITY,
    STUDIO,
    PROFILE
}

data class TutorialChapter(
    val id: String,
    val number: Int,
    val titleEn: String,
    val titleHi: String,
    val durationSec: Int,
    val imageRes: Int,
    val badgeEn: String,
    val badgeHi: String,
    val captionEn: String,
    val captionHi: String,
    val bulletsEn: List<String>,
    val bulletsHi: List<String>,
    val ctaEn: String,
    val ctaHi: String,
    val target: TutorialTarget
)

object TutorialCatalog {
    val chapters: List<TutorialChapter> = listOf(
        TutorialChapter(
            id = "welcome",
            number = 1,
            titleEn = "Welcome & Quick Start",
            titleHi = "Welcome aur Shuruaat Kaise Karein",
            durationSec = 18,
            imageRes = R.drawable.img_tutorial_welcome_1798378938435,
            badgeEn = "START HERE",
            badgeHi = "YAHAN SE SHURU",
            captionEn = "Welcome to JalRaksha! One app for home water saving, full hotel & restaurant management, leak detection, and viral video growth.",
            captionHi = "JalRaksha mein aapka swagat hai! Ek hi app mein paani bachao, hotel-restaurant ki saari service, leak alerts aur viral video growth kit.",
            bulletsEn = listOf(
                "Sign in once with Google so your data stays synced securely",
                "Watch this 2-minute guided walkthrough with voice narration",
                "Switch between Hinglish and English anytime at the top"
            ),
            bulletsHi = listOf(
                "Google se ek baar login karein taaki saara data safe sync rahe",
                "Is 2-minute video guide mein voice ke saath har step seekhein",
                "Upar se kabhi bhi Hinglish ya English toggle kar sakte hain"
            ),
            ctaEn = "Explore Home Dashboard",
            ctaHi = "Home Dashboard Dekhein",
            target = TutorialTarget.HOME
        ),
        TutorialChapter(
            id = "dashboard",
            number = 2,
            titleEn = "Daily Water Dashboard",
            titleHi = "Daily Paani Tracking Dashboard",
            durationSec = 20,
            imageRes = R.drawable.img_dashboard_banner_1798377600114,
            badgeEn = "LIVE METER",
            badgeHi = "LIVE TRACKING",
            captionEn = "The liquid gauge tracks your usage against the 135 LPCD urban India norm. Tap quick chips or press Log Usage to add readings in 2 seconds.",
            captionHi = "Live water gauge dikhata hai ki aap 135 LPCD norm ke andar hain ya nahi. Quick buttons se 2 second mein kitchen, bath ya tank usage log karein.",
            bulletsEn = listOf(
                "Use Quick Log pills for Bucket Bath, Dishes, Laundry, or RO",
                "Check the 7-day bar chart against your dashed daily goal line",
                "Every log saves directly to your private cloud account"
            ),
            bulletsHi = listOf(
                "Bucket Bath, Dishes, Laundry ya RO ke liye Quick Log tap karein",
                "7-day chart par apne daily target se usage compare karein",
                "Har entry turant aapke secure account mein save hoti hai"
            ),
            ctaEn = "Open Home Dashboard",
            ctaHi = "Dashboard Kholen",
            target = TutorialTarget.HOME
        ),
        TutorialChapter(
            id = "leaks",
            number = 3,
            titleEn = "Smart Leak Detection",
            titleHi = "Smart Leak Detection & Alerts",
            durationSec = 18,
            imageRes = R.drawable.img_dashboard_banner_1798377600114,
            badgeEn = "STOP LOSS",
            badgeHi = "LEAK ROKO",
            captionEn = "Catch hidden cistern, kitchen sink, or overhead tank leaks early. JalRaksha estimates hourly water loss and monthly rupee impact.",
            captionHi = "Chhupe hue cistern, kitchen tap ya rooftop tank ke leak turant pakdein. App bata deta hai ki har mahine kitne paani aur rupaye ka nuksaan ho raha hai.",
            bulletsEn = listOf(
                "Open the Leaks tab to inspect flow spikes and alerts",
                "Use the built-in overnight meter check tool",
                "Mark leaks Fixed to automatically track liters saved"
            ),
            bulletsHi = listOf(
                "Leaks tab mein abnormal flow spikes aur alerts check karein",
                "Overnight meter check se chhupe leaks ka pata lagayein",
                "Fix hone par Mark Fixed dabayein aur bacha paani count karein"
            ),
            ctaEn = "Go to Leaks Tab",
            ctaHi = "Leaks Tab Kholen",
            target = TutorialTarget.LEAKS
        ),
        TutorialChapter(
            id = "hotel_rooms",
            number = 4,
            titleEn = "Hotel Rooms & Restaurant Tables",
            titleHi = "Hotel Rooms aur Dining Tables Setup",
            durationSec = 24,
            imageRes = R.drawable.img_hotel_hub_banner_1798378936570,
            badgeEn = "HOTEL HUB",
            badgeHi = "HOTEL & CAFE",
            captionEn = "Open the Hotel & Restaurant Suite from Home. In one tap load starter rooms, dining tables, kitchen and laundry zones, then tap any card to update status.",
            captionHi = "Home se Hotel & Restaurant Suite kholen. Ek tap mein rooms, dining tables, kitchen aur laundry zones load karein aur status Ready, Occupied ya Cleaning badlein.",
            bulletsEn = listOf(
                "Tap Load Starter Setup to add rooms, tables & utility zones",
                "Open Digital Menu & QR Studio to generate printable table QR codes",
                "Monitor total covers, guests, and water usage per zone"
            ),
            bulletsHi = listOf(
                "Load Starter Setup dabate hi rooms, tables aur kitchen ready ho jate hain",
                "Digital Menu & QR Studio se printable table QR menu banayein",
                "Har zone ka paani usage aur guest count live dekhein"
            ),
            ctaEn = "Open Hotel Suite",
            ctaHi = "Hotel Suite Kholen",
            target = TutorialTarget.HOSPITALITY
        ),
        TutorialChapter(
            id = "hotel_ops",
            number = 5,
            titleEn = "FSSAI Checklist, Bills & Tickets",
            titleHi = "Hygiene Checklist, Tanker Bills & Issues",
            durationSec = 24,
            imageRes = R.drawable.img_tutorial_ops_1798378936579,
            badgeEn = "ALL SERVICES",
            badgeHi = "SAARI SERVICE",
            captionEn = "Manage morning, evening, and closing SOP checklists, record water tanker, LPG & grocery bills with automatic GST calculation, and log guest reviews or repairs.",
            captionHi = "Morning se closing tak FSSAI hygiene checklist, tanker, LPG aur grocery bills GST ke saath save karein, aur guest reviews ya repair tickets track karein.",
            bulletsEn = listOf(
                "Load the 10-step FSSAI, grease trap & tank float SOP pack",
                "Log vendor bills with auto GST calculation & Paid/Pending status",
                "Track plumbing, AC, kitchen repairs & 1–5 star guest eco-ratings"
            ),
            bulletsHi = listOf(
                "10-step FSSAI, grease trap aur tank float SOP list ek tap mein load karein",
                "Vendor bills mein GST auto calculate hota hai — Paid/Pending track karein",
                "Plumbing, AC, kitchen issues aur guest star ratings ek jagah rakhein"
            ),
            ctaEn = "Manage Operations",
            ctaHi = "Ops Hub Kholen",
            target = TutorialTarget.HOSPITALITY
        ),
        TutorialChapter(
            id = "hotel_ai",
            number = 6,
            titleEn = "AI Hotel Problem Solver",
            titleHi = "AI Hotel & Restaurant Problem Solver",
            durationSec = 20,
            imageRes = R.drawable.img_tutorial_ops_1798378936579,
            badgeEn = "AI CONSULTANT",
            badgeHi = "AI SOLUTION",
            captionEn = "Facing high bills, blocked grease traps, slow peak-hour orders, or food waste? Describe the problem in Hinglish or English to get an instant step-by-step SOP and ₹ savings plan.",
            captionHi = "High tanker bill, kitchen grease block, slow dining service ya food waste? Apni problem Hinglish mein likhein aur AI se turant step-by-step SOP aur ₹ bachat plan paayein.",
            bulletsEn = listOf(
                "Tap preset problems or type your own restaurant/hotel issue",
                "Get root cause, immediate fixes, staff SOP & monthly ₹ savings",
                "Every generated plan saves automatically for staff training"
            ),
            bulletsHi = listOf(
                "Preset problem chunein ya apni hotel/restaurant dikkat type karein",
                "Root cause, immediate action steps, staff SOP aur ₹ savings milegi",
                "Har plan automatically history mein save hota hai"
            ),
            ctaEn = "Try AI Solver",
            ctaHi = "AI Solver Chalayein",
            target = TutorialTarget.HOSPITALITY
        ),
        TutorialChapter(
            id = "board_studio",
            number = 7,
            titleEn = "Reels, Rewards & Viral Studio",
            titleHi = "Reels Points aur Viral Video Studio",
            durationSec = 24,
            imageRes = R.drawable.img_viral_studio_banner_1798378272091,
            badgeEn = "EARN & GROW",
            badgeHi = "POINTS KAMAO",
            captionEn = "Create short eco Reels from Home to earn up to 100 points per video (10 pts = ₹5 off hotel or restaurant bookings), and use Viral Studio to generate ready-to-post kits.",
            captionHi = "Home se short Reels banakar har video par 100 pts tak kamao (10 pts = ₹5 discount hotel/restaurant booking par), aur Viral Studio se teeno platforms ke viral kits banayein.",
            bulletsEn = listOf(
                "Record or upload a Reel to earn up to 100 reward points per video",
                "Redeem points at checkout for up to 50% off room or table bookings",
                "Use Viral Studio for YouTube, Instagram & Facebook growth kits"
            ),
            bulletsHi = listOf(
                "Reel record ya upload karke har video par 100 pts tak kamao",
                "Hotel room ya table booking mein points se 50% tak discount paayein",
                "Viral Studio se YouTube, Instagram aur Facebook growth kit banayein"
            ),
            ctaEn = "Open Viral Studio",
            ctaHi = "Viral Studio Kholen",
            target = TutorialTarget.STUDIO
        ),
        TutorialChapter(
            id = "profile_finish",
            number = 8,
            titleEn = "Profile & Ready to Go!",
            titleHi = "Profile Setup aur Aap Ready Hain!",
            durationSec = 16,
            imageRes = R.drawable.img_community_banner_1798377599382,
            badgeEn = "ALL SET",
            badgeHi = "TAIYAR HAIN",
            captionEn = "Set your city, household or staff size, and daily water goal in Profile. You can replay this video guide anytime from Home, Hotel Hub, or Profile.",
            captionHi = "Profile mein apna city, members/staff count aur daily paani goal set karein. Yeh video guide aap kabhi bhi Home, Hotel Hub ya Profile se dobara dekh sakte hain.",
            bulletsEn = listOf(
                "Customize city, locality, members & smart meter mode in Profile",
                "Check the Urban India Water-Saving Playbook tips",
                "Start tracking today and watch your monthly bill drop!"
            ),
            bulletsHi = listOf(
                "Profile mein city, locality, members aur target goal update karein",
                "Water-Saving Playbook se roz naye saving tips padhein",
                "Aaj se tracking shuru karein aur apna monthly bill kam karein!"
            ),
            ctaEn = "Finish & Start App",
            ctaHi = "Shuru Karein",
            target = TutorialTarget.HOME
        )
    )

    val totalDurationSec: Int get() = chapters.sumOf { it.durationSec }

    fun chapterStartSec(index: Int): Int =
        chapters.take(index.coerceIn(0, chapters.size)).sumOf { it.durationSec }

    fun formatTime(totalSec: Int): String {
        val safe = totalSec.coerceAtLeast(0)
        val min = safe / 60
        val sec = safe % 60
        return "%d:%02d".format(min, sec)
    }
}
