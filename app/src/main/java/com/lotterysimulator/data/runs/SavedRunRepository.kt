package com.lotterysimulator.data.runs

import com.lotterysimulator.domain.PRIZE_TIER_COUNT
import com.lotterysimulator.engine.RunSnapshot
import com.lotterysimulator.engine.RunSnapshotCodec
import com.lotterysimulator.engine.RunTotals
import kotlinx.coroutines.flow.Flow

class SavedRunRepository(
    private val dao: SavedRunDao,
) {
    fun observeAll(): Flow<List<SavedRunEntity>> = dao.observeAll()

    suspend fun clearAll() {
        dao.deleteAll()
    }

    suspend fun delete(id: Long) {
        dao.deleteById(id)
    }

    suspend fun restore(run: SavedRunEntity): Long {
        return dao.insert(run)
    }

    suspend fun save(
        totals: RunTotals,
        name: String,
        savedAtEpochMillis: Long = System.currentTimeMillis(),
        snapshot: RunSnapshot? = null,
    ): Long {
        return dao.insert(totals.toEntity(name, savedAtEpochMillis, snapshot))
    }
}

fun RunTotals.toEntity(
    name: String,
    savedAtEpochMillis: Long,
    snapshot: RunSnapshot? = null,
): SavedRunEntity {
    require(tierWins.size == PRIZE_TIER_COUNT)
    require(tierPayouts.size == PRIZE_TIER_COUNT)
    return SavedRunEntity(
        name = name,
        game = game.name,
        jackpotUsed = jackpot,
        drawCount = drawCount,
        spent = spent,
        totalPayout = totalPayout,
        winsJackpot = tierWins[0],
        winsMatch5 = tierWins[1],
        winsMatch4Bonus = tierWins[2],
        winsMatch4 = tierWins[3],
        winsMatch3Bonus = tierWins[4],
        winsMatch3 = tierWins[5],
        winsMatch2Bonus = tierWins[6],
        winsMatch1Bonus = tierWins[7],
        winsBonusOnly = tierWins[8],
        payoutJackpot = tierPayouts[0],
        payoutMatch5 = tierPayouts[1],
        payoutMatch4Bonus = tierPayouts[2],
        payoutMatch4 = tierPayouts[3],
        payoutMatch3Bonus = tierPayouts[4],
        payoutMatch3 = tierPayouts[5],
        payoutMatch2Bonus = tierPayouts[6],
        payoutMatch1Bonus = tierPayouts[7],
        payoutBonusOnly = tierPayouts[8],
        drawsWithAWin = drawsWithAWin,
        longestDrySpell = longestDrySpell,
        savedAtEpochMillis = savedAtEpochMillis,
        snapshotBlob = snapshot?.let(RunSnapshotCodec::encode).orEmpty(),
    )
}
