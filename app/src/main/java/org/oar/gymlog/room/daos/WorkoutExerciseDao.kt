package org.oar.gymlog.room.daos

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import org.oar.gymlog.room.entities.WorkoutExerciseEntity

@Dao
interface WorkoutExerciseDao {
    @Query("SELECT * FROM workout_exercise")
    fun getAll(): List<WorkoutExerciseEntity>

    @Update
    fun update(vararg variations: WorkoutExerciseEntity)

    @Query("UPDATE workout_exercise SET exercise_order = :order WHERE workoutExerciseId = :id")
    fun updateOrder(id: Int, order: Int): Int

    @Insert
    fun insert(variation: WorkoutExerciseEntity): Long

    @Insert
    fun insertAll(workoutExercises: List<WorkoutExerciseEntity>): LongArray

    @Delete
    fun delete(workoutExercise: WorkoutExerciseEntity): Int
}
