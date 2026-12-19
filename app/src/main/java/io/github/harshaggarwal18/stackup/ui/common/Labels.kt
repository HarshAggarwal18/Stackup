package io.github.harshaggarwal18.stackup.ui.common

import io.github.harshaggarwal18.stackup.data.db.entity.LoadConvention
import io.github.harshaggarwal18.stackup.data.db.entity.Muscle
import io.github.harshaggarwal18.stackup.data.db.entity.Tracking

object Labels {
    fun muscle(m: Muscle) = when (m) {
        Muscle.CHEST -> "Chest"; Muscle.SHOULDERS -> "Shoulders"; Muscle.BICEPS -> "Biceps"; Muscle.TRICEPS -> "Triceps"
        Muscle.FOREARMS -> "Forearms"; Muscle.BACK_LATS -> "Back (lats)"; Muscle.TRAPS_NECK -> "Traps & neck"
        Muscle.LOWER_BACK -> "Lower back"; Muscle.ABS -> "Abs"; Muscle.OBLIQUES -> "Obliques"; Muscle.GLUTES -> "Glutes"
        Muscle.QUADRICEPS -> "Quads"; Muscle.HAMSTRINGS -> "Hamstrings"; Muscle.CALVES -> "Calves"; Muscle.HIPS_ADDUCTORS -> "Adductors"
    }

    val equipment = linkedMapOf(
        "barbell" to "Barbell", "dumbbell" to "Dumbbell", "kettlebell" to "Kettlebell", "machine" to "Machine",
        "cable" to "Cable", "band" to "Band", "pull_up_bar" to "Pull-up bar", "cardio_machine" to "Cardio machine",
        "traditional" to "Traditional (gada, mudgar…)", "none" to "No equipment", "other" to "Other",
    )

    val groups = linkedMapOf(
        "barbell" to "Barbell", "dumbbell" to "Dumbbell", "kettlebell" to "Kettlebell", "machine" to "Machine",
        "cable" to "Cable", "bodyweight" to "Bodyweight", "core" to "Core", "home" to "Home & band", "cardio" to "Cardio",
        "mobility" to "Mobility & stretching", "yoga" to "Yoga", "surya" to "Surya Namaskar", "indian" to "Indian traditional",
        "sports" to "Sports & athletics", "custom" to "Custom",
    )

    fun group(key: String) = groups[key] ?: key.replaceFirstChar { it.uppercase() }
    fun equipment(key: String?) = key?.let { equipment[it] ?: it } ?: "No equipment"

    fun tracking(t: Tracking) = when (t) {
        Tracking.WEIGHT_REPS -> "Weight × reps"; Tracking.BODYWEIGHT_REPS -> "Bodyweight reps"; Tracking.ASSISTED_REPS -> "Assisted reps"
        Tracking.DURATION -> "Time"; Tracking.DISTANCE_DURATION -> "Distance & time"; Tracking.DISTANCE -> "Distance"
        Tracking.REPS_ONLY -> "Reps only"
    }

    fun loadNote(load: LoadConvention, implements: Int) = when (load) {
        LoadConvention.PER_IMPLEMENT -> if (implements >= 2) "Weight is per dumbbell; volume counts both hands." else "Weight is per dumbbell or bell."
        LoadConvention.BODYWEIGHT_PLUS -> "Log added weight only (belt, vest or plate). Leave empty for bodyweight."
        LoadConvention.ASSISTED -> "Log the assistance; it lowers what you lift, so it never counts as volume."
        LoadConvention.TOTAL -> "Log the total weight moved (bar plus plates, or the stack)."
        LoadConvention.NONE -> ""
    }
}
