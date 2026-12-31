package com.diegodavid.supersave.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.LocalDate

@Entity(tableName = "segments")
data class Segment(
    @PrimaryKey val start: LocalDate,
    val end: LocalDate,
    val budget: Long,
    // Database v5: how much of the budget came from what the segment before it left over
    // (positive) or overspent (negative), as of the day it froze (D41). null = unknown, or
    // the first segment of a month. Stored, because editing last week later doesn't change
    // this frozen budget either (D3).
    val fromPrevious: Long? = null,
    // Database v5: how much [budget] changed after it froze: balance corrections (D18) and
    // monthly costs added or changed (D38). Already in [budget]; kept so home can show it.
    @ColumnInfo(defaultValue = "0") val changes: Long = 0,
)
