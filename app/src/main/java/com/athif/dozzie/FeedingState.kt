package com.athif.dozzie

import androidx.annotation.DrawableRes

// ── Food item ─────────────────────────────────────────────────────────────────

data class FoodItem(
    @DrawableRes val drawable: Int,
    val label: String,   // e.g. "eucalyptus sprig" — used in accessibility text
)

fun foodsForPet(petId: String): List<FoodItem> = when (petId) {
    "koala"    -> listOf(
        FoodItem(R.drawable.ic_food_koala_eucalyptus,  "eucalyptus sprig"),
        FoodItem(R.drawable.ic_food_koala_gum_blossom, "gum blossom"),
        FoodItem(R.drawable.ic_food_koala_gumnuts,     "gumnuts"),
    )
    "otter"    -> listOf(
        FoodItem(R.drawable.ic_food_otter_fish,    "fish"),
        FoodItem(R.drawable.ic_food_otter_crab,    "crab"),
        FoodItem(R.drawable.ic_food_otter_scallop, "scallop"),
    )
    "capybara" -> listOf(
        FoodItem(R.drawable.ic_food_capybara_grass,       "grass"),
        FoodItem(R.drawable.ic_food_capybara_watermelon,  "watermelon"),
        FoodItem(R.drawable.ic_food_capybara_lily_pad,    "lily pad"),
    )
    "fox"      -> listOf(
        FoodItem(R.drawable.ic_food_fox_berries, "berries"),
        FoodItem(R.drawable.ic_food_fox_egg,     "egg"),
        FoodItem(R.drawable.ic_food_fox_mouse,   "mouse"),
    )
    else       -> listOf(
        FoodItem(R.drawable.ic_food_koala_eucalyptus,  "eucalyptus sprig"),
        FoodItem(R.drawable.ic_food_koala_gum_blossom, "gum blossom"),
        FoodItem(R.drawable.ic_food_koala_gumnuts,     "gumnuts"),
    )
}

// ── Mouth target data (SVG 512×512 space) ────────────────────────────────────
// Used in Stage 3+ to map the pet's mouth to screen coordinates.
//
// svgCy: vertical centre of the open-mouth shape.
// svgOpenHalfWidth: half the x-span of the open-mouth path.
// Zone radius in SVG units = svgOpenHalfWidth × 1.4 (generous but not huge).

data class PetMouthData(
    val svgCx: Float = 256f,
    val svgCy: Float,
    val svgOpenHalfWidth: Float,
)

fun mouthDataForPet(petId: String): PetMouthData = when (petId) {
    // Koala PATH_MOUTH_OPEN: x 232–280, pivot y=278, bottom y=322 → centre y=300
    "koala"    -> PetMouthData(svgCy = 300f, svgOpenHalfWidth = 24f)
    // Otter mouthOpen: x 232–280, pivot y=266, bottom y=310 → centre y=288
    "otter"    -> PetMouthData(svgCy = 288f, svgOpenHalfWidth = 24f)
    // Capybara mouthOpen: x 230–282, pivot y=276, bottom y=320 → centre y=298
    "capybara" -> PetMouthData(svgCy = 298f, svgOpenHalfWidth = 26f)
    // Fox mouthOpen: x 232–280, pivot y=286, bottom y=328 → centre y=307
    "fox"      -> PetMouthData(svgCy = 307f, svgOpenHalfWidth = 24f)
    else       -> PetMouthData(svgCy = 300f, svgOpenHalfWidth = 24f)
}

// ── Feeding state machine ─────────────────────────────────────────────────────
// Hoisted in HomeScreen, observed by FruitPanel (tiles) and each Canvas (rig).
//
// Idle      → nothing in flight
// Dragging  → foodIndex tile is lifted; overMouth drives the mouth-zone glow
// Eating    → fly-in + munch + gulp + happy sequence playing
// Missed    → sad sequence playing; food has sprung back

sealed class FeedingState {
    object Idle    : FeedingState()
    data class Dragging(val foodIndex: Int, val overMouth: Boolean) : FeedingState()
    object Eating  : FeedingState()
    object Missed  : FeedingState()
}
