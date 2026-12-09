package com.lotterysimulator.data.runs

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "saved_runs")
data class SavedRunEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val game: String,
    val jackpotUsed: Long,
    val drawCount: Long,
    val spent: Long,
    val totalPayout: Long,
    val winsJackpot: Long,
    val winsMatch5: Long,
    val winsMatch4Bonus: Long,
    val winsMatch4: Long,
    val winsMatch3Bonus: Long,
    val winsMatch3: Long,
    val winsMatch2Bonus: Long,
    val winsMatch1Bonus: Long,
    val winsBonusOnly: Long,
    val payoutJackpot: Long,
    val payoutMatch5: Long,
    val payoutMatch4Bonus: Long,
    val payoutMatch4: Long,
    val payoutMatch3Bonus: Long,
    val payoutMatch3: Long,
    val payoutMatch2Bonus: Long,
    val payoutMatch1Bonus: Long,
    val payoutBonusOnly: Long,
    val drawsWithAWin: Long,
    val longestDrySpell: Long,
    val savedAtEpochMillis: Long,
    val snapshotBlob: String = "",
)
