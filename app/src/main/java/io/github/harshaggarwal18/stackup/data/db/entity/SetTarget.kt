package io.github.harshaggarwal18.stackup.data.db.entity

import androidx.room.ColumnInfo

/** Planned values for one set. All optional; a blank target simply is not shown. */
data class SetTarget(
    @ColumnInfo(name = "target_reps_min") val repsMin: Int? = null,
    @ColumnInfo(name = "target_reps_max") val repsMax: Int? = null,
    @ColumnInfo(name = "target_load_mg") val loadMg: Long? = null,
    @ColumnInfo(name = "target_load_unit") val loadUnit: EnteredUnit? = null,
    @ColumnInfo(name = "target_load_x100") val loadX100: Long? = null,
    /** "70% of 1RM" style target, times 10. Shown as an estimate only when history exists. */
    @ColumnInfo(name = "target_pct_1rm_x10") val pct1rmX10: Int? = null,
    @ColumnInfo(name = "target_duration_ms") val durationMs: Long? = null,
    @ColumnInfo(name = "target_distance_mm") val distanceMm: Long? = null,
    @ColumnInfo(name = "target_rpe_x10") val rpeX10: Int? = null,
    @ColumnInfo(name = "target_rir") val rir: Int? = null,
)
