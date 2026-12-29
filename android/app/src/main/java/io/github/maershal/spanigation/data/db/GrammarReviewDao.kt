package io.github.maershal.spanigation.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface GrammarReviewDao {
    @Query("SELECT guideId FROM grammar_tracked_guides ORDER BY addedAt, guideId")
    fun trackedGuides(): Flow<List<String>>

    /** A guide that is already there keeps its day. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun track(row: GrammarTrackedGuideEntity)

    /** What is known about its questions stays. */
    @Query("DELETE FROM grammar_tracked_guides WHERE guideId = :guideId")
    suspend fun untrack(guideId: String)

    @Query("SELECT * FROM grammar_reviews")
    fun reviews(): Flow<List<GrammarReviewEntity>>

    @Query("SELECT * FROM grammar_reviews WHERE questionId = :questionId")
    suspend fun review(questionId: String): GrammarReviewEntity?

    @Upsert
    suspend fun put(row: GrammarReviewEntity)

    /** Sentences of the ordinary quizzes that were remembered for long enough. Only reads. */
    @Query("SELECT itemId FROM review_states WHERE kind = 'EXERCISE' AND step >= :step")
    fun exercisesFrom(step: Int): Flow<List<String>>
}
