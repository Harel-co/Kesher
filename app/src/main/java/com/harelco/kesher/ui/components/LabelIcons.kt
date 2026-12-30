package com.harelco.kesher.ui.components

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.harelco.kesher.R

/**
 * The icon set offered for labels, grouped so the picker can be browsed by kind.
 * Keys are stored in preferences, so a label keeps its icon across restarts and after
 * a backup restore - never rename one.
 */
object LabelIcons {

    class Category(@StringRes val titleRes: Int, val keys: List<String>)

    val categories: List<Category> = listOf(
        Category(R.string.label_cat_work, listOf("work", "briefcase", "badge", "corporate_fare", "engineering", "construction", "savings", "account_balance")),
        Category(R.string.label_cat_home, listOf("home", "apartment", "key", "chair", "bed", "lightbulb", "cleaning_services")),
        Category(R.string.label_cat_people, listOf("person", "group", "family_restroom", "favorite", "child_care", "elderly", "school", "medical_services", "support_agent")),
        Category(R.string.label_cat_hobbies, listOf("sport", "sports_basketball", "fitness_center", "music_note", "movie", "photo_camera", "menu_book", "palette", "pets", "park", "sports_esports", "beach_access")),
        Category(R.string.label_cat_transport, listOf("directions_car", "flight", "train", "directions_bus", "two_wheeler", "local_taxi", "sailing", "pedal_bike")),
        Category(R.string.label_cat_food, listOf("restaurant", "local_cafe", "local_pizza", "cake", "local_bar", "fastfood", "icecream")),
        Category(R.string.label_cat_other, listOf("star", "bolt", "shopping_cart", "build", "mail", "call", "celebration", "eco")),
    )

    /** Every key, in picker order. */
    val options: List<String> = categories.flatMap { it.keys }

    @DrawableRes
    fun drawableFor(key: String?): Int? = when (key) {
        "work" -> R.drawable.ic_label_work
        "briefcase" -> R.drawable.ic_label_briefcase
        "badge" -> R.drawable.ic_label_badge
        "corporate_fare" -> R.drawable.ic_label_corporate_fare
        "engineering" -> R.drawable.ic_label_engineering
        "construction" -> R.drawable.ic_label_construction
        "savings" -> R.drawable.ic_label_savings
        "account_balance" -> R.drawable.ic_label_account_balance
        "home" -> R.drawable.ic_label_home
        "apartment" -> R.drawable.ic_label_apartment
        "key" -> R.drawable.ic_label_key
        "chair" -> R.drawable.ic_label_chair
        "bed" -> R.drawable.ic_label_bed
        "lightbulb" -> R.drawable.ic_label_lightbulb
        "cleaning_services" -> R.drawable.ic_label_cleaning_services
        "person" -> R.drawable.ic_label_person
        "group" -> R.drawable.ic_label_group
        "family_restroom" -> R.drawable.ic_label_family_restroom
        "favorite" -> R.drawable.ic_label_favorite
        "child_care" -> R.drawable.ic_label_child_care
        "elderly" -> R.drawable.ic_label_elderly
        "school" -> R.drawable.ic_label_school
        "medical_services" -> R.drawable.ic_label_medical_services
        "support_agent" -> R.drawable.ic_label_support_agent
        "sport" -> R.drawable.ic_label_sport
        "sports_basketball" -> R.drawable.ic_label_sports_basketball
        "fitness_center" -> R.drawable.ic_label_fitness_center
        "music_note" -> R.drawable.ic_label_music_note
        "movie" -> R.drawable.ic_label_movie
        "photo_camera" -> R.drawable.ic_label_photo_camera
        "menu_book" -> R.drawable.ic_label_menu_book
        "palette" -> R.drawable.ic_label_palette
        "pets" -> R.drawable.ic_label_pets
        "park" -> R.drawable.ic_label_park
        "sports_esports" -> R.drawable.ic_label_sports_esports
        "beach_access" -> R.drawable.ic_label_beach_access
        "directions_car" -> R.drawable.ic_label_directions_car
        "flight" -> R.drawable.ic_label_flight
        "train" -> R.drawable.ic_label_train
        "directions_bus" -> R.drawable.ic_label_directions_bus
        "two_wheeler" -> R.drawable.ic_label_two_wheeler
        "local_taxi" -> R.drawable.ic_label_local_taxi
        "sailing" -> R.drawable.ic_label_sailing
        "pedal_bike" -> R.drawable.ic_label_pedal_bike
        "restaurant" -> R.drawable.ic_label_restaurant
        "local_cafe" -> R.drawable.ic_label_local_cafe
        "local_pizza" -> R.drawable.ic_label_local_pizza
        "cake" -> R.drawable.ic_label_cake
        "local_bar" -> R.drawable.ic_label_local_bar
        "fastfood" -> R.drawable.ic_label_fastfood
        "icecream" -> R.drawable.ic_label_icecream
        "star" -> R.drawable.ic_label_star
        "bolt" -> R.drawable.ic_label_bolt
        "shopping_cart" -> R.drawable.ic_label_shopping_cart
        "build" -> R.drawable.ic_label_build
        "mail" -> R.drawable.ic_label_mail
        "call" -> R.drawable.ic_label_call
        "celebration" -> R.drawable.ic_label_celebration
        "eco" -> R.drawable.ic_label_eco
        else -> null
    }
}
