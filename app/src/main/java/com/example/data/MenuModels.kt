package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class MenuCategory(val label: String) {
    STARTERS("Starters"),
    MAIN_COURSE("Main Course"),
    BREADS("Breads"),
    RICE_BIRYANI("Rice & Biryani"),
    CHINESE("Indo-Chinese"),
    SOUTH_INDIAN("South Indian"),
    BEVERAGES("Beverages"),
    DESSERTS("Desserts");

    companion object {
        fun fromRaw(raw: String?): MenuCategory =
            entries.firstOrNull { it.name == raw } ?: MAIN_COURSE
    }
}

enum class DietaryType(val label: String, val isVeg: Boolean) {
    VEG("Veg", true),
    NON_VEG("Non-Veg", false),
    VEGAN("Vegan", true),
    JAIN("Jain", true);

    companion object {
        fun fromRaw(raw: String?): DietaryType =
            entries.firstOrNull { it.name == raw } ?: VEG
    }
}

enum class SpiceLevel(val label: String) {
    MILD("Mild"),
    MEDIUM("Medium"),
    SPICY("Spicy");

    companion object {
        fun fromRaw(raw: String?): SpiceLevel =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

@Keep
@IgnoreExtraProperties
data class MenuItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val category: String = MenuCategory.MAIN_COURSE.name,
    val priceInr: Int = 0,
    val dietary: String = DietaryType.VEG.name,
    val description: String = "",
    val spiceLevel: String = SpiceLevel.MEDIUM.name,
    val isBestseller: Boolean = false,
    val isAvailable: Boolean = true,
    val waterTag: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class StarterMenuDish(
    val name: String,
    val category: MenuCategory,
    val priceInr: Int,
    val dietary: DietaryType,
    val description: String,
    val spiceLevel: SpiceLevel,
    val isBestseller: Boolean,
    val waterTag: String = ""
)

object RestaurantMenuStarterPack {
    val dishes: List<StarterMenuDish> = listOf(
        StarterMenuDish("Paneer Tikka", MenuCategory.STARTERS, 260, DietaryType.VEG, "Char-grilled cottage cheese marinated in spiced curd.", SpiceLevel.MEDIUM, true, "Low Water"),
        StarterMenuDish("Crispy Corn Pepper", MenuCategory.STARTERS, 210, DietaryType.VEGAN, "Golden sweet corn tossed with cracked pepper and herbs.", SpiceLevel.MEDIUM, false, "Eco Pick"),
        StarterMenuDish("Chicken Malai Kebab", MenuCategory.STARTERS, 320, DietaryType.NON_VEG, "Tender tandoor chicken in creamy cashew-cardamom glaze.", SpiceLevel.MILD, true),
        StarterMenuDish("Dal Makhani", MenuCategory.MAIN_COURSE, 240, DietaryType.VEG, "Slow-simmered black lentils finished with butter & cream.", SpiceLevel.MILD, true),
        StarterMenuDish("Paneer Butter Masala", MenuCategory.MAIN_COURSE, 285, DietaryType.VEG, "Rich tomato-cashew gravy with soft paneer cubes.", SpiceLevel.MEDIUM, true),
        StarterMenuDish("Jain Kadhai Veg", MenuCategory.MAIN_COURSE, 255, DietaryType.JAIN, "No onion, no garlic seasonal veggies in aromatic spices.", SpiceLevel.MEDIUM, false, "Low Water"),
        StarterMenuDish("Butter Garlic Naan", MenuCategory.BREADS, 65, DietaryType.VEG, "Tandoor-baked leavened flatbread brushed with garlic butter.", SpiceLevel.MILD, true),
        StarterMenuDish("Hyderabadi Veg Dum Biryani", MenuCategory.RICE_BIRYANI, 290, DietaryType.VEG, "Fragrant saffron basmati layered with spiced vegetables & raita.", SpiceLevel.SPICY, true),
        StarterMenuDish("Masala Dosa", MenuCategory.SOUTH_INDIAN, 140, DietaryType.VEGAN, "Crisp fermented crepe stuffed with spiced potato masala & chutney.", SpiceLevel.MEDIUM, true, "Eco Pick"),
        StarterMenuDish("Veg Hakka Noodles", MenuCategory.CHINESE, 220, DietaryType.VEGAN, "Wok-tossed noodles with crisp bell peppers & soy-garlic sauce.", SpiceLevel.MEDIUM, false),
        StarterMenuDish("Fresh Lime Soda", MenuCategory.BEVERAGES, 90, DietaryType.VEGAN, "Chilled filtered RO lime cooler — sweet, salted or mixed.", SpiceLevel.MILD, false, "RO Filtered"),
        StarterMenuDish("Gulab Jamun (2 pcs)", MenuCategory.DESSERTS, 120, DietaryType.VEG, "Warm khoya dumplings soaked in rose-cardamom syrup.", SpiceLevel.MILD, true)
    )
}
